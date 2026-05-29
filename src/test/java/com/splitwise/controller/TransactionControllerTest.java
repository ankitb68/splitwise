package com.splitwise.controller;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.splitwise.model.User;
import com.splitwise.repository.UserRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.http.MediaType;
import org.springframework.test.annotation.DirtiesContext;
import org.springframework.test.web.servlet.MockMvc;

import java.util.List;
import java.util.Map;

import static org.hamcrest.Matchers.*;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

@SpringBootTest
@AutoConfigureMockMvc
@DirtiesContext(classMode = DirtiesContext.ClassMode.BEFORE_EACH_TEST_METHOD)
class TransactionControllerTest {

    @Autowired
    private MockMvc mockMvc;

    @Autowired
    private ObjectMapper objectMapper;

    @Autowired
    private UserRepository userRepository;

    private Long aliceId, bobId, charlieId;

    @BeforeEach
    void seedUsers() {
        User alice   = userRepository.save(User.builder().name("Alice").email("alice@example.com").build());
        User bob     = userRepository.save(User.builder().name("Bob").email("bob@example.com").build());
        User charlie = userRepository.save(User.builder().name("Charlie").email("charlie@example.com").build());
        aliceId   = alice.getId();
        bobId     = bob.getId();
        charlieId = charlie.getId();
    }

    // -----------------------------------------------------------------------
    // POST /api/v1/transactions
    // -----------------------------------------------------------------------

    @Nested
    @DisplayName("POST /transactions")
    class AddTransaction {

        @Test
        @DisplayName("valid 3-way split → 201 with correct splitAmount")
        void valid3WaySplit() throws Exception {
            String body = txBody(aliceId, List.of(aliceId, bobId, charlieId), "300.00", "Dinner");

            mockMvc.perform(post("/api/v1/transactions")
                            .contentType(MediaType.APPLICATION_JSON)
                            .content(body))
                    .andExpect(status().isCreated())
                    .andExpect(jsonPath("$.id").isNumber())
                    .andExpect(jsonPath("$.payerName").value("Alice"))
                    .andExpect(jsonPath("$.amount").value(300.00))
                    .andExpect(jsonPath("$.splitAmount").value(100.00))
                    .andExpect(jsonPath("$.participantNames", hasSize(3)));
        }

        @Test
        @DisplayName("solo expense (payer = only participant) → splitAmount equals total amount")
        void soloExpense() throws Exception {
            String body = txBody(aliceId, List.of(aliceId), "50.00", "Solo lunch");

            mockMvc.perform(post("/api/v1/transactions")
                            .contentType(MediaType.APPLICATION_JSON)
                            .content(body))
                    .andExpect(status().isCreated())
                    .andExpect(jsonPath("$.splitAmount").value(50.00));
        }

        @Test
        @DisplayName("unknown payerId → 404 with resourceType in error body")
        void unknownPayer() throws Exception {
            String body = txBody(9999L, List.of(9999L, bobId), "100.00", "Test");

            mockMvc.perform(post("/api/v1/transactions")
                            .contentType(MediaType.APPLICATION_JSON)
                            .content(body))
                    .andExpect(status().isNotFound())
                    .andExpect(jsonPath("$.status").value(404))
                    .andExpect(jsonPath("$.message").value(containsString("9999")));
        }

        @Test
        @DisplayName("unknown participant ID → 404 with missing ID in message")
        void unknownParticipant() throws Exception {
            String body = txBody(aliceId, List.of(aliceId, 9999L), "100.00", "Test");

            mockMvc.perform(post("/api/v1/transactions")
                            .contentType(MediaType.APPLICATION_JSON)
                            .content(body))
                    .andExpect(status().isNotFound())
                    .andExpect(jsonPath("$.message").value(containsString("9999")));
        }

