package com.yourapp.audiobook.book;

import java.util.List;
import java.util.Optional;
import java.util.UUID;
import org.springframework.data.jpa.repository.JpaRepository;

public interface ChapterRepository extends JpaRepository<Chapter, UUID> {

    List<Chapter> findByBookIdOrderByChapterNumberAsc(UUID bookId);

    Optional<Chapter> findByIdAndBookId(UUID id, UUID bookId);

    boolean existsByBookIdAndChapterNumber(UUID bookId, int chapterNumber);

    long countByBookId(UUID bookId);
}
