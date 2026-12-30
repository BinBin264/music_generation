package com.pbl6.music.repository;

import com.pbl6.music.entity.GenerationJobEntity;
import com.pbl6.music.enums.JobStatus;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.stereotype.Repository;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;
import java.util.Collection;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

@Repository
public interface GenerationJobRepository extends JpaRepository<GenerationJobEntity, UUID> {

    Optional<GenerationJobEntity> findByUserIdAndIdempotencyKey(UUID userId, String idempotencyKey);

    long countByUserIdAndIdempotencyKeyStartingWithAndStatusIn(UUID userId, String keyPrefix, Collection<JobStatus> statuses);

    Optional<GenerationJobEntity> findByJobIdAndUserId(UUID jobId, UUID userId);

    Optional<GenerationJobEntity> findFirstByStatusOrderByCreatedAtAsc(JobStatus status);

    @Query("select j.jobId from GenerationJobEntity j where j.status = com.pbl6.music.enums.JobStatus.RUNNING and j.startedAt < :startedBefore")
    List<UUID> findRunningJobIdsStartedBefore(LocalDateTime startedBefore);

    /** Returns 1 for the only worker that moved the job from QUEUED to RUNNING. */
    @Transactional
    @Modifying(flushAutomatically = true, clearAutomatically = true)
    @Query("""
        update GenerationJobEntity j
        set j.status = com.pbl6.music.enums.JobStatus.RUNNING, j.startedAt = :now
        where j.jobId = :jobId and j.status = com.pbl6.music.enums.JobStatus.QUEUED
        """)
    int start(UUID jobId, LocalDateTime now);

    /** Returns 1 for the only caller that ended the running job. */
    @Modifying(flushAutomatically = true, clearAutomatically = true)
    @Query("""
        update GenerationJobEntity j
        set j.status = :status, j.finishedAt = :now, j.midiContent = null
        where j.jobId = :jobId and j.status = com.pbl6.music.enums.JobStatus.RUNNING
        """)
    int finish(UUID jobId, JobStatus status, LocalDateTime now);
}
