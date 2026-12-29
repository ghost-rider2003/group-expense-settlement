package com.groupsettle.web;

import static org.hamcrest.Matchers.hasSize;
import static org.hamcrest.Matchers.is;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.http.MediaType;
import org.springframework.test.context.TestPropertySource;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.MvcResult;

@SpringBootTest
@AutoConfigureMockMvc
@TestPropertySource(properties = {
        "spring.datasource.url=jdbc:h2:mem:testdb;MODE=PostgreSQL;DATABASE_TO_LOWER=TRUE;DB_CLOSE_DELAY=-1"
})
class TripControllerIntegrationTest {

    @Autowired
    private MockMvc mockMvc;

    @Autowired
    private ObjectMapper objectMapper;

    @Test
    void fullTripLifecycleApiToDatabaseToEngine() throws Exception {
        // 1. Create Trip
        String createBody = objectMapper.writeValueAsString(Map.of(
                "name", "Goa Trip",
                "creatorName", "Harshal",
                "initialMemberNames", List.of("Amit", "Rahul", "Sameer", "Pratik")));

        MvcResult createRes = mockMvc.perform(post("/api/trips")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(createBody))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.trip.name", is("Goa Trip")))
                .andExpect(jsonPath("$.members", hasSize(5)))
                .andReturn();

        JsonNode created = objectMapper.readTree(createRes.getResponse().getContentAsString());
        String tripId = created.get("trip").get("id").asText();
        String token = created.get("trip").get("activeInviteToken").asText();

        Map<String, String> idByName = new HashMap<>();
        for (JsonNode m : created.get("members")) {
            idByName.put(m.get("displayName").asText(), m.get("id").asText());
        }

        // 2. Join via invite token (existing member returns same member), then regenerate & verify old token revoked
        mockMvc.perform(post("/api/invites/" + token + "/join")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"displayName\":\"Amit\"}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.tripId", is(tripId)));

        mockMvc.perform(post("/api/trips/" + tripId + "/invites"))
                .andExpect(status().isOk());

        mockMvc.perform(post("/api/invites/" + token + "/join")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"displayName\":\"Guest\"}"))
                .andExpect(status().isNotFound());

        // 3. Add ₹17,400 multi-payer equal expense
        String addExpBody = objectMapper.writeValueAsString(Map.of(
                "description", "Group Trip Bulk",
                "category", "General",
                "totalAmountPaise", 1740000L,
                "splitType", "EQUAL",
                "payers", List.of(
                        Map.of("memberId", idByName.get("Harshal"), "amountPaise", 1200000L),
                        Map.of("memberId", idByName.get("Amit"), "amountPaise", 240000L),
                        Map.of("memberId", idByName.get("Rahul"), "amountPaise", 300000L)),
                "participantIds", List.copyOf(idByName.values()),
                "splitInputs", List.of(),
                "actor", "Harshal"));

        MvcResult expRes = mockMvc.perform(post("/api/trips/" + tripId + "/expenses")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(addExpBody))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.totalExpenditurePaise", is(1740000)))
                .andExpect(jsonPath("$.settlements", hasSize(4)))
                .andReturn();

        JsonNode afterExp = objectMapper.readTree(expRes.getResponse().getContentAsString());
        String expenseId = afterExp.get("expenses").get(0).get("id").asText();
        JsonNode firstTransfer = afterExp.get("settlements").get(0);

        // 4. Mark first settlement PAID
        String markPaidBody = objectMapper.writeValueAsString(Map.of(
                "fromMemberId", firstTransfer.get("fromMemberId").asText(),
                "toMemberId", firstTransfer.get("toMemberId").asText(),
                "amountPaise", firstTransfer.get("amountPaise").asLong(),
                "actor", "Sameer"));

        mockMvc.perform(post("/api/trips/" + tripId + "/settlements/mark-paid")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(markPaidBody))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.settlements[0].status", is("PAID")));

        // 5. Edit expense -> recalculates total
        String editExpBody = objectMapper.writeValueAsString(Map.of(
                "description", "Group Trip Updated",
                "category", "Stay",
                "totalAmountPaise", 50000L,
                "splitType", "EQUAL",
                "payers", List.of(Map.of("memberId", idByName.get("Harshal"), "amountPaise", 50000L)),
                "participantIds", List.copyOf(idByName.values()),
                "splitInputs", List.of(),
                "actor", "Harshal"));

        mockMvc.perform(put("/api/expenses/" + expenseId)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(editExpBody))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.totalExpenditurePaise", is(50000)));

        // 6. Reject invalid exact split
        String badExpBody = objectMapper.writeValueAsString(Map.of(
                "description", "Bad Split",
                "category", "Food",
                "totalAmountPaise", 10000L,
                "splitType", "EXACT",
                "payers", List.of(Map.of("memberId", idByName.get("Harshal"), "amountPaise", 10000L)),
                "participantIds", List.of(idByName.get("Harshal"), idByName.get("Amit")),
                "splitInputs", List.of(1000L, 2000L),
                "actor", "Harshal"));

        mockMvc.perform(post("/api/trips/" + tripId + "/expenses")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(badExpBody))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.error", is("VALIDATION_ERROR")));

        // 7. Delete expense -> back to 0 expenditure and 0 settlements
        mockMvc.perform(delete("/api/expenses/" + expenseId + "?actor=Harshal"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.totalExpenditurePaise", is(0)))
                .andExpect(jsonPath("$.settlements", hasSize(0)));

        // 8. Verify home HTML loads
        mockMvc.perform(get("/"))
                .andExpect(status().isOk());
    }
}
