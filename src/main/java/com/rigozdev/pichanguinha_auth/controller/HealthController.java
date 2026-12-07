package com.rigozdev.pichanguinha_auth.controller;

import com.rigozdev.pichanguinha_auth.dto.HealthResponse;
import com.rigozdev.pichanguinha_auth.security.RsaKeyProvider;
import java.time.Instant;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.info.BuildProperties;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/v1")
public class HealthController {

	private final RsaKeyProvider keyProvider;
	private final BuildProperties buildProperties;

	public HealthController(
			RsaKeyProvider keyProvider,
			@Autowired(required = false) BuildProperties buildProperties
	) {
		this.keyProvider = keyProvider;
		this.buildProperties = buildProperties;
	}

	@GetMapping("/health")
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
