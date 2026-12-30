package com.pbl6.music.controller;

import com.pbl6.music.dto.request.CreateMusicRequestDTO;
import com.pbl6.music.dto.request.RenameMusicRequestDTO;
import com.pbl6.music.entity.CustomUserDetails;
import com.pbl6.music.entity.UserEntity;
import com.pbl6.music.exception.ErrorCode;
import com.pbl6.music.service.IGenerationJobService;
import com.pbl6.music.service.IMusicService;
import com.pbl6.music.service.IPaymentService;
import com.pbl6.music.service.IUserService;
import com.pbl6.music.service.MusicFile;
import com.pbl6.music.util.ResponseData;
import jakarta.validation.Valid;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import lombok.RequiredArgsConstructor;
import org.springframework.http.ContentDisposition;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.*;

import java.nio.charset.StandardCharsets;

@RestController
@RequiredArgsConstructor
@RequestMapping("/api/user")
@CrossOrigin(origins = "http://127.0.0.1:5501")
public class UserController {

    private final IUserService userService;
    private final IMusicService musicService;
    private final IGenerationJobService jobService;
    private final IPaymentService paymentService;

    @GetMapping("/musics/my-musics")
    public ResponseData<?> getMusicByComposer(@AuthenticationPrincipal CustomUserDetails currentUser,
                                              @RequestParam(required = false) String composerUserName,
                                              @RequestParam(defaultValue = "1") int page,
                                              @RequestParam(defaultValue = "10") @Min(1) @Max(100) int pageSize) {
        UserEntity user = currentUser.getUser();
        return ResponseData.of(ErrorCode.GET_SUCCESSFUL,
                musicService.getMusicByComposer(user.getUserName(), composerUserName, page, pageSize));
    }

    /**
     * The first version of the API: returns the song before its file exists. The song gets its final title and
     * file when the job ends, and disappears when the job fails. New clients use POST /api/user/music-jobs.
     */
    @PostMapping("/musics/create-music")
    public ResponseData<?> createMusic(@AuthenticationPrincipal CustomUserDetails currentUser,
                                       @Valid @RequestBody CreateMusicRequestDTO request) {
        UserEntity user = currentUser.getUser();
        return ResponseData.of(ErrorCode.ADD_SUCCESSFUL, jobService.createMusic(
                user.getUserId(), user.getUserName(), request.composerUserName(), request.categoryId()));
    }

    @GetMapping("/musics/{id}")
    public ResponseData<?> getById(@AuthenticationPrincipal CustomUserDetails currentUser, @PathVariable Long id) {
        return ResponseData.of(ErrorCode.GET_SUCCESSFUL, musicService.getOwn(currentUser.getUser().getUserId(), id));
    }

    @PutMapping("/musics/{id}/title")
    public ResponseData<?> renameMusic(@AuthenticationPrincipal CustomUserDetails currentUser, @PathVariable Long id,
                                       @Valid @RequestBody RenameMusicRequestDTO request) {
        return ResponseData.of(ErrorCode.UPDATE_SUCCESSFUL,
                musicService.rename(currentUser.getUser().getUserId(), id, request.title()));
    }

    @GetMapping("/musics/{id}/payment")
    public ResponseData<?> getPaymentInfo(@AuthenticationPrincipal CustomUserDetails currentUser,
                                          @PathVariable Long id) {
        return ResponseData.of(ErrorCode.GET_SUCCESSFUL,
                paymentService.getPaymentInfo(currentUser.getUser().getUserId(), id));
    }

    @GetMapping("/musics/{id}/file")
    public ResponseEntity<byte[]> downloadMusic(@AuthenticationPrincipal CustomUserDetails currentUser,
                                                @PathVariable Long id) {
        MusicFile file = musicService.download(currentUser.getUser().getUserId(), id);
        return ResponseEntity.ok()
                .contentType(MediaType.parseMediaType("audio/midi"))
                .header(HttpHeaders.CONTENT_DISPOSITION, ContentDisposition.attachment()
                        .filename(file.name(), StandardCharsets.UTF_8).build().toString())
                .body(file.content());
    }

    @GetMapping("/{email}")
    public ResponseData<?> getUserByEmail(@AuthenticationPrincipal CustomUserDetails currentUser,
                                          @PathVariable String email) {
        return ResponseData.of(ErrorCode.GET_SUCCESSFUL, userService.getOwnProfile(currentUser.getUsername(), email));
    }
}
