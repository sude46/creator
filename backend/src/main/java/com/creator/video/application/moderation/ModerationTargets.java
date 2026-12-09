package com.creator.video.application.moderation;

import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Optional;
import org.springframework.stereotype.Component;

/**
 * 按目标类型查找策略实现。新增目标类型只需要增加一个 ModerationTarget Bean。
 */
@Component
public class ModerationTargets {
    private final Map<String, ModerationTarget> targets;

    public ModerationTargets(List<ModerationTarget> targets) {
        var byType = new LinkedHashMap<String, ModerationTarget>();
        for (var target : targets) {
            String type = target.type().toUpperCase(Locale.ROOT);
            if (byType.putIfAbsent(type, target) != null) {
                throw new IllegalStateException("Duplicate moderation target type: " + type);
            }
        }
        this.targets = Map.copyOf(byType);
    }

    public Optional<ModerationTarget> find(String targetType) {
        if (targetType == null || targetType.isBlank()) return Optional.empty();
        return Optional.ofNullable(targets.get(targetType.trim().toUpperCase(Locale.ROOT)));
    }
}
