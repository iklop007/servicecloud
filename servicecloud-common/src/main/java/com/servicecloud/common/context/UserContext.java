package com.servicecloud.common.context;

import com.servicecloud.common.security.LoginUser;

/**
 * 当前登录用户上下文, 由 AuthInterceptor 解析 JWT 后写入
 */
public final class UserContext {

    private static final ThreadLocal<LoginUser> USER = new ThreadLocal<>();

    private UserContext() {
    }

    public static void set(LoginUser user) {
        USER.set(user);
    }

    public static LoginUser get() {
        return USER.get();
    }

    /** 获取当前用户, 未登录返回 null; 内部定时任务等场景无用户上下文 */
    public static Long userIdOrNull() {
        LoginUser u = USER.get();
        return u == null ? null : u.getUserId();
    }

    public static void clear() {
        USER.remove();
    }
}
