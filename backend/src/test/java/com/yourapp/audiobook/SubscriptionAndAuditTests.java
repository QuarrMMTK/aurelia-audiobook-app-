package com.yourapp.audiobook;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.yourapp.audiobook.subscription.VipPackage;
import com.yourapp.audiobook.subscription.VipPackageRepository;
import com.yourapp.audiobook.user.User;
import com.yourapp.audiobook.user.UserRepository;
import java.time.Instant;
import java.time.temporal.ChronoUnit;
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
class SubscriptionAndAuditTests {

    @Autowired
    private MockMvc mockMvc;

    @Autowired
    private UserRepository userRepository;

    @Autowired
    private VipPackageRepository packageRepository;

    @Test
    void packagesEndpointIsPublicAndSortedByPrice() throws Exception {
        mockMvc.perform(get("/api/v1/subscriptions/packages"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.length()").value(3))
                .andExpect(jsonPath("$.data[0].code").value("MONTHLY"))
                .andExpect(jsonPath("$.data[1].code").value("QUARTERLY"))
                .andExpect(jsonPath("$.data[2].code").value("ANNUAL"));
    }

    @Test
    void grantStacksDurationUnlocksVipAndRevokeRestoresCorrectly() throws Exception {
        String adminToken = login("admin@audiobook.local", "Admin123!");
        String listenerToken = login("user@audiobook.local", "User123!");
        User listener = userRepository.findByEmailIgnoreCase("user@audiobook.local").orElseThrow();
        VipPackage monthly = packageRepository.findByCode("MONTHLY").orElseThrow();

        // Reject grant missing both packageId and durationDays
        mockMvc.perform(post("/api/v1/subscriptions/grants")
                        .header("Authorization", "Bearer " + adminToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"userId\":\"%s\"}".formatted(listener.getId())))
                .andExpect(status().isBadRequest());

        // First grant: 30 days MONTHLY ($9.99)
        MvcResult g1 = mockMvc.perform(post("/api/v1/subscriptions/grants")
                        .header("Authorization", "Bearer " + adminToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {
                                  "userId": "%s",
                                  "packageId": "%s",
                                  "note": "First pass"
                                }
                                """.formatted(listener.getId(), monthly.getId())))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.data.amountCents").value(999))
                .andReturn();
        String grant1Id = new JSONObject(g1.getResponse().getContentAsString())
                .getJSONObject("data").getString("id");
        Instant end1 = Instant.parse(new JSONObject(g1.getResponse().getContentAsString())
                .getJSONObject("data").getString("endsAt"));

        // Listener is now PREMIUM_USER and VIP active
        mockMvc.perform(get("/api/v1/auth/me")
                        .header("Authorization", "Bearer " + listenerToken))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.role").value("PREMIUM_USER"))
                .andExpect(jsonPath("$.data.vipActive").value(true));

        // Second grant: custom 15 days ($5.00) stacks after end1
        MvcResult g2 = mockMvc.perform(post("/api/v1/subscriptions/grants")
                        .header("Authorization", "Bearer " + adminToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {
                                  "userId": "%s",
                                  "durationDays": 15,
                                  "amountCents": 500,
                                  "note": "Bonus extension"
                                }
                                """.formatted(listener.getId())))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.data.packageName").value("Custom Grant"))
                .andReturn();
        String grant2Id = new JSONObject(g2.getResponse().getContentAsString())
                .getJSONObject("data").getString("id");
        Instant end2 = Instant.parse(new JSONObject(g2.getResponse().getContentAsString())
                .getJSONObject("data").getString("endsAt"));
        assertThat(ChronoUnit.DAYS.between(end1, end2)).isEqualTo(15);

        // Revenue includes seeded (999 + 2499 = 3498) + 999 + 500 = 4997
        mockMvc.perform(get("/api/v1/subscriptions/reports/revenue")
                        .header("Authorization", "Bearer " + adminToken))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.totalRevenueCents").value(4997));

        // Revoke second grant -> still PREMIUM_USER because grant1 is active
        mockMvc.perform(post("/api/v1/subscriptions/grants/" + grant2Id + "/revoke")
                        .header("Authorization", "Bearer " + adminToken))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.status").value("REVOKED"));

        mockMvc.perform(get("/api/v1/auth/me")
                        .header("Authorization", "Bearer " + listenerToken))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.role").value("PREMIUM_USER"))
                .andExpect(jsonPath("$.data.vipActive").value(true));

        // Double revoke fails
        mockMvc.perform(post("/api/v1/subscriptions/grants/" + grant2Id + "/revoke")
                        .header("Authorization", "Bearer " + adminToken))
                .andExpect(status().isBadRequest());

        // Revoke first grant -> reverts to USER, revenue drops to 3498
        mockMvc.perform(post("/api/v1/subscriptions/grants/" + grant1Id + "/revoke")
                        .header("Authorization", "Bearer " + adminToken))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.status").value("REVOKED"));

        mockMvc.perform(get("/api/v1/auth/me")
                        .header("Authorization", "Bearer " + listenerToken))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.role").value("USER"))
                .andExpect(jsonPath("$.data.vipActive").value(false));

        mockMvc.perform(get("/api/v1/subscriptions/reports/revenue")
                        .header("Authorization", "Bearer " + adminToken))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.totalRevenueCents").value(3498));
    }

    @Test
    void auditLogSearchFiltersByActionEntityAndActor() throws Exception {
        String adminToken = login("admin@audiobook.local", "Admin123!");

        mockMvc.perform(get("/api/v1/audit/logs?action=SEED&entityType=PLATFORM&actorEmail=system")
                        .header("Authorization", "Bearer " + adminToken))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.items.length()").value(1))
                .andExpect(jsonPath("$.data.items[0].action").value("SEED_INITIALIZED"));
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
