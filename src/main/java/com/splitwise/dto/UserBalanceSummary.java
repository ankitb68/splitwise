package com.splitwise.dto;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.math.BigDecimal;

/**
 * Summary of a user's net balance.
 *
 * netBalance > 0  → user is owed this amount (others owe them)
 * netBalance < 0  → user owes this amount (they owe others)
 * netBalance = 0  → fully settled
 */
@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class UserBalanceSummary {

    private Long userId;
    private String userName;
    private String email;

    /** Total amount this user has paid across all transactions */
    private BigDecimal totalPaid;

    /** Total amount this user owes across all transactions */
    private BigDecimal totalOwed;

    /** netBalance = totalPaid - totalOwed */
    private BigDecimal netBalance;

    /** Human-readable status */
    private String status;
}
