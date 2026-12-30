package com.pbl6.music.service.generation;

import com.pbl6.music.enums.GenerationType;
import org.springframework.stereotype.Component;

import java.util.EnumMap;
import java.util.List;
import java.util.Map;

/** Selects the strategy for a job. A type without a strategy stops the application at startup. */
@Component
public class MusicGenerationStrategyFactory {

    private final Map<GenerationType, MusicGenerationStrategy> strategies = new EnumMap<>(GenerationType.class);

    public MusicGenerationStrategyFactory(List<MusicGenerationStrategy> strategies) {
        strategies.forEach(strategy -> this.strategies.put(strategy.type(), strategy));
        for (GenerationType type : GenerationType.values()) {
            if (!this.strategies.containsKey(type)) {
                throw new IllegalStateException("No generation strategy for " + type);
            }
        }
    }

    public MusicGenerationStrategy get(GenerationType type) {
        return strategies.get(type);
    }
}
