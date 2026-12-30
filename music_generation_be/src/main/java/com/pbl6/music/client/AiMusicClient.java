package com.pbl6.music.client;

/** The AI service as the business code sees it. The generate methods return a file name and can take minutes. */
public interface AiMusicClient {

    String generateMonotone(String username);

    String generateMonotoneFromMidi(String username, String midiName, byte[] midiContent);

    String generateMultitone();

    String generateMultitoneFromMidi(String midiName, byte[] midiContent);

    byte[] download(String fileName);
}
