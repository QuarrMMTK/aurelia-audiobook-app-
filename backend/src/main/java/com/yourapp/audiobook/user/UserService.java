package com.yourapp.audiobook.user;

import com.yourapp.audiobook.audit.AuditService;
import com.yourapp.audiobook.auth.UserPrincipal;
import com.yourapp.audiobook.book.Audiobook;
import com.yourapp.audiobook.book.AudiobookRepository;
import com.yourapp.audiobook.book.BookDtos;
import com.yourapp.audiobook.book.BookService;
import com.yourapp.audiobook.book.BookStatus;
import com.yourapp.audiobook.common.ApiException;
import com.yourapp.audiobook.common.PageResponse;
import com.yourapp.audiobook.common.SlugUtils;
import java.time.Instant;
import java.time.temporal.ChronoUnit;
import java.util.List;
import java.util.UUID;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
public class UserService {

    private final UserRepository userRepository;
    private final UserFavoriteRepository favoriteRepository;
    private final AudiobookRepository audiobookRepository;
    private final BookService bookService;
    private final PasswordEncoder passwordEncoder;
    private final AuditService auditService;

    public UserService(
            UserRepository userRepository,
            UserFavoriteRepository favoriteRepository,
            AudiobookRepository audiobookRepository,
            BookService bookService,
            PasswordEncoder passwordEncoder,
            AuditService auditService
    ) {
        this.userRepository = userRepository;
        this.favoriteRepository = favoriteRepository;
        this.audiobookRepository = audiobookRepository;
        this.bookService = bookService;
        this.passwordEncoder = passwordEncoder;
        this.auditService = auditService;
    }

    @Transactional(readOnly = true)
    public PageResponse<UserResponse> listUsers(UserRole role, UserStatus status, String q, int page, int size) {
        int safePage = Math.max(page, 0);
        int safeSize = Math.min(Math.max(size, 1), 100);
        Page<UserResponse> result = userRepository.search(
                role, status, SlugUtils.trimToNull(q), PageRequest.of(safePage, safeSize)
        ).map(UserResponse::from);
        return PageResponse.from(result);
    }

    @Transactional(readOnly = true)
    public UserResponse getById(UUID id) {
        return UserResponse.from(requireUser(id));
    }

    @Transactional
    public UserResponse suspendUser(UUID userId, UserRequests.SuspendUserRequest request, UserPrincipal actor) {
        User target = requireUser(userId);
        guardModerationTarget(target, actor);
        target.setStatus(UserStatus.SUSPENDED);
        target.setSuspendedUntil(Instant.now().plus(request.durationHours(), ChronoUnit.HOURS));
        target.setModerationNote(request.reason().trim());
        target = userRepository.save(target);
        auditService.record(actor, "USER_SUSPENDED", "USER", target.getId().toString(),
                "Suspended " + target.getEmail() + " for " + request.durationHours() + "h: " + request.reason());
        return UserResponse.from(target);
    }

    @Transactional
    public UserResponse banUser(UUID userId, UserRequests.BanUserRequest request, UserPrincipal actor) {
        User target = requireUser(userId);
        guardModerationTarget(target, actor);
        target.setStatus(UserStatus.BANNED);
        target.setSuspendedUntil(null);
        target.setModerationNote(request.reason().trim());
        target = userRepository.save(target);
        auditService.record(actor, "USER_BANNED", "USER", target.getId().toString(),
                "Banned " + target.getEmail() + ": " + request.reason());
        return UserResponse.from(target);
    }

    @Transactional
    public UserResponse releaseUser(UUID userId, UserRequests.ReleaseUserRequest request, UserPrincipal actor) {
        User target = requireUser(userId);
        guardModerationTarget(target, actor);
        target.setStatus(UserStatus.ACTIVE);
        target.setSuspendedUntil(null);
        target.setModerationNote(SlugUtils.trimToNull(request != null ? request.reason() : null));
        target = userRepository.save(target);
        auditService.record(actor, "USER_RELEASED", "USER", target.getId().toString(),
                "Released " + target.getEmail() + " back to ACTIVE");
        return UserResponse.from(target);
    }

