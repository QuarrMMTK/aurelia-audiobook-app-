package com.yourapp.audiobook;

import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.patch;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.yourapp.audiobook.book.AudiobookRepository;
import com.yourapp.audiobook.user.User;
import com.yourapp.audiobook.user.UserRepository;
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
class UserAndModerationTests {

    @Autowired
    private MockMvc mockMvc;

    @Autowired
    private UserRepository userRepository;

    @Autowired
    private AudiobookRepository audiobookRepository;

    @Test
    void moderationHierarchyGuardsEnforced() throws Exception {
        String modToken = login("mod@audiobook.local", "Mod123!");
        String adminToken = login("admin@audiobook.local", "Admin123!");

        User admin = userRepository.findByEmailIgnoreCase("admin@audiobook.local").orElseThrow();
        User mod = userRepository.findByEmailIgnoreCase("mod@audiobook.local").orElseThrow();

        // Moderator cannot self-moderate
        mockMvc.perform(post("/api/v1/users/" + mod.getId() + "/ban")
                        .header("Authorization", "Bearer " + modToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"reason\":\"Self ban\"}"))
                .andExpect(status().isBadRequest());

        // Moderator cannot ban SUPER_ADMIN
        mockMvc.perform(post("/api/v1/users/" + admin.getId() + "/ban")
                        .header("Authorization", "Bearer " + modToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"reason\":\"Attempt\"}"))
                .andExpect(status().isForbidden());

        // Create second moderator as SUPER_ADMIN
        MvcResult secondModRes = mockMvc.perform(post("/api/v1/users/moderators")
                        .header("Authorization", "Bearer " + adminToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {
                                  "email": "mod2@audiobook.local",
                                  "password": "ModPassword1!",
                                  "displayName": "Second Moderator"
                                }
                                """))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.data.role").value("MODERATOR"))
                .andReturn();
        String mod2Id = new JSONObject(secondModRes.getResponse().getContentAsString())
                .getJSONObject("data").getString("id");

        // Moderator cannot suspend another moderator
        mockMvc.perform(post("/api/v1/users/" + mod2Id + "/suspend")
                        .header("Authorization", "Bearer " + modToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"reason\":\"Peer conflict\",\"durationHours\":2}"))
                .andExpect(status().isForbidden());

        // SUPER_ADMIN can suspend and release moderator (testing empty release body too)
        mockMvc.perform(post("/api/v1/users/" + mod2Id + "/suspend")
                        .header("Authorization", "Bearer " + adminToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"reason\":\"Review\",\"durationHours\":12}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.status").value("SUSPENDED"));

        mockMvc.perform(post("/api/v1/users/" + mod2Id + "/release")
                        .header("Authorization", "Bearer " + adminToken))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.status").value("ACTIVE"));

        // Moderator cannot create other moderators or change roles
        mockMvc.perform(post("/api/v1/users/moderators")
                        .header("Authorization", "Bearer " + modToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {
                                  "email": "mod3@audiobook.local",
                                  "password": "ModPassword1!",
                                  "displayName": "Unauthorized"
                                }
                                """))
                .andExpect(status().isForbidden());

        mockMvc.perform(patch("/api/v1/users/" + mod2Id + "/role")
                        .header("Authorization", "Bearer " + modToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"role\":\"USER\"}"))
                .andExpect(status().isForbidden());

        // SUPER_ADMIN cannot demote themselves
        mockMvc.perform(patch("/api/v1/users/" + admin.getId() + "/role")
                        .header("Authorization", "Bearer " + adminToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"role\":\"USER\"}"))
                .andExpect(status().isBadRequest());
    }

    @Test
    void suspendAndReleaseListenerRestoresAccessAndLogsAudit() throws Exception {
        String modToken = login("mod@audiobook.local", "Mod123!");
        String adminToken = login("admin@audiobook.local", "Admin123!");
        User listener = userRepository.findByEmailIgnoreCase("user@audiobook.local").orElseThrow();

        mockMvc.perform(post("/api/v1/users/" + listener.getId() + "/suspend")
                        .header("Authorization", "Bearer " + modToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"reason\":\"Cooldown\",\"durationHours\":4}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.status").value("SUSPENDED"));

        mockMvc.perform(post("/api/v1/users/" + listener.getId() + "/release")
                        .header("Authorization", "Bearer " + modToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"reason\":\"Resolved\"}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.status").value("ACTIVE"));

        login("user@audiobook.local", "User123!");

        mockMvc.perform(get("/api/v1/audit/logs?action=USER_SUSPENDED")
                        .header("Authorization", "Bearer " + adminToken))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.items.length()").value(1));
    }

    @Test
    void contentReportsLifecycleAndValidation() throws Exception {
        String userToken = login("user@audiobook.local", "User123!");
        String modToken = login("mod@audiobook.local", "Mod123!");
        String bookId = audiobookRepository.findAll().getFirst().getId().toString();

        MvcResult created = mockMvc.perform(post("/api/v1/moderation/reports")
                        .header("Authorization", "Bearer " + userToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {
                                  "bookId": "%s",
                                  "reason": "Missing ending",
                                  "details": "Last 15 seconds clipped"
                                }
                                """.formatted(bookId)))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.data.status").value("OPEN"))
                .andReturn();
        String reportId = new JSONObject(created.getResponse().getContentAsString())
                .getJSONObject("data").getString("id");

        mockMvc.perform(get("/api/v1/moderation/reports?status=OPEN")
                        .header("Authorization", "Bearer " + modToken))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.length()").value(2));

        // Invalid status rejected by @Pattern
        mockMvc.perform(post("/api/v1/moderation/reports/" + reportId + "/resolve")
                        .header("Authorization", "Bearer " + modToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"status\":\"IGNORED\",\"resolutionNote\":\"bad\"}"))
                .andExpect(status().isBadRequest());

        mockMvc.perform(post("/api/v1/moderation/reports/" + reportId + "/resolve")
                        .header("Authorization", "Bearer " + modToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"status\":\"RESOLVED\",\"resolutionNote\":\"Audio replaced\"}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.status").value("RESOLVED"))
                .andExpect(jsonPath("$.data.resolvedAt").isNotEmpty());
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
