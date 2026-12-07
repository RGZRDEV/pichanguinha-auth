package com.rigozdev.pichanguinha_auth.dto;

public record TwoFactorStatusResponse(
		boolean totpEnabled,
		long remainingRecoveryCodes
) {}
