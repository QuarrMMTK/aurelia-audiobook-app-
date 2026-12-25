package com.yourapp.audiobook.book;

import com.yourapp.audiobook.auth.UserPrincipal;
import com.yourapp.audiobook.common.ApiResponse;
import com.yourapp.audiobook.common.PageResponse;
import com.yourapp.audiobook.storage.StorageDtos;
import java.util.List;
import java.util.UUID;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/v1")
public class BookController {

    private final BookService bookService;

    public BookController(BookService bookService) {
        this.bookService = bookService;
    }

    @GetMapping("/books")
    public ApiResponse<PageResponse<BookDtos.AudiobookSummaryResponse>> listPublished(
            @RequestParam(required = false) String category,
            @RequestParam(required = false) Boolean vipOnly,
            @RequestParam(required = false) ReleaseStatus releaseStatus,
            @RequestParam(required = false) String q,
            @RequestParam(defaultValue = "0") int page,
            @RequestParam(defaultValue = "20") int size
    ) {
        return ApiResponse.ok(bookService.listPublished(category, vipOnly, releaseStatus, q, page, size));
    }

    @GetMapping("/books/new-releases")
    public ApiResponse<List<BookDtos.AudiobookSummaryResponse>> newReleases() {
        return ApiResponse.ok(bookService.newReleases());
    }

    @GetMapping("/books/vip-picks")
    public ApiResponse<List<BookDtos.AudiobookSummaryResponse>> vipPicks() {
        return ApiResponse.ok(bookService.vipPicks());
    }

    @GetMapping("/books/{bookId}")
    public ApiResponse<BookDtos.AudiobookDetailResponse> detail(
            @PathVariable UUID bookId,
            @AuthenticationPrincipal UserPrincipal principal
    ) {
        return ApiResponse.ok(bookService.getBookDetail(bookId, principal));
    }

    @GetMapping("/chapters/{chapterId}/stream")
    public ApiResponse<StorageDtos.StreamUrlResponse> streamChapter(
            @PathVariable UUID chapterId,
            @AuthenticationPrincipal UserPrincipal principal
    ) {
        return ApiResponse.ok(bookService.getChapterStreamUrl(chapterId, principal));
    }
}
