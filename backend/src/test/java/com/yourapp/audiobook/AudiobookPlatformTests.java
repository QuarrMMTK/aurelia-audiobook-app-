package com.yourapp.audiobook;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import org.json.JSONObject;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.http.MediaType;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.MvcResult;
import org.springframework.transaction.annotation.Transactional;

@SpringBootTest
@AutoConfigureMockMvc
@ActiveProfiles("dev")
@Transactional
class AudiobookPlatformTests {

    @Autowired
    private MockMvc mockMvc;

    @Test
    void contextLoadsAndCatalogIsAccessible() throws Exception {
        mockMvc.perform(get("/api/v1/books"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.success").value(true))
                .andExpect(jsonPath("$.data.items.length()").value(3));
    }

    @Test
    void authAndRoleEnforcementWorkEndToEnd() throws Exception {
        String userToken = login("user@audiobook.local", "User123!");
        String adminToken = login("admin@audiobook.local", "Admin123!");
        String modToken = login("mod@audiobook.local", "Mod123!");
        String studioToken = login("studio@audiobook.local", "Studio123!");

        // Regular listener cannot access audit logs or moderation queue or studio
        mockMvc.perform(get("/api/v1/audit/logs")
                        .header("Authorization", "Bearer " + userToken))
                .andExpect(status().isForbidden());
        mockMvc.perform(get("/api/v1/moderation/queue")
                        .header("Authorization", "Bearer " + userToken))
                .andExpect(status().isForbidden());
        mockMvc.perform(get("/api/v1/studio/books")
                        .header("Authorization", "Bearer " + userToken))
                .andExpect(status().isForbidden());

        // Moderator can read review queue but not audit logs or revenue
        mockMvc.perform(get("/api/v1/moderation/queue")
                        .header("Authorization", "Bearer " + modToken))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.length()").value(1));
        mockMvc.perform(get("/api/v1/audit/logs")
                        .header("Authorization", "Bearer " + modToken))
                .andExpect(status().isForbidden());
        mockMvc.perform(get("/api/v1/subscriptions/reports/revenue")
                        .header("Authorization", "Bearer " + modToken))
                .andExpect(status().isForbidden());

        // Uploader can create a draft book and bulk-add chapters
        MvcResult createResult = mockMvc.perform(post("/api/v1/studio/books")
                        .header("Authorization", "Bearer " + studioToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {
                                  "title": "Test Signals",
                                  "author": "Ada Author",
                                  "category": "Technology",
                                  "language": "en",
                                  "vipOnly": false
                                }
                                """))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.data.status").value("DRAFT"))
                .andReturn();
        String bookId = new JSONObject(createResult.getResponse().getContentAsString())
                .getJSONObject("data").getString("id");

        MvcResult bulkResult = mockMvc.perform(post("/api/v1/studio/books/" + bookId + "/chapters/bulk")
                        .header("Authorization", "Bearer " + studioToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {
                                  "chapters": [
                                    {
                                      "chapterNumber": 1,
                                      "title": "Intro",
                                      "filename": "intro.mp3",
                                      "contentType": "audio/mpeg",
                                      "durationSeconds": 180,
                                      "fileSizeBytes": 2048000,
                                      "vipOnly": false
                                    }
                                  ]
                                }
                                """))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.data[0].upload.uploadUrl").isNotEmpty())
                .andReturn();
        String chapterId = new JSONObject(bulkResult.getResponse().getContentAsString())
                .getJSONArray("data").getJSONObject(0).getJSONObject("chapter").getString("id");

        // Submit book -> Moderator approves -> Listener syncs progress
        mockMvc.perform(post("/api/v1/studio/books/" + bookId + "/submit")
                        .header("Authorization", "Bearer " + studioToken))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.status").value("PENDING_REVIEW"));

        mockMvc.perform(post("/api/v1/moderation/books/" + bookId + "/approve")
                        .header("Authorization", "Bearer " + modToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"note\": \"Clean audio\"}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.status").value("PUBLISHED"));

        mockMvc.perform(put("/api/v1/playback/progress")
                        .header("Authorization", "Bearer " + userToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {
                                  "bookId": "%s",
                                  "chapterId": "%s",
                                  "positionSeconds": 75,
                                  "durationSeconds": 180,
                                  "completed": false
                                }
                                """.formatted(bookId, chapterId)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.positionSeconds").value(75));

        // Admin can see revenue report & audit logs
        mockMvc.perform(get("/api/v1/subscriptions/reports/revenue")
                        .header("Authorization", "Bearer " + adminToken))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.totalRevenueCents").value(3498));

        mockMvc.perform(get("/api/v1/audit/logs")
                        .header("Authorization", "Bearer " + adminToken))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.totalElements").isNumber());

        // Listener cannot stream VIP chapter, VIP listener can
        MvcResult vipBooks = mockMvc.perform(get("/api/v1/books/vip-picks"))
                .andExpect(status().isOk())
                .andReturn();
        String vipBookId = new JSONObject(vipBooks.getResponse().getContentAsString())
                .getJSONArray("data").getJSONObject(0).getString("id");
        MvcResult vipDetail = mockMvc.perform(get("/api/v1/books/" + vipBookId)
                        .header("Authorization", "Bearer " + userToken))
                .andExpect(status().isOk())
                .andReturn();
        String vipChapterId = new JSONObject(vipDetail.getResponse().getContentAsString())
                .getJSONObject("data").getJSONArray("chapters").getJSONObject(0).getString("id");

        mockMvc.perform(get("/api/v1/chapters/" + vipChapterId + "/stream")
                        .header("Authorization", "Bearer " + userToken))
                .andExpect(status().isForbidden());

        String vipToken = login("vip@audiobook.local", "Vip123!");
        MvcResult streamRes = mockMvc.perform(get("/api/v1/chapters/" + vipChapterId + "/stream")
                        .header("Authorization", "Bearer " + vipToken))
                .andExpect(status().isOk())
                .andReturn();
        assertThat(new JSONObject(streamRes.getResponse().getContentAsString())
                .getJSONObject("data").getString("streamUrl")).isNotBlank();
    }

    private String login(String email, String password) throws Exception {
        MvcResult result = mockMvc.perform(post("/api/v1/auth/login")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                { "email": "%s", "password": "%s" }
                                """.formatted(email, password)))
                .andExpect(status().isOk())
                .andReturn();
        return new JSONObject(result.getResponse().getContentAsString())
                .getJSONObject("data").getString("accessToken");
    }
}