    @Transactional
    public UserResponse createModerator(UserRequests.CreateModeratorRequest request, UserPrincipal actor) {
        String email = SlugUtils.normalizeEmail(request.email());
        if (userRepository.existsByEmailIgnoreCase(email)) {
            throw ApiException.conflict("An account with this email already exists");
        }
        User moderator = new User(
                email,
                passwordEncoder.encode(request.password()),
                request.displayName().trim(),
                UserRole.MODERATOR
        );
        moderator = userRepository.save(moderator);
        auditService.record(actor, "MODERATOR_CREATED", "USER", moderator.getId().toString(),
                "Created moderator account: " + moderator.getEmail());
        return UserResponse.from(moderator);
    }

    @Transactional
    public UserResponse updateRole(UUID userId, UserRequests.UpdateUserRoleRequest request, UserPrincipal actor) {
        User target = requireUser(userId);
        if (target.getId().equals(actor.id()) && request.role() != UserRole.SUPER_ADMIN) {
            throw ApiException.badRequest("You cannot remove your own SUPER_ADMIN role");
        }
        UserRole previous = target.getRole();
        target.setRole(request.role());
        target = userRepository.save(target);
        auditService.record(actor, "USER_ROLE_CHANGED", "USER", target.getId().toString(),
                "Changed role for " + target.getEmail() + " from " + previous + " to " + request.role());
        return UserResponse.from(target);
    }

    @Transactional
    public UserResponse updateProfile(UserRequests.UpdateProfileRequest request, UserPrincipal actor) {
        User user = requireUser(actor.id());
        user.setDisplayName(request.displayName().trim());
        user = userRepository.save(user);
        auditService.record(actor, "USER_PROFILE_UPDATED", "USER", user.getId().toString(),
                "Updated display name to: " + user.getDisplayName());
        return UserResponse.from(user);
    }

    @Transactional
    public void changePassword(UserRequests.ChangePasswordRequest request, UserPrincipal actor) {
        User user = requireUser(actor.id());
        if (!passwordEncoder.matches(request.currentPassword(), user.getPasswordHash())) {
            throw ApiException.badRequest("Current password is incorrect");
        }
        if (passwordEncoder.matches(request.newPassword(), user.getPasswordHash())) {
            throw ApiException.badRequest("New password must be different from your current password");
        }
        user.setPasswordHash(passwordEncoder.encode(request.newPassword()));
        userRepository.save(user);
        auditService.record(actor, "USER_PASSWORD_CHANGED", "USER", user.getId().toString(),
                "Changed account password");
    }

    @Transactional(readOnly = true)
    public List<BookDtos.AudiobookSummaryResponse> listFavorites(UserPrincipal principal) {
        return favoriteRepository.findByUserIdOrderByCreatedAtDesc(principal.id())
                .stream()
                .map(fav -> audiobookRepository.findById(fav.getBookId()).orElse(null))
                .filter(book -> book != null && book.getStatus() == BookStatus.PUBLISHED)
                .map(bookService::toSummary)
                .toList();
    }

    @Transactional
    public void addFavorite(UUID bookId, UserPrincipal principal) {
        Audiobook book = audiobookRepository.findById(bookId)
                .orElseThrow(() -> ApiException.notFound("Audiobook not found"));
        if (book.getStatus() != BookStatus.PUBLISHED) {
            throw ApiException.badRequest("Only published audiobooks can be favorited");
        }
        if (!favoriteRepository.existsByUserIdAndBookId(principal.id(), bookId)) {
            favoriteRepository.save(new UserFavorite(principal.id(), bookId));
        }
    }

    @Transactional
    public void removeFavorite(UUID bookId, UserPrincipal principal) {
        favoriteRepository.deleteByUserIdAndBookId(principal.id(), bookId);
    }

    private User requireUser(UUID userId) {
        return userRepository.findById(userId)
                .orElseThrow(() -> ApiException.notFound("User not found"));
    }

    private void guardModerationTarget(User target, UserPrincipal actor) {
        if (target.getId().equals(actor.id())) {
            throw ApiException.badRequest("You cannot moderate your own account");
        }
        if (target.getRole() == UserRole.SUPER_ADMIN) {
            throw ApiException.forbidden("SUPER_ADMIN accounts cannot be moderated");
        }
        if (target.getRole() == UserRole.MODERATOR && actor.role() != UserRole.SUPER_ADMIN) {
            throw ApiException.forbidden("Only SUPER_ADMIN can moderate MODERATOR accounts");
        }
    }
}
