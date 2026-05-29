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
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.util.List;
import java.util.stream.Collectors;

@Service
@RequiredArgsConstructor
public class TransactionService {

    private final TransactionRepository transactionRepository;
    private final UserRepository userRepository;

    @Transactional
    public TransactionResponse addTransaction(TransactionRequest request) {
        User payer = userRepository.findById(request.getPayerId())
                .orElseThrow(() -> new ResourceNotFoundException("User (payer)", request.getPayerId()));

        // Detect any participant IDs that don't exist
        List<Long> requestedIds = request.getParticipantIds();
        List<User> participants = userRepository.findAllById(requestedIds);

        if (participants.size() != requestedIds.size()) {
            List<Long> foundIds = participants.stream().map(User::getId).collect(Collectors.toList());
            List<Long> missingIds = requestedIds.stream()
                    .filter(id -> !foundIds.contains(id))
                    .collect(Collectors.toList());
            throw new ResourceNotFoundException("Participant(s)", missingIds.toString());
        }

        // Participant list must contain duplicate IDs check
        List<Long> uniqueIds = requestedIds.stream().distinct().collect(Collectors.toList());
        if (uniqueIds.size() != requestedIds.size()) {
            throw new BusinessValidationException(
                    "Participant list contains duplicate user IDs. Each participant must appear only once.");
        }

        if (participants.stream().noneMatch(p -> p.getId().equals(payer.getId()))) {
            throw new BusinessValidationException(
                    "Payer (userId=" + payer.getId() + ") must be included in the participant list. "
                            + "Add the payer's ID to 'participantIds'.");
        }

        Transaction transaction = Transaction.builder()
                .payer(payer)
                .participants(participants)
                .amount(request.getAmount())
                .description(request.getDescription())
                .build();

        return toResponse(transactionRepository.save(transaction));
    }

    @Transactional(readOnly = true)
    public List<UserBalanceSummary> getAllBalanceSummaries() {
        return userRepository.findAll()
                .stream()
                .map(this::buildSummary)
                .collect(Collectors.toList());
    }

    @Transactional(readOnly = true)
    public UserBalanceSummary getUserBalanceSummary(Long userId) {
        User user = userRepository.findById(userId)
                .orElseThrow(() -> new ResourceNotFoundException("User", userId));
        return buildSummary(user);
    }

    private UserBalanceSummary buildSummary(User user) {
        BigDecimal totalPaid = transactionRepository.sumAmountPaidByUser(user);

        List<Transaction> participated = transactionRepository.findByParticipant(user);
        BigDecimal totalOwed = participated.stream()
                .map(t -> t.getAmount().divide(
                        BigDecimal.valueOf(t.getParticipants().size()), 2, RoundingMode.HALF_UP))
                .reduce(BigDecimal.ZERO, BigDecimal::add);

        BigDecimal netBalance = totalPaid.subtract(totalOwed);

        String status;
        if (netBalance.compareTo(BigDecimal.ZERO) > 0) {
            status = "IS OWED " + netBalance.setScale(2, RoundingMode.HALF_UP);
        } else if (netBalance.compareTo(BigDecimal.ZERO) < 0) {
            status = "OWES " + netBalance.abs().setScale(2, RoundingMode.HALF_UP);
        } else {
            status = "SETTLED UP";
        }

        return UserBalanceSummary.builder()
                .userId(user.getId())
                .userName(user.getName())
                .email(user.getEmail())
                .totalPaid(totalPaid.setScale(2, RoundingMode.HALF_UP))
                .totalOwed(totalOwed.setScale(2, RoundingMode.HALF_UP))
                .netBalance(netBalance.setScale(2, RoundingMode.HALF_UP))
                .status(status)
                .build();
    }

    @Transactional
    public void deleteUserIfSettled(Long userId) {
        User user = userRepository.findById(userId)
                .orElseThrow(() -> new ResourceNotFoundException("User", userId));

        UserBalanceSummary summary = buildSummary(user);
        if (summary.getNetBalance().compareTo(BigDecimal.ZERO) != 0) {
            throw new BusinessValidationException(
                    "Cannot delete user (userId=" + userId + "): outstanding balance of "
                            + summary.getNetBalance().abs() + ". Settle all dues before deleting.");
        }

        transactionRepository.findByParticipant(user).forEach(t -> t.getParticipants().remove(user));
        transactionRepository.findByPayer(user).forEach(t -> {
            // Orphan cleanup is handled by cascade; just clear payer ref isn't enough —
            // delete payer-owned transactions to keep data consistent.
            transactionRepository.delete(t);
        });
        userRepository.delete(user);
    }

    private TransactionResponse toResponse(Transaction t) {
        BigDecimal splitAmount = t.getAmount().divide(
                BigDecimal.valueOf(t.getParticipants().size()), 2, RoundingMode.HALF_UP);

        return TransactionResponse.builder()
                .id(t.getId())
                .payerId(t.getPayer().getId())
                .payerName(t.getPayer().getName())
                .participantNames(t.getParticipants().stream().map(User::getName).collect(Collectors.toList()))
                .amount(t.getAmount())
                .splitAmount(splitAmount)
                .description(t.getDescription())
                .createdAt(t.getCreatedAt())
                .build();
    }
}
