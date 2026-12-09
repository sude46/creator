package com.creator.video.application;

import com.creator.common.*;
import com.creator.identity.application.AccountQueryService;
import com.creator.identity.domain.Actor;
import com.creator.video.domain.Notification;
import com.creator.video.domain.NotificationMessage;
import com.creator.video.domain.NotificationRepository;
import com.creator.video.domain.NotificationType;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
public class NotificationService {
    private final NotificationRepository notifications;
    private final NotificationFactory factory;
    private final AccountQueryService accounts;

    public NotificationService(NotificationRepository notifications, NotificationFactory factory,
            AccountQueryService accounts) {
        this.notifications = notifications;
        this.factory = factory;
        this.accounts = accounts;
    }

    public void review(long userId, boolean approved, String reason, long videoId) {
        publish(factory.review(userId, approved, reason, videoId));
    }

    public void comment(long userId, String author, long videoId) {
        publishAggregated(factory.comment(userId, author, videoId));
    }

    public void commentReply(long userId, String author, long videoId, String link) {
        publishAggregated(factory.commentReply(userId, author, videoId, link));
    }

    public void reportResolved(long userId, boolean removed, String reason, String link) {
        publish(factory.reportResolved(userId, removed, reason, link));
    }

    public void appealResolved(long userId, boolean accepted, String link, String reason) {
        publish(factory.appealResolved(userId, accepted, link, reason));
    }

    public void moderation(long userId, long commentId, String reason) {
        publish(factory.moderation(userId, commentId, reason));
    }

    public void follow(long userId, String follower) {
        publish(factory.follow(userId, follower));
    }

    public void mention(long userId, String author, long videoId) {
        publish(factory.mention(userId, author, videoId));
    }

    @Transactional(readOnly = true)
    public PageResult<Notification> list(Actor actor, boolean unreadOnly, String type, PageRequest page) {
        active(actor);
        String cleanType = null;
        if (type != null && !type.isBlank()) {
            cleanType = NotificationType.parse(type)
                    .map(NotificationType::name)
                    .orElseThrow(() -> new BusinessException(ErrorCode.INVALID_REQUEST));
        }
        return new PageResult<>(notifications.page(actor.id(), unreadOnly, cleanType, page),
                notifications.count(actor.id(), unreadOnly, cleanType), page.page(), page.size());
    }

    public PageResult<Notification> list(Actor actor, PageRequest page) { return list(actor, false, null, page); }

    @Transactional(readOnly = true)
    public long unread(Actor actor) { active(actor); return notifications.unread(actor.id()); }

    @Transactional(timeout = 5)
    public void markRead(Actor actor, long id) { active(actor); notifications.markRead(actor.id(), id); }

    @Transactional(timeout = 5)
    public void markAll(Actor actor) { active(actor); notifications.markAll(actor.id()); }

    @Transactional(timeout = 5)
    public void delete(Actor actor, long id) {
        active(actor);
        if (id <= 0 || !notifications.delete(actor.id(), id)) throw new BusinessException(ErrorCode.NOT_FOUND);
    }

    @Transactional(timeout = 5)
    public void clearRead(Actor actor) { active(actor); notifications.clearRead(actor.id()); }

    private void publish(NotificationMessage message) {
        notifications.add(message.userId(), message.type().name(), message.title(), message.body(), message.link());
    }

    private void publishAggregated(NotificationMessage message) {
        var existing = notifications.findAggregate(message.userId(), message.type().name(), message.aggregateKey());
        if (existing != null) {
            int count = existing.count() + 1;
            notifications.updateAggregated(existing.id(), count + message.aggregateLabel(),
                    message.aggregateLatest(), count, java.time.LocalDateTime.now(java.time.ZoneOffset.UTC));
        } else {
            notifications.addAggregated(message.userId(), message.type().name(), message.aggregateKey(),
                    message.title(), message.body(), message.link());
        }
    }

    private void active(Actor actor) {
        if (actor == null) throw new BusinessException(ErrorCode.UNAUTHENTICATED);
        if (!accounts.current(actor.username()).equals(actor)) throw new BusinessException(ErrorCode.SESSION_INVALID);
    }
}
