package com.creator.video.domain;

import java.util.Locale;
import java.util.Optional;

/**
 * 站内通知类型。类型白名单集中在这里，避免 Service 和查询接口各维护一份。
 */
public enum NotificationType {
    REVIEW,
    COMMENT,
    FOLLOW,
    REPORT,
    APPEAL,
    MODERATION,
    MENTION;

    public static Optional<NotificationType> parse(String value) {
        if (value == null || value.isBlank()) return Optional.empty();
        try {
            return Optional.of(valueOf(value.trim().toUpperCase(Locale.ROOT)));
        } catch (IllegalArgumentException exception) {
            return Optional.empty();
        }
    }
}
