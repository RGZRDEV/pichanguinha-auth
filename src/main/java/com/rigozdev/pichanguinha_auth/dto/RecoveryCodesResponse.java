package com.rigozdev.pichanguinha_auth.dto;

import java.util.List;

public record RecoveryCodesResponse(
		List<String> recoveryCodes
) {}
