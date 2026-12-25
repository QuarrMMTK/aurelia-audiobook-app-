package com.yourapp.audiobook.book;

import java.util.List;
import java.util.UUID;
import org.springframework.data.jpa.repository.JpaRepository;

public interface BookSeriesRepository extends JpaRepository<BookSeries, UUID> {

    List<BookSeries> findByUploaderIdOrderByCreatedAtDesc(UUID uploaderId);

    List<BookSeries> findAllByOrderByCreatedAtDesc();
}
