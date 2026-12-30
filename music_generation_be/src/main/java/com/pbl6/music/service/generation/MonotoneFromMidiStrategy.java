package com.pbl6.music.service.generation;

import com.pbl6.music.client.AiMusicClient;
import com.pbl6.music.enums.GenerationType;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Component;

@Component
@RequiredArgsConstructor
public class MonotoneFromMidiStrategy implements MusicGenerationStrategy {

    private final AiMusicClient aiMusicClient;

    @Override
    public GenerationType type() {
        return GenerationType.MONOTONE_FROM_MIDI;
    }

    @Override
    public String generate(GenerationRequest request) {
        return aiMusicClient.generateMonotoneFromMidi(request.username(), request.midiName(), request.midiContent());
    }
}
