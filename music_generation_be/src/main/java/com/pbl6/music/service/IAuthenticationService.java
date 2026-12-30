package com.pbl6.music.service;

import com.pbl6.music.dto.request.LoginRequestDTO;
import com.pbl6.music.dto.request.RegisterRequestDTO;
import com.pbl6.music.dto.response.AuthenticationResponseDTO;

public interface IAuthenticationService {

    void registerUser(RegisterRequestDTO registerRequestDTO);

    AuthenticationResponseDTO login(LoginRequestDTO loginRequestDTO);
}
