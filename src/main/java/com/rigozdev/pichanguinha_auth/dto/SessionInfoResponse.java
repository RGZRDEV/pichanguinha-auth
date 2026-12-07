package com.rigozdev.pichanguinha_auth.dto;

import java.time.Instant;
import java.util.UUID;

public record SessionInfoResponse(
		UUID id,
		String userAgent,
		String ipAddress,
		Instant createdAt,
		Instant expiresAt,
		boolean current
) {}
