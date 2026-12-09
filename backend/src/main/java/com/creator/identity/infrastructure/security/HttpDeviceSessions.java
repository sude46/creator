package com.creator.identity.infrastructure.security;

import com.creator.common.web.DeviceSessionAttributes;
import com.creator.identity.application.DeviceSessionService;
import com.creator.identity.domain.DeviceSession;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpSession;
import org.springframework.stereotype.Component;

@Component
public class HttpDeviceSessions implements DeviceSessionRegistrar, DeviceSessionGuard {
    private final DeviceSessionService sessions;

    public HttpDeviceSessions(DeviceSessionService sessions) { this.sessions = sessions; }

    @Override
    public void register(long userId, HttpServletRequest request) {
        HttpSession session = request.getSession(true);
        String previous = attribute(session);
        DeviceSession created = sessions.register(userId, session.getId(),
                request.getHeader("User-Agent"), request.getRemoteAddr());
        if (previous != null && !previous.equals(created.id())) sessions.logout(previous);
        session.setAttribute(DeviceSessionAttributes.SESSION_ID, created.id());
        request.setAttribute(DeviceSessionAttributes.REQUEST_ID, created.id());
    }

    @Override
    public boolean validate(long userId, HttpServletRequest request) {
        HttpSession session = request.getSession(false);
        String id = session == null ? null : attribute(session);
        if (id == null || !sessions.validate(userId, id, session.getId())) return false;
        request.setAttribute(DeviceSessionAttributes.REQUEST_ID, id);
        return true;
    }

    public String currentId(HttpServletRequest request) {
        return DeviceSessionAttributes.currentId(request);
    }

    public void logout(HttpServletRequest request) {
        String id = currentId(request);
        sessions.logout(id);
        HttpSession session = request.getSession(false);
        if (session != null) session.removeAttribute(DeviceSessionAttributes.SESSION_ID);
        request.removeAttribute(DeviceSessionAttributes.REQUEST_ID);
    }

    private String attribute(HttpSession session) {
        Object value = session == null ? null : session.getAttribute(DeviceSessionAttributes.SESSION_ID);
        return value instanceof String id ? id : null;
    }
}
