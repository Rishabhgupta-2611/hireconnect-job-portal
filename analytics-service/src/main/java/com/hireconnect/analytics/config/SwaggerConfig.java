package com.hireconnect.analytics.config;

import io.swagger.v3.oas.models.OpenAPI;
import io.swagger.v3.oas.models.info.Contact;
import io.swagger.v3.oas.models.info.Info;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

@Configuration
public class SwaggerConfig {

    @Bean
    public OpenAPI analyticsOpenAPI() {

        return new OpenAPI()
                .info(new Info()
                        .title("HireConnect Analytics Service API")
                        .version("1.0.0")
                        .description("Analytics APIs for recruiter dashboards, per-job metrics, and platform-wide reporting.")
                        .contact(new Contact()
                                .name("HireConnect Team")
                                .email("support@hireconnect.com")));
    }
}
