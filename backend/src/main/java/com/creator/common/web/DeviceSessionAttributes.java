package com.creator.common.web;

import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpSession;

/**
 * 当前设备会话在请求和 Session 中的属性名。
 *
 * <p>Web 入口只读取这里的属性，不直接依赖安全基础设施。</p>
 */
public final class DeviceSessionAttributes {
    public static final String REQUEST_ID = "creator.deviceSession.id";
    public static final String SESSION_ID = "creator.deviceSession.id";

    private DeviceSessionAttributes() {
    }

    public static String currentId(HttpServletRequest request) {
        Object value = request.getAttribute(REQUEST_ID);
        if (value instanceof String id) return id;
        HttpSession session = request.getSession(false);
        Object stored = session == null ? null : session.getAttribute(SESSION_ID);
        return stored instanceof String id ? id : null;
    }
}
