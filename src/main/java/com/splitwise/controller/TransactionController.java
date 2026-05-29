package com.splitwise.controller;

import com.splitwise.dto.TransactionRequest;
import com.splitwise.dto.TransactionResponse;
import com.splitwise.dto.UserBalanceSummary;
import com.splitwise.service.TransactionService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.Parameter;
import io.swagger.v3.oas.annotations.media.ArraySchema;
import io.swagger.v3.oas.annotations.media.Content;
import io.swagger.v3.oas.annotations.media.Schema;
import io.swagger.v3.oas.annotations.responses.ApiResponse;
import io.swagger.v3.oas.annotations.responses.ApiResponses;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

import java.util.List;

@RestController
@RequestMapping("/api/v1")
@RequiredArgsConstructor
@Tag(name = "Transactions & Balances", description = "Record expenses and query who owes whom")
public class TransactionController {

    private final TransactionService transactionService;

    @Operation(summary = "Get balance summary for all users",
               description = "Returns net balance (total paid minus total owed) for every user in the system.")
    @ApiResponse(responseCode = "200", description = "Balance summaries returned",
            content = @Content(array = @ArraySchema(schema = @Schema(implementation = UserBalanceSummary.class))))
    @GetMapping("/balances")
    public ResponseEntity<List<UserBalanceSummary>> getAllBalances() {
        return ResponseEntity.ok(transactionService.getAllBalanceSummaries());
    }

    @Operation(summary = "Get balance summary for a specific user")
    @ApiResponses({
        @ApiResponse(responseCode = "200", description = "Balance summary returned",
                content = @Content(schema = @Schema(implementation = UserBalanceSummary.class))),
        @ApiResponse(responseCode = "400", description = "userId is not a valid number"),
        @ApiResponse(responseCode = "404", description = "User not found")
    })
    @GetMapping("/balances/{userId}")
    public ResponseEntity<UserBalanceSummary> getUserBalance(
            @Parameter(description = "ID of the user", example = "1")
            @PathVariable Long userId) {
        return ResponseEntity.ok(transactionService.getUserBalanceSummary(userId));
    }

    @Operation(summary = "Add a new transaction (split an expense)",
               description = """
                       Records that the payer paid `amount` on behalf of all `participantIds`.
                       The cost is split equally. The payer must appear in `participantIds`.
                       """)
    @ApiResponses({
        @ApiResponse(responseCode = "201", description = "Transaction recorded",
                content = @Content(schema = @Schema(implementation = TransactionResponse.class))),
        @ApiResponse(responseCode = "400", description = "Validation error in request body"),
        @ApiResponse(responseCode = "404", description = "Payer or one or more participants not found"),
        @ApiResponse(responseCode = "422", description = "Business rule violation (e.g. payer not in participants, duplicate IDs)")
    })
    @PostMapping("/transactions")
    public ResponseEntity<TransactionResponse> addTransaction(@Valid @RequestBody TransactionRequest request) {
        return ResponseEntity.status(HttpStatus.CREATED)
                .body(transactionService.addTransaction(request));
    }
}
