package com.pbl6.music.enums;

import lombok.Getter;
import lombok.RequiredArgsConstructor;

import java.util.Arrays;
import java.util.Optional;

@Getter
@RequiredArgsConstructor
public enum GenerationType {
    MONOTONE(1L, false),
    MONOTONE_FROM_MIDI(1L, true),
    MULTITONE(2L, false),
    MULTITONE_FROM_MIDI(2L, true);

    private final Long categoryId;
    private final boolean fromMidi;

    public static Optional<GenerationType> of(Long categoryId, boolean fromMidi) {
        return Arrays.stream(values())
                .filter(type -> type.categoryId.equals(categoryId) && type.fromMidi == fromMidi)
                .findFirst();
    }
}
