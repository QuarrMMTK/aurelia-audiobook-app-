package com.yourapp.audiobook.user;

import java.time.Instant;
import java.util.Optional;
import java.util.UUID;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

public interface UserRepository extends JpaRepository<User, UUID> {

    Optional<User> findByEmailIgnoreCase(String email);

    boolean existsByEmailIgnoreCase(String email);

    @Query("""
            SELECT u FROM User u
            WHERE (:role IS NULL OR u.role = :role)
              AND (:status IS NULL OR u.status = :status)
              AND (:q IS NULL OR LOWER(u.email) LIKE LOWER(CONCAT('%', :q, '%'))
                   OR LOWER(u.displayName) LIKE LOWER(CONCAT('%', :q, '%')))
            ORDER BY u.createdAt DESC
            """)
    Page<User> search(
            @Param("role") UserRole role,
            @Param("status") UserStatus status,
            @Param("q") String q,
            Pageable pageable
    );

    @Query("""
            SELECT COUNT(u) FROM User u
            WHERE (u.role = com.yourapp.audiobook.user.UserRole.PREMIUM_USER AND (u.vipExpiresAt IS NULL OR u.vipExpiresAt > :now))
               OR (u.vipExpiresAt IS NOT NULL AND u.vipExpiresAt > :now)
            """)
    long countActiveVipUsers(@Param("now") Instant now);
}
