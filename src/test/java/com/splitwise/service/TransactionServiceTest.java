package com.splitwise.service;

import com.splitwise.dto.TransactionRequest;
import com.splitwise.dto.TransactionResponse;
import com.splitwise.dto.UserBalanceSummary;
import com.splitwise.exception.BusinessValidationException;
import com.splitwise.exception.ResourceNotFoundException;
import com.splitwise.model.Transaction;
import com.splitwise.model.User;
import com.splitwise.repository.TransactionRepository;
import com.splitwise.repository.UserRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.Collections;
import java.util.List;
import java.util.Optional;

import static org.assertj.core.api.Assertions.*;
import static org.mockito.ArgumentMatchers.*;
import static org.mockito.BDDMockito.*;

@ExtendWith(MockitoExtension.class)
class TransactionServiceTest {

    @Mock
    private TransactionRepository transactionRepository;

    @Mock
    private UserRepository userRepository;

    @InjectMocks
    private TransactionService service;

    private User alice, bob, charlie;

    @BeforeEach
    void setUp() {
        alice   = User.builder().id(1L).name("Alice").email("alice@example.com").build();
        bob     = User.builder().id(2L).name("Bob").email("bob@example.com").build();
        charlie = User.builder().id(3L).name("Charlie").email("charlie@example.com").build();
    }

    // -----------------------------------------------------------------------
    // addTransaction
    // -----------------------------------------------------------------------

    @Nested
    @DisplayName("addTransaction")
    class AddTransaction {

        @Test
        @DisplayName("happy path — 3-way split returns correct splitAmount")
        void happyPath_threeSplit() {
            TransactionRequest req = request(1L, List.of(1L, 2L, 3L), "300.00", "Dinner");
            given(userRepository.findById(1L)).willReturn(Optional.of(alice));
            given(userRepository.findAllById(List.of(1L, 2L, 3L))).willReturn(List.of(alice, bob, charlie));

            Transaction saved = transaction(1L, alice, List.of(alice, bob, charlie), "300.00");
            given(transactionRepository.save(any())).willReturn(saved);

            TransactionResponse resp = service.addTransaction(req);

            assertThat(resp.getId()).isEqualTo(1L);
            assertThat(resp.getPayerName()).isEqualTo("Alice");
            assertThat(resp.getAmount()).isEqualByComparingTo("300.00");
            assertThat(resp.getSplitAmount()).isEqualByComparingTo("100.00");
            assertThat(resp.getParticipantNames()).containsExactlyInAnyOrder("Alice", "Bob", "Charlie");
        }

        @Test
        @DisplayName("payer not found → ResourceNotFoundException with helpful message")
        void payerNotFound() {
            TransactionRequest req = request(99L, List.of(99L, 2L), "100.00", "Test");
            given(userRepository.findById(99L)).willReturn(Optional.empty());

            assertThatThrownBy(() -> service.addTransaction(req))
                    .isInstanceOf(ResourceNotFoundException.class)
                    .hasMessageContaining("99");
        }

        @Test
        @DisplayName("unknown participant ID → ResourceNotFoundException listing missing IDs")
        void unknownParticipant() {
            TransactionRequest req = request(1L, List.of(1L, 99L), "100.00", "Test");
            given(userRepository.findById(1L)).willReturn(Optional.of(alice));
            given(userRepository.findAllById(List.of(1L, 99L))).willReturn(List.of(alice));

            assertThatThrownBy(() -> service.addTransaction(req))
                    .isInstanceOf(ResourceNotFoundException.class)
                    .hasMessageContaining("99");
        }

        @Test
        @DisplayName("payer not in participant list → BusinessValidationException")
        void payerNotInParticipants() {
            TransactionRequest req = request(1L, List.of(2L, 3L), "60.00", "Groceries");
            given(userRepository.findById(1L)).willReturn(Optional.of(alice));
            given(userRepository.findAllById(List.of(2L, 3L))).willReturn(List.of(bob, charlie));

            assertThatThrownBy(() -> service.addTransaction(req))
                    .isInstanceOf(BusinessValidationException.class)
                    .hasMessageContaining("Payer")
                    .hasMessageContaining("participantIds");
        }

        @Test
        @DisplayName("duplicate participant IDs → BusinessValidationException")
        void duplicateParticipantIds() {
            TransactionRequest req = request(1L, List.of(1L, 2L, 2L), "90.00", "Coffee");
            given(userRepository.findById(1L)).willReturn(Optional.of(alice));
            given(userRepository.findAllById(List.of(1L, 2L, 2L))).willReturn(List.of(alice, bob));

            assertThatThrownBy(() -> service.addTransaction(req))
                    .isInstanceOf(BusinessValidationException.class)
                    .hasMessageContaining("duplicate");
        }

        @Test
        @DisplayName("solo expense (payer is only participant) records 100% split")
        void soloExpense() {
            TransactionRequest req = request(1L, List.of(1L), "50.00", "Solo lunch");
            given(userRepository.findById(1L)).willReturn(Optional.of(alice));
            given(userRepository.findAllById(List.of(1L))).willReturn(List.of(alice));

            Transaction saved = transaction(1L, alice, List.of(alice), "50.00");
            given(transactionRepository.save(any())).willReturn(saved);

            TransactionResponse resp = service.addTransaction(req);
            assertThat(resp.getSplitAmount()).isEqualByComparingTo("50.00");
        }
    }

