package com.pbl6.music.controller;

import com.pbl6.music.dto.request.UserRequestDTO;
import com.pbl6.music.exception.ErrorCode;
import com.pbl6.music.service.IMusicService;
import com.pbl6.music.service.IUserService;
import com.pbl6.music.util.ResponseData;
import jakarta.validation.Valid;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.groups.Default;
import lombok.RequiredArgsConstructor;
import org.springframework.validation.annotation.Validated;
import org.springframework.web.bind.annotation.*;

import java.util.UUID;

@RestController
@RequiredArgsConstructor
@RequestMapping("/api/admin")
@CrossOrigin(origins = "http://127.0.0.1:5501")
public class AdminController {

    private final IUserService userService;
    private final IMusicService musicService;

    @GetMapping("/users")
    public ResponseData<?> getAllUser(@RequestParam(defaultValue = "1") int page,
                                      @RequestParam(defaultValue = "10") @Min(1) @Max(100) int pageSize) {
        return ResponseData.of(ErrorCode.GET_SUCCESSFUL, userService.getAllUser(page, pageSize));
    }

    @GetMapping("/users/{id}")
    public ResponseData<?> getUserById(@PathVariable UUID id) {
        return ResponseData.of(ErrorCode.GET_SUCCESSFUL, userService.getUserById(id));
    }

    @GetMapping("/users/search")
    public ResponseData<?> searchUserByName(@RequestParam String userName) {
        return ResponseData.of(ErrorCode.GET_SUCCESSFUL, userService.getListUserByUsername(userName));
    }

    @PostMapping("/users/create-user")
    public ResponseData<?> addUser(
            @RequestBody @Validated({Default.class, UserRequestDTO.OnCreate.class}) UserRequestDTO request) {
        return ResponseData.of(ErrorCode.ADD_SUCCESSFUL, userService.addUser(request));
    }

    @PutMapping("/users/{id}")
    public ResponseData<?> updateUser(@PathVariable UUID id, @RequestBody @Valid UserRequestDTO request) {
        return ResponseData.of(ErrorCode.UPDATE_SUCCESSFUL, userService.updateUser(id, request));
    }

    @DeleteMapping("/users/{id}")
    public ResponseData<?> deleteUser(@PathVariable UUID id) {
        userService.deleteUser(id);
        ResponseData<?> response = ResponseData.of(ErrorCode.DELETE_SUCCESSFUL, null);
        response.setMessage("Delete user success");
        return response;
    }

    @GetMapping("/musics")
    public ResponseData<?> getAllMusic(@RequestParam(defaultValue = "1") int page,
                                       @RequestParam(defaultValue = "10") @Min(1) @Max(100) int pageSize) {
        return ResponseData.of(ErrorCode.GET_SUCCESSFUL, musicService.getAll(page, pageSize));
    }

    @GetMapping("/musics/{id}")
    public ResponseData<?> getById(@PathVariable Long id) {
        return ResponseData.of(ErrorCode.GET_SUCCESSFUL, musicService.getById(id));
    }

    /** For transfers that the webhook could not match, such as one with the wrong content. */
    @PutMapping("/musics/{id}/purchased")
    public ResponseData<?> markPurchased(@PathVariable Long id) {
        return ResponseData.of(ErrorCode.UPDATE_SUCCESSFUL, musicService.markPurchased(id));
    }
}
