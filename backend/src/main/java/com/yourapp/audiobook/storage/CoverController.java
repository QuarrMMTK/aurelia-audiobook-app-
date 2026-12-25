package com.yourapp.audiobook.storage;

import com.yourapp.audiobook.auth.UserPrincipal;
import com.yourapp.audiobook.book.BookDtos;
import com.yourapp.audiobook.common.ApiResponse;
import java.time.Duration;
import java.util.UUID;
import org.springframework.core.io.Resource;
import org.springframework.http.CacheControl;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.multipart.MultipartFile;

@RestController
@RequestMapping("/api/v1")
public class CoverController {

    private final LocalCoverStorageService coverStorageService;

    public CoverController(LocalCoverStorageService coverStorageService) {
        this.coverStorageService = coverStorageService;
    }

    @PostMapping(value = "/storage/books/{bookId}/cover", consumes = MediaType.MULTIPART_FORM_DATA_VALUE)
    @PreAuthorize("hasAnyRole('UPLOADER', 'SUPER_ADMIN')")
    public ApiResponse<BookDtos.AudiobookDetailResponse> uploadCover(
            @PathVariable UUID bookId,
            @RequestParam("file") MultipartFile file,
            @AuthenticationPrincipal UserPrincipal actor
    ) {
        return ApiResponse.ok("Book cover saved locally", coverStorageService.storeBookCover(bookId, file, actor));
    }

    @GetMapping("/covers/{filename:.+}")
    public ResponseEntity<Resource> serveCover(@PathVariable String filename) {
        LocalCoverStorageService.CoverResource cover = coverStorageService.loadCover(filename);
        return ResponseEntity.ok()
                .contentType(cover.mediaType())
                .cacheControl(CacheControl.maxAge(Duration.ofDays(1)).cachePublic())
                .header("X-Content-Type-Options", "nosniff")
                .body(cover.resource());
    }
}
