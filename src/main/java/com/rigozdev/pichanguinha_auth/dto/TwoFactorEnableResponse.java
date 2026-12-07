package com.rigozdev.pichanguinha_auth.dto;

import java.util.List;

public record TwoFactorEnableResponse(
		boolean totpEnabled,
		List<String> recoveryCodes
) {}
