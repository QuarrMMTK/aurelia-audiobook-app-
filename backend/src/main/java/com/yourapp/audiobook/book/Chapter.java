package com.yourapp.audiobook.book;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Id;
import jakarta.persistence.PrePersist;
import jakarta.persistence.Table;
import java.time.Instant;
import java.util.UUID;

@Entity
@Table(name = "chapters")
public class Chapter {

    @Id
    private UUID id;

    @Column(name = "book_id", nullable = false)
    private UUID bookId;

    @Column(name = "chapter_number", nullable = false)
    private int chapterNumber;

    @Column(nullable = false, length = 200)
    private String title;

    @Column(name = "audio_object_key", nullable = false, length = 500)
    private String audioObjectKey;

    @Column(name = "content_type", nullable = false, length = 80)
    private String contentType = "audio/mpeg";

    @Column(name = "duration_seconds", nullable = false)
    private int durationSeconds;

    @Column(name = "file_size_bytes", nullable = false)
    private long fileSizeBytes;

    @Column(name = "vip_only", nullable = false)
    private boolean vipOnly;

    @Column(name = "created_at", nullable = false, updatable = false)
    private Instant createdAt;

    public Chapter() {
    }

    public Chapter(
            UUID bookId,
            int chapterNumber,
            String title,
            String audioObjectKey,
            String contentType,
            int durationSeconds,
            long fileSizeBytes,
            boolean vipOnly
    ) {
        this.id = UUID.randomUUID();
        this.bookId = bookId;
        this.chapterNumber = chapterNumber;
        this.title = title;
        this.audioObjectKey = audioObjectKey;
        this.contentType = contentType;
        this.durationSeconds = durationSeconds;
        this.fileSizeBytes = fileSizeBytes;
        this.vipOnly = vipOnly;
        this.createdAt = Instant.now();
    }

    @PrePersist
    void prePersist() {
        if (this.id == null) {
            this.id = UUID.randomUUID();
        }
        if (this.createdAt == null) {
            this.createdAt = Instant.now();
        }
    }

    public UUID getId() { return id; }
    public UUID getBookId() { return bookId; }
    public int getChapterNumber() { return chapterNumber; }
    public void setChapterNumber(int chapterNumber) { this.chapterNumber = chapterNumber; }
    public String getTitle() { return title; }
    public void setTitle(String title) { this.title = title; }
    public String getAudioObjectKey() { return audioObjectKey; }
    public void setAudioObjectKey(String audioObjectKey) { this.audioObjectKey = audioObjectKey; }
    public String getContentType() { return contentType; }
    public void setContentType(String contentType) { this.contentType = contentType; }
    public int getDurationSeconds() { return durationSeconds; }
    public void setDurationSeconds(int durationSeconds) { this.durationSeconds = durationSeconds; }
    public long getFileSizeBytes() { return fileSizeBytes; }
    public void setFileSizeBytes(long fileSizeBytes) { this.fileSizeBytes = fileSizeBytes; }
    public boolean isVipOnly() { return vipOnly; }
    public void setVipOnly(boolean vipOnly) { this.vipOnly = vipOnly; }
    public Instant getCreatedAt() { return createdAt; }
}
