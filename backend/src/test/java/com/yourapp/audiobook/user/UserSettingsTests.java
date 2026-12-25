package com.yourapp.audiobook.user;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.multipart;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.patch;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.header;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import org.json.JSONObject;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.mock.web.MockMultipartFile;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.context.DynamicPropertyRegistry;
import org.springframework.test.context.DynamicPropertySource;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.MvcResult;
import org.springframework.transaction.annotation.Transactional;

@SpringBootTest
@AutoConfigureMockMvc
@ActiveProfiles("dev")
@Transactional
class UserSettingsTests {

    @TempDir
    static Path tempCoversDir;

    @DynamicPropertySource
    static void registerCoversDir(DynamicPropertyRegistry registry) {
        registry.add("app.covers.dir", () -> tempCoversDir.toString());
    }

    @Autowired
    private MockMvc mockMvc;

    private static final byte[] VALID_PNG = new byte[]{
            (byte) 0x89, 0x50, 0x4E, 0x47, 0x0D, 0x0A, 0x1A, 0x0A,
            0x00, 0x00, 0x00, 0x0D, 0x49, 0x48, 0x44, 0x52
    };

    private static final byte[] VALID_JPEG = new byte[]{
            (byte) 0xFF, (byte) 0xD8, (byte) 0xFF, (byte) 0xE0, 0x00, 0x10
    };

    @Test
    void vipUserCanUpdateDisplayNameAndRejectsTooShort() throws Exception {
        String token = login("vip@audiobook.local", "Vip123!");

        mockMvc.perform(patch("/api/v1/users/me")
                        .header("Authorization", "Bearer " + token)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"displayName\": \"  Liam Star VIP  \"}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.displayName").value("Liam Star VIP"))
                .andExpect(jsonPath("$.data.vipActive").value(true));

        mockMvc.perform(patch("/api/v1/users/me")
                        .header("Authorization", "Bearer " + token)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"displayName\": \"A\"}"))
                .andExpect(status().isBadRequest());
    }

    @Test
    void userCanChangePasswordAndValidatesCurrentAndReuse() throws Exception {
        String token = login("vip@audiobook.local", "Vip123!");

        // Wrong current password
        mockMvc.perform(put("/api/v1/users/me/password")
                        .header("Authorization", "Bearer " + token)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"currentPassword\": \"Wrong123!\", \"newPassword\": \"NewVipPass1!\"}"))
                .andExpect(status().isBadRequest());

        // Same password rejected
        mockMvc.perform(put("/api/v1/users/me/password")
                        .header("Authorization", "Bearer " + token)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"currentPassword\": \"Vip123!\", \"newPassword\": \"Vip123!\"}"))
                .andExpect(status().isBadRequest());

        // Valid password change
        mockMvc.perform(put("/api/v1/users/me/password")
                        .header("Authorization", "Bearer " + token)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"currentPassword\": \"Vip123!\", \"newPassword\": \"NewVipPass1!\"}"))
                .andExpect(status().isOk());

        // Old password fails, new password succeeds
        mockMvc.perform(post("/api/v1/auth/login")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"email\":\"vip@audiobook.local\",\"password\":\"Vip123!\"}"))
                .andExpect(status().isUnauthorized());

        login("vip@audiobook.local", "NewVipPass1!");
    }

    @Test
    void uploadServeReplaceDeleteAvatarAndRejectSpoofedOrTraversal() throws Exception {
        String token = login("vip@audiobook.local", "Vip123!");
        Path avatarsDir = tempCoversDir.resolveSibling("avatars");

        // Upload PNG avatar
        MockMultipartFile png = new MockMultipartFile("file", "../evil.png", "image/png", VALID_PNG);
        MvcResult first = mockMvc.perform(multipart("/api/v1/users/me/avatar")
                        .file(png)
                        .header("Authorization", "Bearer " + token))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.avatarUrl").value(org.hamcrest.Matchers.startsWith("/api/v1/avatars/")))
                .andReturn();
        String firstUrl = new JSONObject(first.getResponse().getContentAsString())
                .getJSONObject("data").getString("avatarUrl");
        String firstFile = firstUrl.substring("/api/v1/avatars/".length());
        assertThat(firstFile).endsWith(".png").doesNotContain("..");
        assertThat(Files.exists(avatarsDir.resolve(firstFile))).isTrue();

        // Served publicly with nosniff
        mockMvc.perform(get(firstUrl))
                .andExpect(status().isOk())
                .andExpect(header().string(HttpHeaders.CONTENT_TYPE, "image/png"))
                .andExpect(header().string("X-Content-Type-Options", "nosniff"));

        // Replace with JPEG removes old PNG
        MockMultipartFile jpg = new MockMultipartFile("file", "pic.jpg", "image/jpeg", VALID_JPEG);
        MvcResult second = mockMvc.perform(multipart("/api/v1/users/me/avatar")
                        .file(jpg)
                        .header("Authorization", "Bearer " + token))
                .andExpect(status().isOk())
                .andReturn();
        String secondUrl = new JSONObject(second.getResponse().getContentAsString())
                .getJSONObject("data").getString("avatarUrl");
        String secondFile = secondUrl.substring("/api/v1/avatars/".length());
        assertThat(Files.exists(avatarsDir.resolve(firstFile))).isFalse();
        assertThat(Files.exists(avatarsDir.resolve(secondFile))).isTrue();

        // Reject spoofed SVG disguised as JPEG
        MockMultipartFile fake = new MockMultipartFile(
                "file", "bad.jpg", "image/jpeg", "<svg onload=alert(1)>".getBytes(StandardCharsets.UTF_8)
        );
        mockMvc.perform(multipart("/api/v1/users/me/avatar")
                        .file(fake)
                        .header("Authorization", "Bearer " + token))
                .andExpect(status().isBadRequest());

        // Reject path traversal on GET
        mockMvc.perform(get("/api/v1/avatars/..secret.png"))
                .andExpect(status().isBadRequest());

        // Delete avatar
        mockMvc.perform(delete("/api/v1/users/me/avatar")
                        .header("Authorization", "Bearer " + token))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.avatarUrl").isEmpty());
        assertThat(Files.exists(avatarsDir.resolve(secondFile))).isFalse();
    }

    private String login(String email, String password) throws Exception {
        MvcResult result = mockMvc.perform(post("/api/v1/auth/login")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"email\":\"%s\",\"password\":\"%s\"}".formatted(email, password)))
                .andExpect(status().isOk())
                .andReturn();
        return new JSONObject(result.getResponse().getContentAsString())
                .getJSONObject("data").getString("accessToken");
    }
}
