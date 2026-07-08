package com.paf.gpt.auth.controller;

import com.paf.gpt.auth.dto.request.LoginRequest;
import com.paf.gpt.dto.response.ApiResponse;
import com.paf.gpt.auth.dto.response.AuthResponse;
import com.paf.gpt.auth.service.AuthService;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

@RestController
@RequestMapping("/api/auth")
@RequiredArgsConstructor
@Slf4j
public class AuthController {

    private final AuthService authService;

    @PostMapping("/login")
    public ResponseEntity<ApiResponse<AuthResponse>> login(@Valid @RequestBody LoginRequest request) {
        log.info("POST /api/auth/login | usernameOrEmail={}", request.getUsernameOrEmail());
        AuthResponse response = authService.login(request);
        log.info("POST /api/auth/login | user={} | role={} | SUCCESS", response.getUsername(), response.getRole());
        return ResponseEntity.ok(ApiResponse.<AuthResponse>builder()
                .success(true)
                .message("Login successful")
                .data(response)
                .build());
    }
}
