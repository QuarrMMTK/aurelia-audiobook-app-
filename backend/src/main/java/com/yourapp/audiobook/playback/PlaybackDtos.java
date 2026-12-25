package com.yourapp.audiobook.playback;

import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotNull;
import java.time.Instant;
import java.util.UUID;

public final class PlaybackDtos {

    private PlaybackDtos() {
    }

    public record SyncProgressRequest(
            @NotNull UUID bookId,
            @NotNull UUID chapterId,
            @Min(0) int positionSeconds,
            @Min(0) int durationSeconds,
            boolean completed
    ) {
    }

    public record PlaybackProgressResponse(
            UUID bookId,
            String bookTitle,
            String bookAuthor,
            String coverUrl,
            UUID chapterId,
            int chapterNumber,
            String chapterTitle,
            int positionSeconds,
            int durationSeconds,
            boolean completed,
            Instant lastPlayedAt
    ) {
    }
}
