package com.pbl6.music.controller;

import com.pbl6.music.dto.request.LoginRequestDTO;
import com.pbl6.music.dto.request.RegisterRequestDTO;
import com.pbl6.music.dto.response.AuthenticationResponseDTO;
import com.pbl6.music.service.IAuthenticationService;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

@RestController
@RequestMapping("/api/auth")
@RequiredArgsConstructor
@CrossOrigin(origins = "http://127.0.0.1:5501")
public class AuthenticationController {

    private final IAuthenticationService authenticationService;

    @PostMapping("/register")
    public ResponseEntity<String> registerUser(@Valid @RequestBody RegisterRequestDTO registerRequestDTO) {
        authenticationService.registerUser(registerRequestDTO);
        return ResponseEntity.status(HttpStatus.CREATED).body("User registered successfully");
    }

    @PostMapping("/login")
    public AuthenticationResponseDTO authenticateUser(@Valid @RequestBody LoginRequestDTO loginRequest) {
        return authenticationService.login(loginRequest);
    }
}
