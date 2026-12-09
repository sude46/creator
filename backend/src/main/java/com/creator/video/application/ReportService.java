package com.creator.video.application;

import com.creator.common.*;
import com.creator.identity.application.AccountQueryService;
import com.creator.identity.domain.Actor;
import com.creator.video.application.moderation.ModerationTargets;
import com.creator.video.domain.*;
import org.springframework.beans.factory.ObjectProvider;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
public class ReportService {
    private final ReportRepository reports;
    private final ModerationTargets targets;
    private final AccountQueryService accounts;
    private final ObjectProvider<NotificationService> notifications;
    public ReportService(ReportRepository reports, ModerationTargets targets, AccountQueryService accounts,
            ObjectProvider<NotificationService> notifications) {
        this.reports = reports;
        this.targets = targets;
        this.accounts = accounts;
        this.notifications = notifications;
    }
    @Transactional(timeout = 5)
    public void report(Actor actor, String targetType, long targetId, String reason) {
        active(actor);
        var target = targets.find(targetType).orElseThrow(() -> new BusinessException(ErrorCode.INVALID_REQUEST));
        String clean = reason == null ? "" : reason.trim();
        if (clean.isEmpty() || clean.length() > 500) throw new BusinessException(ErrorCode.INVALID_REQUEST);
        target.requireReportable(targetId);
        reports.add(actor.id(), target.type(), targetId, clean);
    }
    @Transactional(readOnly = true)
    public PageResult<ContentReport> list(Actor actor, String status, PageRequest page) {
        requireAdmin(actor);
        String clean = status == null || status.isBlank() ? null : status.trim().toUpperCase();
        if (clean != null && !(clean.equals("OPEN") || clean.equals("DISMISSED") || clean.equals("REMOVED"))) {
            throw new BusinessException(ErrorCode.INVALID_REQUEST);
        }
        return new PageResult<>(reports.page(clean, page), reports.count(clean), page.page(), page.size());
    }
    @Transactional(timeout = 5)
    public void resolve(Actor actor, long id, String action, String reason) {
        requireAdmin(actor);
        String cleanAction = action == null ? "" : action.trim().toUpperCase();
        if (!(cleanAction.equals("DISMISS") || cleanAction.equals("REMOVE"))) throw new BusinessException(ErrorCode.INVALID_REQUEST);
        var report = reports.lock(id).orElseThrow(() -> new BusinessException(ErrorCode.NOT_FOUND));
        if (!report.status().equals("OPEN")) throw new BusinessException(ErrorCode.STALE_WRITE);
        var target = targets.find(report.targetType())
                .orElseThrow(() -> new BusinessException(ErrorCode.INVALID_REQUEST));
        String notificationLink = target.reportNotificationLink(report.targetId());
        if (cleanAction.equals("REMOVE")) {
            target.remove(actor, report.targetId(), reason);
        }
        boolean removed = cleanAction.equals("REMOVE");
        if (!reports.resolve(id, actor.id(), removed ? "REMOVED" : "DISMISSED", reason)) {
            throw new BusinessException(ErrorCode.STALE_WRITE);
        }
        String cleanReason = reason == null || reason.isBlank() ? "管理员已处理你的举报。" : reason;
        notifications.ifAvailable(service -> service.reportResolved(report.reporterId(), removed, cleanReason,
                removed ? null : notificationLink));
    }
    private void active(Actor actor) {
        if (actor == null) throw new BusinessException(ErrorCode.UNAUTHENTICATED);
        if (!accounts.current(actor.username()).equals(actor)) throw new BusinessException(ErrorCode.SESSION_INVALID);
    }
    private void requireAdmin(Actor actor) {
        active(actor);
        if (!actor.canModerate()) throw new BusinessException(ErrorCode.FORBIDDEN);
    }
}
