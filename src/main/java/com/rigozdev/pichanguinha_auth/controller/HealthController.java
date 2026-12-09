package com.rigozdev.pichanguinha_auth.controller;

import com.rigozdev.pichanguinha_auth.dto.HealthResponse;
import com.rigozdev.pichanguinha_auth.security.RsaKeyProvider;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.responses.ApiResponse;
import io.swagger.v3.oas.annotations.tags.Tag;
import java.time.Instant;
import org.springframework.beans.factory.ObjectProvider;
import org.springframework.boot.info.BuildProperties;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/v1")
@Tag(name = "Health", description = "Estado operativo, versión desplegada y metadata de firma JWT del servicio")
public class HealthController {

	private final RsaKeyProvider keyProvider;
	private final BuildProperties buildProperties;

	public HealthController(
			RsaKeyProvider keyProvider,
			ObjectProvider<BuildProperties> buildPropertiesProvider
	) {
		this.keyProvider = keyProvider;
		this.buildProperties = buildPropertiesProvider.getIfAvailable();
	}

	@GetMapping("/health")
	@Operation(
			summary = "Consultar estado de salud de pichanguinha-auth",
			description = """
					**Finalidad:** comprobación rápida (healthcheck) para verificar desde consola, navegador, Docker o Railway que el microservicio levantó correctamente.
					**Qué devuelve:** estado `UP`, nombre del servicio, versión compilada, `keyId` activo de la llave RSA y algoritmo `RS256`.
					"""
	)
	@ApiResponse(responseCode = "200", description = "Servicio operativo")
	public HealthResponse health() {
		String version = buildProperties != null ? buildProperties.getVersion() : "dev";
		return new HealthResponse(
				"UP",
				"pichanguinha-auth",
				version,
				keyProvider.keyId(),
				"RS256",
				Instant.now()
		);
	}
}
