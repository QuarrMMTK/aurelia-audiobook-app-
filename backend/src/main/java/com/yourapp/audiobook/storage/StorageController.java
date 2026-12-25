package com.yourapp.audiobook.storage;

import com.yourapp.audiobook.common.ApiResponse;
import jakarta.validation.Valid;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/v1/storage")
public class StorageController {

    private final R2StorageService storageService;

    public StorageController(R2StorageService storageService) {
        this.storageService = storageService;
    }

    @PostMapping("/presign-upload")
    @PreAuthorize("hasAnyRole('UPLOADER', 'SUPER_ADMIN')")
    public ApiResponse<StorageDtos.PresignUploadResponse> presignUpload(
            @Valid @RequestBody StorageDtos.PresignUploadRequest request
    ) {
        StorageDtos.PresignUploadResponse result = storageService.createPresignedUpload(
                request.bookId(),
                request.kind(),
                request.filename(),
                request.contentType()
        );
        return ApiResponse.ok(result);
    }

    @GetMapping("/status")
    @PreAuthorize("hasAnyRole('UPLOADER', 'MODERATOR', 'SUPER_ADMIN')")
    public ApiResponse<StorageDtos.StorageStatusResponse> status() {
        return ApiResponse.ok(storageService.status());
    }
}
