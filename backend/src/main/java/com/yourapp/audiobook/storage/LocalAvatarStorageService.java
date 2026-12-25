package com.yourapp.audiobook.storage;

import com.yourapp.audiobook.audit.AuditService;
import com.yourapp.audiobook.auth.UserPrincipal;
import com.yourapp.audiobook.common.ApiException;
import com.yourapp.audiobook.config.AppProperties;
import com.yourapp.audiobook.user.User;
import com.yourapp.audiobook.user.UserRepository;
import com.yourapp.audiobook.user.UserResponse;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.Paths;
import java.util.UUID;
import java.util.regex.Pattern;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.core.io.Resource;
import org.springframework.core.io.UrlResource;
import org.springframework.http.MediaType;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.multipart.MultipartFile;

@Service
public class LocalAvatarStorageService {

    private static final Logger log = LoggerFactory.getLogger(LocalAvatarStorageService.class);
    private static final String LOCAL_KEY_PREFIX = "local-avatars/";
    private static final Pattern SAFE_FILENAME = Pattern.compile("^[a-zA-Z0-9._-]+$");

    private final Path avatarsDir;
    private final long maxBytes;
    private final UserRepository userRepository;
    private final AuditService auditService;

    public LocalAvatarStorageService(
            AppProperties properties,
            UserRepository userRepository,
            AuditService auditService
    ) {
        String configuredDir = properties.covers() != null && properties.covers().dir() != null
                ? properties.covers().dir()
                : "./data/covers";
        // Sibling directory next to COVERS_DIR (e.g. ./data/avatars) so cover listings stay isolated.
        this.avatarsDir = Paths.get(configuredDir).toAbsolutePath().normalize().resolveSibling("avatars");
        this.maxBytes = properties.covers() != null && properties.covers().maxBytes() > 0
                ? properties.covers().maxBytes()
                : 5_242_880L;
        this.userRepository = userRepository;
        this.auditService = auditService;
        try {
            Files.createDirectories(this.avatarsDir);
        } catch (IOException ex) {
            throw new IllegalStateException("Failed to initialize local avatar directory: " + this.avatarsDir, ex);
        }
    }

    @Transactional
    public UserResponse storeUserAvatar(MultipartFile file, UserPrincipal actor) {
        if (file == null || file.isEmpty()) {
            throw ApiException.badRequest("Profile picture file is required");
        }
        if (file.getSize() > maxBytes) {
            throw ApiException.badRequest("Profile picture exceeds maximum size of " + (maxBytes / (1024 * 1024)) + " MB");
        }

        User user = userRepository.findById(actor.id())
                .orElseThrow(() -> ApiException.notFound("User not found"));

        byte[] bytes;
        try {
            bytes = file.getBytes();
        } catch (IOException ex) {
            throw ApiException.badRequest("Could not read uploaded profile picture");
        }

        ImageFormat format = detectFormat(bytes, file.getContentType());
        String filename = "avatar-" + user.getId() + "-" + UUID.randomUUID() + "." + format.extension();
        Path target = resolveSafe(filename);

        try {
            Files.write(target, bytes);
        } catch (IOException ex) {
            throw new IllegalStateException("Failed to save profile picture to local disk", ex);
        }

        deletePreviousLocalAvatar(user.getAvatarObjectKey());

        user.setAvatarObjectKey(LOCAL_KEY_PREFIX + filename);
        user.setAvatarUrl("/api/v1/avatars/" + filename);
        user = userRepository.save(user);

        auditService.record(actor, "USER_AVATAR_UPDATED", "USER", user.getId().toString(),
                "Updated profile picture: " + filename + " (" + bytes.length + " bytes)");

        return UserResponse.from(user);
    }

    @Transactional
    public UserResponse removeUserAvatar(UserPrincipal actor) {
        User user = userRepository.findById(actor.id())
                .orElseThrow(() -> ApiException.notFound("User not found"));

        deletePreviousLocalAvatar(user.getAvatarObjectKey());
        user.setAvatarObjectKey(null);
        user.setAvatarUrl(null);
        user = userRepository.save(user);

        auditService.record(actor, "USER_AVATAR_REMOVED", "USER", user.getId().toString(),
                "Removed profile picture");

        return UserResponse.from(user);
    }

