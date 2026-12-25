package com.yourapp.audiobook.auth;

import com.yourapp.audiobook.audit.AuditService;
import com.yourapp.audiobook.common.ApiException;
import com.yourapp.audiobook.common.SlugUtils;
import com.yourapp.audiobook.user.User;
import com.yourapp.audiobook.user.UserRepository;
import com.yourapp.audiobook.user.UserResponse;
import com.yourapp.audiobook.user.UserRole;
import com.yourapp.audiobook.user.UserStatus;
import java.time.Instant;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
public class AuthService {

    private final UserRepository userRepository;
    private final PasswordEncoder passwordEncoder;
    private final JwtService jwtService;
    private final AuditService auditService;

    public AuthService(
            UserRepository userRepository,
            PasswordEncoder passwordEncoder,
            JwtService jwtService,
            AuditService auditService
    ) {
        this.userRepository = userRepository;
        this.passwordEncoder = passwordEncoder;
        this.jwtService = jwtService;
        this.auditService = auditService;
    }

    @Transactional
    public AuthDtos.AuthResponse register(AuthDtos.RegisterRequest request) {
        String email = SlugUtils.normalizeEmail(request.email());
        if (userRepository.existsByEmailIgnoreCase(email)) {
            throw ApiException.conflict("An account with this email already exists");
        }
        User user = new User(
                email,
                passwordEncoder.encode(request.password()),
                request.displayName().trim(),
                UserRole.USER
        );
        user = userRepository.save(user);
        auditService.record(UserPrincipal.from(user), "USER_REGISTERED", "USER", user.getId().toString(),
                "Self-registered listener account");
        String token = jwtService.generateToken(user);
        return new AuthDtos.AuthResponse(token, jwtService.getExpirationSeconds(), UserResponse.from(user));
    }

    @Transactional
    public AuthDtos.AuthResponse login(AuthDtos.LoginRequest request) {
        String email = SlugUtils.normalizeEmail(request.email());
        User user = userRepository.findByEmailIgnoreCase(email)
                .orElseThrow(() -> ApiException.unauthorized("Invalid email or password"));
        if (!passwordEncoder.matches(request.password(), user.getPasswordHash())) {
            throw ApiException.unauthorized("Invalid email or password");
        }
        Instant now = Instant.now();
        if (user.getStatus() == UserStatus.SUSPENDED
                && user.getSuspendedUntil() != null
                && user.getSuspendedUntil().isBefore(now)) {
            user.setStatus(UserStatus.ACTIVE);
            user.setSuspendedUntil(null);
            user = userRepository.save(user);
        }
        if (user.getStatus() == UserStatus.BANNED) {
            throw ApiException.forbidden("This account has been permanently banned");
        }
        if (user.getStatus() == UserStatus.SUSPENDED) {
            throw ApiException.forbidden("This account is suspended until " + user.getSuspendedUntil());
        }
        String token = jwtService.generateToken(user);
        return new AuthDtos.AuthResponse(token, jwtService.getExpirationSeconds(), UserResponse.from(user));
    }

    @Transactional(readOnly = true)
    public UserResponse me(UserPrincipal principal) {
        User user = userRepository.findById(principal.id())
                .orElseThrow(() -> ApiException.notFound("User not found"));
        return UserResponse.from(user);
    }
}
