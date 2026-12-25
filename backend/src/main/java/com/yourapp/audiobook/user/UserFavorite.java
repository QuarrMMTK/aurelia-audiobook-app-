package com.yourapp.audiobook.user;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Id;
import jakarta.persistence.IdClass;
import jakarta.persistence.Table;
import java.time.Instant;
import java.util.UUID;

@Entity
@Table(name = "user_favorites")
@IdClass(UserFavoriteId.class)
public class UserFavorite {

    @Id
    @Column(name = "user_id", nullable = false)
    private UUID userId;

    @Id
    @Column(name = "book_id", nullable = false)
    private UUID bookId;

    @Column(name = "created_at", nullable = false)
    private Instant createdAt;

    public UserFavorite() {
    }

    public UserFavorite(UUID userId, UUID bookId) {
        this.userId = userId;
        this.bookId = bookId;
        this.createdAt = Instant.now();
    }

    public UUID getUserId() { return userId; }
    public UUID getBookId() { return bookId; }
    public Instant getCreatedAt() { return createdAt; }
}
