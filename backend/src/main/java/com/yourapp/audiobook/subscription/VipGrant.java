package com.yourapp.audiobook.subscription;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Id;
import jakarta.persistence.PrePersist;
import jakarta.persistence.Table;
import java.time.Instant;
import java.util.UUID;

@Entity
@Table(name = "vip_grants")
public class VipGrant {

    @Id
    private UUID id;

    @Column(name = "user_id", nullable = false)
    private UUID userId;

    @Column(name = "package_id")
    private UUID packageId;

    @Column(name = "granted_by_id")
    private UUID grantedById;

    @Column(name = "starts_at", nullable = false)
    private Instant startsAt;

    @Column(name = "ends_at", nullable = false)
    private Instant endsAt;

    @Column(name = "amount_cents", nullable = false)
    private long amountCents;

    @Column(nullable = false, length = 8)
    private String currency = "USD";

    @Column(nullable = false, length = 32)
    private String source;

    @Column(nullable = false, length = 32)
    private String status = "ACTIVE";

    @Column(length = 500)
    private String note;

    @Column(name = "created_at", nullable = false, updatable = false)
    private Instant createdAt;

    public VipGrant() {
    }

    public VipGrant(
            UUID userId,
            UUID packageId,
            UUID grantedById,
            Instant startsAt,
            Instant endsAt,
            long amountCents,
            String currency,
            String source,
            String note
    ) {
        this.id = UUID.randomUUID();
        this.userId = userId;
        this.packageId = packageId;
        this.grantedById = grantedById;
        this.startsAt = startsAt;
        this.endsAt = endsAt;
        this.amountCents = amountCents;
        this.currency = currency;
        this.source = source;
        this.status = "ACTIVE";
        this.note = note;
        this.createdAt = Instant.now();
    }

    @PrePersist
    void prePersist() {
        if (this.id == null) {
            this.id = UUID.randomUUID();
        }
        if (this.createdAt == null) {
            this.createdAt = Instant.now();
        }
    }

    public UUID getId() { return id; }
    public UUID getUserId() { return userId; }
    public UUID getPackageId() { return packageId; }
    public UUID getGrantedById() { return grantedById; }
    public Instant getStartsAt() { return startsAt; }
    public Instant getEndsAt() { return endsAt; }
    public long getAmountCents() { return amountCents; }
    public String getCurrency() { return currency; }
    public String getSource() { return source; }
    public String getStatus() { return status; }
    public void setStatus(String status) { this.status = status; }
    public String getNote() { return note; }
    public Instant getCreatedAt() { return createdAt; }
}
