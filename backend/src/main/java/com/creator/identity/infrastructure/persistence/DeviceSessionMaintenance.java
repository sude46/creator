package com.creator.identity.infrastructure.persistence;

import com.creator.identity.domain.DeviceSessionRepository;
import java.time.Clock;
import java.time.LocalDateTime;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.scheduling.annotation.Scheduled;

/**
 * 删除已过期以及已经撤销超过保留期的设备会话。每轮只处理有界数量。
 */
public class DeviceSessionMaintenance {
    private static final Logger LOGGER = LoggerFactory.getLogger(DeviceSessionMaintenance.class);
    private final DeviceSessionRepository sessions;
    private final Clock clock;
    private final int retentionDays;
    private final int limit;

    public DeviceSessionMaintenance(DeviceSessionRepository sessions, Clock clock, int retentionDays, int limit) {
        if (retentionDays < 1 || retentionDays > 3650) {
            throw new IllegalArgumentException("Session retention days must be 1..3650");
        }
        if (limit < 1 || limit > 5000) {
            throw new IllegalArgumentException("Session cleanup limit must be 1..5000");
        }
        this.sessions = sessions;
        this.clock = clock;
        this.retentionDays = retentionDays;
        this.limit = limit;
    }

    @Scheduled(fixedDelayString = "${creator.session.cleanup-interval-ms:3600000}",
            initialDelayString = "${creator.session.cleanup-interval-ms:3600000}")
    public void clean() {
        try {
            LocalDateTime now = LocalDateTime.now(clock);
            int deleted = sessions.deleteStale(now, now.minusDays(retentionDays), limit);
            if (deleted > 0) LOGGER.info("Stale device sessions removed [count={}]", deleted);
        } catch (RuntimeException exception) {
            LOGGER.warn("Device session cleanup unavailable [failure={}]; next run will retry",
                    exception.getClass().getSimpleName());
        }
    }
}
