package com.splitwise.dto;

import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotEmpty;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Positive;
import lombok.Data;

import java.math.BigDecimal;
import java.util.List;

@Data
@Schema(description = "Payload for recording a new shared expense")
public class TransactionRequest {

    @NotNull(message = "Payer ID is required")
    @Schema(description = "ID of the user who paid the bill", example = "1", requiredMode = Schema.RequiredMode.REQUIRED)
    private Long payerId;

    @NotEmpty(message = "At least one participant is required")
    @Schema(description = "IDs of all users splitting the expense (must include the payer)",
            example = "[1, 2, 3]", requiredMode = Schema.RequiredMode.REQUIRED)
    private List<Long> participantIds;

    @NotNull(message = "Amount is required")
    @Positive(message = "Amount must be positive")
    @Schema(description = "Total amount paid by the payer", example = "300.00", requiredMode = Schema.RequiredMode.REQUIRED)
    private BigDecimal amount;

    @NotBlank(message = "Description is required")
    @Schema(description = "Short description of the expense", example = "Dinner at restaurant",
            requiredMode = Schema.RequiredMode.REQUIRED)
    private String description;
}
