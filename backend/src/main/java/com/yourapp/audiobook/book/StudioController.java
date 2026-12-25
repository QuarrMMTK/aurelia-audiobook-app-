package com.yourapp.audiobook.book;

import com.yourapp.audiobook.auth.UserPrincipal;
import com.yourapp.audiobook.common.ApiResponse;
import jakarta.validation.Valid;
import java.util.List;
import java.util.UUID;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PatchMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/v1/studio")
@PreAuthorize("hasAnyRole('UPLOADER', 'SUPER_ADMIN')")
public class StudioController {

    private final BookService bookService;

    public StudioController(BookService bookService) {
        this.bookService = bookService;
    }

    @GetMapping("/books")
    public ApiResponse<List<BookDtos.AudiobookSummaryResponse>> myBooks(
            @AuthenticationPrincipal UserPrincipal principal
    ) {
        return ApiResponse.ok(bookService.listStudioBooks(principal));
    }

    @PostMapping("/books")
    public ResponseEntity<ApiResponse<BookDtos.AudiobookDetailResponse>> createBook(
            @Valid @RequestBody BookDtos.CreateBookRequest request,
            @AuthenticationPrincipal UserPrincipal principal
    ) {
        return ResponseEntity.status(HttpStatus.CREATED)
                .body(ApiResponse.ok("Audiobook draft created", bookService.createBook(request, principal)));
    }

    @PutMapping("/books/{bookId}")
    public ApiResponse<BookDtos.AudiobookDetailResponse> updateBook(
            @PathVariable UUID bookId,
            @Valid @RequestBody BookDtos.UpdateBookRequest request,
            @AuthenticationPrincipal UserPrincipal principal
    ) {
        return ApiResponse.ok("Audiobook updated", bookService.updateBook(bookId, request, principal));
    }

    @PatchMapping("/books/{bookId}/release-status")
    public ApiResponse<BookDtos.AudiobookDetailResponse> updateReleaseStatus(
            @PathVariable UUID bookId,
            @Valid @RequestBody BookDtos.UpdateReleaseStatusRequest request,
            @AuthenticationPrincipal UserPrincipal principal
    ) {
        return ApiResponse.ok("Release status updated", bookService.updateReleaseStatus(bookId, request, principal));
    }

    @PostMapping("/books/{bookId}/chapters")
    public ResponseEntity<ApiResponse<BookDtos.ChapterUploadTicketResponse>> addChapter(
            @PathVariable UUID bookId,
            @Valid @RequestBody BookDtos.CreateChapterRequest request,
            @AuthenticationPrincipal UserPrincipal principal
    ) {
        return ResponseEntity.status(HttpStatus.CREATED)
                .body(ApiResponse.ok("Chapter created with upload URL", bookService.addChapter(bookId, request, principal)));
    }

    @PostMapping("/books/{bookId}/chapters/bulk")
    public ResponseEntity<ApiResponse<List<BookDtos.ChapterUploadTicketResponse>>> addChaptersBulk(
            @PathVariable UUID bookId,
            @Valid @RequestBody BookDtos.BulkChaptersRequest request,
            @AuthenticationPrincipal UserPrincipal principal
    ) {
        return ResponseEntity.status(HttpStatus.CREATED)
                .body(ApiResponse.ok("Bulk chapters created with upload URLs",
                        bookService.addChaptersBulk(bookId, request, principal)));
    }

    @DeleteMapping("/books/{bookId}/chapters/{chapterId}")
    public ApiResponse<Void> deleteChapter(
            @PathVariable UUID bookId,
            @PathVariable UUID chapterId,
            @AuthenticationPrincipal UserPrincipal principal
    ) {
        bookService.deleteChapter(bookId, chapterId, principal);
        return ApiResponse.okMessage("Chapter deleted");
    }

    @PostMapping("/books/{bookId}/submit")
    public ApiResponse<BookDtos.AudiobookDetailResponse> submit(
            @PathVariable UUID bookId,
            @AuthenticationPrincipal UserPrincipal principal
    ) {
        return ApiResponse.ok("Submitted for moderation review", bookService.submitForReview(bookId, principal));
    }
}
