package com.rigozdev.pichanguinha_auth.dto;

import io.swagger.v3.oas.annotations.media.Schema;
import java.time.Instant;
import java.util.UUID;

@Schema(description = "Sesión activa asociada a un dispositivo/navegador con refresh token vigente.")
public record SessionInfoResponse(
		@Schema(description = "Identificador único UUID de la sesión (útil para revocarla individualmente).", example = "c1a9f2d0-8e4b-4b2f-a3f0-112233445566")
		UUID id,
		@Schema(description = "Cabecera User-Agent del navegador o dispositivo donde se inició la sesión.", example = "Mozilla/5.0 (Macintosh; Intel Mac OS X 10_15_7)", nullable = true)
		String userAgent,
		@Schema(description = "Dirección IP registrada al crear o renovar la sesión.", example = "190.160.10.24", nullable = true)
		String ipAddress,
		@Schema(description = "Fecha y hora UTC en que se inició o rotó esta sesión.", example = "2026-12-08T18:00:00Z")
		Instant createdAt,
		@Schema(description = "Fecha y hora UTC de expiración máxima del refresh token (por defecto 30 días).", example = "2027-01-07T18:00:00Z")
		Instant expiresAt,
		@Schema(description = "Verdadero si corresponde al dispositivo desde el que se realiza la consulta (coincide con la cookie actual).", example = "true")
		boolean current
) {}
