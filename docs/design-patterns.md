# 设计模式与重构记录

本文只记录当前代码里能指认到具体类的模式，以及由重构引入的模式。基线提交为 `dd0cede`。

## 1. 最终清单

| 模式 | 类别 | 具体类 | 来源 |
| --- | --- | --- | --- |
| 适配器 | 结构型 | `ObjectStorage`、`MinioObjectStorage`、`CosObjectStorage`；`MediaProcessor`、`FfmpegMediaProcessor` | 现有代码 |
| 责任链 | 行为型 | `RequestTraceFilter`、`JsonRequestSizeFilter`、`AuthRateLimitFilter`、`ActiveAccountFilter`、`UploadAdmissionFilter` | 现有代码 |
| 策略 | 行为型 | `ModerationTarget`、`VideoModerationTarget`、`CommentModerationTarget` | 重构 A：`aa8e07d` |
| 工厂 | 创建型 | `NotificationFactory` | 重构 B：`9405f0e` |
| 建造者 | 创建型 | `NotificationMessage.Builder` | 重构 B：`9405f0e` |

覆盖 3 个类别：结构型、行为型、创建型。

没有把 Spring `@Bean` 算作工厂方法，没有把 MinIO/COS 同时算作策略，也没有把 `MediaProcessor` 的 default 方法算作模板方法。

## 2. 现有模式

### 2.1 适配器模式

目标接口：

- `com.creator.video.application.ObjectStorage`
- `com.creator.video.application.processing.ProcessingStorage`
- `com.creator.video.application.processing.MediaProcessor`

适配器：

- `com.creator.video.infrastructure.upload.MinioObjectStorage`
- `com.creator.video.infrastructure.upload.CosObjectStorage`
- `com.creator.video.infrastructure.media.FfmpegMediaProcessor`

MinIO/COS 适配器把两套 SDK 转成同一组存储操作；`FfmpegMediaProcessor` 把 FFmpeg/FFprobe 进程调用转成 `MediaProcessor`。业务层不直接依赖 SDK 或进程参数。

### 2.2 责任链模式

项目注册的过滤器：

1. `RequestTraceFilter`
2. `JsonRequestSizeFilter`
3. `AuthRateLimitFilter`
4. `ActiveAccountFilter`
5. `UploadAdmissionFilter`

每个过滤器实现 `doFilterInternal`，通过 `chain.doFilter` 继续传递；限流、请求体超限、会话失效或上传准入失败时直接写响应并返回，不再调用后续链。

边界说明：链的组装由 Servlet 容器和 Spring Security 的 `FilterChain` 完成，项目贡献的是链上的处理节点，不是自研的通用处理链框架。

## 3. 重构 A：举报/申诉目标策略

### 3.1 重构前

`ReportService` 和 `AppealService` 在多处按 `VIDEO` / `COMMENT` 分支：

```java
// ReportService.report
if (type.equals("VIDEO")) {
    videos.findPublic(targetId).orElseThrow(...);
} else {
    comments.find(targetId).orElseThrow(...);
}

// ReportService.resolve
String notificationLink = report.targetType().equals("VIDEO")
        ? "/videos/" + report.targetId()
        : comments.find(report.targetId()).map(comment -> "/videos/" + comment.videoId()).orElse(null);

if (report.targetType().equals("COMMENT")) {
    commentService.delete(actor, report.targetId(), reason);
} else {
    var video = creatorVideos.findAny(report.targetId(), false).orElseThrow(...);
    deletions.deleteByAdmin(actor, video.id(), video.version(), new ModerationReason(...));
}

// AppealService.resolve
if (appeal.targetType().equals("VIDEO")) {
    var video = videos.findAny(appeal.targetId(), false).orElseThrow(...);
    publications.unblock(actor, video.id(), video.version(), new ModerationReason(...));
} else {
    var comment = comments.findAny(appeal.targetId()).orElseThrow(...);
    // 检查父评论、恢复评论
    comments.restore(comment.id());
}
```

原有写法的问题：

1. 目标类型的“存在性、可举报、可申诉、删除、恢复、通知链接”分散在多个方法里。
2. 新增一种举报/申诉目标类型，需要同时修改 `ReportService` 和 `AppealService` 的多个分支。
3. 举报和申诉对同一目标类型的规则容易不一致。
4. `ReportService` 同时依赖视频查询、评论查询、删除服务和评论服务，构造函数职责过重。

### 3.2 重构后

新增：

- `com.creator.video.application.moderation.ModerationTarget`
- `com.creator.video.application.moderation.VideoModerationTarget`
- `com.creator.video.application.moderation.CommentModerationTarget`
- `com.creator.video.application.moderation.ModerationTargets`

策略接口：

```java
public interface ModerationTarget {
    String type();
    void requireReportable(long targetId);
    void requireAppealable(Actor actor, long targetId);
    void remove(Actor actor, long targetId, String reason);
    void restore(Actor actor, long targetId, String reason);
    String reportNotificationLink(long targetId);
    String appealLink(long targetId);
}
```

`VideoModerationTarget` 负责作品的公开查询、所有者校验、删除和解禁；`CommentModerationTarget` 负责评论的存在性、所有者校验、删除、父评论检查和恢复。

