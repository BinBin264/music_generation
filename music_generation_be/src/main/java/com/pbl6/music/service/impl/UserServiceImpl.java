package com.pbl6.music.service.impl;

import com.pbl6.music.dto.request.UserRequestDTO;
import com.pbl6.music.dto.response.UserResponseDTO;
import com.pbl6.music.entity.UserEntity;
import com.pbl6.music.exception.ApiException;
import com.pbl6.music.exception.ErrorCode;
import com.pbl6.music.mapper.UserMapper;
import com.pbl6.music.repository.UserRepository;
import com.pbl6.music.service.ICreditService;
import com.pbl6.music.service.IUserService;
import com.pbl6.music.util.PageResponse;
import lombok.RequiredArgsConstructor;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;
import java.util.UUID;

@Service
@RequiredArgsConstructor
public class UserServiceImpl implements IUserService {

    private final UserRepository userRepository;
    private final UserMapper userMapper;
    private final PasswordEncoder passwordEncoder;
    private final ICreditService creditService;

    @Override
    public PageResponse<?> getAllUser(int page, int pageSize) {
        Page<UserEntity> users = userRepository.findAllUser(PageRequest.of(Math.max(page - 1, 0), pageSize));
        return PageResponse.builder()
                .page(page)
                .pageSize(pageSize)
                .totalPage(users.getTotalPages())
                .items(users.map(userMapper::toUserResponseDTO).getContent())
                .build();
    }

    @Override
    public UserResponseDTO getUserById(UUID id) {
        return userMapper.toUserResponseDTO(find(id));
    }

    @Override
    public List<UserResponseDTO> getListUserByUsername(String username) {
        List<UserEntity> users = userRepository.findListUserByUsername(username);
        if (users.isEmpty()) {
            throw new ApiException(ErrorCode.USER_NOT_FOUND);
        }
        return users.stream().map(userMapper::toUserResponseDTO).toList();
    }

    @Override
    @Transactional
    public UserResponseDTO addUser(UserRequestDTO request) {
        if (userRepository.existsByEmail(request.getEmailRequestDTO())) {
            throw new ApiException(ErrorCode.EMAIL_EXISTED);
        }
        if (userRepository.existsByUserName(request.getUserNameRequestDTO())) {
            throw new ApiException(ErrorCode.USER_EXISTED);
        }
        UserEntity user = userMapper.toUserEntity(request);
        user.setPassword(passwordEncoder.encode(request.getPasswordRequestDTO()));
        user.setUserRole("USER");
        user = userRepository.saveAndFlush(user);
        creditService.openAccount(user.getUserId());
        return userMapper.toUserResponseDTO(user);
    }

    @Override
    public UserResponseDTO updateUser(UUID id, UserRequestDTO request) {
        UserEntity user = find(id);
        user.setUserName(request.getUserNameRequestDTO());
        user.setEmail(request.getEmailRequestDTO());
        user.setFullName(request.getFullNameRequestDTO());
        user.setPhoneNumber(request.getPhoneNumberRequestDTO());
        return userMapper.toUserResponseDTO(userRepository.save(user));
    }

    @Override
    public void deleteUser(UUID id) {
        userRepository.delete(find(id));
    }

    @Override
    public UserResponseDTO getOwnProfile(String currentEmail, String email) {
        if (!email.equalsIgnoreCase(currentEmail)) {
            throw new ApiException(ErrorCode.UNAUTHORIZED);
        }
        return userRepository.findUserByEmail(currentEmail)
                .map(userMapper::toUserResponseDTO)
                .orElseThrow(() -> new ApiException(ErrorCode.USER_NOT_FOUND));
    }

    private UserEntity find(UUID id) {
        return userRepository.findById(id).orElseThrow(() -> new ApiException(ErrorCode.USER_NOT_FOUND));
    }
}
