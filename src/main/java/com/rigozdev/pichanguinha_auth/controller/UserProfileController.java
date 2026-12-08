package com.rigozdev.pichanguinha_auth.controller;

import com.rigozdev.pichanguinha_auth.config.OpenApiConfig;
import com.rigozdev.pichanguinha_auth.dto.ChangePasswordRequest;
import com.rigozdev.pichanguinha_auth.dto.SessionInfoResponse;
import com.rigozdev.pichanguinha_auth.dto.UpdateProfileRequest;
import com.rigozdev.pichanguinha_auth.dto.UserProfileResponse;
import com.rigozdev.pichanguinha_auth.security.AuthPrincipal;
import com.rigozdev.pichanguinha_auth.security.RefreshCookieHelper;
import com.rigozdev.pichanguinha_auth.service.UserProfileService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.Parameter;
import io.swagger.v3.oas.annotations.responses.ApiResponse;
import io.swagger.v3.oas.annotations.responses.ApiResponses;
import io.swagger.v3.oas.annotations.security.SecurityRequirement;
import io.swagger.v3.oas.annotations.tags.Tag;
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
@SecurityRequirement(name = OpenApiConfig.BEARER_AUTH_SCHEME)
@Tag(
		name = "User Profile & Sessions",
		description = "Lectura y edición del perfil propio, cambio de contraseña y control de dispositivos/sesiones activas"
)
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
	@Operation(
			summary = "Obtener perfil de la cuenta autenticada",
			description = "Retorna datos públicos de la cuenta (`displayName`, `bio`, liga preferida, rol y estado 2FA). Nunca expone `passwordHash` ni secretos."
	)
	@ApiResponses({
			@ApiResponse(responseCode = "200", description = "Perfil obtenido"),
			@ApiResponse(responseCode = "401", description = "Bearer JWT ausente o inválido")
	})
	public UserProfileResponse getProfile(@AuthenticationPrincipal AuthPrincipal principal) {
		return profileService.getProfile(principal.userId());
	}

	@PatchMapping("/profile")
	@Operation(
			summary = "Actualizar perfil del usuario",
			description = "Actualiza `displayName`, `bio` (máx. 240 caracteres) y liga preferida. El rol permanece de solo lectura."
	)
	@ApiResponses({
			@ApiResponse(responseCode = "200", description = "Perfil actualizado"),
			@ApiResponse(responseCode = "400", description = "Datos inválidos"),
			@ApiResponse(responseCode = "401", description = "Bearer JWT ausente o inválido")
	})
	public UserProfileResponse updateProfile(
			@AuthenticationPrincipal AuthPrincipal principal,
			@Valid @RequestBody UpdateProfileRequest request
	) {
		return profileService.updateProfile(principal.userId(), request);
	}

	@PutMapping("/password")
	@Operation(
			summary = "Cambiar contraseña de la cuenta",
			description = "Verifica la contraseña actual contra `Argon2id`, valida política fuerte en la nueva clave y revoca todas las sesiones activas previas."
	)
	@ApiResponses({
			@ApiResponse(responseCode = "204", description = "Contraseña actualizada y sesiones previas revocadas"),
			@ApiResponse(responseCode = "400", description = "Nueva contraseña débil o payload inválido"),
			@ApiResponse(responseCode = "401", description = "JWT inválido o contraseña actual incorrecta")
	})
	public ResponseEntity<Void> changePassword(
			@AuthenticationPrincipal AuthPrincipal principal,
			@Valid @RequestBody ChangePasswordRequest request
	) {
		profileService.changePassword(principal.userId(), request);
		return ResponseEntity.noContent().build();
	}

	@GetMapping("/sessions")
	@Operation(
			summary = "Listar sesiones activas de la cuenta",
			description = "Devuelve los dispositivos/navegadores con refresh tokens vigentes e identifica la sesión actual mediante la cookie `pichanguinha_refresh`."
	)
	@ApiResponses({
			@ApiResponse(responseCode = "200", description = "Listado de sesiones obtenido"),
			@ApiResponse(responseCode = "401", description = "Bearer JWT ausente o inválido")
	})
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
	@Operation(
			summary = "Revocar una sesión específica",
			description = "Revoca de inmediato la familia del refresh token seleccionado (cierra ese dispositivo)."
	)
	@ApiResponses({
			@ApiResponse(responseCode = "204", description = "Sesión revocada"),
			@ApiResponse(responseCode = "401", description = "Bearer JWT ausente o inválido"),
			@ApiResponse(responseCode = "404", description = "Sesión no encontrada para este usuario")
	})
	public ResponseEntity<Void> revokeSession(
			@AuthenticationPrincipal AuthPrincipal principal,
			@Parameter(description = "UUID de la sesión a revocar")
			@PathVariable UUID sessionId
	) {
		profileService.revokeSession(principal.userId(), sessionId);
		return ResponseEntity.noContent().build();
	}
}
