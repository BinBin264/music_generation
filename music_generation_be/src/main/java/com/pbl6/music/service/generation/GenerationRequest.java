package com.pbl6.music.service.generation;

/** midiName and midiContent are null unless the song starts from a MIDI file. */
public record GenerationRequest(String username, String midiName, byte[] midiContent) {
}
