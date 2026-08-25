package com.servicecloud.common.security;

import io.jsonwebtoken.Claims;
import io.jsonwebtoken.JwtException;
import io.jsonwebtoken.Jwts;
import io.jsonwebtoken.security.Keys;

import javax.crypto.SecretKey;
import java.nio.charset.StandardCharsets;
import java.util.Date;
import java.util.List;

/**
 * JWT 工具, HS256 对称签名, 网关与各服务共享同一 secret 即可离线验签
 */
public class JwtUtil {

    private static final String CLAIM_TENANT_ID = "tid";
    private static final String CLAIM_USER_NAME = "name";
    private static final String CLAIM_ACCOUNT = "account";
    private static final String CLAIM_ROLES = "roles";

    private final SecretKey key;
    private final long expireMillis;

    public JwtUtil(String secret, long expireHours) {
        if (secret == null || secret.length() < 32) {
            throw new IllegalArgumentException("jwt secret must be at least 32 chars");
        }
        this.key = Keys.hmacShaKeyFor(secret.getBytes(StandardCharsets.UTF_8));
        this.expireMillis = expireHours * 3600_000L;
    }

    public String createToken(LoginUser user) {
        long now = System.currentTimeMillis();
        return Jwts.builder()
                .subject(String.valueOf(user.getUserId()))
                .claim(CLAIM_TENANT_ID, user.getTenantId())
                .claim(CLAIM_ACCOUNT, user.getAccount())
                .claim(CLAIM_USER_NAME, user.getUserName())
                .claim(CLAIM_ROLES, user.getRoles())
                .issuedAt(new Date(now))
                .expiration(new Date(now + expireMillis))
                .signWith(key)
                .compact();
    }

    /**
     * @throws JwtException 令牌非法或过期
     */
    public LoginUser parse(String token) {
        Claims claims = Jwts.parser().verifyWith(key).build()
                .parseSignedClaims(token).getPayload();
        Number tid = claims.get(CLAIM_TENANT_ID, Number.class);
        @SuppressWarnings("unchecked")
        List<String> roles = claims.get(CLAIM_ROLES, List.class);
        return LoginUser.builder()
                .userId(Long.valueOf(claims.getSubject()))
                .tenantId(tid == null ? null : tid.longValue())
                .account(claims.get(CLAIM_ACCOUNT, String.class))
                .userName(claims.get(CLAIM_USER_NAME, String.class))
                .roles(roles)
                .build();
    }
}
