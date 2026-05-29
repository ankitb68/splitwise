package com.splitwise.controller;

import com.splitwise.exception.DuplicateResourceException;
import com.splitwise.model.User;
import com.splitwise.repository.UserRepository;
import com.splitwise.service.TransactionService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.media.ArraySchema;
import io.swagger.v3.oas.annotations.media.Content;
import io.swagger.v3.oas.annotations.media.Schema;
import io.swagger.v3.oas.annotations.responses.ApiResponse;
import io.swagger.v3.oas.annotations.responses.ApiResponses;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import jakarta.validation.constraints.Email;
import jakarta.validation.constraints.NotBlank;
import lombok.Data;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

import java.util.List;

@RestController
@RequestMapping("/api/v1/users")
@RequiredArgsConstructor
@Tag(name = "Users", description = "Manage users in the system")
public class UserController {

    private final UserRepository userRepository;
    private final TransactionService transactionService;

    @Operation(summary = "Create a new user")
    @ApiResponses({
        @ApiResponse(responseCode = "201", description = "User created",
                content = @Content(schema = @Schema(implementation = User.class))),
        @ApiResponse(responseCode = "400", description = "Validation failed — name or email missing / invalid"),
        @ApiResponse(responseCode = "409", description = "A user with this email already exists")
    })
    @PostMapping
    public ResponseEntity<User> createUser(@Valid @RequestBody CreateUserRequest request) {
        if (userRepository.existsByEmail(request.getEmail())) {
            throw new DuplicateResourceException("User", "email", request.getEmail());
        }
        User user = User.builder()
                .name(request.getName())
                .email(request.getEmail())
                .build();
        return ResponseEntity.status(HttpStatus.CREATED).body(userRepository.save(user));
    }

    @Operation(summary = "List all users")
    @ApiResponse(responseCode = "200", description = "List of all users",
            content = @Content(array = @ArraySchema(schema = @Schema(implementation = User.class))))
    @GetMapping
    public ResponseEntity<List<User>> getAllUsers() {
        return ResponseEntity.ok(userRepository.findAll());
    }

    @Operation(summary = "Delete a user if their bill is cleared")
    @ApiResponses({
        @ApiResponse(responseCode = "204", description = "User deleted successfully"),
        @ApiResponse(responseCode = "404", description = "User not found"),
        @ApiResponse(responseCode = "422", description = "User has an outstanding balance and cannot be deleted")
    })
    @DeleteMapping("/{id}")
    public ResponseEntity<Void> deleteUser(@PathVariable Long id) {
        transactionService.deleteUserIfSettled(id);
        return ResponseEntity.noContent().build();
    }

    @Data
    @Schema(name = "CreateUserRequest", description = "Payload for creating a new user")
    static class CreateUserRequest {
        @NotBlank(message = "Name must not be blank")
        @Schema(description = "Full name of the user", example = "Alice")
        private String name;

        @NotBlank(message = "Email must not be blank")
        @Email(message = "Email must be a valid email address")
        @Schema(description = "Unique email address", example = "alice@example.com")
        private String email;
    }
}
