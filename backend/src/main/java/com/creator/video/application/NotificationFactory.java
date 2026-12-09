package com.creator.video.application;

import com.creator.video.domain.NotificationMessage;
import com.creator.video.domain.NotificationType;
import org.springframework.stereotype.Component;

/**
 * 集中构造各业务场景的通知内容。业务 Service 只描述“发生了什么”，
 * 标题、正文、链接和聚合文案由这里统一维护。
 */
@Component
public class NotificationFactory {
    public NotificationMessage review(long userId, boolean approved, String reason, long videoId) {
        return NotificationMessage.builder(userId, NotificationType.REVIEW)
                .title(approved ? "作品审核通过" : "作品未通过")
                .body(reason == null ? "" : reason)
                .link("/studio/" + videoId)
                .build();
    }

    public NotificationMessage comment(long userId, String author, long videoId) {
        return NotificationMessage.builder(userId, NotificationType.COMMENT)
                .title(author + " 评论了你的作品")
                .link("/videos/" + videoId)
                .aggregate("COMMENT:" + videoId + ":root", " 条新评论", "最新来自 " + author)
                .build();
    }

    public NotificationMessage commentReply(long userId, String author, long videoId, String link) {
        return NotificationMessage.builder(userId, NotificationType.COMMENT)
                .title(author + " 回复了你的评论")
                .link(link)
                .aggregate("COMMENT:" + videoId + ":reply", " 条新回复", "最新来自 " + author)
                .build();
    }

    public NotificationMessage reportResolved(long userId, boolean removed, String reason, String link) {
        String message = reason == null || reason.isBlank() ? "管理员已处理你的举报。" : reason;
        return NotificationMessage.builder(userId, NotificationType.REPORT)
                .title(removed ? "举报已处理：内容已删除" : "举报已处理：未发现违规")
                .body(message)
                .link(link)
                .build();
    }

    public NotificationMessage appealResolved(long userId, boolean accepted, String link, String reason) {
        return NotificationMessage.builder(userId, NotificationType.APPEAL)
                .title(accepted ? "申诉已受理" : "申诉已驳回")
                .body(reason == null ? "" : reason)
                .link(link)
                .build();
    }

    public NotificationMessage moderation(long userId, long commentId, String reason) {
        return NotificationMessage.builder(userId, NotificationType.MODERATION)
                .title("评论已被删除")
                .body(reason == null || reason.isBlank() ? "你可以在站内提交申诉。" : reason)
                .link("/comments/" + commentId + "/appeal")
                .build();
    }

    public NotificationMessage follow(long userId, String follower) {
        return NotificationMessage.builder(userId, NotificationType.FOLLOW)
                .title(follower + " 关注了你")
                .link("/authors/" + userId)
                .build();
    }

    public NotificationMessage mention(long userId, String author, long videoId) {
        return NotificationMessage.builder(userId, NotificationType.MENTION)
                .title(author + " 在评论中提到了你")
                .body("打开作品查看评论。")
                .link("/videos/" + videoId)
                .build();
    }
}
