package com.paf.gpt.user.controller;

import com.paf.gpt.user.dto.request.AdminChangePasswordRequest;
import com.paf.gpt.user.dto.request.ChangeNameRequest;
import com.paf.gpt.user.dto.request.ChangePasswordRequest;
import com.paf.gpt.user.dto.request.CreateUserRequest;
import com.paf.gpt.user.dto.request.UpdateUserRequest;
import com.paf.gpt.dto.response.ApiResponse;
import com.paf.gpt.user.dto.response.UserResponse;
import com.paf.gpt.user.entity.User;
import com.paf.gpt.user.mapper.UserMapper;
import com.paf.gpt.user.service.UserService;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.*;

import java.util.List;

@RestController
@RequestMapping("/api/users")
@RequiredArgsConstructor
@Slf4j
public class UserController {

    private final UserService userService;
    private final UserMapper userMapper;

    @GetMapping("/me")
    public ResponseEntity<ApiResponse<UserResponse>> getCurrentUser(@AuthenticationPrincipal User user) {
        log.info("GET /api/users/me | user={}", user.getUsername());
        UserResponse response = userMapper.toResponse(user);
        return ResponseEntity.ok(ApiResponse.<UserResponse>builder()
                .success(true)
                .message("User profile retrieved successfully")
                .data(response)
                .build());
    }

    @PutMapping("/change-password")
    public ResponseEntity<ApiResponse<Void>> changePassword(
            @AuthenticationPrincipal User user,
            @Valid @RequestBody ChangePasswordRequest request) {
        log.info("PUT /api/users/change-password | user={}", user.getUsername());
        userService.changePassword(user, request);
        return ResponseEntity.ok(ApiResponse.<Void>builder()
                .success(true)
                .message("Password changed successfully")
                .build());
    }

    @PutMapping("/change-name")
    public ResponseEntity<ApiResponse<UserResponse>> changeName(
            @AuthenticationPrincipal User user,
            @Valid @RequestBody ChangeNameRequest request) {
        log.info("PUT /api/users/change-name | user={} | fullName={}", user.getUsername(), request.getFullName());
        UserResponse response = userService.changeName(user, request);
        return ResponseEntity.ok(ApiResponse.<UserResponse>builder()
                .success(true)
                .message("Name changed successfully")
                .data(response)
                .build());
    }

    @PutMapping("/{id}")
    public ResponseEntity<ApiResponse<UserResponse>> updateUser(
            @PathVariable Long id,
            @Valid @RequestBody UpdateUserRequest request) {
        log.info("PUT /api/users/{} | username={} | email={} | fullName={}",
                id, request.getUsername(), request.getEmail(), request.getFullName());
        UserResponse user = userService.updateUser(id, request);
        return ResponseEntity.ok(ApiResponse.<UserResponse>builder()
                .success(true)
                .message("User updated successfully")
                .data(user)
                .build());
    }

    @PutMapping("/{id}/admin-change-password")
    public ResponseEntity<ApiResponse<Void>> adminChangePassword(
            @PathVariable Long id,
            @Valid @RequestBody AdminChangePasswordRequest request) {
        log.info("PUT /api/users/{}/admin-change-password", id);
        userService.adminChangePassword(id, request);
        return ResponseEntity.ok(ApiResponse.<Void>builder()
                .success(true)
                .message("Password changed successfully")
                .build());
    }

    @PostMapping
    public ResponseEntity<ApiResponse<UserResponse>> createUser(@Valid @RequestBody CreateUserRequest request) {
        log.info("POST /api/users | username={} | email={} | role={}",
                request.getUsername(), request.getEmail(), request.getRole());
        UserResponse user = userService.createUser(request);
        return ResponseEntity.ok(ApiResponse.<UserResponse>builder()
                .success(true)
                .message("User created successfully")
                .data(user)
                .build());
    }

    @GetMapping
    public ResponseEntity<ApiResponse<List<UserResponse>>> getAllUsers() {
        log.info("GET /api/users");
        List<UserResponse> users = userService.getAllUsers();
        return ResponseEntity.ok(ApiResponse.<List<UserResponse>>builder()
                .success(true)
                .message("Users retrieved successfully")
                .data(users)
                .build());
    }

    @GetMapping("/{id}")
    public ResponseEntity<ApiResponse<UserResponse>> getUserById(@PathVariable Long id) {
        log.info("GET /api/users/{}", id);
        UserResponse user = userService.getUserById(id);
        return ResponseEntity.ok(ApiResponse.<UserResponse>builder()
                .success(true)
                .message("User retrieved successfully")
                .data(user)
                .build());
    }

    @DeleteMapping("/{id}")
    public ResponseEntity<ApiResponse<Void>> deleteUser(@PathVariable Long id) {
        log.info("DELETE /api/users/{}", id);
        userService.deleteUser(id);
        return ResponseEntity.ok(ApiResponse.<Void>builder()
                .success(true)
                .message("User deleted successfully")
                .build());
    }
}
