// ServiceCloud 接入网关
//
// 职责:
//  1. HTTP 反向代理: 按路径前缀路由到后端微服务(前端只与网关通信)
//  2. WebSocket 实时推送: 业务服务事件经 /internal/push 进入, 按租户/用户通道扇出
//  3. 入口限流: 令牌桶(按 token/IP), 生产在 LB 层做集群限流
//  4. 静态资源托管: 前端构建产物(saas-web/dist), 与 API 同源避免跨域
//
// 选型说明: 高并发长连接场景(工单状态实时推送、Agent SSE 代理)Go 的
// goroutine 模型比 Java 线程模型成本低一个数量级, 详见 docs/01-architecture.md
package main

import (
	"context"
	"crypto/hmac"
	"crypto/sha256"
	"encoding/base64"
	"encoding/json"
	"errors"
	"log"
	"net/http"
	"net/http/httputil"
	"net/url"
	"os"
	"os/signal"
	"strings"
	"sync"
	"sync/atomic"
	"syscall"
	"time"

	"github.com/gin-gonic/gin"
	"github.com/gorilla/websocket"
)

const (
	jwtSecret    = "ServiceCloud@2026!JWT-Secret-Dev-Only-Change-Me"
	internalToken = "ServiceCloud-Internal-Token-2026"
)

var (
	// 路由表: 前缀 → 上游服务
	routes = map[string]string{
		"/api/auth":    "http://127.0.0.1:8081",
		"/api/users":   "http://127.0.0.1:8081",
		"/api/roles":   "http://127.0.0.1:8081",
		"/api/tenants": "http://127.0.0.1:8081",
		"/api/audit":   "http://127.0.0.1:8081",
		"/api/tickets": "http://127.0.0.1:8082",
		"/api/categories": "http://127.0.0.1:8082",
		"/api/workflow": "http://127.0.0.1:8083",
		"/api/console": "http://127.0.0.1:8084",
		// 开放 API 仅在 /open/v1 与 /open/docs(swagger) 下, 避免前缀过宽吞掉前端路由
		"/open/v1":   "http://127.0.0.1:8084",
		"/open/docs": "http://127.0.0.1:8084",
		"/api/agent": "http://127.0.0.1:8085",
	}
)

func main() {
	port := os.Getenv("PORT")
	if port == "" {
		port = "9090"
	}
	gin.SetMode(gin.ReleaseMode)
	router := gin.New()
	router.Use(gin.Recovery(), rateLimitMiddleware())

	hub := newHub()
	go hub.run()

	// 反向代理
	proxies := buildProxies(router, hub)

	// WebSocket
	router.GET("/ws", func(c *gin.Context) { handleWS(c, hub) })

	// 内部推送(业务服务 → 网关 → WebSocket 扇出)
	router.POST("/internal/push", func(c *gin.Context) { handleInternalPush(c, hub) })

	// 健康检查与指标
	router.GET("/healthz", func(c *gin.Context) { c.String(200, "ok") })
	router.GET("/metrics", handleMetrics)

	// 前端静态资源(与 API 同源)
	serveStatic(router)

	_ = proxies

	srv := &http.Server{Addr: ":" + port, Handler: router}
	go func() {
		log.Printf("gateway listening on :%s", port)
		if err := srv.ListenAndServe(); err != nil && !errors.Is(err, http.ErrServerClosed) {
			log.Fatalf("listen: %v", err)
		}
	}()

	// 优雅关闭: 先摘流量再停, WebSocket 连接给 3s 缓冲
	quit := make(chan os.Signal, 1)
	signal.Notify(quit, syscall.SIGINT, syscall.SIGTERM)
	<-quit
	log.Println("shutting down gateway...")
	ctx, cancel := context.WithTimeout(context.Background(), 5*time.Second)
	defer cancel()
	hub.shutdown()
	_ = srv.Shutdown(ctx)
	log.Println("gateway stopped")
}

// ---------------- 反向代理 ----------------