        @Test
        @DisplayName("payer not in participant list → 422 with actionable message")
        void payerNotInParticipants() throws Exception {
            String body = txBody(aliceId, List.of(bobId, charlieId), "90.00", "Groceries");

            mockMvc.perform(post("/api/v1/transactions")
                            .contentType(MediaType.APPLICATION_JSON)
                            .content(body))
                    .andExpect(status().isUnprocessableEntity())
                    .andExpect(jsonPath("$.status").value(422))
                    .andExpect(jsonPath("$.message").value(containsString("participantIds")));
        }

        @Test
        @DisplayName("duplicate participant IDs → 422")
        void duplicateParticipantIds() throws Exception {
            String body = txBody(aliceId, List.of(aliceId, bobId, bobId), "90.00", "Coffee");

            mockMvc.perform(post("/api/v1/transactions")
                            .contentType(MediaType.APPLICATION_JSON)
                            .content(body))
                    .andExpect(status().isUnprocessableEntity());
        }

        @Test
        @DisplayName("missing payerId → 400 validationErrors")
        void missingPayerId() throws Exception {
            String body = objectMapper.writeValueAsString(Map.of(
                    "participantIds", List.of(aliceId, bobId),
                    "amount", "100.00",
                    "description", "Test"
            ));

            mockMvc.perform(post("/api/v1/transactions")
                            .contentType(MediaType.APPLICATION_JSON)
                            .content(body))
                    .andExpect(status().isBadRequest())
                    .andExpect(jsonPath("$.validationErrors").isArray());
        }

        @Test
        @DisplayName("negative amount → 400")
        void negativeAmount() throws Exception {
            String body = txBody(aliceId, List.of(aliceId, bobId), "-50.00", "Invalid");

            mockMvc.perform(post("/api/v1/transactions")
                            .contentType(MediaType.APPLICATION_JSON)
                            .content(body))
                    .andExpect(status().isBadRequest());
        }

        @Test
        @DisplayName("zero amount → 400")
        void zeroAmount() throws Exception {
            String body = txBody(aliceId, List.of(aliceId, bobId), "0", "Invalid");

            mockMvc.perform(post("/api/v1/transactions")
                            .contentType(MediaType.APPLICATION_JSON)
                            .content(body))
                    .andExpect(status().isBadRequest());
        }

        @Test
        @DisplayName("blank description → 400")
        void blankDescription() throws Exception {
            String body = txBody(aliceId, List.of(aliceId, bobId), "100.00", "");

            mockMvc.perform(post("/api/v1/transactions")
                            .contentType(MediaType.APPLICATION_JSON)
                            .content(body))
                    .andExpect(status().isBadRequest());
        }

        @Test
        @DisplayName("empty participant list → 400")
        void emptyParticipants() throws Exception {
            String body = objectMapper.writeValueAsString(Map.of(
                    "payerId", aliceId,
                    "participantIds", List.of(),
                    "amount", "100.00",
                    "description", "Test"
            ));

            mockMvc.perform(post("/api/v1/transactions")
                            .contentType(MediaType.APPLICATION_JSON)
                            .content(body))
                    .andExpect(status().isBadRequest());
        }
    }

    // -----------------------------------------------------------------------
    // GET /api/v1/balances
    // -----------------------------------------------------------------------

    @Nested
    @DisplayName("GET /balances")
    class GetAllBalances {

        @Test
        @DisplayName("returns a list with one entry per seeded user")
        void returnsAllUsers() throws Exception {
            mockMvc.perform(get("/api/v1/balances"))
                    .andExpect(status().isOk())
                    .andExpect(jsonPath("$").isArray())
                    .andExpect(jsonPath("$", hasSize(3)));
        }

        @Test
        @DisplayName("fresh users with no transactions are all SETTLED UP")
        void freshUsersSettledUp() throws Exception {
            mockMvc.perform(get("/api/v1/balances"))
                    .andExpect(status().isOk())
                    .andExpect(jsonPath("$[*].status", everyItem(equalTo("SETTLED UP"))));
        }

