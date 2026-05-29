package com.splitwise.controller;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.splitwise.model.Transaction;
import com.splitwise.model.User;
import com.splitwise.repository.TransactionRepository;
import com.splitwise.repository.UserRepository;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.http.MediaType;
import org.springframework.test.annotation.DirtiesContext;
import org.springframework.test.web.servlet.MockMvc;

import java.math.BigDecimal;
import java.util.List;
import java.util.Map;

import static org.hamcrest.Matchers.*;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

@SpringBootTest
@AutoConfigureMockMvc
@DirtiesContext(classMode = DirtiesContext.ClassMode.BEFORE_EACH_TEST_METHOD)
class UserControllerTest {

    @Autowired
    private MockMvc mockMvc;

    @Autowired
    private ObjectMapper objectMapper;

    @Autowired
    private UserRepository userRepository;

    @Autowired
    private TransactionRepository transactionRepository;

    // -----------------------------------------------------------------------
    // POST /api/v1/users
    // -----------------------------------------------------------------------

    @Test
    @DisplayName("POST /users — creates user and returns 201 with body")
    void createUser_success() throws Exception {
        mockMvc.perform(post("/api/v1/users")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(json("Eve", "eve@example.com")))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.id").isNumber())
                .andExpect(jsonPath("$.name").value("Eve"))
                .andExpect(jsonPath("$.email").value("eve@example.com"));
    }

    @Test
    @DisplayName("POST /users — duplicate email returns 409 with conflictField in body")
    void createUser_duplicateEmail_returns409() throws Exception {
        userRepository.save(User.builder().name("Alice").email("alice@example.com").build());

        mockMvc.perform(post("/api/v1/users")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(json("Alice2", "alice@example.com")))
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.status").value(409))
                .andExpect(jsonPath("$.conflictField").value("email"))
                .andExpect(jsonPath("$.message").value(containsString("alice@example.com")));
    }

    @Test
    @DisplayName("POST /users — missing name returns 400 with validationErrors")
    void createUser_missingName_returns400() throws Exception {
        mockMvc.perform(post("/api/v1/users")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"email\":\"test@test.com\"}"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.status").value(400))
                .andExpect(jsonPath("$.validationErrors").isArray());
    }

    @Test
    @DisplayName("POST /users — missing email returns 400")
    void createUser_missingEmail_returns400() throws Exception {
        mockMvc.perform(post("/api/v1/users")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"name\":\"Bob\"}"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.status").value(400));
    }

    @Test
    @DisplayName("POST /users — invalid email format returns 400")
    void createUser_invalidEmail_returns400() throws Exception {
        mockMvc.perform(post("/api/v1/users")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(json("Bob", "not-an-email")))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.validationErrors[0].field").value("email"));
    }

    @Test
    @DisplayName("POST /users — blank name returns 400 with field error")
    void createUser_blankName_returns400() throws Exception {
        mockMvc.perform(post("/api/v1/users")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(json("  ", "valid@email.com")))
                .andExpect(status().isBadRequest());
    }

    // -----------------------------------------------------------------------
    // GET /api/v1/users
    // -----------------------------------------------------------------------

    @Test
    @DisplayName("GET /users — returns list of seeded users")
    void getAllUsers_returnsList() throws Exception {
        mockMvc.perform(get("/api/v1/users"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$").isArray())
                .andExpect(jsonPath("$", hasSize(greaterThanOrEqualTo(0))));
    }

    @Test
    @DisplayName("GET /users — created user appears in list")
    void getAllUsers_includesCreatedUser() throws Exception {
        userRepository.save(User.builder().name("Zara").email("zara@example.com").build());

        mockMvc.perform(get("/api/v1/users"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$[?(@.email == 'zara@example.com')]").exists());
    }

    // -----------------------------------------------------------------------
    // DELETE /api/v1/users/{id}
    // -----------------------------------------------------------------------

    @Test
    @DisplayName("DELETE /users/{id} — settled user is deleted, returns 204")
    void deleteUser_settled_returns204() throws Exception {
        User user = userRepository.save(User.builder().name("Settled Sam").email("sam@example.com").build());

        mockMvc.perform(delete("/api/v1/users/{id}", user.getId()))
                .andExpect(status().isNoContent());

        assertFalse(userRepository.existsById(user.getId()));
    }

    @Test
    @DisplayName("DELETE /users/{id} — non-existent user returns 404")
    void deleteUser_notFound_returns404() throws Exception {
        mockMvc.perform(delete("/api/v1/users/{id}", 999999L))
                .andExpect(status().isNotFound());
    }

    @Test
    @DisplayName("DELETE /users/{id} — user with outstanding balance returns 422")
    void deleteUser_outstandingBalance_returns422() throws Exception {
        User payer = userRepository.save(User.builder().name("Rich Rick").email("rick@example.com").build());
        User participant = userRepository.save(User.builder().name("Owes Owen").email("owen@example.com").build());

        transactionRepository.save(Transaction.builder()
                .payer(payer)
                .participants(List.of(payer, participant))
                .amount(new BigDecimal("100.00"))
                .description("Dinner")
                .build());

        // participant owes money — cannot be deleted
        mockMvc.perform(delete("/api/v1/users/{id}", participant.getId()))
                .andExpect(status().isUnprocessableEntity())
                .andExpect(jsonPath("$.message").value(containsString("outstanding balance")));
    }

    @Test
    @DisplayName("DELETE /users/{id} — payer with unsettled transaction returns 422")
    void deleteUser_payerWithUnsettledTransaction_returns422() throws Exception {
        User payer = userRepository.save(User.builder().name("Paying Pete").email("pete@example.com").build());
        User participant = userRepository.save(User.builder().name("Debtor Dan").email("dan@example.com").build());

        transactionRepository.save(Transaction.builder()
                .payer(payer)
                .participants(List.of(payer, participant))
                .amount(new BigDecimal("60.00"))
                .description("Lunch")
                .build());

        // payer is owed money — cannot be deleted
        mockMvc.perform(delete("/api/v1/users/{id}", payer.getId()))
                .andExpect(status().isUnprocessableEntity())
                .andExpect(jsonPath("$.message").value(containsString("outstanding balance")));
    }

    // -----------------------------------------------------------------------
    // Helpers
    // -----------------------------------------------------------------------

    private String json(String name, String email) throws Exception {
        return objectMapper.writeValueAsString(Map.of("name", name, "email", email));
    }
}
