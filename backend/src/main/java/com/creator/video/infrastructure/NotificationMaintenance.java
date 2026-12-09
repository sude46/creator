package com.creator.video.infrastructure;

import com.creator.video.domain.NotificationRepository;
import java.time.Clock;
import java.time.LocalDateTime;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.scheduling.annotation.Scheduled;

/**
 * 删除超过保留期的站内通知。每轮只处理有界数量，避免一次清理锁住大表。
 */
public class NotificationMaintenance {
    private static final Logger LOGGER = LoggerFactory.getLogger(NotificationMaintenance.class);
    private final NotificationRepository notifications;
    private final Clock clock;
    private final int retentionDays;
    private final int limit;

    public NotificationMaintenance(NotificationRepository notifications, Clock clock, int retentionDays, int limit) {
        if (retentionDays < 1 || retentionDays > 3650) {
            throw new IllegalArgumentException("Notification retention days must be 1..3650");
        }
        if (limit < 1 || limit > 5000) {
            throw new IllegalArgumentException("Notification cleanup limit must be 1..5000");
        }
        this.notifications = notifications;
        this.clock = clock;
        this.retentionDays = retentionDays;
        this.limit = limit;
    }

    @Scheduled(fixedDelayString = "${creator.notification.cleanup-interval-ms:3600000}",
            initialDelayString = "${creator.notification.cleanup-interval-ms:3600000}")
    public void clean() {
        try {
            int deleted = notifications.deleteOlderThan(
                    LocalDateTime.now(clock).minusDays(retentionDays), limit);
            if (deleted > 0) LOGGER.info("Expired notifications removed [count={}]", deleted);
        } catch (RuntimeException exception) {
            LOGGER.warn("Notification cleanup unavailable [failure={}]; next run will retry",
                    exception.getClass().getSimpleName());
        }
    }
}
