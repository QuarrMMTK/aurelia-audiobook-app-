package com.yourapp.audiobook.storage;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import com.yourapp.audiobook.common.ApiException;
import com.yourapp.audiobook.common.SlugUtils;
import com.yourapp.audiobook.config.AppProperties;
import java.util.List;
import java.util.UUID;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.http.HttpStatus;

class R2StorageServiceUnitTest {

    private R2StorageService service;

    @BeforeEach
    void setUp() {
        AppProperties props = new AppProperties(
                new AppProperties.JwtProperties("test-secret-key-with-at-least-32-bytes-length", 3600, "test"),
                new AppProperties.CorsProperties(List.of("http://localhost:4200")),
                new AppProperties.R2Properties(
                        false,
                        "https://example.r2.cloudflarestorage.com",
                        "auto",
                        "test-bucket",
                        "",
                        "",
                        "https://cdn.example.com/",
                        15,
                        30
                ),
                new AppProperties.CoversProperties("./target/test-covers", 5_242_880L)
        );
        service = new R2StorageService(props, null);
    }

    @Test
    void devMockStatusAndTrailingSlashNormalization() {
        StorageDtos.StorageStatusResponse status = service.status();
        assertThat(status.r2Enabled()).isFalse();
        assertThat(status.mode()).isEqualTo("DEV_MOCK");
        assertThat(status.bucket()).isEqualTo("test-bucket");
        assertThat(service.buildPublicUrl("books/1/covers/a.jpg"))
                .isEqualTo("https://cdn.example.com/books/1/covers/a.jpg");
    }

    @Test
    void presignSanitizesPathTraversalFilenames() {
        UUID bookId = UUID.randomUUID();
        StorageDtos.PresignUploadResponse res = service.createPresignedUpload(
                bookId, StorageDtos.UploadKind.CHAPTER_AUDIO, "../../etc/shadow.MP3", "audio/mpeg"
        );
        assertThat(res.objectKey())
                .startsWith("books/" + bookId + "/chapters/")
                .endsWith(".mp3")
                .doesNotContain("..");
        assertThat(res.uploadUrl()).isEqualTo("/api/v1/storage/dev-upload/" + res.objectKey());
        assertThat(res.mode()).isEqualTo("DEV_MOCK");
    }

    @Test
    void presignRejectsInvalidMimeTypes() {
        UUID bookId = UUID.randomUUID();
        assertThatThrownBy(() -> service.createPresignedUpload(
                bookId, StorageDtos.UploadKind.CHAPTER_AUDIO, "evil.html", "text/html"
        ))
                .isInstanceOf(ApiException.class)
                .satisfies(ex -> assertThat(((ApiException) ex).getStatus()).isEqualTo(HttpStatus.BAD_REQUEST));

        assertThatThrownBy(() -> service.createPresignedUpload(
                bookId, StorageDtos.UploadKind.BOOK_COVER, "evil.svg", "image/svg+xml"
        ))
                .isInstanceOf(ApiException.class);

        assertThatThrownBy(() -> service.createPresignedUpload(
                bookId, StorageDtos.UploadKind.BOOK_COVER, "audio.mp3", "audio/mpeg"
        ))
                .isInstanceOf(ApiException.class);

        assertThatThrownBy(() -> service.createPresignedUpload(
                bookId, StorageDtos.UploadKind.CHAPTER_AUDIO, "cover.png", "image/png"
        ))
                .isInstanceOf(ApiException.class);
    }

    @Test
    void presignAllowsValidImageAndAudioFormats() {
        UUID bookId = UUID.randomUUID();
        assertThat(service.createPresignedUpload(
                bookId, StorageDtos.UploadKind.BOOK_COVER, "cover.WEBP", "image/webp"
        ).objectKey()).endsWith(".webp").contains("/covers/");

        assertThat(service.createPresignedUpload(
                bookId, StorageDtos.UploadKind.CHAPTER_AUDIO, "part1.m4b", "audio/x-m4b"
        ).objectKey()).endsWith(".m4b").contains("/chapters/");
    }

    @Test
    void slugUtilsHandleEdgeCases() {
        assertThat(SlugUtils.safeExtension(null, "mp3")).isEqualTo("mp3");
        assertThat(SlugUtils.safeExtension("noext", "mp3")).isEqualTo("mp3");
        assertThat(SlugUtils.safeExtension("file.a$b!", "mp3")).isEqualTo("ab");
        assertThat(SlugUtils.safeExtension("file.verylongextensionname", "mp3")).isEqualTo("mp3");
        assertThat(SlugUtils.normalizeEmail("  Test@Example.COM ")).isEqualTo("test@example.com");
        assertThat(SlugUtils.trimToNull("   ")).isNull();
        assertThat(SlugUtils.trimToNull(" ok ")).isEqualTo("ok");
    }
}
