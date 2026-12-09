package com.creator.video.domain;

import com.creator.video.application.NotificationFactory;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.*;

class NotificationMessageTest {
    private final NotificationFactory factory = new NotificationFactory();

    @Test
    void reviewMessageCarriesApprovalOutcomeAndStudioLink() {
        var approved = factory.review(7, true, null, 42);
        assertEquals(NotificationType.REVIEW, approved.type());
        assertEquals("作品审核通过", approved.title());
        assertEquals("", approved.body());
        assertEquals("/studio/42", approved.link());
        assertFalse(approved.aggregated());

        var rejected = factory.review(7, false, "内容不符合规范", 42);
        assertEquals("作品未通过", rejected.title());
        assertEquals("内容不符合规范", rejected.body());
    }

    @Test
    void commentMessagesExposeAggregateKeyLabelAndLatestSource() {
        var comment = factory.comment(7, "alice", 42);
        assertEquals(NotificationType.COMMENT, comment.type());
        assertEquals("alice 评论了你的作品", comment.title());
        assertEquals("/videos/42", comment.link());
        assertTrue(comment.aggregated());
        assertEquals("COMMENT:42:root", comment.aggregateKey());
        assertEquals(" 条新评论", comment.aggregateLabel());
        assertEquals("最新来自 alice", comment.aggregateLatest());

        var reply = factory.commentReply(7, "bob", 42, "/videos/42");
        assertEquals("bob 回复了你的评论", reply.title());
        assertEquals("COMMENT:42:reply", reply.aggregateKey());
        assertEquals(" 条新回复", reply.aggregateLabel());
    }

    @Test
    void reportAndAppealMessagesKeepNotificationLinks() {
        var removed = factory.reportResolved(7, true, "确认违规", null);
        assertEquals(NotificationType.REPORT, removed.type());
        assertEquals("举报已处理：内容已删除", removed.title());
        assertEquals("确认违规", removed.body());
        assertNull(removed.link());

        var accepted = factory.appealResolved(7, true, "/comments/9/appeal", "恢复评论");
        assertEquals("申诉已受理", accepted.title());
        assertEquals("/comments/9/appeal", accepted.link());
    }

    @Test
    void builderRejectsIncompleteAggregateMetadata() {
        assertThrows(IllegalArgumentException.class, () -> NotificationMessage.builder(7, NotificationType.COMMENT)
                .title("评论")
                .link("/videos/42")
                .aggregate("COMMENT:42:root", null, "最新来自 alice")
                .build());
    }

    @Test
    void notificationTypeParsingIsCentralizedAndStrict() {
        assertEquals(NotificationType.REVIEW, NotificationType.parse(" review ").orElseThrow());
        assertTrue(NotificationType.parse(null).isEmpty());
        assertTrue(NotificationType.parse("UNKNOWN").isEmpty());
    }
}
