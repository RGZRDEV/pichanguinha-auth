package com.rigozdev.pichanguinha_auth.controller;

import com.rigozdev.pichanguinha_auth.dto.RecoveryCodesResponse;
import com.rigozdev.pichanguinha_auth.dto.TwoFactorActionRequest;
import com.rigozdev.pichanguinha_auth.dto.TwoFactorCodeRequest;
import com.rigozdev.pichanguinha_auth.dto.TwoFactorEnableResponse;
import com.rigozdev.pichanguinha_auth.dto.TwoFactorSetupResponse;
import com.rigozdev.pichanguinha_auth.dto.TwoFactorStatusResponse;
import com.rigozdev.pichanguinha_auth.security.AuthPrincipal;
import com.rigozdev.pichanguinha_auth.service.TwoFactorService;
import jakarta.validation.Valid;
import org.springframework.http.HttpStatus;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/v1/me/2fa")
public class TwoFactorController {

	private final TwoFactorService twoFactorService;

	public TwoFactorController(TwoFactorService twoFactorService) {
		this.twoFactorService = twoFactorService;
	}

	@GetMapping("/status")
	public TwoFactorStatusResponse status(@AuthenticationPrincipal AuthPrincipal principal) {
		return twoFactorService.getStatus(principal.userId());
	}

	@PostMapping("/setup")
	public TwoFactorSetupResponse setup(@AuthenticationPrincipal AuthPrincipal principal) {
		return twoFactorService.initiateSetup(principal.userId());
	}

	@PostMapping("/enable")
	public TwoFactorEnableResponse enable(
			@AuthenticationPrincipal AuthPrincipal principal,
			@Valid @RequestBody TwoFactorCodeRequest request
	) {
		return twoFactorService.enableTwoFactor(principal.userId(), request.code());
	}

	@PostMapping("/disable")
	@ResponseStatus(HttpStatus.NO_CONTENT)
	public void disable(
			@AuthenticationPrincipal AuthPrincipal principal,
			@Valid @RequestBody TwoFactorActionRequest request
	) {
		twoFactorService.disableTwoFactor(principal.userId(), request);
	}

	@PostMapping("/recovery-codes/regenerate")
	public RecoveryCodesResponse regenerateRecoveryCodes(
			@AuthenticationPrincipal AuthPrincipal principal,
			@Valid @RequestBody TwoFactorActionRequest request
	) {
		return twoFactorService.regenerateRecoveryCodes(principal.userId(), request);
	}
}
