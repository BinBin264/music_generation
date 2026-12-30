package com.pbl6.music.controller;

import com.pbl6.music.dto.response.CreditResponseDTO;
import com.pbl6.music.dto.response.MusicJobResponseDTO;
import com.pbl6.music.entity.CustomUserDetails;
import com.pbl6.music.exception.ErrorCode;
import com.pbl6.music.service.ICreditService;
import com.pbl6.music.service.IGenerationJobService;
import com.pbl6.music.service.MidiUpload;
import com.pbl6.music.util.ResponseData;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.multipart.MultipartFile;

import java.io.IOException;
import java.util.Objects;
import java.util.UUID;

@RestController
@RequiredArgsConstructor
@RequestMapping("/api/user")
public class MusicJobController {

    private final IGenerationJobService jobService;
    private final ICreditService creditService;

    @PostMapping("/music-jobs")
    public ResponseEntity<ResponseData<MusicJobResponseDTO>> submit(
            @AuthenticationPrincipal CustomUserDetails currentUser,
            @RequestHeader("Idempotency-Key") @NotBlank @Size(max = 64) String idempotencyKey,
            @RequestParam Long categoryId,
            @RequestParam(required = false) MultipartFile file) throws IOException {
        MidiUpload midi = file == null ? null
                : new MidiUpload(Objects.requireNonNullElse(file.getOriginalFilename(), "input.mid"), file.getBytes());
        MusicJobResponseDTO job = jobService.submit(currentUser.getUser().getUserId(), categoryId, midi, idempotencyKey);
        return ResponseEntity.status(HttpStatus.ACCEPTED).body(ResponseData.of(ErrorCode.JOB_ACCEPTED, job));
    }

    @GetMapping("/music-jobs/{jobId}")
    public ResponseData<MusicJobResponseDTO> getJob(@AuthenticationPrincipal CustomUserDetails currentUser,
                                                    @PathVariable UUID jobId) {
        return ResponseData.of(ErrorCode.GET_SUCCESSFUL, jobService.getJob(currentUser.getUser().getUserId(), jobId));
    }

    @GetMapping("/credits")
    public ResponseData<CreditResponseDTO> getCredits(@AuthenticationPrincipal CustomUserDetails currentUser) {
        return ResponseData.of(ErrorCode.GET_SUCCESSFUL,
                new CreditResponseDTO(creditService.getBalance(currentUser.getUser().getUserId())));
    }
}
