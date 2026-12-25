package com.yourapp.audiobook.user;

import java.io.Serializable;
import java.util.Objects;
import java.util.UUID;

public class UserFavoriteId implements Serializable {

    private UUID userId;
    private UUID bookId;

    public UserFavoriteId() {
    }

    public UserFavoriteId(UUID userId, UUID bookId) {
        this.userId = userId;
        this.bookId = bookId;
    }

    public UUID getUserId() { return userId; }
    public UUID getBookId() { return bookId; }

    @Override
    public boolean equals(Object o) {
        if (this == o) return true;
        if (!(o instanceof UserFavoriteId that)) return false;
        return Objects.equals(userId, that.userId) && Objects.equals(bookId, that.bookId);
    }

    @Override
    public int hashCode() {
        return Objects.hash(userId, bookId);
    }
}