`ReportService` 不再出现 `VIDEO` / `COMMENT` 分支：

```java
var target = targets.find(report.targetType())
        .orElseThrow(() -> new BusinessException(ErrorCode.INVALID_REQUEST));

target.requireReportable(report.targetId());

if (removed) {
    target.remove(actor, report.targetId(), reason);
}
```

`AppealService` 同样只调用策略：

```java
var target = targets.find(appeal.targetType())
        .orElseThrow(() -> new BusinessException(ErrorCode.INVALID_APPEAL));

if (accepted) {
    target.restore(actor, appeal.targetId(), cleanReason);
}
```

`ModerationTargets` 只是按 `type()` 查找实现，不单独算一种模式。

效果：

- `ReportService` 不再依赖 `CommentRepository`、`CreatorVideoRepository`、`VideoDeletionService`、`CommentService`。
- `AppealService` 不再依赖 `CreatorVideoRepository`、`PublicationService`、`CommentRepository`。
- 新增目标类型只需要新增一个 `ModerationTarget` 实现。
- 权限、事务和状态记录仍在原应用服务中完成。

## 4. 重构 B：通知消息工厂与建造者

### 4.1 重构前

`NotificationService` 里类型字符串、标题、正文、链接和聚合 key 分散在各个方法：

```java
notifications.add(userId, "REVIEW",
        approved ? "作品审核通过" : "作品未通过",
        reason == null ? "" : reason,
        "/studio/" + videoId);
```

列表接口还有一份硬编码白名单：

```java
if (cleanType != null && !(cleanType.equals("REVIEW") || cleanType.equals("COMMENT")
        || cleanType.equals("FOLLOW") || cleanType.equals("REPORT")
        || cleanType.equals("APPEAL") || cleanType.equals("MODERATION")
        || cleanType.equals("MENTION"))) {
    throw new BusinessException(ErrorCode.INVALID_REQUEST);
}
```

原有写法的问题：

1. 通知类型散落在字符串里，新增类型要改多处。
2. 标题、正文、链接的构造规则和列表接口的类型校验不是同一份定义。
3. 聚合通知字段多，直接构造容易漏字段或传错顺序。

### 4.2 重构后

新增：

- `com.creator.video.domain.NotificationType`
- `com.creator.video.domain.NotificationMessage`
- `com.creator.video.application.NotificationFactory`

`NotificationFactory` 集中构造业务消息：

```java
public NotificationMessage review(long userId, boolean approved, String reason, long videoId) {
    return NotificationMessage.builder(userId, NotificationType.REVIEW)
            .title(approved ? "作品审核通过" : "作品未通过")
            .body(reason == null ? "" : reason)
            .link("/studio/" + videoId)
            .build();
}
```

`NotificationMessage.Builder` 负责字段组装和完整性校验：

```java
NotificationMessage.builder(userId, NotificationType.COMMENT)
        .title(author + " 评论了你的作品")
        .link("/videos/" + videoId)
        .aggregate("COMMENT:" + videoId + ":root", " 条新评论", "最新来自 " + author)
        .build();
```

`NotificationService` 只负责发布和聚合更新：

```java
public void review(long userId, boolean approved, String reason, long videoId) {
    publish(factory.review(userId, approved, reason, videoId));
}
```

列表类型校验集中到 `NotificationType.parse`：

```java
cleanType = NotificationType.parse(type)
        .map(NotificationType::name)
        .orElseThrow(() -> new BusinessException(ErrorCode.INVALID_REQUEST));
```

## 5. 测试证据

后端全量测试：

```text
mvn test
269 tests, 0 failures, 0 errors, 12 skipped
```

重点覆盖：

- `ReportIntegrationTest`：作品举报删除、评论举报删除、非法目标类型。
- `AppealIntegrationTest`：作品申诉、评论申诉恢复、权限和重复处理。
- `NotificationAggregationIntegrationTest`：评论聚合、回复聚合、@ 提醒。
- `NotificationMessageTest`：工厂文案、Builder 必填字段、聚合元数据、类型解析。
- `ReviewIntegrationTest`、`CommentInteractionIntegrationTest`、`FollowIntegrationTest`：通知调用方回归。

## 6. 不计入的模式

| 项目 | 原因 |
| --- | --- |
| `@Bean` 工厂方法 | 这是 Spring 配置装配，不作为自研工厂模式计数；真正的工厂类是 `NotificationFactory` |
| `MediaProcessor` default 方法 | 没有固定算法骨架 + 多个子类填空，不作为模板方法计数 |
| MinIO/COS 实现 | 只算适配器；按配置切换不重复算策略 |
| `ModerationTargets` | 只做类型查表，不单独算工厂模式 |
| Servlet/Spring 过滤器链 | 链由框架组装，项目只贡献链上的处理节点，已在责任链条目中说明 |

## 7. 对接口和数据的影响

- 未新增数据库迁移。
- 未修改 HTTP 接口。
- 未修改前端。
- `NotificationService` 的公开方法签名保持不变（`commentReply` 移除了未使用的 `parentId` 参数，调用方已同步）。