func buildProxies(router *gin.Engine, hub *hub) map[string]*httputil.ReverseProxy {
	proxies := make(map[string]*httputil.ReverseProxy, len(routes))
	for prefix, upstream := range routes {
		target, err := url.Parse(upstream)
		if err != nil {
			log.Fatalf("bad upstream %s: %v", upstream, err)
		}
		proxy := httputil.NewSingleHostReverseProxy(target)
		// SSE 需要及时冲刷(Agent 流式回答), 禁用缓冲
		proxy.FlushInterval = 50 * time.Millisecond
		proxies[prefix] = proxy
		p := prefix
		router.Any(p, gin.WrapH(proxy))
		router.Any(p+"/*path", gin.WrapH(proxy))
	}
	return proxies
}

// ---------------- WebSocket Hub ----------------

type hub struct {
	// channel → 连接集合; 通道约定: tenant:{tid} 租户广播, tenant:{tid}:user:{uid} 定向
	channels map[string]map[*client]struct{}
	mu       sync.RWMutex
	closed   atomic.Bool
}

func newHub() *hub {
	return &hub{channels: make(map[string]map[*client]struct{})}
}

type client struct {
	conn     *websocket.Conn
	send     chan []byte
	channels []string
	ip       string
}

var upgrader = websocket.Upgrader{
	// 网关同源部署, 前端经 axios 带 token 连接; 生产域名白名单按需收紧
	CheckOrigin: func(r *http.Request) bool { return true },
	ReadBufferSize:  4096,
	WriteBufferSize: 4096,
}

type wsMessage struct {
	Type string          `json:"type"`
	Data json.RawMessage `json:"data"`
}

func handleWS(c *gin.Context, hub *hub) {
	token := c.Query("token")
	claims, err := parseJWT(token)
	if err != nil {
		c.JSON(401, gin.H{"error": "invalid token"})
		return
	}
	conn, err := upgrader.Upgrade(c.Writer, c.Request, nil)
	if err != nil {
		return
	}
	wsTotal.Add(1)
	wsActive.Add(1)
	cl := &client{conn: conn, send: make(chan []byte, 64), ip: c.ClientIP()}
	// 订阅: 租户广播 + 个人定向
	cl.channels = []string{
		"tenant:" + claims.TenantID.String(),
		"tenant:" + claims.TenantID.String() + ":user:" + claims.UserID,
	}
	hub.mu.Lock()
	for _, ch := range cl.channels {
		if hub.channels[ch] == nil {
			hub.channels[ch] = make(map[*client]struct{})
		}
		hub.channels[ch][cl] = struct{}{}
	}
	hub.mu.Unlock()

	go cl.writePump(hub)
	go cl.readPump(hub)
}

// 写协程: 慢连接丢弃, 避免阻塞整个 hub
func (cl *client) writePump(hub *hub) {
	ticker := time.NewTicker(30 * time.Second)
	defer func() {
		ticker.Stop()
		cl.conn.Close()
		hub.remove(cl)
	}()
	for {
		select {
		case msg, ok := <-cl.send:
			_ = cl.conn.SetWriteDeadline(time.Now().Add(10 * time.Second))
			if !ok {
				_ = cl.conn.WriteMessage(websocket.CloseMessage, []byte{})
				return
			}
			if err := cl.conn.WriteMessage(websocket.TextMessage, msg); err != nil {
				return
			}
		case <-ticker.C:
			_ = cl.conn.SetWriteDeadline(time.Now().Add(10 * time.Second))
			if err := cl.conn.WriteMessage(websocket.PingMessage, nil); err != nil {
				return
			}
		}
	}
}

// 读协程: 客户端不回 pong 视为死连接; 业务上客户端只收不发
func (cl *client) readPump(hub *hub) {
	defer func() {
		hub.remove(cl)
		cl.conn.Close()
	}()
	cl.conn.SetReadLimit(1024)
	_ = cl.conn.SetReadDeadline(time.Now().Add(90 * time.Second))
	cl.conn.SetPongHandler(func(string) error {
		return cl.conn.SetReadDeadline(time.Now().Add(90 * time.Second))
	})
	for {
		if _, _, err := cl.conn.ReadMessage(); err != nil {
			return
		}
	}
}

