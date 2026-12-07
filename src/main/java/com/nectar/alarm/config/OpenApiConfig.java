package com.nectar.alarm.config;

import io.swagger.v3.oas.models.Components;
import io.swagger.v3.oas.models.OpenAPI;
import io.swagger.v3.oas.models.info.Info;
import io.swagger.v3.oas.models.security.SecurityRequirement;
import io.swagger.v3.oas.models.security.SecurityScheme;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

/**
 * Configures OpenAPI 3 specification and Swagger UI with global {@code X-API-Key} authentication.
 */
@Configuration
public class OpenApiConfig {

    private static final String SECURITY_SCHEME_NAME = "X-API-Key";

    @Bean
    public OpenAPI nectarOpenApi() {
        return new OpenAPI()
                .info(new Info()
                        .title("Nectar Sensor Alarm & CMMS API")
                        .version("1.0.0")
                        .description("Ingests heterogeneous building sensor telemetry into UTC readings, "
                                + "evaluates data-driven alarm rules, and manages CMMS maintenance work orders."))
                .addSecurityItem(new SecurityRequirement().addList(SECURITY_SCHEME_NAME))
                .components(new Components()
                        .addSecuritySchemes(SECURITY_SCHEME_NAME, new SecurityScheme()
                                .name(SECURITY_SCHEME_NAME)
                                .type(SecurityScheme.Type.APIKEY)
                                .in(SecurityScheme.In.HEADER)));
    }
}
