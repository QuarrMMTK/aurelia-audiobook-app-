package com.yourapp.audiobook.playback;

import java.util.List;
import java.util.Optional;
import java.util.UUID;
import org.springframework.data.jpa.repository.JpaRepository;

public interface PlaybackProgressRepository extends JpaRepository<PlaybackProgress, UUID> {

    Optional<PlaybackProgress> findByUserIdAndBookId(UUID userId, UUID bookId);

    List<PlaybackProgress> findTop10ByUserIdAndCompletedFalseOrderByLastPlayedAtDesc(UUID userId);

    List<PlaybackProgress> findByUserIdOrderByLastPlayedAtDesc(UUID userId);
}
