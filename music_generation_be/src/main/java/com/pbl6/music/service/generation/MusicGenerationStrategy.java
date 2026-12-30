package com.pbl6.music.service.generation;

import com.pbl6.music.enums.GenerationType;

/** One way of generating a song. */
public interface MusicGenerationStrategy {

    GenerationType type();

    /** Returns the name of the file kept by the AI service. This can take minutes. */
    String generate(GenerationRequest request);
}
