package com.creator.video.application.moderation;

import com.creator.common.BusinessException;
import com.creator.common.ErrorCode;
import com.creator.identity.domain.Actor;
import com.creator.video.application.PublicationService;
import com.creator.video.application.VideoDeletionService;
import com.creator.video.domain.CreatorVideoRepository;
import com.creator.video.domain.ModerationReason;
import com.creator.video.domain.VideoQueryRepository;
import org.springframework.stereotype.Component;

/**
 * 作品举报/申诉的目标策略。
 */
@Component
public class VideoModerationTarget implements ModerationTarget {
    private final VideoQueryRepository videos;
    private final CreatorVideoRepository creatorVideos;
    private final VideoDeletionService deletions;
    private final PublicationService publications;

    public VideoModerationTarget(VideoQueryRepository videos, CreatorVideoRepository creatorVideos,
            VideoDeletionService deletions, PublicationService publications) {
        this.videos = videos;
        this.creatorVideos = creatorVideos;
        this.deletions = deletions;
        this.publications = publications;
    }

    @Override
    public String type() {
        return "VIDEO";
    }

    @Override
    public void requireReportable(long targetId) {
        videos.findPublic(targetId).orElseThrow(() -> new BusinessException(ErrorCode.NOT_FOUND));
    }

    @Override
    public void requireAppealable(Actor actor, long targetId) {
        var video = creatorVideos.findOwned(actor.id(), targetId, false)
                .orElseThrow(() -> new BusinessException(ErrorCode.NOT_FOUND));
        if (!video.moderationBlocked()) throw new BusinessException(ErrorCode.INVALID_APPEAL);
    }

    @Override
    public void remove(Actor actor, long targetId, String reason) {
        var video = creatorVideos.findAny(targetId, false)
                .orElseThrow(() -> new BusinessException(ErrorCode.NOT_FOUND));
        deletions.deleteByAdmin(actor, video.id(), video.version(),
                new ModerationReason(reason == null ? "举报处理" : reason));
    }

    @Override
    public void restore(Actor actor, long targetId, String reason) {
        var video = creatorVideos.findAny(targetId, false)
                .orElseThrow(() -> new BusinessException(ErrorCode.NOT_FOUND));
        if (!video.moderationBlocked()) throw new BusinessException(ErrorCode.PUBLICATION_STATE_CONFLICT);
        publications.unblock(actor, video.id(), video.version(),
                new ModerationReason("申诉受理：" + reason));
    }

    @Override
    public String reportNotificationLink(long targetId) {
        return "/videos/" + targetId;
    }

    @Override
    public String appealLink(long targetId) {
        return "/studio/" + targetId;
    }
}
