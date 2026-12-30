package com.pbl6.music.service;

import com.pbl6.music.dto.response.MusicJobResponseDTO;
import com.pbl6.music.dto.response.MusicResponseDTO;

import java.util.UUID;

public interface IGenerationJobService {

    /**
     * Takes the credit and queues the song. Calling it again with the same key returns the first job
     * without charging again.
     *
     * @param midi null when the song does not start from a MIDI file
     */
    MusicJobResponseDTO submit(UUID userId, Long categoryId, MidiUpload midi, String idempotencyKey);

    /**
     * Queues a song and returns it before its file exists. While that song is being generated, calling it again
     * for the same category returns the same song without charging again.
     *
     * @param composerUserName null for the current user; any other name than their own is refused
     */
    MusicResponseDTO createMusic(UUID userId, String currentUserName, String composerUserName, Long categoryId);

    MusicJobResponseDTO getJob(UUID userId, UUID jobId);
}
