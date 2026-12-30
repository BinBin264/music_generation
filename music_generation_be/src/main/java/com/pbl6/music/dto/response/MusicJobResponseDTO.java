package com.pbl6.music.dto.response;

import com.pbl6.music.entity.GenerationJobEntity;
import com.pbl6.music.enums.JobStatus;

import java.util.UUID;

/** musicId is set when the job succeeded, errorMessage when it failed. */
public record MusicJobResponseDTO(UUID jobId, JobStatus status, Long musicId, String errorMessage) {

    public static MusicJobResponseDTO from(GenerationJobEntity job) {
        Long musicId = job.getStatus() == JobStatus.SUCCEEDED ? job.getMusicId() : null;
        return new MusicJobResponseDTO(job.getJobId(), job.getStatus(), musicId, job.getErrorMessage());
    }
}
