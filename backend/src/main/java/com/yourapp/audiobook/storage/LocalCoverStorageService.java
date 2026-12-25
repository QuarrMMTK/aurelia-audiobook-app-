package com.yourapp.audiobook.storage;

import com.yourapp.audiobook.audit.AuditService;
import com.yourapp.audiobook.auth.UserPrincipal;
import com.yourapp.audiobook.book.Audiobook;
import com.yourapp.audiobook.book.AudiobookRepository;
import com.yourapp.audiobook.book.BookDtos;
import com.yourapp.audiobook.book.BookService;
import com.yourapp.audiobook.common.ApiException;
import com.yourapp.audiobook.config.AppProperties;
import com.yourapp.audiobook.user.UserRole;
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
public class LocalCoverStorageService {

    private static final Logger log = LoggerFactory.getLogger(LocalCoverStorageService.class);
    private static final String LOCAL_KEY_PREFIX = "local-covers/";
    private static final Pattern SAFE_FILENAME = Pattern.compile("^[a-zA-Z0-9._-]+$");

    private final Path coversDir;
    private final long maxBytes;
    private final AudiobookRepository audiobookRepository;
    private final BookService bookService;
    private final AuditService auditService;

    public LocalCoverStorageService(
            AppProperties properties,
            AudiobookRepository audiobookRepository,
            BookService bookService,
            AuditService auditService
    ) {
        String configuredDir = properties.covers() != null && properties.covers().dir() != null
                ? properties.covers().dir()
                : "./data/covers";
        this.coversDir = Paths.get(configuredDir).toAbsolutePath().normalize();
        this.maxBytes = properties.covers() != null && properties.covers().maxBytes() > 0
                ? properties.covers().maxBytes()
                : 5_242_880L;
        this.audiobookRepository = audiobookRepository;
        this.bookService = bookService;
        this.auditService = auditService;
        try {
            Files.createDirectories(this.coversDir);
        } catch (IOException ex) {
            throw new IllegalStateException("Failed to initialize local cover directory: " + this.coversDir, ex);
        }
    }

    public Path getCoversDir() {
        return coversDir;
    }

    @Transactional
    public BookDtos.AudiobookDetailResponse storeBookCover(UUID bookId, MultipartFile file, UserPrincipal actor) {
        if (file == null || file.isEmpty()) {
            throw ApiException.badRequest("Cover image file is required");
        }
        if (file.getSize() > maxBytes) {
            throw ApiException.badRequest("Cover image exceeds maximum size of " + (maxBytes / (1024 * 1024)) + " MB");
        }

        Audiobook book = audiobookRepository.findById(bookId)
                .orElseThrow(() -> ApiException.notFound("Audiobook not found"));
        if (!book.getUploaderId().equals(actor.id()) && !actor.hasRole(UserRole.SUPER_ADMIN)) {
            throw ApiException.forbidden("You do not own this audiobook");
        }

        byte[] bytes;
        try {
            bytes = file.getBytes();
        } catch (IOException ex) {
            throw ApiException.badRequest("Could not read uploaded cover file");
        }

        ImageFormat format = detectFormat(bytes, file.getContentType());
        String filename = bookId + "-" + UUID.randomUUID() + "." + format.extension();
        Path target = resolveSafe(filename);

        try {
            Files.write(target, bytes);
        } catch (IOException ex) {
            throw new IllegalStateException("Failed to save cover image to local disk", ex);
        }

        deletePreviousLocalCover(book.getCoverObjectKey());

        book.setCoverObjectKey(LOCAL_KEY_PREFIX + filename);
        book.setCoverUrl("/api/v1/covers/" + filename);
        audiobookRepository.save(book);

        auditService.record(actor, "BOOK_COVER_UPLOADED", "AUDIOBOOK", bookId.toString(),
                "Stored local cover image: " + filename + " (" + bytes.length + " bytes)");

        return bookService.getBookDetail(bookId, actor);
    }

    public CoverResource loadCover(String filename) {
        if (filename == null || filename.isBlank() || filename.contains("..") || !SAFE_FILENAME.matcher(filename).matches()) {
            throw ApiException.badRequest("Invalid cover filename");
        }
        Path target = resolveSafe(filename);
        if (!Files.exists(target) || !Files.isRegularFile(target)) {
            throw ApiException.notFound("Cover image not found");
        }
        try {
            Resource resource = new UrlResource(target.toUri());
            MediaType mediaType = mediaTypeForFilename(filename);
            return new CoverResource(resource, mediaType);
        } catch (IOException ex) {
            throw ApiException.notFound("Cover image not found");
        }
    }

    private Path resolveSafe(String filename) {
        Path resolved = coversDir.resolve(filename).normalize();
        if (!resolved.startsWith(coversDir)) {
            throw ApiException.badRequest("Invalid cover path");
        }
        return resolved;
    }

    private void deletePreviousLocalCover(String previousKey) {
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
            log.warn("Failed to remove old local cover file {}: {}", oldFilename, ex.getMessage());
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
        throw ApiException.badRequest("Only valid JPEG, PNG, or WebP cover images are allowed");
    }

    private MediaType mediaTypeForFilename(String filename) {
        String lower = filename.toLowerCase();
        if (lower.endsWith(".png")) return MediaType.IMAGE_PNG;
        if (lower.endsWith(".webp")) return MediaType.parseMediaType("image/webp");
        return MediaType.IMAGE_JPEG;
    }

    private record ImageFormat(String extension, MediaType mediaType) {
    }

    public record CoverResource(Resource resource, MediaType mediaType) {
    }
}
