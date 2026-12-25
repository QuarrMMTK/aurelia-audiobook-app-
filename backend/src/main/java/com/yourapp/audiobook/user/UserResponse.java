package com.yourapp.audiobook.user;

import java.time.Instant;
import java.util.UUID;

public record UserResponse(
        UUID id,
        String email,
        String displayName,
        UserRole role,
        UserStatus status,
        boolean vipActive,
        Instant vipExpiresAt,
        Instant suspendedUntil,
        String moderationNote,
        String avatarUrl,
        Instant createdAt
) {
    public static UserResponse from(User user) {
        return new UserResponse(
                user.getId(),
                user.getEmail(),
                user.getDisplayName(),
                user.getRole(),
                user.getStatus(),
                user.isVipActive(Instant.now()),
                user.getVipExpiresAt(),
                user.getSuspendedUntil(),
                user.getModerationNote(),
                user.getAvatarUrl(),
                user.getCreatedAt()
        );
    }
}
