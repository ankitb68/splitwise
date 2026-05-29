package com.splitwise.config;

import com.splitwise.model.User;
import com.splitwise.repository.UserRepository;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.boot.CommandLineRunner;
import org.springframework.stereotype.Component;

import java.util.List;

/**
 * Seeds sample users on startup for easy testing.
 * Remove this class in production.
 */
@Component
@RequiredArgsConstructor
@Slf4j
public class DataSeeder implements CommandLineRunner {

    private final UserRepository userRepository;

    @Override
    public void run(String... args) {
        List<User> users = List.of(
                User.builder().name("Alice").email("alice@example.com").build(),
                User.builder().name("Bob").email("bob@example.com").build(),
                User.builder().name("Charlie").email("charlie@example.com").build(),
                User.builder().name("Diana").email("diana@example.com").build()
        );
        userRepository.saveAll(users);
        log.info("Seeded {} users", users.size());
    }
}
