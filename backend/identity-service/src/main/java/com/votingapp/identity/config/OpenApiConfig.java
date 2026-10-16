package com.votingapp.identity.config;

import io.swagger.v3.oas.models.OpenAPI;
import io.swagger.v3.oas.models.info.Info;
import io.swagger.v3.oas.models.info.License;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

@Configuration
public class OpenApiConfig {

    @Bean
    public OpenAPI identityOpenAPI() {
        return new OpenAPI().info(new Info()
                .title("Identity Service API")
                .description("""
                        App Identity Number issuance for the Nigerian Political Voting System.

                        This is a personal/demo project. It is NOT connected to NIMC and does
                        NOT issue or validate Nigerian National Identification Numbers.
                        """)
                .version("v1")
                .license(new License()
                        .name("Personal project — not licensed for production election use")));
    }
}