package com.yourapp.audiobook.subscription;

import java.time.Instant;
import java.util.List;
import java.util.UUID;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

public interface VipGrantRepository extends JpaRepository<VipGrant, UUID> {

    List<VipGrant> findByUserIdOrderByCreatedAtDesc(UUID userId);

    List<VipGrant> findAllByOrderByCreatedAtDesc();

    List<VipGrant> findByUserIdAndStatusAndEndsAtAfterOrderByEndsAtDesc(UUID userId, String status, Instant now);

    @Query("SELECT COALESCE(SUM(g.amountCents), 0) FROM VipGrant g WHERE g.status <> 'REVOKED'")
    long sumTotalRevenueCents();

    @Query("SELECT COUNT(g) FROM VipGrant g WHERE g.status = 'ACTIVE' AND g.endsAt > :now")
    long countActiveGrants(@Param("now") Instant now);
}