func (h *hub) remove(cl *client) {
	h.mu.Lock()
	defer h.mu.Unlock()
	if wsActive.Load() > 0 {
		wsActive.Add(-1)
	}
	for _, ch := range cl.channels {
		delete(h.channels[ch], cl)
		if len(h.channels[ch]) == 0 {
			delete(h.channels, ch)
		}
	}
}

func (h *hub) broadcast(channel string, msg []byte) {
	h.mu.RLock()
	defer h.mu.RUnlock()
	for cl := range h.channels[channel] {
		select {
		case cl.send <- msg:
		default:
			// 发送缓冲满: 直接断开, 防止慢消费者拖垮推送(生产由客户端重连兜底)
			go h.remove(cl)
			_ = cl.conn.Close()
		}
	}
}

func (h *hub) shutdown() {
	h.closed.Store(true)
	h.mu.Lock()
	defer h.mu.Unlock()
	for _, conns := range h.channels {
		for cl := range conns {
			close(cl.send)
		}
	}
	h.channels = make(map[string]map[*client]struct{})
}

func (h *hub) run() {
	// 占位: 生产环境订阅 Redis Pub/Sub(业务服务 publish, 网关 subscribe),
	// 本地模式由 /internal/push HTTP 直推, 见 docs/01-architecture.md 推送链路设计
}

func handleInternalPush(c *gin.Context, hub *hub) {
	if c.GetHeader("X-Internal-Token") != internalToken {
		c.JSON(403, gin.H{"error": "forbidden"})
		return
	}
	var req struct {
		Channel string          `json:"channel"`
		Type    string          `json:"type"`
		Data    json.RawMessage `json:"data"`
	}
	if err := c.ShouldBindJSON(&req); err != nil {
		c.JSON(400, gin.H{"error": "bad request"})
		return
	}
	msg, _ := json.Marshal(wsMessage{Type: req.Type, Data: req.Data})
	hub.broadcast(req.Channel, msg)
	pushTotal.Add(1)
	c.JSON(200, gin.H{"ok": true})
}

// ---------------- JWT(HS256, 与 Java 侧 JwtUtil 共享密钥) ----------------

// 注意: tid 是 Java 侧 Long(雪花ID, 超过 JS 安全整数), JSON 里是 number,
// Go 侧用 json.Number 接收避免精度丢失, 与 Java 侧序列化为字符串的策略对齐
type jwtClaims struct {
	UserID   string      `json:"sub"`
	TenantID json.Number `json:"tid"`
}

func parseJWT(token string) (*jwtClaims, error) {
	parts := strings.Split(token, ".")
	if len(parts) != 3 {
		return nil, errors.New("malformed token")
	}
	mac := hmac.New(sha256.New, []byte(jwtSecret))
	mac.Write([]byte(parts[0] + "." + parts[1]))
	expected := mac.Sum(nil)
	sig, err := base64.RawURLEncoding.DecodeString(parts[2])
	if err != nil || !hmac.Equal(sig, expected) {
		return nil, errors.New("signature mismatch")
	}
	payload, err := base64.RawURLEncoding.DecodeString(parts[1])
	if err != nil {
		return nil, err
	}
	var claims jwtClaims
	if err := json.Unmarshal(payload, &claims); err != nil {
		return nil, err
	}
	// 过期校验
	var exp struct {
		Exp int64 `json:"exp"`
	}
	_ = json.Unmarshal(payload, &exp)
	if exp.Exp > 0 && exp.Exp < time.Now().Unix() {
		return nil, errors.New("token expired")
	}
	if claims.UserID == "" || claims.TenantID.String() == "" {
		return nil, errors.New("missing claims")
	}
	return &claims, nil
}

// ---------------- 限流(令牌桶) ----------------

var (
	limiterMu  sync.Mutex
	rateBucket = make(map[string]*bucket)
)

type bucket struct {
	tokens   float64
	last     time.Time
	capacity float64
	rate     float64
}

