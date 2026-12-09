package com.creator.video.application;

import com.creator.common.BusinessException;
import com.creator.common.ErrorCode;
import com.creator.common.PageRequest;
import com.creator.identity.application.AccountQueryService;
import com.creator.identity.domain.Actor;
import com.creator.identity.domain.AdminScope;
import com.creator.identity.domain.Role;
import com.creator.video.application.moderation.ModerationTarget;
import com.creator.video.application.moderation.ModerationTargets;
import com.creator.video.domain.AppealRepository;
import com.creator.video.domain.ContentAppeal;
import com.creator.video.domain.ContentReport;
import com.creator.video.domain.ReportRepository;
import java.time.LocalDateTime;
import java.util.List;
import java.util.Optional;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.*;

class ModerationTargetResolutionTest {
    private final Actor admin = new Actor(1L, "admin", Role.ADMIN, AdminScope.SUPER_ADMIN);
    private final AccountQueryService accounts = new AccountQueryService(null) {
        @Override
        public Actor current(String username) {
            return admin;
        }
    };
    private final ModerationTargets targets = new ModerationTargets(List.of());

    @Test
    void reportWithStoredUnknownTargetTypeIsRejectedBeforeResolution() {
        var repository = new ReportRepositoryStub("USER");
        var service = new ReportService(repository, targets, accounts, null);

        assertEquals(ErrorCode.INVALID_REQUEST,
                failure(() -> service.resolve(admin, 42, "DISMISS", "未知目标类型")));
        assertFalse(repository.resolved);
    }

    @Test
    void appealWithStoredUnknownTargetTypeIsRejectedBeforeResolution() {
        var repository = new AppealRepositoryStub("USER");
        var service = new AppealService(repository, targets, accounts, null, null);

        assertEquals(ErrorCode.INVALID_REQUEST,
                failure(() -> service.resolve(admin, 42, "REJECT", "未知目标类型")));
        assertFalse(repository.resolved);
    }

    @Test
    void duplicateTargetTypesFailFast() {
        assertThrows(IllegalStateException.class,
                () -> new ModerationTargets(List.of(new StubTarget("VIDEO"), new StubTarget("video"))));
    }

    private ErrorCode failure(org.junit.jupiter.api.function.Executable operation) {
        return assertThrows(BusinessException.class, operation).getCode();
    }

    private static final class StubTarget implements ModerationTarget {
        private final String type;

        private StubTarget(String type) {
            this.type = type;
        }

        @Override
        public String type() { return type; }

        @Override
        public void requireReportable(long targetId) { }

        @Override
        public void requireAppealable(Actor actor, long targetId) { }

        @Override
        public void remove(Actor actor, long targetId, String reason) { }

        @Override
        public void restore(Actor actor, long targetId, String reason) { }

        @Override
        public String reportNotificationLink(long targetId) { return null; }

        @Override
        public String appealLink(long targetId) { return null; }
    }

    private static final class ReportRepositoryStub implements ReportRepository {
        private final String targetType;
        private boolean resolved;

        private ReportRepositoryStub(String targetType) {
            this.targetType = targetType;
        }

        @Override
        public void add(long reporterId, String targetType, long targetId, String reason) { }

        @Override
        public List<ContentReport> page(String status, PageRequest page) { return List.of(); }

        @Override
        public long count(String status) { return 0; }

        @Override
        public Optional<ContentReport> lock(long id) {
            return Optional.of(new ContentReport(id, 2, "reporter", targetType, 7, "原因",
                    "OPEN", null, null, LocalDateTime.now(), null));
        }

        @Override
        public boolean resolve(long id, long resolverId, String status, String reason) {
            resolved = true;
            return true;
        }
    }

    private static final class AppealRepositoryStub implements AppealRepository {
        private final String targetType;
        private boolean resolved;

        private AppealRepositoryStub(String targetType) {
            this.targetType = targetType;
        }

        @Override
        public void add(long appellantId, String targetType, long targetId, String reason) { }

        @Override
        public boolean openExists(long appellantId, String targetType, long targetId) { return false; }

        @Override
        public List<ContentAppeal> page(Long appellantId, String targetType, Long targetId, String status,
                PageRequest page) { return List.of(); }

        @Override
        public long count(Long appellantId, String targetType, Long targetId, String status) { return 0; }

        @Override
        public Optional<ContentAppeal> lock(long id) {
            return Optional.of(new ContentAppeal(id, 2, "appellant", targetType, 7, "标题", "原因",
                    "OPEN", null, null, LocalDateTime.now(), null));
        }

        @Override
        public boolean resolve(long id, long resolverId, String status, String reason) {
            resolved = true;
            return true;
        }
    }
}
