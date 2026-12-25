package com.yourapp.audiobook.subscription;

import com.yourapp.audiobook.audit.AuditService;
import com.yourapp.audiobook.auth.UserPrincipal;
import com.yourapp.audiobook.common.ApiException;
import com.yourapp.audiobook.common.SlugUtils;
import com.yourapp.audiobook.user.User;
import com.yourapp.audiobook.user.UserRepository;
import com.yourapp.audiobook.user.UserRole;
import java.time.Instant;
import java.time.temporal.ChronoUnit;
import java.util.Comparator;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.stream.Collectors;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
public class SubscriptionService {

    private final VipPackageRepository packageRepository;
    private final VipGrantRepository grantRepository;
    private final UserRepository userRepository;
    private final AuditService auditService;

    public SubscriptionService(
            VipPackageRepository packageRepository,
            VipGrantRepository grantRepository,
            UserRepository userRepository,
            AuditService auditService
    ) {
        this.packageRepository = packageRepository;
        this.grantRepository = grantRepository;
        this.userRepository = userRepository;
        this.auditService = auditService;
    }

    @Transactional(readOnly = true)
    public List<SubscriptionDtos.VipPackageResponse> listPackages() {
        return packageRepository.findByActiveTrueOrderByPriceCentsAsc()
                .stream()
                .map(SubscriptionDtos.VipPackageResponse::from)
                .toList();
    }

    @Transactional(readOnly = true)
    public SubscriptionDtos.MySubscriptionResponse mySubscription(UserPrincipal principal) {
        User user = userRepository.findById(principal.id())
                .orElseThrow(() -> ApiException.notFound("User not found"));
        List<SubscriptionDtos.VipGrantResponse> grants = mapGrants(
                grantRepository.findByUserIdOrderByCreatedAtDesc(user.getId())
        );
        return new SubscriptionDtos.MySubscriptionResponse(
                user.isVipActive(Instant.now()),
                user.getVipExpiresAt(),
                grants
        );
    }

    @Transactional(readOnly = true)
    public List<SubscriptionDtos.VipGrantResponse> listAllGrants() {
        return mapGrants(grantRepository.findAllByOrderByCreatedAtDesc());
    }

    @Transactional
    public SubscriptionDtos.VipGrantResponse grantVip(
            SubscriptionDtos.CreateVipGrantRequest request, UserPrincipal actor
    ) {
        User target = userRepository.findById(request.userId())
                .orElseThrow(() -> ApiException.notFound("User not found"));

        VipPackage pkg = null;
        int durationDays;
        long amountCents;
        String currency = "USD";
        if (request.packageId() != null) {
            pkg = packageRepository.findById(request.packageId())
                    .orElseThrow(() -> ApiException.notFound("VIP package not found"));
            durationDays = request.durationDays() != null ? request.durationDays() : pkg.getDurationDays();
            amountCents = request.amountCents() != null ? request.amountCents() : pkg.getPriceCents();
            currency = pkg.getCurrency();
        } else {
            if (request.durationDays() == null) {
                throw ApiException.badRequest("Specify either packageId or durationDays");
            }
            durationDays = request.durationDays();
            amountCents = request.amountCents() != null ? request.amountCents() : 0L;
        }

        Instant now = Instant.now();
        Instant startsAt = target.getVipExpiresAt() != null && target.getVipExpiresAt().isAfter(now)
                ? target.getVipExpiresAt()
                : now;
        Instant endsAt = startsAt.plus(durationDays, ChronoUnit.DAYS);

        VipGrant grant = new VipGrant(
                target.getId(),
                pkg != null ? pkg.getId() : null,
                actor.id(),
                startsAt,
                endsAt,
                amountCents,
                currency,
                "ADMIN_GRANT",
                SlugUtils.trimToNull(request.note())
        );
        grant = grantRepository.save(grant);

        if (target.getRole() == UserRole.USER) {
            target.setRole(UserRole.PREMIUM_USER);
        }
        target.setVipExpiresAt(endsAt);
        userRepository.save(target);

        auditService.record(actor, "VIP_GRANTED", "VIP_GRANT", grant.getId().toString(),
                "Granted " + durationDays + " days VIP to " + target.getEmail()
                        + (pkg != null ? " (" + pkg.getCode() + ")" : ""));

        return toResponse(grant, target.getEmail(), pkg != null ? pkg.getName() : "Custom Grant");
    }

