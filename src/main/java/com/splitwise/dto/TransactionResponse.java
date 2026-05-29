package com.splitwise.dto;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.List;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class TransactionResponse {

    private Long id;
    private Long payerId;
    private String payerName;
    private List<String> participantNames;
    private BigDecimal amount;
    private BigDecimal splitAmount;
    private String description;
    private LocalDateTime createdAt;
}
