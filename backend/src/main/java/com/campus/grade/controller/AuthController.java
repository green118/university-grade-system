package com.campus.grade.controller;

import com.campus.grade.dto.AuthDtos;
import com.campus.grade.security.AuthUser;
import com.campus.grade.service.AuthService;
import jakarta.validation.Valid;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.util.Map;

@RestController
@RequestMapping("/api/auth")
public class AuthController {

    private final AuthService authService;

    public AuthController(AuthService authService) {
        this.authService = authService;
    }

    @PostMapping("/login")
    public AuthDtos.LoginResponse login(@Valid @RequestBody AuthDtos.LoginRequest request) {
        return authService.login(request);
    }

    @GetMapping("/me")
    public AuthDtos.UserView me(@AuthenticationPrincipal AuthUser user) {
        return authService.me(user);
    }

    @PutMapping("/password")
    public ResponseEntity<Map<String, String>> changePassword(@AuthenticationPrincipal AuthUser user,
                                                              @Valid @RequestBody AuthDtos.ChangePasswordRequest request) {
        authService.changePassword(user, request);
        return ResponseEntity.ok(Map.of("message", "密码修改成功"));
    }
}
