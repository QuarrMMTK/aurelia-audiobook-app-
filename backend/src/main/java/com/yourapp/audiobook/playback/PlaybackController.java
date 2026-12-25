package com.yourapp.audiobook.playback;

import com.yourapp.audiobook.auth.UserPrincipal;
import com.yourapp.audiobook.common.ApiResponse;
import jakarta.validation.Valid;
import java.util.List;
import java.util.UUID;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/v1/playback")
public class PlaybackController {

    private final PlaybackService playbackService;

    public PlaybackController(PlaybackService playbackService) {
        this.playbackService = playbackService;
    }

    @PutMapping("/progress")
    public ApiResponse<PlaybackDtos.PlaybackProgressResponse> syncProgress(
            @Valid @RequestBody PlaybackDtos.SyncProgressRequest request,
            @AuthenticationPrincipal UserPrincipal principal
    ) {
        return ApiResponse.ok(playbackService.syncProgress(request, principal));
    }

    @GetMapping("/progress/continue-listening")
    public ApiResponse<List<PlaybackDtos.PlaybackProgressResponse>> continueListening(
            @AuthenticationPrincipal UserPrincipal principal
    ) {
        return ApiResponse.ok(playbackService.continueListening(principal));
    }

    @GetMapping("/progress/history")
    public ApiResponse<List<PlaybackDtos.PlaybackProgressResponse>> history(
            @AuthenticationPrincipal UserPrincipal principal
    ) {
        return ApiResponse.ok(playbackService.history(principal));
    }

    @GetMapping("/progress/books/{bookId}")
    public ApiResponse<PlaybackDtos.PlaybackProgressResponse> bookProgress(
            @PathVariable UUID bookId,
            @AuthenticationPrincipal UserPrincipal principal
    ) {
        return ApiResponse.ok(playbackService.getBookProgress(bookId, principal).orElse(null));
    }
}
