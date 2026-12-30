package com.campus.grade.dto;

import com.campus.grade.domain.Role;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;

import java.time.LocalDateTime;

public final class AuthDtos {

    private AuthDtos() {
    }

    public record LoginRequest(
            @NotBlank(message = "请输入用户名")
            @Size(max = 30, message = "用户名过长")
            String username,
            @NotBlank(message = "请输入密码")
            @Size(max = 64, message = "密码过长")
            String password
    ) {
    }

    public record UserView(Long id, String username, String displayName, Role role, Long refId) {
    }

    public record LoginResponse(String token, LocalDateTime expiresAt, UserView user) {
    }

    public record ChangePasswordRequest(
            @NotBlank(message = "请输入当前密码")
            String oldPassword,
            @NotBlank(message = "请输入新密码")
            @Size(min = 6, max = 64, message = "新密码长度应为 6-64 位")
            @Pattern(regexp = "^(?=.*[A-Za-z])(?=.*\\d).{6,64}$", message = "新密码需同时包含字母和数字")
            String newPassword
    ) {
    }
}
