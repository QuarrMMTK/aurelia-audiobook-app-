package com.yourapp.audiobook.book;

import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.yourapp.audiobook.user.User;
import com.yourapp.audiobook.user.UserRepository;
import com.yourapp.audiobook.user.UserRole;
import org.json.JSONObject;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.http.MediaType;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.MvcResult;
import org.springframework.transaction.annotation.Transactional;

@SpringBootTest
@AutoConfigureMockMvc
@ActiveProfiles("dev")
@Transactional
class SeriesTests {

    @Autowired
    private MockMvc mockMvc;

    @Autowired
    private UserRepository userRepository;

    @Autowired
    private PasswordEncoder passwordEncoder;

    @Test
    void seededSeriesExposedPubliclyWithOrderedBook() throws Exception {
        MvcResult listRes = mockMvc.perform(get("/api/v1/series"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.length()").value(1))
                .andExpect(jsonPath("$.data[0].title").value("Coastal Noir Collection"))
                .andExpect(jsonPath("$.data[0].publishedBookCount").value(1))
                .andReturn();

        String seriesId = new JSONObject(listRes.getResponse().getContentAsString())
                .getJSONArray("data").getJSONObject(0).getString("id");

        mockMvc.perform(get("/api/v1/series/" + seriesId))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.books.length()").value(1))
                .andExpect(jsonPath("$.data.books[0].title").value("Midnight Harbor"))
                .andExpect(jsonPath("$.data.books[0].seriesOrder").value(1));
    }

    @Test
    void createAttachOrderCollisionOwnershipAndSafeDelete() throws Exception {
        userRepository.save(new User(
                "other-series-studio@audiobook.local", passwordEncoder.encode("Other123!"), "Other Studio", UserRole.UPLOADER
        ));
        String studioToken = login("studio@audiobook.local", "Studio123!");
        String otherToken = login("other-series-studio@audiobook.local", "Other123!");
        String modToken = login("mod@audiobook.local", "Mod123!");

        // Create new series (initially unpublished -> hidden from public /api/v1/series)
        MvcResult seriesRes = mockMvc.perform(post("/api/v1/studio/series")
                        .header("Authorization", "Bearer " + studioToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"title\":\"Galaxy Trilogy\",\"description\":\"Sci-fi audio drama\"}"))
                .andExpect(status().isCreated())
                .andReturn();
        String seriesId = new JSONObject(seriesRes.getResponse().getContentAsString())
                .getJSONObject("data").getString("id");

        mockMvc.perform(get("/api/v1/series/" + seriesId))
                .andExpect(status().isNotFound());

        // Another uploader cannot delete or attach books to this series
        mockMvc.perform(delete("/api/v1/studio/series/" + seriesId)
                        .header("Authorization", "Bearer " + otherToken))
                .andExpect(status().isForbidden());

        mockMvc.perform(post("/api/v1/studio/books")
                        .header("Authorization", "Bearer " + otherToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {
                                  "title": "Hijacked Entry",
                                  "author": "X",
                                  "category": "Sci-Fi",
                                  "vipOnly": false,
                                  "seriesId": "%s",
                                  "seriesOrder": 1
                                }
                                """.formatted(seriesId)))
                .andExpect(status().isForbidden());

        // Create Book #2 first, then Book #1 -> series detail sorts ascending (#1 before #2)
        String book2Id = createAndPublishBook(studioToken, modToken, "Book Two", seriesId, 2);

        // Duplicate order #2 rejected with 409
        mockMvc.perform(post("/api/v1/studio/books")
                        .header("Authorization", "Bearer " + studioToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {
                                  "title": "Collision Book",
                                  "author": "A",
                                  "category": "Sci-Fi",
                                  "vipOnly": false,
                                  "seriesId": "%s",
                                  "seriesOrder": 2
                                }
                                """.formatted(seriesId)))
                .andExpect(status().isConflict());

        String book1Id = createAndPublishBook(studioToken, modToken, "Book One", seriesId, 1);

        mockMvc.perform(get("/api/v1/series/" + seriesId))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.books.length()").value(2))
                .andExpect(jsonPath("$.data.books[0].id").value(book1Id))
                .andExpect(jsonPath("$.data.books[0].seriesOrder").value(1))
                .andExpect(jsonPath("$.data.books[1].id").value(book2Id))
                .andExpect(jsonPath("$.data.books[1].seriesOrder").value(2));

        // Delete series -> books remain published as standalone with null seriesId
        mockMvc.perform(delete("/api/v1/studio/series/" + seriesId)
                        .header("Authorization", "Bearer " + studioToken))
                .andExpect(status().isOk());

        mockMvc.perform(get("/api/v1/books/" + book1Id))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.seriesId").isEmpty())
                .andExpect(jsonPath("$.data.seriesTitle").isEmpty());
    }

    private String createAndPublishBook(
            String studioToken, String modToken, String title, String seriesId, int order
    ) throws Exception {
        MvcResult bookRes = mockMvc.perform(post("/api/v1/studio/books")
                        .header("Authorization", "Bearer " + studioToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {
                                  "title": "%s",
                                  "author": "Nova Author",
                                  "category": "Sci-Fi",
                                  "vipOnly": false,
                                  "seriesId": "%s",
                                  "seriesOrder": %d
                                }
                                """.formatted(title, seriesId, order)))
                .andExpect(status().isCreated())
                .andReturn();
        String bookId = new JSONObject(bookRes.getResponse().getContentAsString())
                .getJSONObject("data").getString("id");

        mockMvc.perform(post("/api/v1/studio/books/" + bookId + "/chapters")
                        .header("Authorization", "Bearer " + studioToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {
                                  "chapterNumber": 1,
                                  "title": "Opening",
                                  "filename": "open.mp3",
                                  "contentType": "audio/mpeg",
                                  "durationSeconds": 180,
                                  "fileSizeBytes": 2000,
                                  "vipOnly": false
                                }
                                """))
                .andExpect(status().isCreated());

        mockMvc.perform(post("/api/v1/studio/books/" + bookId + "/submit")
                        .header("Authorization", "Bearer " + studioToken))
                .andExpect(status().isOk());

        mockMvc.perform(post("/api/v1/moderation/books/" + bookId + "/approve")
                        .header("Authorization", "Bearer " + modToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"note\":\"Approved\"}"))
                .andExpect(status().isOk());

        return bookId;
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
