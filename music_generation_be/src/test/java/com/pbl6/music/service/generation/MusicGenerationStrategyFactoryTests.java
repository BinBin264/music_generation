package com.pbl6.music.service.generation;

import com.pbl6.music.client.AiMusicClient;
import com.pbl6.music.enums.GenerationType;
import org.junit.jupiter.api.Test;

import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;

class MusicGenerationStrategyFactoryTests {

    private final AiMusicClient client = mock(AiMusicClient.class);

    @Test
    void eachTypeUsesItsOwnGeneration() {
        MusicGenerationStrategyFactory factory = new MusicGenerationStrategyFactory(List.of(
                new MonotoneStrategy(client), new MonotoneFromMidiStrategy(client),
                new MultitoneStrategy(client), new MultitoneFromMidiStrategy(client)));
        byte[] midi = {1};
        for (GenerationType type : GenerationType.values()) {
            assertThat(factory.get(type).type()).isEqualTo(type);
            factory.get(type).generate(new GenerationRequest("alice", "in.mid", midi));
        }
        verify(client).generateMonotone("alice");
        verify(client).generateMonotoneFromMidi("alice", "in.mid", midi);
        verify(client).generateMultitone();
        verify(client).generateMultitoneFromMidi("in.mid", midi);
    }

    @Test
    void missingStrategyIsReportedAtStartup() {
        assertThatThrownBy(() -> new MusicGenerationStrategyFactory(List.of(new MonotoneStrategy(client))))
                .isInstanceOf(IllegalStateException.class).hasMessageContaining("MONOTONE_FROM_MIDI");
    }
}
