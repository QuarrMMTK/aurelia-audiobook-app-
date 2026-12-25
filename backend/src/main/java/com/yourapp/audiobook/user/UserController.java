package com.yourapp.audiobook.user;

import com.yourapp.audiobook.auth.UserPrincipal;
import com.yourapp.audiobook.book.BookDtos;
import com.yourapp.audiobook.common.ApiResponse;
import com.yourapp.audiobook.common.PageResponse;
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
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/v1/users")
public class UserController {

    private final UserService userService;

    public UserController(UserService userService) {
        this.userService = userService;
    }

    @PatchMapping("/me")
    public ApiResponse<UserResponse> updateProfile(
            @Valid @RequestBody UserRequests.UpdateProfileRequest request,
            @AuthenticationPrincipal UserPrincipal principal
    ) {
        return ApiResponse.ok("Profile updated", userService.updateProfile(request, principal));
    }

    @PutMapping("/me/password")
    public ApiResponse<Void> changePassword(
            @Valid @RequestBody UserRequests.ChangePasswordRequest request,
            @AuthenticationPrincipal UserPrincipal principal
    ) {
        userService.changePassword(request, principal);
        return ApiResponse.okMessage("Password updated");
    }

    @GetMapping("/me/favorites")
    public ApiResponse<List<BookDtos.AudiobookSummaryResponse>> favorites(
            @AuthenticationPrincipal UserPrincipal principal
    ) {
        return ApiResponse.ok(userService.listFavorites(principal));
    }

    @PostMapping("/me/favorites/{bookId}")
    public ApiResponse<Void> addFavorite(
            @PathVariable UUID bookId,
            @AuthenticationPrincipal UserPrincipal principal
    ) {
        userService.addFavorite(bookId, principal);
        return ApiResponse.okMessage("Added to favorites");
    }

    @DeleteMapping("/me/favorites/{bookId}")
    public ApiResponse<Void> removeFavorite(
            @PathVariable UUID bookId,
            @AuthenticationPrincipal UserPrincipal principal
    ) {
        userService.removeFavorite(bookId, principal);
        return ApiResponse.okMessage("Removed from favorites");
    }

    @GetMapping
    @PreAuthorize("hasAnyRole('MODERATOR', 'SUPER_ADMIN')")
    public ApiResponse<PageResponse<UserResponse>> listUsers(
            @RequestParam(required = false) UserRole role,
            @RequestParam(required = false) UserStatus status,
            @RequestParam(required = false) String q,
            @RequestParam(defaultValue = "0") int page,
            @RequestParam(defaultValue = "25") int size
    ) {
        return ApiResponse.ok(userService.listUsers(role, status, q, page, size));
    }

    @GetMapping("/{userId}")
    @PreAuthorize("hasAnyRole('MODERATOR', 'SUPER_ADMIN')")
    public ApiResponse<UserResponse> getUser(@PathVariable UUID userId) {
        return ApiResponse.ok(userService.getById(userId));
    }

    @PostMapping("/{userId}/suspend")
    @PreAuthorize("hasAnyRole('MODERATOR', 'SUPER_ADMIN')")
    public ApiResponse<UserResponse> suspend(
            @PathVariable UUID userId,
            @Valid @RequestBody UserRequests.SuspendUserRequest request,
            @AuthenticationPrincipal UserPrincipal actor
    ) {
        return ApiResponse.ok("User suspended", userService.suspendUser(userId, request, actor));
    }

    @PostMapping("/{userId}/ban")
    @PreAuthorize("hasAnyRole('MODERATOR', 'SUPER_ADMIN')")
    public ApiResponse<UserResponse> ban(
            @PathVariable UUID userId,
            @Valid @RequestBody UserRequests.BanUserRequest request,
            @AuthenticationPrincipal UserPrincipal actor
    ) {
        return ApiResponse.ok("User banned", userService.banUser(userId, request, actor));
    }

    @PostMapping("/{userId}/release")
    @PreAuthorize("hasAnyRole('MODERATOR', 'SUPER_ADMIN')")
    public ApiResponse<UserResponse> release(
            @PathVariable UUID userId,
            @Valid @RequestBody(required = false) UserRequests.ReleaseUserRequest request,
            @AuthenticationPrincipal UserPrincipal actor
    ) {
        return ApiResponse.ok("User released", userService.releaseUser(userId, request, actor));
    }

    @PostMapping("/moderators")
    @PreAuthorize("hasRole('SUPER_ADMIN')")
    public ResponseEntity<ApiResponse<UserResponse>> createModerator(
            @Valid @RequestBody UserRequests.CreateModeratorRequest request,
            @AuthenticationPrincipal UserPrincipal actor
    ) {
        return ResponseEntity.status(HttpStatus.CREATED)
                .body(ApiResponse.ok("Moderator created", userService.createModerator(request, actor)));
    }

    @PatchMapping("/{userId}/role")
    @PreAuthorize("hasRole('SUPER_ADMIN')")
    public ApiResponse<UserResponse> updateRole(
            @PathVariable UUID userId,
            @Valid @RequestBody UserRequests.UpdateUserRoleRequest request,
            @AuthenticationPrincipal UserPrincipal actor
    ) {
        return ApiResponse.ok("User role updated", userService.updateRole(userId, request, actor));
    }
}
