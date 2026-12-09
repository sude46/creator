CREATE INDEX idx_notification_cleanup ON notification(created_at, id);
CREATE INDEX idx_user_session_cleanup ON user_session(revoked_at, expires_at);