    // -----------------------------------------------------------------------
    // getUserBalanceSummary
    // -----------------------------------------------------------------------

    @Nested
    @DisplayName("getUserBalanceSummary")
    class GetUserBalance {

        @Test
        @DisplayName("user paid more than owed → positive netBalance / IS OWED status")
        void userIsOwed() {
            given(userRepository.findById(1L)).willReturn(Optional.of(alice));
            given(transactionRepository.sumAmountPaidByUser(alice)).willReturn(new BigDecimal("300.00"));

            Transaction t = transaction(1L, alice, List.of(alice, bob, charlie), "300.00");
            given(transactionRepository.findByParticipant(alice)).willReturn(List.of(t));

            UserBalanceSummary summary = service.getUserBalanceSummary(1L);

            assertThat(summary.getTotalPaid()).isEqualByComparingTo("300.00");
            assertThat(summary.getTotalOwed()).isEqualByComparingTo("100.00");
            assertThat(summary.getNetBalance()).isEqualByComparingTo("200.00");
            assertThat(summary.getStatus()).startsWith("IS OWED");
        }

        @Test
        @DisplayName("user owes more than paid → negative netBalance / OWES status")
        void userOwes() {
            given(userRepository.findById(2L)).willReturn(Optional.of(bob));
            given(transactionRepository.sumAmountPaidByUser(bob)).willReturn(BigDecimal.ZERO);

            Transaction t = transaction(1L, alice, List.of(alice, bob, charlie), "300.00");
            given(transactionRepository.findByParticipant(bob)).willReturn(List.of(t));

            UserBalanceSummary summary = service.getUserBalanceSummary(2L);

            assertThat(summary.getNetBalance()).isEqualByComparingTo("-100.00");
            assertThat(summary.getStatus()).startsWith("OWES");
        }

        @Test
        @DisplayName("equal paid and owed → SETTLED UP status")
        void settledUp() {
            given(userRepository.findById(1L)).willReturn(Optional.of(alice));
            given(transactionRepository.sumAmountPaidByUser(alice)).willReturn(new BigDecimal("100.00"));

            Transaction t = transaction(1L, alice, List.of(alice), "100.00");
            given(transactionRepository.findByParticipant(alice)).willReturn(List.of(t));

            UserBalanceSummary summary = service.getUserBalanceSummary(1L);

            assertThat(summary.getNetBalance()).isEqualByComparingTo("0.00");
            assertThat(summary.getStatus()).isEqualTo("SETTLED UP");
        }

        @Test
        @DisplayName("user with no transactions has zero balances and SETTLED UP status")
        void noTransactions() {
            given(userRepository.findById(1L)).willReturn(Optional.of(alice));
            given(transactionRepository.sumAmountPaidByUser(alice)).willReturn(BigDecimal.ZERO);
            given(transactionRepository.findByParticipant(alice)).willReturn(Collections.emptyList());

            UserBalanceSummary summary = service.getUserBalanceSummary(1L);

            assertThat(summary.getTotalPaid()).isEqualByComparingTo("0.00");
            assertThat(summary.getTotalOwed()).isEqualByComparingTo("0.00");
            assertThat(summary.getStatus()).isEqualTo("SETTLED UP");
        }

        @Test
        @DisplayName("unknown userId → ResourceNotFoundException")
        void userNotFound() {
            given(userRepository.findById(99L)).willReturn(Optional.empty());

            assertThatThrownBy(() -> service.getUserBalanceSummary(99L))
                    .isInstanceOf(ResourceNotFoundException.class)
                    .hasMessageContaining("99");
        }
    }

    // -----------------------------------------------------------------------
    // getAllBalanceSummaries
    // -----------------------------------------------------------------------

    @Nested
    @DisplayName("getAllBalanceSummaries")
    class GetAllBalances {

        @Test
        @DisplayName("returns one summary per user")
        void returnsSummaryPerUser() {
            given(userRepository.findAll()).willReturn(List.of(alice, bob));
            given(transactionRepository.sumAmountPaidByUser(any())).willReturn(BigDecimal.ZERO);
            given(transactionRepository.findByParticipant(any())).willReturn(Collections.emptyList());

            List<UserBalanceSummary> summaries = service.getAllBalanceSummaries();

            assertThat(summaries).hasSize(2);
        }

        @Test
        @DisplayName("empty user table returns empty list")
        void noUsers() {
            given(userRepository.findAll()).willReturn(Collections.emptyList());

            assertThat(service.getAllBalanceSummaries()).isEmpty();
        }
    }

    // -----------------------------------------------------------------------
    // Helpers
    // -----------------------------------------------------------------------

    private TransactionRequest request(Long payerId, List<Long> participantIds, String amount, String desc) {
        TransactionRequest r = new TransactionRequest();
        r.setPayerId(payerId);
        r.setParticipantIds(participantIds);
        r.setAmount(new BigDecimal(amount));
        r.setDescription(desc);
        return r;
    }

    private Transaction transaction(Long id, User payer, List<User> participants, String amount) {
        return Transaction.builder()
                .id(id)
                .payer(payer)
                .participants(participants)
                .amount(new BigDecimal(amount))
                .description("Test expense")
                .createdAt(LocalDateTime.now())
                .build();
    }
}
