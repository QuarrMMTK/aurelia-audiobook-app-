package com.yourapp.audiobook.auth;

import com.yourapp.audiobook.user.UserResponse;
import jakarta.validation.constraints.Email;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

public final class AuthDtos {

    private AuthDtos() {
    }

    public record LoginRequest(
            @NotBlank @Email String email,
            @NotBlank String password
    ) {
        public LoginRequest {
            email = email != null ? email.trim() : null;
        }
    }

    public record RegisterRequest(
            @NotBlank @Email @Size(max = 255) String email,
            @NotBlank @Size(min = 8, max = 128) String password,
            @NotBlank @Size(min = 2, max = 120) String displayName
    ) {
        public RegisterRequest {
            email = email != null ? email.trim() : null;
            displayName = displayName != null ? displayName.trim() : null;
        }
    }

    public record AuthResponse(
            String accessToken,
            long expiresIn,
            UserResponse user
    ) {
    }
}
