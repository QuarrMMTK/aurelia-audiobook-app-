package com.yourapp.audiobook.playback;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Id;
import jakarta.persistence.PrePersist;
import jakarta.persistence.Table;
import jakarta.persistence.UniqueConstraint;
import java.time.Instant;
import java.util.UUID;

@Entity
@Table(
        name = "playback_progress",
        uniqueConstraints = @UniqueConstraint(name = "uq_playback_user_book", columnNames = {"user_id", "book_id"})
)
public class PlaybackProgress {

    @Id
    private UUID id;

    @Column(name = "user_id", nullable = false)
    private UUID userId;

    @Column(name = "book_id", nullable = false)
    private UUID bookId;

    @Column(name = "chapter_id", nullable = false)
    private UUID chapterId;

    @Column(name = "position_seconds", nullable = false)
    private int positionSeconds;

    @Column(name = "duration_seconds", nullable = false)
    private int durationSeconds;

    @Column(nullable = false)
    private boolean completed;

    @Column(name = "last_played_at", nullable = false)
    private Instant lastPlayedAt;

    public PlaybackProgress() {
    }

    public PlaybackProgress(UUID userId, UUID bookId, UUID chapterId, int positionSeconds, int durationSeconds, boolean completed) {
        this.id = UUID.randomUUID();
        this.userId = userId;
        this.bookId = bookId;
        this.chapterId = chapterId;
        this.positionSeconds = positionSeconds;
        this.durationSeconds = durationSeconds;
        this.completed = completed;
        this.lastPlayedAt = Instant.now();
    }

    @PrePersist
    void prePersist() {
        if (this.id == null) {
            this.id = UUID.randomUUID();
        }
        if (this.lastPlayedAt == null) {
            this.lastPlayedAt = Instant.now();
        }
    }

    public UUID getId() { return id; }
    public UUID getUserId() { return userId; }
    public UUID getBookId() { return bookId; }
    public UUID getChapterId() { return chapterId; }
    public void setChapterId(UUID chapterId) { this.chapterId = chapterId; }
    public int getPositionSeconds() { return positionSeconds; }
    public void setPositionSeconds(int positionSeconds) { this.positionSeconds = positionSeconds; }
    public int getDurationSeconds() { return durationSeconds; }
    public void setDurationSeconds(int durationSeconds) { this.durationSeconds = durationSeconds; }
    public boolean isCompleted() { return completed; }
    public void setCompleted(boolean completed) { this.completed = completed; }
    public Instant getLastPlayedAt() { return lastPlayedAt; }
    public void setLastPlayedAt(Instant lastPlayedAt) { this.lastPlayedAt = lastPlayedAt; }
}
