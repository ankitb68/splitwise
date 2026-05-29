package com.splitwise.config;

import io.swagger.v3.oas.models.OpenAPI;
import io.swagger.v3.oas.models.info.Contact;
import io.swagger.v3.oas.models.info.Info;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

@Configuration
public class OpenApiConfig {

    @Bean
    public OpenAPI splitwiseOpenAPI() {
        return new OpenAPI()
                .info(new Info()
                        .title("Splitwise API")
                        .version("1.0.0")
                        .description("""
                                REST API for tracking shared expenses between friends and family.

                                **Workflow:**
                                1. Create users via `POST /api/v1/users`
                                2. Record transactions via `POST /api/v1/transactions`
                                3. Query balances via `GET /api/v1/balances` or `GET /api/v1/balances/{userId}`
                                """)
                        .contact(new Contact().name("Splitwise Team")));
    }
}
