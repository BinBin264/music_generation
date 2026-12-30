package com.pbl6.music.worker;

import com.pbl6.music.client.AiServiceException;
import com.pbl6.music.entity.GenerationJobEntity;
import com.pbl6.music.entity.UserEntity;
import com.pbl6.music.repository.UserRepository;
import com.pbl6.music.service.generation.GenerationRequest;
import com.pbl6.music.service.generation.MusicGenerationStrategyFactory;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;

import java.time.Duration;
import java.time.LocalDateTime;
import java.util.Optional;

/** Runs the queued jobs one at a time, because one generation already keeps the AI service's CPU busy. */
@Component
@Slf4j
public class GenerationWorker {

    private static final String FAILED = "The song could not be generated, your credit has been returned";
    private static final Duration ABANDONED_MARGIN = Duration.ofMinutes(5);

    private final GenerationJobQueue queue;
    private final MusicGenerationStrategyFactory strategyFactory;
    private final UserRepository userRepository;
    private final Duration abandonedAfter;

    public GenerationWorker(GenerationJobQueue queue, MusicGenerationStrategyFactory strategyFactory,
                            UserRepository userRepository,
                            @Value("${app.ai.timeout}") Duration aiTimeout) {
        this.queue = queue;
        this.strategyFactory = strategyFactory;
        this.userRepository = userRepository;
        this.abandonedAfter = aiTimeout.plus(ABANDONED_MARGIN);
    }

    @Scheduled(fixedDelayString = "${app.generation.poll-delay}", initialDelayString = "${app.generation.poll-delay}")
    public void runQueue() {
        queue.findAbandoned(LocalDateTime.now().minus(abandonedAfter)).forEach(jobId -> queue.fail(jobId, FAILED));

        Optional<GenerationJobEntity> job = queue.takeNext();
        while (job.isPresent()) {
            run(job.get());
            job = queue.takeNext();
        }
    }

    private void run(GenerationJobEntity job) {
        try {
            String username = userRepository.findById(job.getUserId()).map(UserEntity::getUserName).orElseThrow();
            String fileName = strategyFactory.get(job.getType())
                    .generate(new GenerationRequest(username, job.getMidiName(), job.getMidiContent()));
            queue.succeed(job.getJobId(), fileName);
        } catch (AiServiceException e) {
            log.warn("Generation job {} failed", job.getJobId(), e);
            queue.fail(job.getJobId(), e.getUserMessage());
        } catch (RuntimeException e) {
            log.error("Generation job {} failed", job.getJobId(), e);
            queue.fail(job.getJobId(), FAILED);
        }
    }
}
