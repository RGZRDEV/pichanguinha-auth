package com.rigozdev.pichanguinha_auth.dto;

import io.swagger.v3.oas.annotations.media.Schema;
import java.time.Instant;

@Schema(description = "Estado operativo del microservicio de autenticación y metadata del par RSA activo.")
public record HealthResponse(
		@Schema(description = "Estado general del servicio (`UP` cuando está listo para recibir tráfico).", example = "UP")
		String status,
		@Schema(description = "Identificador del servicio Spring Boot.", example = "pichanguinha-auth")
		String service,
		@Schema(description = "Versión del artefacto desplegado (o `dev` si se ejecuta sin metadata de build).", example = "0.2.2")
		String version,
		@Schema(description = "Identificador `kid` de la llave RSA pública publicada en `/.well-known/jwks.json`.", example = "pichanguinha-auth-prod-1")
		String keyId,
		@Schema(description = "Algoritmo criptográfico asimétrico utilizado para firmar los Access Tokens JWT.", example = "RS256")
		String algorithm,
		@Schema(description = "Marca de tiempo UTC de la comprobación de salud.", example = "2026-12-08T22:15:00Z")
		Instant timestamp
) {}
