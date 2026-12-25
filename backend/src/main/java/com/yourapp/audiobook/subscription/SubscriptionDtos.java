package com.yourapp.audiobook.subscription;

import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;
import java.time.Instant;
import java.util.List;
import java.util.UUID;

public final class SubscriptionDtos {

    private SubscriptionDtos() {
    }

    public record VipPackageResponse(
            UUID id,
            String code,
            String name,
            String description,
            int durationDays,
            long priceCents,
            String currency,
            boolean active
    ) {
        public static VipPackageResponse from(VipPackage pkg) {
            return new VipPackageResponse(
                    pkg.getId(), pkg.getCode(), pkg.getName(), pkg.getDescription(),
                    pkg.getDurationDays(), pkg.getPriceCents(), pkg.getCurrency(), pkg.isActive()
            );
        }
    }

    public record VipGrantResponse(
            UUID id,
            UUID userId,
            String userEmail,
            UUID packageId,
            String packageName,
            UUID grantedById,
            Instant startsAt,
            Instant endsAt,
            long amountCents,
            String currency,
            String source,
            String status,
            String note,
            Instant createdAt
    ) {
    }

    public record CreateVipGrantRequest(
            @NotNull UUID userId,
            UUID packageId,
            @Min(1) @Max(3650) Integer durationDays,
            @Min(0) Long amountCents,
            @Size(max = 500) String note
    ) {
    }

    public record MySubscriptionResponse(
            boolean vipActive,
            Instant vipExpiresAt,
            List<VipGrantResponse> grants
    ) {
    }

    public record PackageRevenueBreakdown(
            String packageName,
            long grantCount,
            long revenueCents
    ) {
    }

    public record RevenueReportResponse(
            long totalRevenueCents,
            String currency,
            long totalGrants,
            long activeGrants,
            long activeVipUsers,
            List<PackageRevenueBreakdown> byPackage
    ) {
    }
}
