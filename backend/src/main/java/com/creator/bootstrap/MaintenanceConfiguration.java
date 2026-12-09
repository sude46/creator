package com.creator.bootstrap;

import com.creator.identity.domain.DeviceSessionRepository;
import com.creator.identity.infrastructure.persistence.DeviceSessionMaintenance;
import com.creator.video.domain.NotificationRepository;
import com.creator.video.infrastructure.NotificationMaintenance;
import java.time.Clock;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.context.annotation.Profile;
import org.springframework.scheduling.annotation.EnableScheduling;

/**
 * API 进程的周期清理任务。Worker 不重复执行这些维护任务。
 */
@Configuration
@Profile("!worker")
@EnableScheduling
public class MaintenanceConfiguration {
    @Bean
    NotificationMaintenance notificationMaintenance(NotificationRepository notifications, Clock clock,
            @Value("${creator.notification.retention-days:90}") int retentionDays,
            @Value("${creator.notification.cleanup-limit:500}") int limit) {
        return new NotificationMaintenance(notifications, clock, retentionDays, limit);
    }

    @Bean
    DeviceSessionMaintenance deviceSessionMaintenance(DeviceSessionRepository sessions, Clock clock,
            @Value("${creator.session.retention-days:7}") int retentionDays,
            @Value("${creator.session.cleanup-limit:500}") int limit) {
        return new DeviceSessionMaintenance(sessions, clock, retentionDays, limit);
    }
}