    public AvatarResource loadAvatar(String filename) {
        if (filename == null || filename.isBlank() || filename.contains("..") || !SAFE_FILENAME.matcher(filename).matches()) {
            throw ApiException.badRequest("Invalid avatar filename");
        }
        Path target = resolveSafe(filename);
        if (!Files.exists(target) || !Files.isRegularFile(target)) {
            throw ApiException.notFound("Profile picture not found");
        }
        try {
            Resource resource = new UrlResource(target.toUri());
            MediaType mediaType = mediaTypeForFilename(filename);
            return new AvatarResource(resource, mediaType);
        } catch (IOException ex) {
            throw ApiException.notFound("Profile picture not found");
        }
    }

    private Path resolveSafe(String filename) {
        Path resolved = avatarsDir.resolve(filename).normalize();
        if (!resolved.startsWith(avatarsDir)) {
            throw ApiException.badRequest("Invalid avatar path");
        }
        return resolved;
    }

    private void deletePreviousLocalAvatar(String previousKey) {
        if (previousKey == null || !previousKey.startsWith(LOCAL_KEY_PREFIX)) {
            return;
        }
        String oldFilename = previousKey.substring(LOCAL_KEY_PREFIX.length());
        if (!SAFE_FILENAME.matcher(oldFilename).matches() || oldFilename.contains("..")) {
            return;
        }
        try {
            Files.deleteIfExists(resolveSafe(oldFilename));
        } catch (IOException ex) {
            log.warn("Failed to remove old local avatar file {}: {}", oldFilename, ex.getMessage());
        }
    }

    private ImageFormat detectFormat(byte[] bytes, String declaredType) {
        String mime = declaredType == null ? "" : declaredType.trim().toLowerCase();
        // Verify magic bytes so spoofed MIME types or HTML/SVG payloads are rejected
        if (bytes.length >= 3
                && (bytes[0] & 0xFF) == 0xFF
                && (bytes[1] & 0xFF) == 0xD8
                && (bytes[2] & 0xFF) == 0xFF) {
            if (!mime.isEmpty() && !mime.equals("image/jpeg") && !mime.equals("image/jpg")) {
                throw ApiException.badRequest("Declared content type does not match JPEG file content");
            }
            return new ImageFormat("jpg", MediaType.IMAGE_JPEG);
        }
        if (bytes.length >= 8
                && (bytes[0] & 0xFF) == 0x89
                && bytes[1] == 0x50
                && bytes[2] == 0x4E
                && bytes[3] == 0x47
                && bytes[4] == 0x0D
                && bytes[5] == 0x0A
                && bytes[6] == 0x1A
                && bytes[7] == 0x0A) {
            if (!mime.isEmpty() && !mime.equals("image/png")) {
                throw ApiException.badRequest("Declared content type does not match PNG file content");
            }
            return new ImageFormat("png", MediaType.IMAGE_PNG);
        }
        if (bytes.length >= 12
                && bytes[0] == 'R' && bytes[1] == 'I' && bytes[2] == 'F' && bytes[3] == 'F'
                && bytes[8] == 'W' && bytes[9] == 'E' && bytes[10] == 'B' && bytes[11] == 'P') {
            if (!mime.isEmpty() && !mime.equals("image/webp")) {
                throw ApiException.badRequest("Declared content type does not match WebP file content");
            }
            return new ImageFormat("webp", MediaType.parseMediaType("image/webp"));
        }
        throw ApiException.badRequest("Only valid JPEG, PNG, or WebP profile pictures are allowed");
    }

    private MediaType mediaTypeForFilename(String filename) {
        String lower = filename.toLowerCase();
        if (lower.endsWith(".png")) return MediaType.IMAGE_PNG;
        if (lower.endsWith(".webp")) return MediaType.parseMediaType("image/webp");
        return MediaType.IMAGE_JPEG;
    }

    private record ImageFormat(String extension, MediaType mediaType) {
    }

    public record AvatarResource(Resource resource, MediaType mediaType) {
    }
}
