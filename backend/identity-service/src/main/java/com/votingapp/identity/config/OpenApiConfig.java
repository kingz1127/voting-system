package com.votingapp.identity.config;

import io.swagger.v3.oas.models.Components;
import io.swagger.v3.oas.models.OpenAPI;
import io.swagger.v3.oas.models.info.Info;
import io.swagger.v3.oas.models.security.SecurityRequirement;
import io.swagger.v3.oas.models.security.SecurityScheme;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

@Configuration
public class OpenApiConfig {

    private static final String SERVICE_TOKEN = "serviceToken";

    @Bean
    public OpenAPI identityOpenAPI() {
        return new OpenAPI()
                .info(new Info()
                        .title("Identity Service API")
                        .description("""
                                App Identity Number issuance and email verification.

                                This is a personal/demo project. It is NOT connected to NIMC and does
                                NOT issue or validate Nigerian National Identification Numbers.
                                """)
                        .version("v1"))
                .addSecurityItem(new SecurityRequirement().addList(SERVICE_TOKEN))
                .components(new Components()
                        .addSecuritySchemes(SERVICE_TOKEN,
                                new SecurityScheme()
                                        .type(SecurityScheme.Type.APIKEY)
                                        .in(SecurityScheme.In.HEADER)
                                        .name("X-Service-Token")
                                        .description("Required only for internal endpoints like /identity/verify. Value = IDENTITY_SERVICE_TOKEN from .env.")));
    }
}