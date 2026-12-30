package com.pbl6.music.service;

import com.pbl6.music.dto.request.UserRequestDTO;
import com.pbl6.music.dto.response.UserResponseDTO;
import com.pbl6.music.util.PageResponse;

import java.util.List;
import java.util.UUID;

public interface IUserService {

    PageResponse<?> getAllUser(int page, int pageSize);

    UserResponseDTO getUserById(UUID id);

    List<UserResponseDTO> getListUserByUsername(String username);

    UserResponseDTO addUser(UserRequestDTO request);

    /** Keeps the password and the role. */
    UserResponseDTO updateUser(UUID id, UserRequestDTO request);

    void deleteUser(UUID id);

    /** Refuses any email other than the one of the current user. */
    UserResponseDTO getOwnProfile(String currentEmail, String email);
}