    @Transactional
    public SubscriptionDtos.VipGrantResponse revokeGrant(UUID grantId, UserPrincipal actor) {
        VipGrant grant = grantRepository.findById(grantId)
                .orElseThrow(() -> ApiException.notFound("VIP grant not found"));
        if ("REVOKED".equals(grant.getStatus())) {
            throw ApiException.badRequest("VIP grant is already revoked");
        }
        grant.setStatus("REVOKED");
        grant = grantRepository.save(grant);

        User target = userRepository.findById(grant.getUserId())
                .orElseThrow(() -> ApiException.notFound("User not found"));
        Instant now = Instant.now();
        List<VipGrant> remaining = grantRepository
                .findByUserIdAndStatusAndEndsAtAfterOrderByEndsAtDesc(target.getId(), "ACTIVE", now);
        if (remaining.isEmpty()) {
            target.setVipExpiresAt(null);
            if (target.getRole() == UserRole.PREMIUM_USER) {
                target.setRole(UserRole.USER);
            }
        } else {
            target.setVipExpiresAt(remaining.getFirst().getEndsAt());
        }
        userRepository.save(target);

        auditService.record(actor, "VIP_REVOKED", "VIP_GRANT", grant.getId().toString(),
                "Revoked VIP grant for " + target.getEmail());

        String pkgName = grant.getPackageId() != null
                ? packageRepository.findById(grant.getPackageId()).map(VipPackage::getName).orElse("Package")
                : "Custom Grant";
        return toResponse(grant, target.getEmail(), pkgName);
    }

    @Transactional(readOnly = true)
    public SubscriptionDtos.RevenueReportResponse revenueReport() {
        Instant now = Instant.now();
        List<VipGrant> grants = grantRepository.findAll();
        Map<UUID, String> pkgNames = packageRepository.findAll().stream()
                .collect(Collectors.toMap(VipPackage::getId, VipPackage::getName));

        Map<String, long[]> grouped = new LinkedHashMap<>();
        long nonRevokedCount = 0;
        for (VipGrant grant : grants) {
            if ("REVOKED".equals(grant.getStatus())) {
                continue;
            }
            nonRevokedCount++;
            String label = grant.getPackageId() != null
                    ? pkgNames.getOrDefault(grant.getPackageId(), "Package")
                    : "Custom Grant";
            long[] acc = grouped.computeIfAbsent(label, k -> new long[2]);
            acc[0] += 1;
            acc[1] += grant.getAmountCents();
        }

        List<SubscriptionDtos.PackageRevenueBreakdown> breakdown = grouped.entrySet().stream()
                .map(e -> new SubscriptionDtos.PackageRevenueBreakdown(e.getKey(), e.getValue()[0], e.getValue()[1]))
                .sorted(Comparator.comparingLong(SubscriptionDtos.PackageRevenueBreakdown::revenueCents).reversed())
                .toList();

        return new SubscriptionDtos.RevenueReportResponse(
                grantRepository.sumTotalRevenueCents(),
                "USD",
                nonRevokedCount,
                grantRepository.countActiveGrants(now),
                userRepository.countActiveVipUsers(now),
                breakdown
        );
    }

    private List<SubscriptionDtos.VipGrantResponse> mapGrants(List<VipGrant> grants) {
        Map<UUID, String> emails = userRepository.findAllById(
                grants.stream().map(VipGrant::getUserId).collect(Collectors.toSet())
        ).stream().collect(Collectors.toMap(User::getId, User::getEmail));
        Map<UUID, String> pkgNames = packageRepository.findAll().stream()
                .collect(Collectors.toMap(VipPackage::getId, VipPackage::getName));
        return grants.stream()
                .map(g -> toResponse(
                        g,
                        emails.getOrDefault(g.getUserId(), "unknown"),
                        g.getPackageId() != null ? pkgNames.getOrDefault(g.getPackageId(), "Package") : "Custom Grant"
                ))
                .toList();
    }

    private SubscriptionDtos.VipGrantResponse toResponse(VipGrant grant, String email, String packageName) {
        String effectiveStatus = "ACTIVE".equals(grant.getStatus()) && grant.getEndsAt().isBefore(Instant.now())
                ? "EXPIRED"
                : grant.getStatus();
        return new SubscriptionDtos.VipGrantResponse(
                grant.getId(),
                grant.getUserId(),
                email,
                grant.getPackageId(),
                packageName,
                grant.getGrantedById(),
                grant.getStartsAt(),
                grant.getEndsAt(),
                grant.getAmountCents(),
                grant.getCurrency(),
                grant.getSource(),
                effectiveStatus,
                grant.getNote(),
                grant.getCreatedAt()
        );
    }
}
