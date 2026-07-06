package com.zidio.nexushr.auth;

import jakarta.validation.constraints.Email;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

public class AuthDtos {

    public record LoginRequest(
            @NotBlank @Email String email,
            @NotBlank String password) {}

    public record RefreshRequest(@NotBlank String refreshToken) {}

    public record ChangePasswordRequest(
            @NotBlank String currentPassword,
            @NotBlank @Size(min = 8, max = 72) String newPassword) {}

    public record AuthResponse(
            String accessToken,
            String refreshToken,
            UserInfo user) {}

    public record UserInfo(
            Long id,
            String employeeCode,
            String fullName,
            String email,
            String role,
            String designation,
            String department) {}
}
