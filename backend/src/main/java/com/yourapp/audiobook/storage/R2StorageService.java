package com.yourapp.audiobook.storage;

import com.yourapp.audiobook.common.ApiException;
import com.yourapp.audiobook.common.SlugUtils;
import com.yourapp.audiobook.config.AppProperties;
import java.time.Duration;
import java.time.Instant;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Service;
import software.amazon.awssdk.services.s3.model.GetObjectRequest;
import software.amazon.awssdk.services.s3.model.PutObjectRequest;
import software.amazon.awssdk.services.s3.presigner.S3Presigner;
import software.amazon.awssdk.services.s3.presigner.model.GetObjectPresignRequest;
import software.amazon.awssdk.services.s3.presigner.model.PutObjectPresignRequest;

@Service
public class R2StorageService {

    private static final Set<String> ALLOWED_AUDIO_TYPES = Set.of(
            "audio/mpeg", "audio/mp3", "audio/mp4", "audio/x-m4a", "audio/m4a", "audio/x-m4b",
            "audio/ogg", "audio/flac", "audio/wav", "audio/aac"
    );

    private static final Set<String> ALLOWED_IMAGE_TYPES = Set.of(
            "image/jpeg", "image/png", "image/webp"
    );

    private final AppProperties.R2Properties r2;
    private final S3Presigner presigner;

    public R2StorageService(
            AppProperties properties,
            @Autowired(required = false) S3Presigner presigner
    ) {
        this.r2 = properties.r2();
        this.presigner = presigner;
    }

    public StorageDtos.StorageStatusResponse status() {
        boolean live = isLiveMode();
        return new StorageDtos.StorageStatusResponse(live, r2.bucket(), live ? "R2_LIVE" : "DEV_MOCK");
    }

    public boolean isLiveMode() {
        return r2.enabled() && presigner != null;
    }

    public StorageDtos.PresignUploadResponse createPresignedUpload(
            UUID bookId,
            StorageDtos.UploadKind kind,
            String filename,
            String contentType
    ) {
        String normalizedType = contentType.trim().toLowerCase();
        validateContentType(kind, normalizedType);
        String ext = SlugUtils.safeExtension(filename, kind == StorageDtos.UploadKind.BOOK_COVER ? "jpg" : "mp3");
        String folder = kind == StorageDtos.UploadKind.BOOK_COVER ? "covers" : "chapters";
        String objectKey = "books/" + bookId + "/" + folder + "/" + UUID.randomUUID() + "." + ext;
        Duration ttl = Duration.ofMinutes(Math.max(r2.presignUploadMinutes(), 1));
        Instant expiresAt = Instant.now().plus(ttl);
        String publicUrl = buildPublicUrl(objectKey);

        if (isLiveMode()) {
            PutObjectRequest putObjectRequest = PutObjectRequest.builder()
                    .bucket(r2.bucket())
                    .key(objectKey)
                    .contentType(normalizedType)
                    .build();
            PutObjectPresignRequest presignRequest = PutObjectPresignRequest.builder()
                    .signatureDuration(ttl)
                    .putObjectRequest(putObjectRequest)
                    .build();
            String signedUrl = presigner.presignPutObject(presignRequest).url().toString();
            return new StorageDtos.PresignUploadResponse(
                    objectKey, signedUrl, publicUrl, normalizedType, expiresAt, "R2_LIVE"
            );
        }

        String devUploadUrl = "/api/v1/storage/dev-upload/" + objectKey;
        return new StorageDtos.PresignUploadResponse(
                objectKey, devUploadUrl, publicUrl, normalizedType, expiresAt, "DEV_MOCK"
        );
    }

    public StreamUrlResult createPresignedStream(String objectKey) {
        Duration ttl = Duration.ofMinutes(Math.max(r2.presignStreamMinutes(), 1));
        Instant expiresAt = Instant.now().plus(ttl);

        if (isLiveMode()) {
            GetObjectRequest getObjectRequest = GetObjectRequest.builder()
                    .bucket(r2.bucket())
                    .key(objectKey)
                    .build();
            GetObjectPresignRequest presignRequest = GetObjectPresignRequest.builder()
                    .signatureDuration(ttl)
                    .getObjectRequest(getObjectRequest)
                    .build();
            String signedUrl = presigner.presignGetObject(presignRequest).url().toString();
            return new StreamUrlResult(signedUrl, expiresAt, "R2_LIVE");
        }

        String stubUrl = buildPublicUrl(objectKey);
        return new StreamUrlResult(stubUrl, expiresAt, "DEV_MOCK");
    }

    public String buildPublicUrl(String objectKey) {
        String base = r2.publicBaseUrl();
        if (base != null && !base.isBlank()) {
            String normalizedBase = base.endsWith("/") ? base.substring(0, base.length() - 1) : base;
            return normalizedBase + "/" + objectKey;
        }
        return "https://demo-media.audiobook.local/" + objectKey;
    }

    private void validateContentType(StorageDtos.UploadKind kind, String contentType) {
        Set<String> allowed = kind == StorageDtos.UploadKind.BOOK_COVER ? ALLOWED_IMAGE_TYPES : ALLOWED_AUDIO_TYPES;
        if (!allowed.contains(contentType)) {
            throw ApiException.badRequest("Unsupported content type '" + contentType + "' for " + kind);
        }
    }

    public Optional<String> getBucket() {
        return Optional.ofNullable(r2.bucket());
    }

    public record StreamUrlResult(String url, Instant expiresAt, String mode) {
    }
}
