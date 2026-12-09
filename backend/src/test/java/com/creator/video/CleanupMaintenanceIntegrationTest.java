package com.creator.video;

import com.creator.identity.application.RegisterUser;
import com.creator.identity.domain.AccountSummary;
import com.creator.identity.domain.DeviceSession;
import com.creator.identity.domain.DeviceSessionRepository;
import com.creator.identity.infrastructure.persistence.DeviceSessionMaintenance;
import com.creator.video.domain.NotificationRepository;
import com.creator.video.infrastructure.NotificationMaintenance;
import java.sql.Timestamp;
import java.time.LocalDateTime;
import java.util.UUID;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.context.ActiveProfiles;

import static org.junit.jupiter.api.Assertions.*;

@SpringBootTest
@ActiveProfiles("test")
class CleanupMaintenanceIntegrationTest {
    @Autowired JdbcTemplate database;
    @Autowired NotificationRepository notifications;
    @Autowired DeviceSessionRepository sessions;
    @Autowired NotificationMaintenance notificationMaintenance;
    @Autowired DeviceSessionMaintenance deviceSessionMaintenance;
    @Autowired RegisterUser registration;
    AccountSummary user;

    @BeforeEach
    void reset() {
        user = registration.execute("cleanup_" + UUID.randomUUID().toString().substring(0, 8), "SafePassword123");
    }

    @AfterEach
    void cleanup() {
        database.update("DELETE FROM notification WHERE user_id=?", user.id());
        database.update("DELETE FROM user_session WHERE user_id=?", user.id());
    }

    @Test
    void notificationCleanupDeletesOnlyRowsOlderThanRetention() {
        notifications.add(user.id(), "REVIEW", "old", "", "/old");
        notifications.add(user.id(), "REVIEW", "fresh", "", "/fresh");
        database.update("UPDATE notification SET created_at=? WHERE user_id=? AND title='old'",
                Timestamp.valueOf(LocalDateTime.now().minusDays(100)), user.id());

        notificationMaintenance.clean();

        assertEquals(0, count("SELECT COUNT(*) FROM notification WHERE user_id=? AND title='old'", user.id()));
        assertEquals(1, count("SELECT COUNT(*) FROM notification WHERE user_id=? AND title='fresh'", user.id()));
    }

    @Test
    void sessionCleanupDeletesExpiredAndOldRevokedButKeepsActiveAndRecentlyRevoked() {
        LocalDateTime now = LocalDateTime.now();
        session("expired", now.minusDays(2), now.minusDays(1), null, 1);
        session("revoked-old", now, now.plusDays(1), now.minusDays(30), 2);
        session("revoked-recent", now, now.plusDays(1), now.minusDays(1), 3);
        session("active", now, now.plusDays(1), null, 4);

        deviceSessionMaintenance.clean();

        assertEquals(0, count("SELECT COUNT(*) FROM user_session WHERE user_id=? AND id='expired'", user.id()));
        assertEquals(0, count("SELECT COUNT(*) FROM user_session WHERE user_id=? AND id='revoked-old'", user.id()));
        assertEquals(1, count("SELECT COUNT(*) FROM user_session WHERE user_id=? AND id='revoked-recent'", user.id()));
        assertEquals(1, count("SELECT COUNT(*) FROM user_session WHERE user_id=? AND id='active'", user.id()));
    }

    private void session(String id, LocalDateTime createdAt, LocalDateTime expiresAt,
            LocalDateTime revokedAt, int index) {
        sessions.insert(new DeviceSession(id, user.id(), String.format("%064d", index), 0,
                "127.0.0.1", "test-agent", createdAt, createdAt, expiresAt, null));
        if (revokedAt != null) {
            database.update("UPDATE user_session SET revoked_at=? WHERE id=?",
                    Timestamp.valueOf(revokedAt), id);
        }
    }

    private int count(String sql, Object... arguments) {
        return database.queryForObject(sql, Integer.class, arguments);
    }
}
