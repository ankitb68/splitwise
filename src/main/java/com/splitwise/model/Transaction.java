package com.splitwise.model;

import jakarta.persistence.*;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.List;

/**
 * Represents a transaction where a payer splits an amount among participants.
 *
 * Example: Alice pays Rs.300 for dinner with Bob and Charlie.
 *   - payer = Alice
 *   - participants = [Alice, Bob, Charlie]
 *   - amount = 300
 *   - each owes 100 (amount / participants.size())
 *   - net effect: Bob owes Alice 100, Charlie owes Alice 100
 */
@Entity
@Table(name = "transactions")
@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class Transaction {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @ManyToOne(optional = false)
    @JoinColumn(name = "payer_id")
    private User payer;

    /**
     * All participants (including the payer). The amount is split equally among them.
     */
    @ManyToMany
    @JoinTable(
        name = "transaction_participants",
        joinColumns = @JoinColumn(name = "transaction_id"),
        inverseJoinColumns = @JoinColumn(name = "user_id")
    )
    private List<User> participants;

    @Column(nullable = false, precision = 12, scale = 2)
    private BigDecimal amount;

    @Column(nullable = false)
    private String description;

    @Column(nullable = false)
    private LocalDateTime createdAt;

    @PrePersist
    protected void onCreate() {
        createdAt = LocalDateTime.now();
    }
}
