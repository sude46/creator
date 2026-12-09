package com.creator.video.application.moderation;

import com.creator.identity.domain.Actor;

/**
 * 举报和申诉共同的目标类型策略。
 *
 * <p>目标类型的“是否存在、是否可操作、如何删除、如何恢复、通知链接”由具体实现负责，
 * 举报/申诉用例只负责鉴权、事务和状态记录。</p>
 */
public interface ModerationTarget {
    String type();

    void requireReportable(long targetId);

    void requireAppealable(Actor actor, long targetId);

    void remove(Actor actor, long targetId, String reason);

    void restore(Actor actor, long targetId, String reason);

    String reportNotificationLink(long targetId);

    String appealLink(long targetId);
}
