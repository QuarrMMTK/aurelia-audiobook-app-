package com.yourapp.audiobook.book;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.Id;
import jakarta.persistence.PrePersist;
import jakarta.persistence.PreUpdate;
import jakarta.persistence.Table;
import java.time.Instant;
import java.util.UUID;

@Entity
@Table(name = "audiobooks")
public class Audiobook {

    @Id
    private UUID id;

    @Column(nullable = false, length = 200)
    private String title;

    @Column(nullable = false, length = 150)
    private String author;

    @Column(length = 150)
    private String narrator;

    @Column(columnDefinition = "TEXT")
    private String description;

    @Column(nullable = false, length = 80)
    private String category;

    @Column(nullable = false, length = 16)
    private String language = "en";

    @Column(name = "cover_object_key", length = 500)
    private String coverObjectKey;

    @Column(name = "cover_url", length = 1000)
    private String coverUrl;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 32)
    private BookStatus status = BookStatus.DRAFT;

    @Enumerated(EnumType.STRING)
    @Column(name = "release_status", nullable = false, length = 32)
    private ReleaseStatus releaseStatus = ReleaseStatus.ONGOING;

    @Column(name = "vip_only", nullable = false)
    private boolean vipOnly;

    @Column(name = "uploader_id", nullable = false)
    private UUID uploaderId;

    @Column(name = "reviewer_id")
    private UUID reviewerId;

    @Column(name = "review_note", length = 1000)
    private String reviewNote;

    @Column(name = "total_duration_sec", nullable = false)
    private int totalDurationSec;

    @Column(name = "series_id")
    private UUID seriesId;

    @Column(name = "series_order")
    private Integer seriesOrder;

    @Column(name = "published_at")
    private Instant publishedAt;

    @Column(name = "created_at", nullable = false, updatable = false)
    private Instant createdAt;

    @Column(name = "updated_at", nullable = false)
    private Instant updatedAt;

    public Audiobook() {
    }

    public Audiobook(
            String title,
            String author,
            String narrator,
            String description,
            String category,
            String language,
            boolean vipOnly,
            UUID uploaderId
    ) {
        this.id = UUID.randomUUID();
        this.title = title;
        this.author = author;
        this.narrator = narrator;
        this.description = description;
        this.category = category;
        this.language = language != null && !language.isBlank() ? language : "en";
        this.status = BookStatus.DRAFT;
        this.vipOnly = vipOnly;
        this.uploaderId = uploaderId;
        this.createdAt = Instant.now();
        this.updatedAt = this.createdAt;
    }

    @PrePersist
    void prePersist() {
        Instant now = Instant.now();
        if (this.id == null) {
            this.id = UUID.randomUUID();
        }
        if (this.createdAt == null) {
            this.createdAt = now;
        }
        this.updatedAt = now;
    }

    @PreUpdate
    void preUpdate() {
        this.updatedAt = Instant.now();
    }

    public UUID getId() { return id; }
    public String getTitle() { return title; }
    public void setTitle(String title) { this.title = title; }
    public String getAuthor() { return author; }
    public void setAuthor(String author) { this.author = author; }
    public String getNarrator() { return narrator; }
    public void setNarrator(String narrator) { this.narrator = narrator; }
    public String getDescription() { return description; }
    public void setDescription(String description) { this.description = description; }
    public String getCategory() { return category; }
    public void setCategory(String category) { this.category = category; }
    public String getLanguage() { return language; }
    public void setLanguage(String language) { this.language = language; }
    public String getCoverObjectKey() { return coverObjectKey; }
    public void setCoverObjectKey(String coverObjectKey) { this.coverObjectKey = coverObjectKey; }
    public String getCoverUrl() { return coverUrl; }
    public void setCoverUrl(String coverUrl) { this.coverUrl = coverUrl; }
    public BookStatus getStatus() { return status; }
    public void setStatus(BookStatus status) { this.status = status; }
    public ReleaseStatus getReleaseStatus() { return releaseStatus; }
    public void setReleaseStatus(ReleaseStatus releaseStatus) { this.releaseStatus = releaseStatus != null ? releaseStatus : ReleaseStatus.ONGOING; }
    public boolean isVipOnly() { return vipOnly; }
    public void setVipOnly(boolean vipOnly) { this.vipOnly = vipOnly; }
    public UUID getUploaderId() { return uploaderId; }
    public UUID getReviewerId() { return reviewerId; }
    public void setReviewerId(UUID reviewerId) { this.reviewerId = reviewerId; }
    public String getReviewNote() { return reviewNote; }
    public void setReviewNote(String reviewNote) { this.reviewNote = reviewNote; }
    public int getTotalDurationSec() { return totalDurationSec; }
    public void setTotalDurationSec(int totalDurationSec) { this.totalDurationSec = totalDurationSec; }
    public UUID getSeriesId() { return seriesId; }
    public void setSeriesId(UUID seriesId) { this.seriesId = seriesId; }
    public Integer getSeriesOrder() { return seriesOrder; }
    public void setSeriesOrder(Integer seriesOrder) { this.seriesOrder = seriesOrder; }
    public Instant getPublishedAt() { return publishedAt; }
    public void setPublishedAt(Instant publishedAt) { this.publishedAt = publishedAt; }
    public Instant getCreatedAt() { return createdAt; }
    public Instant getUpdatedAt() { return updatedAt; }
}
