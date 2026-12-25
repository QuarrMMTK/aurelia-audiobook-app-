package com.yourapp.audiobook.moderation;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;
import java.time.Instant;
import java.util.UUID;

public final class ModerationDtos {

    private ModerationDtos() {
    }

    public record ApproveBookRequest(
            @Size(max = 1000) String note
    ) {
    }

    public record RejectBookRequest(
            @NotBlank @Size(max = 1000) String reason
    ) {
    }

    public record CreateReportRequest(
            @NotNull UUID bookId,
            UUID chapterId,
            @NotBlank @Size(max = 120) String reason,
            @Size(max = 2000) String details
    ) {
    }

    public record ResolveReportRequest(
            @NotBlank @Pattern(regexp = "RESOLVED|DISMISSED") String status,
            @Size(max = 1000) String resolutionNote
    ) {
    }

    public record ContentReportResponse(
            UUID id,
            UUID bookId,
            String bookTitle,
            UUID chapterId,
            UUID reporterId,
            String reporterEmail,
            String reason,
            String details,
            String status,
            UUID resolvedById,
            String resolutionNote,
            Instant createdAt,
            Instant resolvedAt
    ) {
    }
}
