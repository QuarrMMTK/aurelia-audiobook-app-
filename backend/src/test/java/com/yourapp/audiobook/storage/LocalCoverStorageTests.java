package com.yourapp.audiobook.storage;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.multipart;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.header;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.yourapp.audiobook.user.User;
import com.yourapp.audiobook.user.UserRepository;
import com.yourapp.audiobook.user.UserRole;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import org.json.JSONObject;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.mock.web.MockMultipartFile;
import org.springframework.security.crypto.password.PasswordEncoder;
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
class LocalCoverStorageTests {

    @TempDir
    static Path tempCoversDir;

    @DynamicPropertySource
    static void registerCoverDir(DynamicPropertyRegistry registry) {
        registry.add("app.covers.dir", () -> tempCoversDir.toString());
    }

    @Autowired
    private MockMvc mockMvc;

    @Autowired
    private UserRepository userRepository;

    @Autowired
    private PasswordEncoder passwordEncoder;

    private static final byte[] VALID_PNG = new byte[]{
            (byte) 0x89, 0x50, 0x4E, 0x47, 0x0D, 0x0A, 0x1A, 0x0A,
            0x00, 0x00, 0x00, 0x0D, 0x49, 0x48, 0x44, 0x52
    };

    private static final byte[] VALID_JPEG = new byte[]{
            (byte) 0xFF, (byte) 0xD8, (byte) 0xFF, (byte) 0xE0, 0x00, 0x10
    };

    @Test
    void uploadServeAndReplaceCoverOnLocalDisk() throws Exception {
        String studioToken = login("studio@audiobook.local", "Studio123!");
        String bookId = createDraftBook(studioToken, "Local Cover Test");

        // Upload PNG cover
        MockMultipartFile pngFile = new MockMultipartFile(
                "file", "../../evil-name.png", "image/png", VALID_PNG
        );
        MvcResult firstUpload = mockMvc.perform(multipart("/api/v1/storage/books/" + bookId + "/cover")
                        .file(pngFile)
                        .header("Authorization", "Bearer " + studioToken))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.coverUrl").value(org.hamcrest.Matchers.startsWith("/api/v1/covers/")))
                .andReturn();
        String firstUrl = new JSONObject(firstUpload.getResponse().getContentAsString())
                .getJSONObject("data").getString("coverUrl");
        String firstFilename = firstUrl.substring("/api/v1/covers/".length());
        assertThat(firstFilename).endsWith(".png").doesNotContain("..");
        assertThat(Files.exists(tempCoversDir.resolve(firstFilename))).isTrue();

        // Served publicly (no Authorization header) with nosniff
        mockMvc.perform(get(firstUrl))
                .andExpect(status().isOk())
                .andExpect(header().string(HttpHeaders.CONTENT_TYPE, "image/png"))
                .andExpect(header().string("X-Content-Type-Options", "nosniff"));

        // Replace with JPEG -> previous PNG file is deleted from disk
        MockMultipartFile jpgFile = new MockMultipartFile(
                "file", "cover.jpg", "image/jpeg", VALID_JPEG
        );
        MvcResult secondUpload = mockMvc.perform(multipart("/api/v1/storage/books/" + bookId + "/cover")
                        .file(jpgFile)
                        .header("Authorization", "Bearer " + studioToken))
                .andExpect(status().isOk())
                .andReturn();
        String secondUrl = new JSONObject(secondUpload.getResponse().getContentAsString())
                .getJSONObject("data").getString("coverUrl");
        String secondFilename = secondUrl.substring("/api/v1/covers/".length());

        assertThat(Files.exists(tempCoversDir.resolve(firstFilename))).isFalse();
        assertThat(Files.exists(tempCoversDir.resolve(secondFilename))).isTrue();

        try (var files = Files.list(tempCoversDir)) {
            List<Path> remaining = files.toList();
            assertThat(remaining).hasSize(1);
        }
    }

    @Test
    void rejectsSpoofedMimeNonOwnerAndPathTraversal() throws Exception {
        userRepository.save(new User(
                "other-studio@audiobook.local", passwordEncoder.encode("Other123!"), "Other Studio", UserRole.UPLOADER
        ));
        String studioToken = login("studio@audiobook.local", "Studio123!");
        String otherToken = login("other-studio@audiobook.local", "Other123!");
        String userToken = login("user@audiobook.local", "User123!");
        String bookId = createDraftBook(studioToken, "Security Check Book");

        // Listener forbidden
        MockMultipartFile png = new MockMultipartFile("file", "c.png", "image/png", VALID_PNG);
        mockMvc.perform(multipart("/api/v1/storage/books/" + bookId + "/cover")
                        .file(png)
                        .header("Authorization", "Bearer " + userToken))
                .andExpect(status().isForbidden());

        // Different uploader forbidden
        mockMvc.perform(multipart("/api/v1/storage/books/" + bookId + "/cover")
                        .file(png)
                        .header("Authorization", "Bearer " + otherToken))
                .andExpect(status().isForbidden());

        // Spoofed SVG/HTML disguised as image/jpeg rejected via magic bytes
        MockMultipartFile fakeJpg = new MockMultipartFile(
                "file", "evil.jpg", "image/jpeg", "<svg onload=alert(1)>".getBytes(StandardCharsets.UTF_8)
        );
        mockMvc.perform(multipart("/api/v1/storage/books/" + bookId + "/cover")
                        .file(fakeJpg)
                        .header("Authorization", "Bearer " + studioToken))
                .andExpect(status().isBadRequest());

        // Mismatched declared MIME vs actual PNG magic bytes rejected
        MockMultipartFile wrongMime = new MockMultipartFile("file", "c.jpg", "image/jpeg", VALID_PNG);
        mockMvc.perform(multipart("/api/v1/storage/books/" + bookId + "/cover")
                        .file(wrongMime)
                        .header("Authorization", "Bearer " + studioToken))
                .andExpect(status().isBadRequest());

        // Path traversal attempt on GET cover
        mockMvc.perform(get("/api/v1/covers/..secret.png"))
                .andExpect(status().isBadRequest());
    }

    private String createDraftBook(String token, String title) throws Exception {
        MvcResult res = mockMvc.perform(post("/api/v1/studio/books")
                        .header("Authorization", "Bearer " + token)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {
                                  "title": "%s",
                                  "author": "Test Author",
                                  "category": "Fiction",
                                  "vipOnly": false
                                }
                                """.formatted(title)))
                .andExpect(status().isCreated())
                .andReturn();
        return new JSONObject(res.getResponse().getContentAsString())
                .getJSONObject("data").getString("id");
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
