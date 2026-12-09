package com.creator.video.application.moderation;

import com.creator.common.BusinessException;
import com.creator.common.ErrorCode;
import com.creator.identity.domain.Actor;
import com.creator.video.application.CommentService;
import com.creator.video.domain.CommentRepository;
import org.springframework.stereotype.Component;

/**
 * 评论举报/申诉的目标策略。
 */
@Component
public class CommentModerationTarget implements ModerationTarget {
    private final CommentRepository comments;
    private final CommentService commentService;

    public CommentModerationTarget(CommentRepository comments, CommentService commentService) {
        this.comments = comments;
        this.commentService = commentService;
    }

    @Override
    public String type() {
        return "COMMENT";
    }

    @Override
    public void requireReportable(long targetId) {
        comments.find(targetId).orElseThrow(() -> new BusinessException(ErrorCode.NOT_FOUND));
    }

    @Override
    public void requireAppealable(Actor actor, long targetId) {
        var comment = comments.findAny(targetId)
                .orElseThrow(() -> new BusinessException(ErrorCode.NOT_FOUND));
        if (comment.userId() != actor.id() || !comment.status().equals("DELETED")) {
            throw new BusinessException(ErrorCode.INVALID_APPEAL);
        }
    }

    @Override
    public void remove(Actor actor, long targetId, String reason) {
        commentService.delete(actor, targetId, reason);
    }

    @Override
    public void restore(Actor actor, long targetId, String reason) {
        var comment = comments.findAny(targetId)
                .orElseThrow(() -> new BusinessException(ErrorCode.NOT_FOUND));
        if (!comment.status().equals("DELETED")) throw new BusinessException(ErrorCode.PUBLICATION_STATE_CONFLICT);
        if (comment.parentId() != null) {
            var parent = comments.findAny(comment.parentId())
                    .orElseThrow(() -> new BusinessException(ErrorCode.NOT_FOUND));
            if (!parent.status().equals("ACTIVE")) throw new BusinessException(ErrorCode.PUBLICATION_STATE_CONFLICT);
        }
        if (!comments.restore(comment.id())) throw new BusinessException(ErrorCode.PUBLICATION_STATE_CONFLICT);
    }

    @Override
    public String reportNotificationLink(long targetId) {
        return comments.find(targetId).map(comment -> "/videos/" + comment.videoId()).orElse(null);
    }

    @Override
    public String appealLink(long targetId) {
        return "/comments/" + targetId + "/appeal";
    }
}
