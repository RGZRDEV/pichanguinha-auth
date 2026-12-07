package com.rigozdev.pichanguinha_auth.config;

import io.swagger.v3.oas.models.Components;
import io.swagger.v3.oas.models.OpenAPI;
import io.swagger.v3.oas.models.info.Info;
import io.swagger.v3.oas.models.security.SecurityScheme;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

@Configuration
public class OpenApiConfig {

	@Bean
	public OpenAPI authOpenApi() {
		return new OpenAPI()
				.info(new Info()
						.title("Pichanguinha Auth API")
						.version("0.1.0")
						.description("Microservicio de identidad, JWT RS256/JWKS, sesiones HttpOnly y administración"))
				.components(new Components().addSecuritySchemes(
						"BearerAuth",
						new SecurityScheme()
								.type(SecurityScheme.Type.HTTP)
								.scheme("bearer")
								.bearerFormat("JWT")
				));
	}
}
