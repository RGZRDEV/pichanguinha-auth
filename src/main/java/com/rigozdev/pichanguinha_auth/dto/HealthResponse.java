package com.rigozdev.pichanguinha_auth.dto;

import java.time.Instant;

public record HealthResponse(
		String status,
		String service,
		String version,
		String keyId,
		String algorithm,
		Instant timestamp
) {}
