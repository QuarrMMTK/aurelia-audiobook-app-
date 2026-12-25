package com.yourapp.audiobook.user;

import jakarta.validation.constraints.Email;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

public final class UserRequests {

    private UserRequests() {
    }

    public record SuspendUserRequest(
            @NotBlank @Size(max = 500) String reason,
            @Min(1) @Max(8760) int durationHours
    ) {
    }

    public record BanUserRequest(
            @NotBlank @Size(max = 500) String reason
    ) {
    }

    public record ReleaseUserRequest(
            @Size(max = 500) String reason
    ) {
    }

    public record CreateModeratorRequest(
            @NotBlank @Email @Size(max = 255) String email,
            @NotBlank @Size(min = 8, max = 128) String password,
            @NotBlank @Size(min = 2, max = 120) String displayName
    ) {
        public CreateModeratorRequest {
            email = email != null ? email.trim() : null;
            displayName = displayName != null ? displayName.trim() : null;
        }
    }

    public record UpdateUserRoleRequest(
            @NotNull UserRole role
    ) {
    }

    public record UpdateProfileRequest(
            @NotBlank @Size(min = 2, max = 120) String displayName
    ) {
        public UpdateProfileRequest {
            displayName = displayName != null ? displayName.trim() : null;
        }
    }

    public record ChangePasswordRequest(
            @NotBlank String currentPassword,
            @NotBlank @Size(min = 8, max = 128) String newPassword
    ) {
    }
}
