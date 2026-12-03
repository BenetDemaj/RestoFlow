package com.pulse.shared.api;

import io.swagger.v3.oas.models.Components;
import io.swagger.v3.oas.models.OpenAPI;
import io.swagger.v3.oas.models.info.Info;
import io.swagger.v3.oas.models.security.SecurityRequirement;
import io.swagger.v3.oas.models.security.SecurityScheme;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

@Configuration
public class OpenApiConfig {

    @Bean
    public OpenAPI pulseApi() {
        final String scheme = "bearerAuth";

        return new OpenAPI()
                .info(new Info()
                        .title("Pulse POS API")
                        .version("v1")
                        .description("""
                                Platformë POS për restorante: porosi, inventar me receta, \
                                pagesa, taksa amerikane dhe raporte.

                                Autentikimi: merr një token nga POST /api/v1/auth/login, \
                                pastaj shtype butonin Authorize më lart.
                                """))
                // Deklarimi i skemës e shfaq butonin "Authorize" te Swagger UI,
                // që token-i të vendoset një herë për të gjitha thirrjet.
                .components(new Components().addSecuritySchemes(scheme,
                        new SecurityScheme()
                                .type(SecurityScheme.Type.HTTP)
                                .scheme("bearer")
                                .bearerFormat("JWT")))
                .addSecurityItem(new SecurityRequirement().addList(scheme));
    }
}