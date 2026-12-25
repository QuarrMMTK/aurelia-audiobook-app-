package com.yourapp.audiobook.book;

import java.util.List;
import java.util.UUID;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

public interface AudiobookRepository extends JpaRepository<Audiobook, UUID> {

    @Query("""
            SELECT b FROM Audiobook b
            WHERE b.status = com.yourapp.audiobook.book.BookStatus.PUBLISHED
              AND (:category IS NULL OR LOWER(b.category) = LOWER(:category))
              AND (:vipOnly IS NULL OR b.vipOnly = :vipOnly)
              AND (:releaseStatus IS NULL OR b.releaseStatus = :releaseStatus)
              AND (:q IS NULL OR LOWER(b.title) LIKE LOWER(CONCAT('%', :q, '%'))
                   OR LOWER(b.author) LIKE LOWER(CONCAT('%', :q, '%')))
            ORDER BY b.publishedAt DESC, b.createdAt DESC
            """)
    Page<Audiobook> searchPublished(
            @Param("category") String category,
            @Param("vipOnly") Boolean vipOnly,
            @Param("releaseStatus") ReleaseStatus releaseStatus,
            @Param("q") String q,
            Pageable pageable
    );

    List<Audiobook> findTop10ByStatusOrderByPublishedAtDescCreatedAtDesc(BookStatus status);

    List<Audiobook> findTop10ByStatusAndVipOnlyTrueOrderByPublishedAtDescCreatedAtDesc(BookStatus status);

    List<Audiobook> findByUploaderIdOrderByUpdatedAtDesc(UUID uploaderId);

    List<Audiobook> findAllByOrderByUpdatedAtDesc();

    List<Audiobook> findByStatusOrderByUpdatedAtAsc(BookStatus status);

    List<Audiobook> findBySeriesIdOrderBySeriesOrderAscCreatedAtAsc(UUID seriesId);

    List<Audiobook> findBySeriesIdAndStatusOrderBySeriesOrderAscCreatedAtAsc(UUID seriesId, BookStatus status);

    long countBySeriesIdAndStatus(UUID seriesId, BookStatus status);

    long countBySeriesId(UUID seriesId);

    boolean existsBySeriesIdAndSeriesOrder(UUID seriesId, Integer seriesOrder);

    boolean existsBySeriesIdAndSeriesOrderAndIdNot(UUID seriesId, Integer seriesOrder, UUID id);
}
