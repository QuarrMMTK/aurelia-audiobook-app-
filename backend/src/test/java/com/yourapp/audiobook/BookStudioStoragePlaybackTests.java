package com.yourapp.audiobook;

import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.yourapp.audiobook.book.Audiobook;
import com.yourapp.audiobook.book.AudiobookRepository;
import com.yourapp.audiobook.book.BookStatus;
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
class BookStudioStoragePlaybackTests {

    @Autowired
    private MockMvc mockMvc;

    @Autowired
    private AudiobookRepository audiobookRepository;

    @Autowired
    private UserRepository userRepository;

    @Autowired
    private PasswordEncoder passwordEncoder;

    @Test
    void unpublishedBookHiddenFromPublicAndCatalogFiltersWork() throws Exception {
        Audiobook pending = audiobookRepository.findByStatusOrderByUpdatedAtAsc(BookStatus.PENDING_REVIEW).getFirst();

        mockMvc.perform(get("/api/v1/books/" + pending.getId()))
                .andExpect(status().isNotFound());

        mockMvc.perform(get("/api/v1/books?category=Science&vipOnly=true&q=orbital"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.items.length()").value(1))
                .andExpect(jsonPath("$.data.items[0].title").value("Orbital Architecture"));

        mockMvc.perform(get("/api/v1/books?category=NonExistent"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.items.length()").value(0));
    }

    @Test
    void uploaderOwnershipAndChapterValidationAndRejectResubmitFlow() throws Exception {
        userRepository.save(new User(
                "studio2@audiobook.local", passwordEncoder.encode("Studio2!"), "Second Studio", UserRole.UPLOADER
        ));
        String studio1 = login("studio@audiobook.local", "Studio123!");
        String studio2 = login("studio2@audiobook.local", "Studio2!");
        String modToken = login("mod@audiobook.local", "Mod123!");

        // Create VIP draft
        MvcResult createRes = mockMvc.perform(post("/api/v1/studio/books")
                        .header("Authorization", "Bearer " + studio1)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {
                                  "title": "Deep Sea Notes",
                                  "author": "Clara Lin",
                                  "category": "Science",
                                  "vipOnly": true
                                }
                                """))
                .andExpect(status().isCreated())
                .andReturn();
        String bookId = new JSONObject(createRes.getResponse().getContentAsString())
                .getJSONObject("data").getString("id");

        // Cannot submit empty draft with 0 chapters
        mockMvc.perform(post("/api/v1/studio/books/" + bookId + "/submit")
                        .header("Authorization", "Bearer " + studio1))
                .andExpect(status().isBadRequest());

        // Cannot approve draft before submission
        mockMvc.perform(post("/api/v1/moderation/books/" + bookId + "/approve")
                        .header("Authorization", "Bearer " + modToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"note\":\"skip\"}"))
                .andExpect(status().isBadRequest());

        // Second uploader cannot modify or submit first uploader's book
        mockMvc.perform(post("/api/v1/studio/books/" + bookId + "/submit")
                        .header("Authorization", "Bearer " + studio2))
                .andExpect(status().isForbidden());

        mockMvc.perform(put("/api/v1/studio/books/" + bookId)
                        .header("Authorization", "Bearer " + studio2)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"title\":\"Hijack\",\"author\":\"X\",\"category\":\"Y\",\"vipOnly\":false}"))
                .andExpect(status().isForbidden());

        // Duplicate chapter numbers within bulk request -> 400
        mockMvc.perform(post("/api/v1/studio/books/" + bookId + "/chapters/bulk")
                        .header("Authorization", "Bearer " + studio1)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {
                                  "chapters": [
                                    {"chapterNumber": 1, "title": "A", "filename": "a.mp3", "contentType": "audio/mpeg", "durationSeconds": 100, "fileSizeBytes": 1000, "vipOnly": false},
                                    {"chapterNumber": 1, "title": "B", "filename": "b.mp3", "contentType": "audio/mpeg", "durationSeconds": 100, "fileSizeBytes": 1000, "vipOnly": false}
                                  ]
                                }
                                """))
                .andExpect(status().isBadRequest());

        // Add chapter (should inherit vipOnly=true from book even though request says false)
        MvcResult chRes = mockMvc.perform(post("/api/v1/studio/books/" + bookId + "/chapters")
                        .header("Authorization", "Bearer " + studio1)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {
                                  "chapterNumber": 1,
                                  "title": "Descent",
                                  "filename": "descent.mp3",
                                  "contentType": "audio/mpeg",
                                  "durationSeconds": 240,
                                  "fileSizeBytes": 4000,
                                  "vipOnly": false
                                }
                                """))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.data.chapter.vipOnly").value(true))
                .andReturn();
        String chapter1Id = new JSONObject(chRes.getResponse().getContentAsString())
                .getJSONObject("data").getJSONObject("chapter").getString("id");

        // Adding colliding chapter number -> 409
        mockMvc.perform(post("/api/v1/studio/books/" + bookId + "/chapters")
                        .header("Authorization", "Bearer " + studio1)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {
                                  "chapterNumber": 1,
                                  "title": "Duplicate",
                                  "filename": "dup.mp3",
                                  "contentType": "audio/mpeg",
                                  "durationSeconds": 120,
                                  "fileSizeBytes": 2000,
                                  "vipOnly": false
                                }
                                """))
                .andExpect(status().isConflict());

        // Add chapter 2 then delete it -> totalDurationSec recalculates back to 240
        MvcResult ch2Res = mockMvc.perform(post("/api/v1/studio/books/" + bookId + "/chapters")
                        .header("Authorization", "Bearer " + studio1)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {
                                  "chapterNumber": 2,
                                  "title": "Temporary",
                                  "filename": "tmp.mp3",
                                  "contentType": "audio/mpeg",
                                  "durationSeconds": 300,
                                  "fileSizeBytes": 5000,
                                  "vipOnly": false
                                }
                                """))
                .andExpect(status().isCreated())
                .andReturn();
        String chapter2Id = new JSONObject(ch2Res.getResponse().getContentAsString())
                .getJSONObject("data").getJSONObject("chapter").getString("id");

        mockMvc.perform(delete("/api/v1/studio/books/" + bookId + "/chapters/" + chapter2Id)
                        .header("Authorization", "Bearer " + studio1))
                .andExpect(status().isOk());

        mockMvc.perform(get("/api/v1/books/" + bookId)
                        .header("Authorization", "Bearer " + studio1))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.totalDurationSec").value(240));

        // Submit -> reject (requires reason) -> resubmit -> approve
        mockMvc.perform(post("/api/v1/studio/books/" + bookId + "/submit")
                        .header("Authorization", "Bearer " + studio1))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.status").value("PENDING_REVIEW"));

        mockMvc.perform(post("/api/v1/moderation/books/" + bookId + "/reject")
                        .header("Authorization", "Bearer " + modToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"reason\":\"\"}"))
                .andExpect(status().isBadRequest());

        mockMvc.perform(post("/api/v1/moderation/books/" + bookId + "/reject")
                        .header("Authorization", "Bearer " + modToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"reason\":\"Needs normalized loudness\"}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.status").value("REJECTED"))
                .andExpect(jsonPath("$.data.reviewNote").value("Needs normalized loudness"));

        mockMvc.perform(post("/api/v1/studio/books/" + bookId + "/submit")
                        .header("Authorization", "Bearer " + studio1))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.status").value("PENDING_REVIEW"));

        mockMvc.perform(post("/api/v1/moderation/books/" + bookId + "/approve")
                        .header("Authorization", "Bearer " + modToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"note\":\"Looks great\"}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.status").value("PUBLISHED"));

        // Uploader cannot edit published book
        mockMvc.perform(put("/api/v1/studio/books/" + bookId)
                        .header("Authorization", "Bearer " + studio1)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"title\":\"Changed\",\"author\":\"Clara\",\"category\":\"Science\",\"vipOnly\":true}"))
                .andExpect(status().isBadRequest());

        // Presign endpoint rejects unsafe content type
        mockMvc.perform(post("/api/v1/storage/presign-upload")
                        .header("Authorization", "Bearer " + studio1)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {
                                  "bookId": "%s",
                                  "kind": "CHAPTER_AUDIO",
                                  "filename": "payload.exe",
                                  "contentType": "application/octet-stream"
                                }
                                """.formatted(bookId)))
                .andExpect(status().isBadRequest());

        // Non-VIP listener cannot stream VIP chapter of newly published book
        String userToken = login("user@audiobook.local", "User123!");
        mockMvc.perform(get("/api/v1/chapters/" + chapter1Id + "/stream")
                        .header("Authorization", "Bearer " + userToken))
                .andExpect(status().isForbidden());
    }

    @Test
    void playbackClampsPositionAndHidesCompletedFromContinueListening() throws Exception {
        String userToken = login("user@audiobook.local", "User123!");
        MvcResult releases = mockMvc.perform(get("/api/v1/books/new-releases"))
                .andExpect(status().isOk())
                .andReturn();
        String bookId = new JSONObject(releases.getResponse().getContentAsString())
                .getJSONArray("data").getJSONObject(0).getString("id");
        MvcResult detail = mockMvc.perform(get("/api/v1/books/" + bookId))
                .andExpect(status().isOk())
                .andReturn();
        String chapterId = new JSONObject(detail.getResponse().getContentAsString())
                .getJSONObject("data").getJSONArray("chapters").getJSONObject(0).getString("id");

        // Position beyond duration clamps cleanly
        mockMvc.perform(put("/api/v1/playback/progress")
                        .header("Authorization", "Bearer " + userToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {
                                  "bookId": "%s",
                                  "chapterId": "%s",
                                  "positionSeconds": 99999,
                                  "durationSeconds": 600,
                                  "completed": false
                                }
                                """.formatted(bookId, chapterId)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.positionSeconds").value(600));

        // Mark completed -> excluded from continue-listening, present in history
        mockMvc.perform(put("/api/v1/playback/progress")
                        .header("Authorization", "Bearer " + userToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {
                                  "bookId": "%s",
                                  "chapterId": "%s",
                                  "positionSeconds": 600,
                                  "durationSeconds": 600,
                                  "completed": true
                                }
                                """.formatted(bookId, chapterId)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.completed").value(true));

        MvcResult contRes = mockMvc.perform(get("/api/v1/playback/progress/continue-listening")
                        .header("Authorization", "Bearer " + userToken))
                .andExpect(status().isOk())
                .andReturn();
        // Seeded book1 is still incomplete, newly completed book is NOT in continue-listening
        org.assertj.core.api.Assertions.assertThat(contRes.getResponse().getContentAsString())
                .doesNotContain(bookId);

        MvcResult histRes = mockMvc.perform(get("/api/v1/playback/progress/history")
                        .header("Authorization", "Bearer " + userToken))
                .andExpect(status().isOk())
                .andReturn();
        org.assertj.core.api.Assertions.assertThat(histRes.getResponse().getContentAsString())
                .contains(bookId);
    }

    @Test
    void favoritesAreIdempotentAndBlockUnpublishedBooks() throws Exception {
        String userToken = login("user@audiobook.local", "User123!");
        Audiobook published = audiobookRepository.findTop10ByStatusOrderByPublishedAtDescCreatedAtDesc(
                BookStatus.PUBLISHED).getFirst();
        Audiobook pending = audiobookRepository.findByStatusOrderByUpdatedAtAsc(BookStatus.PENDING_REVIEW).getFirst();

        mockMvc.perform(post("/api/v1/users/me/favorites/" + pending.getId())
                        .header("Authorization", "Bearer " + userToken))
                .andExpect(status().isBadRequest());

        mockMvc.perform(post("/api/v1/users/me/favorites/" + published.getId())
                        .header("Authorization", "Bearer " + userToken))
                .andExpect(status().isOk());
        mockMvc.perform(post("/api/v1/users/me/favorites/" + published.getId())
                        .header("Authorization", "Bearer " + userToken))
                .andExpect(status().isOk());

        mockMvc.perform(get("/api/v1/books/" + published.getId())
                        .header("Authorization", "Bearer " + userToken))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.favorited").value(true));

        mockMvc.perform(delete("/api/v1/users/me/favorites/" + published.getId())
                        .header("Authorization", "Bearer " + userToken))
                .andExpect(status().isOk());

        mockMvc.perform(get("/api/v1/books/" + published.getId())
                        .header("Authorization", "Bearer " + userToken))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.favorited").value(false));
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
