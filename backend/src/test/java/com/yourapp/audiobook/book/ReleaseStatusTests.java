package com.yourapp.audiobook.book;

import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.patch;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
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
class ReleaseStatusTests {

    @Autowired
    private MockMvc mockMvc;

    @Test
    void filtersPublishedBooksByReleaseStatusAndExposesChapterCount() throws Exception {
        mockMvc.perform(get("/api/v1/books").param("releaseStatus", "ONGOING"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.items.length()").value(1))
                .andExpect(jsonPath("$.data.items[0].title").value("Midnight Harbor"))
                .andExpect(jsonPath("$.data.items[0].releaseStatus").value("ONGOING"))
                .andExpect(jsonPath("$.data.items[0].chapterCount").value(2));

        mockMvc.perform(get("/api/v1/books").param("releaseStatus", "HIATUS"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.items.length()").value(1))
                .andExpect(jsonPath("$.data.items[0].title").value("Orbital Architecture"))
                .andExpect(jsonPath("$.data.items[0].releaseStatus").value("HIATUS"));

        mockMvc.perform(get("/api/v1/books").param("releaseStatus", "COMPLETED"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.items.length()").value(1))
                .andExpect(jsonPath("$.data.items[0].title").value("Small Systems, Calm Teams"))
                .andExpect(jsonPath("$.data.items[0].releaseStatus").value("COMPLETED"));
    }

    @Test
    void studioOwnerCanChangeReleaseStatusEvenAfterPublish() throws Exception {
        String studioToken = login("studio@audiobook.local", "Studio123!");
        String userToken = login("user@audiobook.local", "User123!");

        MvcResult books = mockMvc.perform(get("/api/v1/books").param("releaseStatus", "ONGOING"))
                .andExpect(status().isOk())
                .andReturn();
        String bookId = new JSONObject(books.getResponse().getContentAsString())
                .getJSONObject("data").getJSONArray("items").getJSONObject(0).getString("id");

        // Regular listener forbidden
        mockMvc.perform(patch("/api/v1/studio/books/" + bookId + "/release-status")
                        .header("Authorization", "Bearer " + userToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"releaseStatus\": \"HIATUS\"}"))
                .andExpect(status().isForbidden());

        // Studio owner updates ONGOING -> COMPLETED
        mockMvc.perform(patch("/api/v1/studio/books/" + bookId + "/release-status")
                        .header("Authorization", "Bearer " + studioToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"releaseStatus\": \"COMPLETED\"}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.releaseStatus").value("COMPLETED"));

        // Verify filter reflects change
        mockMvc.perform(get("/api/v1/books").param("releaseStatus", "COMPLETED"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.items.length()").value(2));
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
