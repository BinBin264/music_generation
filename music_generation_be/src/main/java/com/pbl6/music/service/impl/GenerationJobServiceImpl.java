package com.pbl6.music.service.impl;

import com.pbl6.music.dto.response.MusicJobResponseDTO;
import com.pbl6.music.dto.response.MusicResponseDTO;
import com.pbl6.music.entity.GenerationJobEntity;
import com.pbl6.music.enums.GenerationType;
import com.pbl6.music.enums.JobStatus;
import com.pbl6.music.exception.ApiException;
import com.pbl6.music.exception.ErrorCode;
import com.pbl6.music.repository.GenerationJobRepository;
import com.pbl6.music.service.ICreditService;
import com.pbl6.music.service.IGenerationJobService;
import com.pbl6.music.service.IMusicService;
import com.pbl6.music.service.MidiUpload;
import lombok.RequiredArgsConstructor;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.support.TransactionTemplate;

import java.time.LocalDateTime;
import java.util.Arrays;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

@Service
@RequiredArgsConstructor
public class GenerationJobServiceImpl implements IGenerationJobService {

    private static final byte[] MIDI_HEADER = {'M', 'T', 'h', 'd'};
    private static final int MAX_NAME_LENGTH = 255;
    private static final List<JobStatus> ENDED = List.of(JobStatus.SUCCEEDED, JobStatus.FAILED);

    private final GenerationJobRepository jobRepository;
    private final ICreditService creditService;
    private final IMusicService musicService;
    private final TransactionTemplate transactionTemplate;

    @Override
    public MusicJobResponseDTO submit(UUID userId, Long categoryId, MidiUpload midi, String idempotencyKey) {
        return MusicJobResponseDTO.from(submit(userId, categoryId, midi, idempotencyKey, false));
    }

    @Override
    public MusicResponseDTO createMusic(UUID userId, String currentUserName, String composerUserName, Long categoryId) {
        if (composerUserName != null && !composerUserName.equals(currentUserName)) {
            throw new ApiException(ErrorCode.UNAUTHORIZED);
        }
        // The key stays the same until the running job ends, which makes a second click return that job
        String keyPrefix = "create-music-" + categoryId + "-";
        long ended = jobRepository.countByUserIdAndIdempotencyKeyStartingWithAndStatusIn(userId, keyPrefix, ENDED);
        GenerationJobEntity job = submit(userId, categoryId, null, keyPrefix + ended, true);
        return musicService.getOwn(userId, job.getMusicId());
    }

    @Override
    public MusicJobResponseDTO getJob(UUID userId, UUID jobId) {
        return jobRepository.findByJobIdAndUserId(jobId, userId)
                .map(MusicJobResponseDTO::from)
                .orElseThrow(() -> new ApiException(ErrorCode.JOB_NOT_FOUND));
    }

    private GenerationJobEntity submit(UUID userId, Long categoryId, MidiUpload midi, String idempotencyKey,
                                       boolean withPlaceholder) {
        Optional<GenerationJobEntity> submitted = jobRepository.findByUserIdAndIdempotencyKey(userId, idempotencyKey);
        if (submitted.isPresent()) {
            return submitted.get();
        }
        GenerationType type = GenerationType.of(categoryId, midi != null)
                .orElseThrow(() -> new ApiException(ErrorCode.CATEGORY_NOT_FOUND));
        if (midi != null && !isMidi(midi.content())) {
            throw new ApiException(ErrorCode.INVALID_MIDI);
        }
        try {
            return transactionTemplate.execute(status ->
                    createPaidJob(userId, type, midi, idempotencyKey, withPlaceholder));
        } catch (DataIntegrityViolationException e) {
            // A request with the same key won the race; the charge of this one was rolled back
            return jobRepository.findByUserIdAndIdempotencyKey(userId, idempotencyKey).orElseThrow(() -> e);
        }
    }

    private GenerationJobEntity createPaidJob(UUID userId, GenerationType type, MidiUpload midi, String idempotencyKey,
                                              boolean withPlaceholder) {
        GenerationJobEntity job = jobRepository.saveAndFlush(GenerationJobEntity.builder()
                .userId(userId)
                .categoryId(type.getCategoryId())
                .type(type)
                .status(JobStatus.QUEUED)
                .idempotencyKey(idempotencyKey)
                .midiName(midi == null ? null : truncate(midi.name()))
                .midiContent(midi == null ? null : midi.content())
                .musicId(withPlaceholder ? musicService.addPlaceholder(userId, type.getCategoryId()) : null)
                .createdAt(LocalDateTime.now())
                .build());
        creditService.charge(userId, job.getJobId());
        return job;
    }

    private static boolean isMidi(byte[] content) {
        return content.length > MIDI_HEADER.length
                && Arrays.equals(content, 0, MIDI_HEADER.length, MIDI_HEADER, 0, MIDI_HEADER.length);
    }

    private static String truncate(String name) {
        return name.length() <= MAX_NAME_LENGTH ? name : name.substring(0, MAX_NAME_LENGTH);
    }
}
