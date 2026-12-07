package com.rigozdev.pichanguinha_auth.controller;

import com.rigozdev.pichanguinha_auth.dto.ChangePasswordRequest;
import com.rigozdev.pichanguinha_auth.dto.SessionInfoResponse;
import com.rigozdev.pichanguinha_auth.dto.UpdateProfileRequest;
import com.rigozdev.pichanguinha_auth.dto.UserProfileResponse;
import com.rigozdev.pichanguinha_auth.security.AuthPrincipal;
import com.rigozdev.pichanguinha_auth.security.RefreshCookieHelper;
import com.rigozdev.pichanguinha_auth.service.UserProfileService;
import io.swagger.v3.oas.annotations.security.SecurityRequirement;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.validation.Valid;
import java.util.List;
import java.util.UUID;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PatchMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/v1/me")
@SecurityRequirement(name = "BearerAuth")
public class UserProfileController {

	private final UserProfileService profileService;
	private final RefreshCookieHelper cookieHelper;

	public UserProfileController(
			UserProfileService profileService,
			RefreshCookieHelper cookieHelper
	) {
		this.profileService = profileService;
		this.cookieHelper = cookieHelper;
	}

	@GetMapping("/profile")
	public UserProfileResponse getProfile(@AuthenticationPrincipal AuthPrincipal principal) {
		return profileService.getProfile(principal.userId());
	}

	@PatchMapping("/profile")
	public UserProfileResponse updateProfile(
			@AuthenticationPrincipal AuthPrincipal principal,
			@Valid @RequestBody UpdateProfileRequest request
	) {
		return profileService.updateProfile(principal.userId(), request);
	}

	@PutMapping("/password")
	public ResponseEntity<Void> changePassword(
			@AuthenticationPrincipal AuthPrincipal principal,
			@Valid @RequestBody ChangePasswordRequest request
	) {
		profileService.changePassword(principal.userId(), request);
		return ResponseEntity.noContent().build();
	}

	@GetMapping("/sessions")
	public List<SessionInfoResponse> listSessions(
			@AuthenticationPrincipal AuthPrincipal principal,
			HttpServletRequest httpRequest
	) {
		return profileService.listSessions(
				principal.userId(),
				cookieHelper.extractRefreshToken(httpRequest)
		);
	}

	@DeleteMapping("/sessions/{sessionId}")
	public ResponseEntity<Void> revokeSession(
			@AuthenticationPrincipal AuthPrincipal principal,
			@PathVariable UUID sessionId
	) {
		profileService.revokeSession(principal.userId(), sessionId);
		return ResponseEntity.noContent().build();
	}
}
