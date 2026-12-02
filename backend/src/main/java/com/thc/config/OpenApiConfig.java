package com.thc.config;

import io.swagger.v3.oas.models.Components;
import io.swagger.v3.oas.models.OpenAPI;
import io.swagger.v3.oas.models.info.Contact;
import io.swagger.v3.oas.models.info.Info;
import io.swagger.v3.oas.models.security.SecurityRequirement;
import io.swagger.v3.oas.models.security.SecurityScheme;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

@Configuration
public class OpenApiConfig {

    @Bean
    public OpenAPI telehealthOpenApi() {
        final String schemeName = "bearerAuth";
        return new OpenAPI()
                .info(new Info()
                        .title("Tele Health Connect (J23) REST API")
                        .version("v1.0.0")
                        .description("Virtual healthcare platform API covering Auth/RBAC, Doctor & Patient Profiles, " +
                                "Double-Booking-Safe Scheduling, WebRTC Room Signaling, Digital Prescriptions, " +
                                "Consultation Messaging, and Sandbox Billing & Invoicing.")
                        .contact(new Contact().name("Sneha Giroti — ABES Engineering College (Project J23)")))
                .addSecurityItem(new SecurityRequirement().addList(schemeName))
                .components(new Components()
                        .addSecuritySchemes(schemeName, new SecurityScheme()
                                .name(schemeName)
                                .type(SecurityScheme.Type.HTTP)
                                .scheme("bearer")
                                .bearerFormat("JWT")));
    }
}
