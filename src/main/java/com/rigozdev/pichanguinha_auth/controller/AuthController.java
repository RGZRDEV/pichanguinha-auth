package com.rigozdev.pichanguinha_auth.controller;

import com.rigozdev.pichanguinha_auth.dto.AuthTokenResponse;
import com.rigozdev.pichanguinha_auth.dto.ForgotPasswordRequest;
import com.rigozdev.pichanguinha_auth.dto.LoginRequest;
import com.rigozdev.pichanguinha_auth.dto.MessageResponse;
import com.rigozdev.pichanguinha_auth.dto.RegisterRequest;
import com.rigozdev.pichanguinha_auth.dto.ResetPasswordRequest;
import com.rigozdev.pichanguinha_auth.dto.TwoFactorVerifyRequest;
import com.rigozdev.pichanguinha_auth.security.AuthPrincipal;
import com.rigozdev.pichanguinha_auth.security.RefreshCookieHelper;
import com.rigozdev.pichanguinha_auth.service.AuthService;
import com.rigozdev.pichanguinha_auth.service.AuthService.AuthSessionResult;
import com.rigozdev.pichanguinha_auth.service.PasswordRecoveryService;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.validation.Valid;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/v1/auth")
public class AuthController {

	private final AuthService authService;
	private final PasswordRecoveryService passwordRecoveryService;
	private final RefreshCookieHelper cookieHelper;

	public AuthController(
			AuthService authService,
			PasswordRecoveryService passwordRecoveryService,
			RefreshCookieHelper cookieHelper
	) {
		this.authService = authService;
		this.passwordRecoveryService = passwordRecoveryService;
		this.cookieHelper = cookieHelper;
	}

	@PostMapping("/register")
	public ResponseEntity<AuthTokenResponse> register(
			@Valid @RequestBody RegisterRequest request,
			HttpServletRequest httpRequest
	) {
		AuthSessionResult result = authService.register(
				request,
				httpRequest.getHeader("User-Agent"),
				httpRequest.getRemoteAddr()
		);
		return ResponseEntity.status(HttpStatus.CREATED)
				.header(HttpHeaders.SET_COOKIE, cookieHelper.buildRefreshCookie(result.rawRefreshToken()).toString())
				.body(result.response());
	}

	@PostMapping("/login")
	public ResponseEntity<AuthTokenResponse> login(
			@Valid @RequestBody LoginRequest request,
			HttpServletRequest httpRequest
	) {
		AuthSessionResult result = authService.login(
				request,
				httpRequest.getHeader("User-Agent"),
				httpRequest.getRemoteAddr()
		);
		if (result.rawRefreshToken() == null) {
			return ResponseEntity.ok(result.response());
		}
		return ResponseEntity.ok()
				.header(HttpHeaders.SET_COOKIE, cookieHelper.buildRefreshCookie(result.rawRefreshToken()).toString())
				.body(result.response());
	}

	@PostMapping("/2fa/verify")
	public ResponseEntity<AuthTokenResponse> verifyTwoFactor(
			@Valid @RequestBody TwoFactorVerifyRequest request,
			HttpServletRequest httpRequest
	) {
		AuthSessionResult result = authService.verifyTwoFactorLogin(
				request.challengeToken(),
				request.code(),
				httpRequest.getHeader("User-Agent"),
				httpRequest.getRemoteAddr()
		);
		return ResponseEntity.ok()
				.header(HttpHeaders.SET_COOKIE, cookieHelper.buildRefreshCookie(result.rawRefreshToken()).toString())
				.body(result.response());
	}

	@PostMapping("/refresh")
	public ResponseEntity<AuthTokenResponse> refresh(HttpServletRequest httpRequest) {
		String rawRefreshToken = cookieHelper.extractRefreshToken(httpRequest);
		AuthSessionResult result = authService.refresh(
				rawRefreshToken,
				httpRequest.getHeader("User-Agent"),
				httpRequest.getRemoteAddr()
		);
		return ResponseEntity.ok()
				.header(HttpHeaders.SET_COOKIE, cookieHelper.buildRefreshCookie(result.rawRefreshToken()).toString())
				.body(result.response());
	}

	@PostMapping("/logout")
	public ResponseEntity<Void> logout(HttpServletRequest httpRequest) {
		String rawRefreshToken = cookieHelper.extractRefreshToken(httpRequest);
		authService.logout(rawRefreshToken);
		return ResponseEntity.noContent()
				.header(HttpHeaders.SET_COOKIE, cookieHelper.clearRefreshCookie().toString())
				.build();
	}

	@PostMapping("/logout-all")
	public ResponseEntity<Void> logoutAll(@AuthenticationPrincipal AuthPrincipal principal) {
		authService.logoutAll(principal.userId());
		return ResponseEntity.noContent()
				.header(HttpHeaders.SET_COOKIE, cookieHelper.clearRefreshCookie().toString())
				.build();
	}

	@PostMapping("/forgot-password")
	public MessageResponse forgotPassword(@Valid @RequestBody ForgotPasswordRequest request) {
		passwordRecoveryService.requestPasswordReset(request.email());
		return new MessageResponse(
				"Si existe una cuenta asociada a ese correo, enviaremos las instrucciones para restablecer tu contraseña."
		);
	}

	@PostMapping("/reset-password")
	public MessageResponse resetPassword(@Valid @RequestBody ResetPasswordRequest request) {
		passwordRecoveryService.resetPassword(request.token(), request.newPassword());
		return new MessageResponse("Tu contraseña ha sido actualizada correctamente.");
	}
}
