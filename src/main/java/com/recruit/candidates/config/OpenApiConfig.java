package com.recruit.candidates.config;

import io.swagger.v3.oas.models.OpenAPI;
import io.swagger.v3.oas.models.info.Info;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

@Configuration
public class OpenApiConfig {

    @Bean
    OpenAPI candidateOpenApi() {
        return new OpenAPI().info(new Info()
                .title("Candidate Management API")
                .version("v1")
                .description("Create, view, update, delete, search and filter candidate information."));
    }
}
