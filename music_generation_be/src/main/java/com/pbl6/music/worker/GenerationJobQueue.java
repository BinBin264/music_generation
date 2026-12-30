package com.pbl6.music.worker;

import com.pbl6.music.entity.GenerationJobEntity;
import com.pbl6.music.enums.JobStatus;
import com.pbl6.music.repository.GenerationJobRepository;
import com.pbl6.music.service.ICreditService;
import com.pbl6.music.service.IMusicService;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

/** Moves jobs between states. Each step is a guarded update, so a job ends, and is refunded, only once. */
@Component
@RequiredArgsConstructor
public class GenerationJobQueue {

    private final GenerationJobRepository jobRepository;
    private final IMusicService musicService;
    private final ICreditService creditService;

    /** Takes the oldest waiting job, also when several backends share the queue. */
    public Optional<GenerationJobEntity> takeNext() {
        while (true) {
            Optional<GenerationJobEntity> job = jobRepository.findFirstByStatusOrderByCreatedAtAsc(JobStatus.QUEUED);
            if (job.isEmpty() || jobRepository.start(job.get().getJobId(), LocalDateTime.now()) == 1) {
                return job;
            }
        }
    }

    @Transactional
    public void succeed(UUID jobId, String fileName) {
        if (jobRepository.finish(jobId, JobStatus.SUCCEEDED, LocalDateTime.now()) == 1) {
            GenerationJobEntity job = jobRepository.findById(jobId).orElseThrow();
            if (job.getMusicId() == null) {
                job.setMusicId(musicService.addPlaceholder(job.getUserId(), job.getCategoryId()));
            }
            musicService.completePlaceholder(job.getMusicId(), fileName);
        }
    }

    @Transactional
    public void fail(UUID jobId, String userMessage) {
        if (jobRepository.finish(jobId, JobStatus.FAILED, LocalDateTime.now()) == 1) {
            GenerationJobEntity job = jobRepository.findById(jobId).orElseThrow();
            job.setErrorMessage(userMessage);
            if (job.getMusicId() != null) {
                musicService.deletePlaceholder(job.getMusicId());
                job.setMusicId(null);
            }
            creditService.refund(job.getUserId(), jobId);
        }
    }

    /** Jobs left running by a backend that stopped. */
    public List<UUID> findAbandoned(LocalDateTime startedBefore) {
        return jobRepository.findRunningJobIdsStartedBefore(startedBefore);
    }
}