        @Test
        @DisplayName("after a transaction, payer IS OWED and participants OWE")
        void afterTransaction_balancesUpdated() throws Exception {
            String tx = txBody(aliceId, List.of(aliceId, bobId, charlieId), "300.00", "Dinner");
            mockMvc.perform(post("/api/v1/transactions")
                    .contentType(MediaType.APPLICATION_JSON)
                    .content(tx));

            mockMvc.perform(get("/api/v1/balances"))
                    .andExpect(status().isOk())
                    .andExpect(jsonPath("$[?(@.userId == " + aliceId + ")].status",
                            hasItem(containsString("IS OWED"))))
                    .andExpect(jsonPath("$[?(@.userId == " + bobId + ")].status",
                            hasItem(containsString("OWES"))));
        }
    }

    // -----------------------------------------------------------------------
    // GET /api/v1/balances/{userId}
    // -----------------------------------------------------------------------

    @Nested
    @DisplayName("GET /balances/{userId}")
    class GetUserBalance {

        @Test
        @DisplayName("known userId returns summary with correct fields")
        void knownUser() throws Exception {
            mockMvc.perform(get("/api/v1/balances/{id}", aliceId))
                    .andExpect(status().isOk())
                    .andExpect(jsonPath("$.userId").value(aliceId))
                    .andExpect(jsonPath("$.userName").value("Alice"))
                    .andExpect(jsonPath("$.email").value("alice@example.com"))
                    .andExpect(jsonPath("$.totalPaid").exists())
                    .andExpect(jsonPath("$.netBalance").exists())
                    .andExpect(jsonPath("$.status").exists());
        }

        @Test
        @DisplayName("unknown userId → 404 with identifier in body")
        void unknownUser_returns404() throws Exception {
            mockMvc.perform(get("/api/v1/balances/9999"))
                    .andExpect(status().isNotFound())
                    .andExpect(jsonPath("$.status").value(404))
                    .andExpect(jsonPath("$.message").value(containsString("9999")));
        }

        @Test
        @DisplayName("non-numeric userId → 400 with type mismatch message")
        void nonNumericUserId_returns400() throws Exception {
            mockMvc.perform(get("/api/v1/balances/abc"))
                    .andExpect(status().isBadRequest())
                    .andExpect(jsonPath("$.status").value(400))
                    .andExpect(jsonPath("$.message").value(containsString("userId")));
        }

        @Test
        @DisplayName("alice IS OWED after paying for group")
        void aliceIsOwedAfterPayment() throws Exception {
            String tx = txBody(aliceId, List.of(aliceId, bobId, charlieId), "300.00", "Hotel");
            mockMvc.perform(post("/api/v1/transactions")
                    .contentType(MediaType.APPLICATION_JSON)
                    .content(tx));

            mockMvc.perform(get("/api/v1/balances/{id}", aliceId))
                    .andExpect(status().isOk())
                    .andExpect(jsonPath("$.netBalance").value(200.00))
                    .andExpect(jsonPath("$.status").value(containsString("IS OWED 200.00")));
        }

        @Test
        @DisplayName("bob OWES after alice paid for group")
        void bobOwesAfterAlicePaid() throws Exception {
            String tx = txBody(aliceId, List.of(aliceId, bobId, charlieId), "300.00", "Hotel");
            mockMvc.perform(post("/api/v1/transactions")
                    .contentType(MediaType.APPLICATION_JSON)
                    .content(tx));

            mockMvc.perform(get("/api/v1/balances/{id}", bobId))
                    .andExpect(status().isOk())
                    .andExpect(jsonPath("$.netBalance").value(-100.00))
                    .andExpect(jsonPath("$.status").value(containsString("OWES 100.00")));
        }
    }

    // -----------------------------------------------------------------------
    // Helpers
    // -----------------------------------------------------------------------

    private String txBody(Long payerId, List<Long> participantIds, String amount, String description)
            throws Exception {
        return objectMapper.writeValueAsString(Map.of(
                "payerId", payerId,
                "participantIds", participantIds,
                "amount", new java.math.BigDecimal(amount),
                "description", description
        ));
    }
}
