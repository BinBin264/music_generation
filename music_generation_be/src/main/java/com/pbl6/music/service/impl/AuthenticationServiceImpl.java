package com.pbl6.music.service.impl;

import com.pbl6.music.dto.request.LoginRequestDTO;
import com.pbl6.music.dto.request.RegisterRequestDTO;
import com.pbl6.music.dto.response.AuthenticationResponseDTO;
import com.pbl6.music.dto.response.UserResponseDTO;
import com.pbl6.music.entity.CustomUserDetails;
import com.pbl6.music.entity.UserEntity;
import com.pbl6.music.exception.ApiException;
import com.pbl6.music.exception.ErrorCode;
import com.pbl6.music.filter.JwtTokenProvider;
import com.pbl6.music.repository.UserRepository;
import com.pbl6.music.service.IAuthenticationService;
import com.pbl6.music.service.ICreditService;
import lombok.RequiredArgsConstructor;
import org.springframework.security.authentication.AuthenticationManager;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.Authentication;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
@RequiredArgsConstructor
public class AuthenticationServiceImpl implements IAuthenticationService {

    private final UserRepository userRepository;
    private final PasswordEncoder passwordEncoder;
    private final AuthenticationManager authenticationManager;
    private final JwtTokenProvider tokenProvider;
    private final ICreditService creditService;

    @Override
    @Transactional
    public void registerUser(RegisterRequestDTO request) {
        if (userRepository.existsByEmail(request.getEmail())) {
            throw new ApiException(ErrorCode.EMAIL_EXISTED);
        }
        if (userRepository.existsByUserName(request.getUsername())) {
            throw new ApiException(ErrorCode.USER_EXISTED);
        }

        UserEntity user = new UserEntity();
        user.setCreatedBy("system");
        user.setModifiedBy("system");
        user.setUserName(request.getUsername());
        user.setEmail(request.getEmail());
        user.setPassword(passwordEncoder.encode(request.getPassword()));
        user.setFullName(request.getFullName());
        user.setUserRole("USER");
        user.setPhoneNumber(request.getPhoneNumber());
        creditService.openAccount(userRepository.saveAndFlush(user).getUserId());
    }

    @Override
    public AuthenticationResponseDTO login(LoginRequestDTO request) {
        Authentication authentication = authenticationManager.authenticate(new UsernamePasswordAuthenticationToken(
                request.getEmailRequestDTO(), request.getPasswordRequestDTO()));
        CustomUserDetails userDetails = (CustomUserDetails) authentication.getPrincipal();
        UserResponseDTO user = new UserResponseDTO(userDetails.getUsername(), userDetails.getUser().getUserRole());
        return new AuthenticationResponseDTO(tokenProvider.generateToken(userDetails), user);
    }
}
