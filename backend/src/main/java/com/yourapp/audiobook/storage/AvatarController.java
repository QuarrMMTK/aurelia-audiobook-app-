package com.yourapp.audiobook.storage;

import com.yourapp.audiobook.auth.UserPrincipal;
import com.yourapp.audiobook.common.ApiResponse;
import com.yourapp.audiobook.user.UserResponse;
import java.time.Duration;
import org.springframework.core.io.Resource;
import org.springframework.http.CacheControl;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.multipart.MultipartFile;

@RestController
@RequestMapping("/api/v1")
public class AvatarController {

    private final LocalAvatarStorageService avatarStorageService;

    public AvatarController(LocalAvatarStorageService avatarStorageService) {
        this.avatarStorageService = avatarStorageService;
    }

    @PostMapping(value = "/users/me/avatar", consumes = MediaType.MULTIPART_FORM_DATA_VALUE)
    public ApiResponse<UserResponse> uploadAvatar(
            @RequestParam("file") MultipartFile file,
            @AuthenticationPrincipal UserPrincipal actor
    ) {
        return ApiResponse.ok("Profile picture updated", avatarStorageService.storeUserAvatar(file, actor));
    }

    @DeleteMapping("/users/me/avatar")
    public ApiResponse<UserResponse> removeAvatar(@AuthenticationPrincipal UserPrincipal actor) {
        return ApiResponse.ok("Profile picture removed", avatarStorageService.removeUserAvatar(actor));
    }

    @GetMapping("/avatars/{filename:.+}")
    public ResponseEntity<Resource> serveAvatar(@PathVariable String filename) {
        LocalAvatarStorageService.AvatarResource avatar = avatarStorageService.loadAvatar(filename);
        return ResponseEntity.ok()
                .contentType(avatar.mediaType())
                .cacheControl(CacheControl.maxAge(Duration.ofDays(1)).cachePublic())
                .header("X-Content-Type-Options", "nosniff")
                .body(avatar.resource());
    }
}
