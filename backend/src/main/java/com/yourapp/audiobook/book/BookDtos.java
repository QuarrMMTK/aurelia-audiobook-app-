package com.yourapp.audiobook.book;

import com.yourapp.audiobook.storage.StorageDtos;
import jakarta.validation.Valid;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotEmpty;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;
import java.time.Instant;
import java.util.List;
import java.util.UUID;

public final class BookDtos {

    private BookDtos() {
    }

    public record ChapterResponse(
            UUID id,
            UUID bookId,
            int chapterNumber,
            String title,
            int durationSeconds,
            long fileSizeBytes,
            boolean vipOnly,
            boolean locked,
            Instant createdAt
    ) {
        public static ChapterResponse from(Chapter chapter, boolean locked) {
            return new ChapterResponse(
                    chapter.getId(),
                    chapter.getBookId(),
                    chapter.getChapterNumber(),
                    chapter.getTitle(),
                    chapter.getDurationSeconds(),
                    chapter.getFileSizeBytes(),
                    chapter.isVipOnly(),
                    locked,
                    chapter.getCreatedAt()
            );
        }
    }

    public record SeriesSummaryResponse(
            UUID id,
            String title,
            String description,
            String coverUrl,
            UUID uploaderId,
            int bookCount,
            int publishedBookCount,
            Instant createdAt,
            Instant updatedAt
    ) {
    }

    public record SeriesDetailResponse(
            UUID id,
            String title,
            String description,
            String coverUrl,
            UUID uploaderId,
            Instant createdAt,
            Instant updatedAt,
            List<AudiobookSummaryResponse> books
    ) {
    }

    public record CreateSeriesRequest(
            @NotBlank @Size(max = 200) String title,
            @Size(max = 5000) String description,
            @Size(max = 1000) String coverUrl
    ) {
    }

    public record UpdateSeriesRequest(
            @NotBlank @Size(max = 200) String title,
            @Size(max = 5000) String description,
            @Size(max = 1000) String coverUrl
    ) {
    }

    public record AudiobookSummaryResponse(
            UUID id,
            String title,
            String author,
            String narrator,
            String category,
            String language,
            String coverUrl,
            BookStatus status,
            ReleaseStatus releaseStatus,
            boolean vipOnly,
            UUID uploaderId,
            int totalDurationSec,
            int chapterCount,
            UUID seriesId,
            String seriesTitle,
            Integer seriesOrder,
            String reviewNote,
            Instant publishedAt,
            Instant updatedAt
    ) {
        public static AudiobookSummaryResponse from(Audiobook book, int chapterCount, String seriesTitle) {
            return new AudiobookSummaryResponse(
                    book.getId(),
                    book.getTitle(),
                    book.getAuthor(),
                    book.getNarrator(),
                    book.getCategory(),
                    book.getLanguage(),
                    book.getCoverUrl(),
                    book.getStatus(),
                    book.getReleaseStatus(),
                    book.isVipOnly(),
                    book.getUploaderId(),
                    book.getTotalDurationSec(),
                    chapterCount,
                    book.getSeriesId(),
                    seriesTitle,
                    book.getSeriesOrder(),
                    book.getReviewNote(),
                    book.getPublishedAt(),
                    book.getUpdatedAt()
            );
        }
    }

    public record AudiobookDetailResponse(
            UUID id,
            String title,
            String author,
            String narrator,
            String description,
            String category,
            String language,
            String coverUrl,
            BookStatus status,
            ReleaseStatus releaseStatus,
            boolean vipOnly,
            UUID uploaderId,
            int totalDurationSec,
            UUID seriesId,
            String seriesTitle,
            Integer seriesOrder,
            String reviewNote,
            boolean favorited,
            Instant publishedAt,
            Instant createdAt,
            Instant updatedAt,
            List<ChapterResponse> chapters
    ) {
    }

    public record CreateBookRequest(
            @NotBlank @Size(max = 200) String title,
            @NotBlank @Size(max = 150) String author,
            @Size(max = 150) String narrator,
            @Size(max = 5000) String description,
            @NotBlank @Size(max = 80) String category,
            @Size(max = 16) String language,
            boolean vipOnly,
            ReleaseStatus releaseStatus,
            @Size(max = 500) String coverObjectKey,
            @Size(max = 1000) String coverUrl,
            UUID seriesId,
            @Min(1) Integer seriesOrder
    ) {
    }

    public record UpdateBookRequest(
            @NotBlank @Size(max = 200) String title,
            @NotBlank @Size(max = 150) String author,
            @Size(max = 150) String narrator,
            @Size(max = 5000) String description,
            @NotBlank @Size(max = 80) String category,
            @Size(max = 16) String language,
            boolean vipOnly,
            ReleaseStatus releaseStatus,
            @Size(max = 500) String coverObjectKey,
            @Size(max = 1000) String coverUrl,
            UUID seriesId,
            @Min(1) Integer seriesOrder
    ) {
    }

    public record UpdateReleaseStatusRequest(
            @NotNull ReleaseStatus releaseStatus
    ) {
    }

    public record CreateChapterRequest(
            @Min(1) int chapterNumber,
            @NotBlank @Size(max = 200) String title,
            @NotBlank @Size(max = 255) String filename,
            @NotBlank @Size(max = 100) String contentType,
            @Min(0) int durationSeconds,
            @Min(0) long fileSizeBytes,
            boolean vipOnly
    ) {
    }

    public record BulkChaptersRequest(
            @NotEmpty @Size(max = 100) List<@Valid CreateChapterRequest> chapters
    ) {
    }

    public record ChapterUploadTicketResponse(
            ChapterResponse chapter,
            StorageDtos.PresignUploadResponse upload
    ) {
    }
}
