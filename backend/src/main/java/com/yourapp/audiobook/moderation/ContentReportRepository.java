package com.yourapp.audiobook.moderation;

import java.util.List;
import java.util.UUID;
import org.springframework.data.jpa.repository.JpaRepository;

public interface ContentReportRepository extends JpaRepository<ContentReport, UUID> {

    List<ContentReport> findByStatusOrderByCreatedAtDesc(String status);

    List<ContentReport> findAllByOrderByCreatedAtDesc();
}
