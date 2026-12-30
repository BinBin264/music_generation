package com.pbl6.music.service.impl;

import com.pbl6.music.client.AiMusicClient;
import com.pbl6.music.client.AiServiceException;
import com.pbl6.music.dto.response.MusicResponseDTO;
import com.pbl6.music.entity.MusicEntity;
import com.pbl6.music.exception.ApiException;
import com.pbl6.music.exception.ErrorCode;
import com.pbl6.music.mapper.MusicMapper;
import com.pbl6.music.repository.CategoryRepository;
import com.pbl6.music.repository.MusicRepository;
import com.pbl6.music.repository.UserRepository;
import com.pbl6.music.service.IMusicService;
import com.pbl6.music.service.MusicFile;
import com.pbl6.music.util.PageResponse;
import lombok.RequiredArgsConstructor;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Pageable;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.util.UUID;

@Service
@RequiredArgsConstructor
public class MusicServiceImpl implements IMusicService {

    private static final BigDecimal PRICE = BigDecimal.valueOf(10000);
    private static final String FILE_EXTENSION = ".midi";
    private static final String PLACEHOLDER_TITLE = "Clone Title";

    private final UserRepository userRepository;
    private final MusicRepository musicRepository;
    private final CategoryRepository categoryRepository;
    private final MusicMapper musicMapper;
    private final AiMusicClient aiMusicClient;

    @Override
    public PageResponse<?> getAll(int page, int pageSize) {
        return toPageResponse(musicRepository.findAllAvailableMusic(pageable(page, pageSize)), page, pageSize);
    }

    @Override
    public MusicResponseDTO getById(Long id) {
        return musicMapper.toResponseDTO(find(id));
    }

    @Override
    public PageResponse<?> getMusicByComposer(String currentUserName, String composerName, int page, int pageSize) {
        if (composerName != null && !composerName.equals(currentUserName)) {
            throw new ApiException(ErrorCode.UNAUTHORIZED);
        }
        return toPageResponse(musicRepository.findMusicByComposer(currentUserName, pageable(page, pageSize)), page, pageSize);
    }

    @Override
    public MusicResponseDTO getOwn(UUID userId, Long musicId) {
        return musicMapper.toResponseDTO(findOwn(userId, musicId));
    }

    @Override
    @Transactional
    public MusicResponseDTO rename(UUID userId, Long musicId, String title) {
        MusicEntity music = findOwn(userId, musicId);
        music.setTitle(title.strip());
        return musicMapper.toResponseDTO(music);
    }

    @Override
    public MusicFile download(UUID userId, Long musicId) {
        MusicEntity music = findOwn(userId, musicId);
        if (!music.isPurchased()) {
            throw new ApiException(ErrorCode.MUSIC_NOT_PURCHASED);
        }
        if (music.getFileName() == null) {
            throw new ApiException(ErrorCode.MUSIC_FILE_NOT_FOUND);
        }
        try {
            return new MusicFile(music.getTitle() + FILE_EXTENSION, aiMusicClient.download(music.getFileName()));
        } catch (AiServiceException e) {
            throw new ApiException(e.isNotFound() ? ErrorCode.MUSIC_FILE_NOT_FOUND : ErrorCode.AI_SERVICE_UNAVAILABLE, e);
        }
    }

    @Override
    @Transactional
    public MusicResponseDTO markPurchased(Long musicId) {
        MusicEntity music = find(musicId);
        music.setPurchased(true);
        return musicMapper.toResponseDTO(music);
    }

    @Override
    @Transactional
    public Long addPlaceholder(UUID composerId, Long categoryId) {
        MusicEntity music = new MusicEntity();
        music.setTitle(PLACEHOLDER_TITLE);
        music.setFullUrl("");
        music.setComposer(userRepository.getReferenceById(composerId));
        music.setCategory(categoryRepository.getReferenceById(categoryId));
        music.setPrice(PRICE);
        music.setPurchased(false);
        return musicRepository.save(music).getMusicId();
    }

    @Override
    @Transactional
    public void completePlaceholder(Long musicId, String fileName) {
        MusicEntity music = find(musicId);
        if (music.getTitle().equals(PLACEHOLDER_TITLE)) {
            music.setTitle(fileName.endsWith(FILE_EXTENSION)
                    ? fileName.substring(0, fileName.length() - FILE_EXTENSION.length()) : fileName);
        }
        music.setFileName(fileName);
        music.setFullUrl("/api/user/musics/" + musicId + "/file");
    }

    @Override
    public void deletePlaceholder(Long musicId) {
        musicRepository.deleteById(musicId);
    }

    private MusicEntity find(Long id) {
        return musicRepository.findById(id).orElseThrow(() -> new ApiException(ErrorCode.MUSIC_NOT_FOUND));
    }

    private MusicEntity findOwn(UUID userId, Long id) {
        MusicEntity music = find(id);
        if (music.getComposer() == null || !music.getComposer().getUserId().equals(userId)) {
            throw new ApiException(ErrorCode.UNAUTHORIZED);
        }
        return music;
    }

    private static Pageable pageable(int page, int pageSize) {
        return PageRequest.of(page > 0 ? page - 1 : 0, pageSize);
    }

    private static PageResponse<?> toPageResponse(Page<MusicResponseDTO> musics, int page, int pageSize) {
        return PageResponse.builder()
                .page(page)
                .pageSize(pageSize)
                .totalPage(musics.getTotalPages())
                .items(musics.getContent())
                .build();
    }
}
