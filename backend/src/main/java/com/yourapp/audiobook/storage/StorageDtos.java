package com.yourapp.audiobook.storage;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;
import java.time.Instant;
import java.util.UUID;

public final class StorageDtos {

    private StorageDtos() {
    }

    public enum UploadKind {
        CHAPTER_AUDIO,
        BOOK_COVER
    }

    public record PresignUploadRequest(
            @NotNull UUID bookId,
            @NotNull UploadKind kind,
            @NotBlank @Size(max = 255) String filename,
            @NotBlank @Size(max = 100) String contentType
    ) {
    }

    public record PresignUploadResponse(
            String objectKey,
            String uploadUrl,
            String publicUrl,
            String contentType,
            Instant expiresAt,
            String mode
    ) {
    }

    public record StreamUrlResponse(
            UUID chapterId,
            UUID bookId,
            String title,
            int durationSeconds,
            String streamUrl,
            Instant expiresAt,
            String mode
    ) {
    }

    public record StorageStatusResponse(
            boolean r2Enabled,
            String bucket,
            String mode
    ) {
    }
}
