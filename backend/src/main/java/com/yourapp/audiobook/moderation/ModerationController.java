package com.yourapp.audiobook.moderation;

import com.yourapp.audiobook.auth.UserPrincipal;
import com.yourapp.audiobook.book.BookDtos;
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
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/v1/moderation")
public class ModerationController {

    private final ModerationService moderationService;

    public ModerationController(ModerationService moderationService) {
        this.moderationService = moderationService;
    }

    @GetMapping("/queue")
    @PreAuthorize("hasAnyRole('MODERATOR', 'SUPER_ADMIN')")
    public ApiResponse<List<BookDtos.AudiobookSummaryResponse>> queue() {
        return ApiResponse.ok(moderationService.reviewQueue());
    }

    @PostMapping("/books/{bookId}/approve")
    @PreAuthorize("hasAnyRole('MODERATOR', 'SUPER_ADMIN')")
    public ApiResponse<BookDtos.AudiobookSummaryResponse> approve(
            @PathVariable UUID bookId,
            @Valid @RequestBody(required = false) ModerationDtos.ApproveBookRequest request,
            @AuthenticationPrincipal UserPrincipal actor
    ) {
        return ApiResponse.ok("Audiobook approved and published", moderationService.approveBook(bookId, request, actor));
    }

    @PostMapping("/books/{bookId}/reject")
    @PreAuthorize("hasAnyRole('MODERATOR', 'SUPER_ADMIN')")
    public ApiResponse<BookDtos.AudiobookSummaryResponse> reject(
            @PathVariable UUID bookId,
            @Valid @RequestBody ModerationDtos.RejectBookRequest request,
            @AuthenticationPrincipal UserPrincipal actor
    ) {
        return ApiResponse.ok("Audiobook rejected", moderationService.rejectBook(bookId, request, actor));
    }

    @PostMapping("/reports")
    public ResponseEntity<ApiResponse<ModerationDtos.ContentReportResponse>> createReport(
            @Valid @RequestBody ModerationDtos.CreateReportRequest request,
            @AuthenticationPrincipal UserPrincipal reporter
    ) {
        return ResponseEntity.status(HttpStatus.CREATED)
                .body(ApiResponse.ok("Report submitted", moderationService.createReport(request, reporter)));
    }

    @GetMapping("/reports")
    @PreAuthorize("hasAnyRole('MODERATOR', 'SUPER_ADMIN')")
    public ApiResponse<List<ModerationDtos.ContentReportResponse>> listReports(
            @RequestParam(required = false) String status
    ) {
        return ApiResponse.ok(moderationService.listReports(status));
    }

    @PostMapping("/reports/{reportId}/resolve")
    @PreAuthorize("hasAnyRole('MODERATOR', 'SUPER_ADMIN')")
    public ApiResponse<ModerationDtos.ContentReportResponse> resolveReport(
            @PathVariable UUID reportId,
            @Valid @RequestBody ModerationDtos.ResolveReportRequest request,
            @AuthenticationPrincipal UserPrincipal actor
    ) {
        return ApiResponse.ok("Report updated", moderationService.resolveReport(reportId, request, actor));
    }
}
