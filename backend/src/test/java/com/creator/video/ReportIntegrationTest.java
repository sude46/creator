package com.creator.video;

import com.creator.catalog.application.CategoryService;
import com.creator.common.*;
import com.creator.identity.application.*;
import com.creator.identity.domain.*;
import com.creator.video.application.*;
import com.creator.video.domain.*;
import java.util.*;
import org.junit.jupiter.api.*;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.context.ActiveProfiles;

import static org.junit.jupiter.api.Assertions.*;

@SpringBootTest
@ActiveProfiles("test")
class ReportIntegrationTest {
    @Autowired JdbcTemplate database;
    @Autowired DraftService drafts;
    @Autowired ReviewService reviews;
    @Autowired ReportService reports;
    @Autowired CommentService comments;
    @Autowired CommentRepository commentRepository;
    @Autowired NotificationService notifications;
    @Autowired CategoryService categories;
    @Autowired RegisterUser registration;
    @Autowired BootstrapAdmin bootstrap;
    @Autowired AccountRepository accounts;
    Actor author;
    Actor reporter;
    Actor admin;
    long categoryId;

    @BeforeEach
    void reset() {
        database.update("DELETE FROM operation_log");
        database.update("DELETE FROM content_appeal");
        database.update("DELETE FROM content_report");
        database.update("DELETE FROM review_record");
        database.update("DELETE FROM processing_task");
        database.update("DELETE FROM upload_attempt");
        database.update("UPDATE video SET source_asset_id=NULL");
        database.update("DELETE FROM media_asset");
        database.update("DELETE FROM video_view_daily");
        database.update("DELETE FROM video_comment_like");
        database.update("DELETE FROM video_comment WHERE parent_id IS NOT NULL");
        database.update("DELETE FROM video_comment");
        database.update("DELETE FROM video_like");
        database.update("DELETE FROM video_favorite");
        database.update("DELETE FROM favorite_folder_item");
        database.update("DELETE FROM favorite_folder");
        database.update("DELETE FROM view_history");
        database.update("DELETE FROM video_tag_item");
        database.update("DELETE FROM video_tag");
        database.update("DELETE FROM notification");
        database.update("DELETE FROM video_collection_item");
        database.update("DELETE FROM video_collection");
        database.update("DELETE FROM video");
        database.update("DELETE FROM video_category");
        database.update("DELETE FROM user_follow");
        database.update("DELETE FROM user_profile");
        database.update("DELETE FROM user_account");
        registration.execute("report_author", "SafePassword123");
        registration.execute("report_reporter", "SafePassword123");
        bootstrap.execute("report_admin", "SafePassword123");
        author = actor("report_author");
        reporter = actor("report_reporter");
        admin = actor("report_admin");
        categoryId = categories.create(admin, "report", 0).id();
    }

    @AfterEach
    void cleanup() {
        database.update("DELETE FROM video_deletion");
    }

    @Test
    void commentReportRemovalDeletesCommentAndNotifiesReporter() {
        long video = published("评论举报");
        var comment = comments.add(reporter, video, "违规评论");

        reports.report(author, "COMMENT", comment.id(), "垃圾评论");
        var report = reports.list(admin, "OPEN", new PageRequest(1, 20)).items().getFirst();
        reports.resolve(admin, report.id(), "REMOVE", "确认违规");

        assertEquals("DELETED", commentRepository.findAny(comment.id()).orElseThrow().status());
        assertEquals(1, reports.list(admin, "REMOVED", new PageRequest(1, 20)).total());
        var notice = notifications.list(author, false, "REPORT", new PageRequest(1, 20));
        assertEquals(1, notice.total());
        assertEquals("举报已处理：内容已删除", notice.items().getFirst().title());
        assertEquals("确认违规", notice.items().getFirst().body());
    }

    @Test
    void videoReportRemovalUsesVideoTargetAndNotifiesReporter() {
        long video = published("作品举报");
        reports.report(reporter, "VIDEO", video, "垃圾内容");

        var report = reports.list(admin, "OPEN", new PageRequest(1, 20)).items().getFirst();
        reports.resolve(admin, report.id(), "REMOVE", "确认违规");

        assertEquals(1, reports.list(admin, "REMOVED", new PageRequest(1, 20)).total());
        var notice = notifications.list(reporter, false, "REPORT", new PageRequest(1, 20));
        assertEquals(1, notice.total());
        assertEquals("举报已处理：内容已删除", notice.items().getFirst().title());
        assertEquals("确认违规", notice.items().getFirst().body());
    }

    @Test
    void unsupportedTargetTypeIsRejectedBeforeWritingReport() {
        assertEquals(ErrorCode.INVALID_REQUEST,
                failure(() -> reports.report(author, "USER", 1, "不支持的目标")));
        assertEquals(0, reports.list(admin, "OPEN", new PageRequest(1, 20)).total());
    }

    private long published(String title) {
        long id = drafts.create(author, UUID.randomUUID().toString(), new VideoMetadata(title, "description", categoryId)).id();
        database.update("INSERT INTO media_asset (video_id,kind,object_key,size_bytes) VALUES (?,'SOURCE',?,64)", id, "sources/" + UUID.randomUUID() + ".mp4");
        long asset = database.queryForObject("SELECT id FROM media_asset WHERE video_id=?", Long.class, id);
        database.update("INSERT INTO media_asset (video_id,kind,object_key,size_bytes) VALUES (?,'COVER',?,10)", id, "covers/" + UUID.randomUUID() + ".jpg");
        database.update("UPDATE video SET source_asset_id=?,processing_status='READY',duration_millis=1000,media_width=320,media_height=240 WHERE id=?", asset, id);
        database.update("INSERT INTO processing_task (video_id,state) VALUES (?,'SUCCEEDED')", id);
        reviews.submit(author, id, 0);
        reviews.decide(admin, id, 1, 1, new ReviewDecision(ReviewDecision.Outcome.APPROVED, ""));
        return id;
    }

    private ErrorCode failure(org.junit.jupiter.api.function.Executable operation) {
        return assertThrows(BusinessException.class, operation).getCode();
    }

    private Actor actor(String name) {
        var account = accounts.findSummary(name).orElseThrow();
        return new Actor(account.id(), name, account.role(), account.adminScope());
    }
}