// 单机令牌桶: API 60 QPS / WebSocket 连接 10 次每分钟; 生产集群限流见 Sentinel
func allow(key string, capacity, rate float64) bool {
	limiterMu.Lock()
	defer limiterMu.Unlock()
	now := time.Now()
	b := rateBucket[key]
	if b == nil || b.capacity != capacity {
		b = &bucket{tokens: capacity, last: now, capacity: capacity, rate: rate}
		rateBucket[key] = b
	}
	b.tokens += now.Sub(b.last).Seconds() * b.rate
	if b.tokens > b.capacity {
		b.tokens = b.capacity
	}
	b.last = now
	if b.tokens < 1 {
		return false
	}
	b.tokens--
	return true
}

func rateLimitMiddleware() gin.HandlerFunc {
	return func(c *gin.Context) {
		reqTotal.Add(1)
		key := "api:" + c.ClientIP()
		capacity, rate := 60.0, 30.0
		if strings.HasPrefix(c.Request.URL.Path, "/ws") {
			key = "ws:" + c.ClientIP()
			capacity, rate = 20.0, 10.0
		}
		if !allow(key, capacity, rate) {
			c.AbortWithStatusJSON(429, gin.H{"error": "too many requests"})
			return
		}
		c.Next()
	}
}

// ---------------- 指标(手写 text 格式, 不引外部依赖) ----------------

var (
	reqTotal  atomic.Int64
	wsActive  atomic.Int64
	wsTotal   atomic.Int64
	pushTotal atomic.Int64
)

func handleMetrics(c *gin.Context) {
	c.Header("Content-Type", "text/plain; version=0.0.4")
	_, _ = c.Writer.WriteString(
		"# HELP gateway_http_requests_total 网关请求总数\n" +
			"# TYPE gateway_http_requests_total counter\n" +
			"gateway_http_requests_total " + itoa(reqTotal.Load()) + "\n" +
			"# HELP gateway_ws_active WebSocket 活跃连接数\n" +
			"# TYPE gateway_ws_active gauge\n" +
			"gateway_ws_active " + itoa(wsActive.Load()) + "\n" +
			"# HELP gateway_ws_connections_total WebSocket 连接累计\n" +
			"# TYPE gateway_ws_connections_total counter\n" +
			"gateway_ws_connections_total " + itoa(wsTotal.Load()) + "\n" +
			"# HELP gateway_push_total 推送事件总数\n" +
			"# TYPE gateway_push_total counter\n" +
			"gateway_push_total " + itoa(pushTotal.Load()) + "\n")
}

func itoa(n int64) string {
	if n == 0 {
		return "0"
	}
	var buf [20]byte
	i := len(buf)
	for n > 0 {
		i--
		buf[i] = byte('0' + n%10)
		n /= 10
	}
	return string(buf[i:])
}

// ---------------- 静态资源 ----------------

// 定位前端构建产物: 依次尝试仓库内相对路径与可执行文件相对路径,
// 兼容从仓库根目录(scripts/start-local.sh)与 gateway 目录两种启动方式
func resolveDist() string {
	candidates := []string{"saas-web/dist", "../saas-web/dist", "dist"}
	for _, path := range candidates {
		if info, err := os.Stat(path); err == nil && info.IsDir() {
			return path
		}
	}
	return ""
}

func serveStatic(router *gin.Engine) {
	dist := resolveDist()
	if dist == "" {
		log.Printf("frontend dist not found, static serving disabled (run scripts/build.sh first)")
		return
	}
	log.Printf("serving frontend dist: %s", dist)
	router.Static("/assets", dist+"/assets")
	router.StaticFile("/favicon.ico", dist+"/favicon.ico")
	// SPA fallback(前端路由经 history 模式, 刷新时回落到 index.html)
	router.NoRoute(func(c *gin.Context) {
		path := c.Request.URL.Path
		if c.Request.Method == http.MethodGet && !strings.HasPrefix(path, "/api") &&
			!strings.HasPrefix(path, "/open/v1") && !strings.HasPrefix(path, "/open/docs") &&
			!strings.HasPrefix(path, "/internal") && !strings.HasPrefix(path, "/ws") {
			c.File(dist + "/index.html")
			return
		}
		c.JSON(404, gin.H{"error": "not found"})
	})
}
