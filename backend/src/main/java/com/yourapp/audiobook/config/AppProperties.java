package com.yourapp.audiobook.config;

import java.util.List;
import org.springframework.boot.context.properties.ConfigurationProperties;

@ConfigurationProperties(prefix = "app")
public record AppProperties(
        JwtProperties jwt,
        CorsProperties cors,
        R2Properties r2,
        CoversProperties covers
) {
    public record JwtProperties(
            String secret,
            long expirationSeconds,
            String issuer
    ) {
    }

    public record CorsProperties(
            List<String> allowedOrigins
    ) {
    }

    public record R2Properties(
            boolean enabled,
            String endpoint,
            String region,
            String bucket,
            String accessKeyId,
            String secretAccessKey,
            String publicBaseUrl,
            int presignUploadMinutes,
            int presignStreamMinutes
    ) {
    }

    public record CoversProperties(
            String dir,
            long maxBytes
    ) {
    }
}
