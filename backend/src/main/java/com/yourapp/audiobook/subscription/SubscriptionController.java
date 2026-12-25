package com.yourapp.audiobook.subscription;

import com.yourapp.audiobook.auth.UserPrincipal;
import com.yourapp.audiobook.common.ApiResponse;
import jakarta.validation.Valid;
import java.util.List;
import java.util.UUID;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/v1/subscriptions")
public class SubscriptionController {

    private final SubscriptionService subscriptionService;

    public SubscriptionController(SubscriptionService subscriptionService) {
        this.subscriptionService = subscriptionService;
    }

    @GetMapping("/packages")
    public ApiResponse<List<SubscriptionDtos.VipPackageResponse>> packages() {
        return ApiResponse.ok(subscriptionService.listPackages());
    }

    @GetMapping("/me")
    public ApiResponse<SubscriptionDtos.MySubscriptionResponse> mySubscription(
            @AuthenticationPrincipal UserPrincipal principal
    ) {
        return ApiResponse.ok(subscriptionService.mySubscription(principal));
    }

    @GetMapping("/grants")
    @PreAuthorize("hasRole('SUPER_ADMIN')")
    public ApiResponse<List<SubscriptionDtos.VipGrantResponse>> allGrants() {
        return ApiResponse.ok(subscriptionService.listAllGrants());
    }

    @PostMapping("/grants")
    @PreAuthorize("hasRole('SUPER_ADMIN')")
    public ResponseEntity<ApiResponse<SubscriptionDtos.VipGrantResponse>> createGrant(
            @Valid @RequestBody SubscriptionDtos.CreateVipGrantRequest request,
            @AuthenticationPrincipal UserPrincipal actor
    ) {
        return ResponseEntity.status(HttpStatus.CREATED)
                .body(ApiResponse.ok("VIP granted", subscriptionService.grantVip(request, actor)));
    }

    @PostMapping("/grants/{grantId}/revoke")
    @PreAuthorize("hasRole('SUPER_ADMIN')")
    public ApiResponse<SubscriptionDtos.VipGrantResponse> revokeGrant(
            @PathVariable UUID grantId,
            @AuthenticationPrincipal UserPrincipal actor
    ) {
        return ApiResponse.ok("VIP grant revoked", subscriptionService.revokeGrant(grantId, actor));
    }

    @GetMapping("/reports/revenue")
    @PreAuthorize("hasRole('SUPER_ADMIN')")
    public ApiResponse<SubscriptionDtos.RevenueReportResponse> revenueReport() {
        return ApiResponse.ok(subscriptionService.revenueReport());
    }
}
