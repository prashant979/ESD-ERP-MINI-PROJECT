package com.esd.erp.config;

import io.swagger.v3.oas.models.Components;
import io.swagger.v3.oas.models.OpenAPI;
import io.swagger.v3.oas.models.info.Info;
import io.swagger.v3.oas.models.security.SecurityRequirement;
import io.swagger.v3.oas.models.security.SecurityScheme;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

/** Swagger UI at http://localhost:8080/swagger-ui.html */
@Configuration
public class OpenApiConfig {

    public static final String BEARER = "bearerAuth";

    @Bean
    public OpenAPI academicErpOpenApi() {
        return new OpenAPI()
                .info(new Info()
                        .title("Academic ERP - 8.6 Placement Student Selection")
                        .version("1.0")
                        .description("""
                                How to authorize:
                                1. Sign in on the React app (http://localhost:5173) with Google.
                                2. Copy the token shown under your name -> "Copy API token".
                                3. Click **Authorize** here and paste it (without the word Bearer).

                                Roles: **ADMIN** can select / unselect students. **USER** is read-only.
                                """))
                .addSecurityItem(new SecurityRequirement().addList(BEARER))
                .components(new Components().addSecuritySchemes(BEARER,
                        new SecurityScheme()
                                .type(SecurityScheme.Type.HTTP)
                                .scheme("bearer")
                                .bearerFormat("JWT")));
    }
}
