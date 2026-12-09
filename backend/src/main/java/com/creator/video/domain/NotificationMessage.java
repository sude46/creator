package com.creator.video.domain;

/**
 * 一条待写入的通知消息。
 *
 * <p>普通通知只使用 userId/type/title/body/link；评论通知额外带上聚合键、计数单位和
 * “最新来自”文案，由 NotificationService 决定新增还是更新聚合行。</p>
 */
public record NotificationMessage(long userId, NotificationType type, String title, String body, String link,
        String aggregateKey, String aggregateLabel, String aggregateLatest) {
    public NotificationMessage {
        if (userId <= 0) throw new IllegalArgumentException("Notification user is required");
        if (type == null) throw new IllegalArgumentException("Notification type is required");
        if (title == null || title.isBlank()) throw new IllegalArgumentException("Notification title is required");
        body = body == null ? "" : body;
        boolean aggregate = aggregateKey != null && !aggregateKey.isBlank();
        if (!aggregate && (aggregateLabel != null || aggregateLatest != null)) {
            throw new IllegalArgumentException("Aggregate metadata requires an aggregate key");
        }
        if (aggregate && (aggregateLabel == null || aggregateLatest == null)) {
            throw new IllegalArgumentException("Aggregate key requires label and latest text");
        }
    }

    public boolean aggregated() {
        return aggregateKey != null && !aggregateKey.isBlank();
    }

    public static Builder builder(long userId, NotificationType type) {
        return new Builder(userId, type);
    }

    public static final class Builder {
        private final long userId;
        private final NotificationType type;
        private String title;
        private String body = "";
        private String link;
        private String aggregateKey;
        private String aggregateLabel;
        private String aggregateLatest;

        private Builder(long userId, NotificationType type) {
            this.userId = userId;
            this.type = type;
        }

        public Builder title(String value) {
            this.title = value;
            return this;
        }

        public Builder body(String value) {
            this.body = value;
            return this;
        }

        public Builder link(String value) {
            this.link = value;
            return this;
        }

        public Builder aggregate(String key, String label, String latest) {
            this.aggregateKey = key;
            this.aggregateLabel = label;
            this.aggregateLatest = latest;
            return this;
        }

        public NotificationMessage build() {
            return new NotificationMessage(userId, type, title, body, link,
                    aggregateKey, aggregateLabel, aggregateLatest);
        }
    }
}
