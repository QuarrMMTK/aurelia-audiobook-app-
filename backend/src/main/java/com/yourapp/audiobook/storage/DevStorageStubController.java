package com.yourapp.audiobook.storage;

import com.yourapp.audiobook.common.ApiResponse;
import org.springframework.context.annotation.Profile;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

/**
 * Local development upload sink so the Uploader Studio works end-to-end
 * before Cloudflare R2 credentials are configured (app.r2.enabled=false).
 */
@Profile("dev")
@RestController
@RequestMapping("/api/v1/storage")
public class DevStorageStubController {

    @PutMapping("/dev-upload/**")
    public ApiResponse<Void> devUploadSink() {
        return ApiResponse.okMessage("Simulated dev upload accepted (configure R2_ENABLED=true for Cloudflare R2)");
    }
}
