package com.pbl6.music.service;

import com.pbl6.music.dto.response.MusicResponseDTO;
import com.pbl6.music.util.PageResponse;

import java.util.UUID;

/** Methods that take a userId work only on songs of that user. */
public interface IMusicService {

    PageResponse<?> getAll(int page, int pageSize);

    MusicResponseDTO getById(Long id);

    /** @param composerName null for the current user; any other name than their own is refused */
    PageResponse<?> getMusicByComposer(String currentUserName, String composerName, int page, int pageSize);

    MusicResponseDTO getOwn(UUID userId, Long musicId);

    MusicResponseDTO rename(UUID userId, Long musicId, String title);

    MusicFile download(UUID userId, Long musicId);

    MusicResponseDTO markPurchased(Long musicId);

    /** Adds a song whose file does not exist yet and returns its id. */
    Long addPlaceholder(UUID composerId, Long categoryId);

    /** Gives the song its file, and its title unless the user has already chosen one. */
    void completePlaceholder(Long musicId, String fileName);

    void deletePlaceholder(Long musicId);
}
