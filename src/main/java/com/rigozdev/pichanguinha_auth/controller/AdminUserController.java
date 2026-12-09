package com.rigozdev.pichanguinha_auth.controller;

import com.rigozdev.pichanguinha_auth.config.OpenApiConfig;
import com.rigozdev.pichanguinha_auth.dto.AdminUserResponse;
import com.rigozdev.pichanguinha_auth.dto.PageResponse;
import com.rigozdev.pichanguinha_auth.dto.UpdateRoleRequest;
import com.rigozdev.pichanguinha_auth.dto.UpdateStatusRequest;
import com.rigozdev.pichanguinha_auth.security.AuthPrincipal;
import com.rigozdev.pichanguinha_auth.service.AdminUserService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.Parameter;
import io.swagger.v3.oas.annotations.responses.ApiResponse;
import io.swagger.v3.oas.annotations.responses.ApiResponses;
import io.swagger.v3.oas.annotations.security.SecurityRequirement;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import java.util.UUID;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PatchMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/v1/admin/users")
@SecurityRequirement(name = OpenApiConfig.BEARER_AUTH_SCHEME)
@Tag(
		name = "Admin — User Management",
		description = "Administración paginada de cuentas, roles (`USER` / `ADMIN`) y suspensión (exclusivo para rol `ADMIN`)"
)
public class AdminUserController {

	private final AdminUserService adminUserService;

	public AdminUserController(AdminUserService adminUserService) {
		this.adminUserService = adminUserService;
	}

	@GetMapping
	@Operation(
			summary = "Listar y buscar usuarios de forma paginada",
			description = """
					**Finalidad:** poblar el panel administrativo `/admin/usuarios` (acceso exclusivo para rol `ADMIN`).
					**Cómo funciona:** pagina las cuentas registradas ordenadas por creación y permite filtrar opcionalmente con el parámetro `q` por correo electrónico, nombre de usuario o nombre visible.
					"""
	)
	@ApiResponses({
			@ApiResponse(responseCode = "200", description = "Página de usuarios obtenida"),
			@ApiResponse(responseCode = "401", description = "Bearer JWT ausente o inválido"),
			@ApiResponse(responseCode = "403", description = "Acceso denegado: requiere rol `ADMIN`")
	})
	public PageResponse<AdminUserResponse> listUsers(
			@Parameter(description = "Número de página (base 0)", example = "0")
			@RequestParam(defaultValue = "0") int page,
			@Parameter(description = "Cantidad de elementos por página", example = "20")
			@RequestParam(defaultValue = "20") int size,
			@Parameter(description = "Filtro opcional por email, username o nombre visible", example = "hincha")
			@RequestParam(required = false) String q
	) {
		return adminUserService.listUsers(page, size, q);
	}

	@PatchMapping("/{userId}/role")
	@Operation(
			summary = "Cambiar rol de un usuario (`USER` ↔ `ADMIN`)",
			description = """
					**Finalidad:** promover un usuario a administrador o degradarlo a usuario estándar desde `/admin/usuarios`.
					**Efecto:** actualiza la columna `role` en PostgreSQL; el cambio se reflejará en el claim `role` la próxima vez que el usuario inicie sesión o ejecute `/refresh`.
					"""
	)
	@ApiResponses({
			@ApiResponse(responseCode = "200", description = "Rol actualizado"),
			@ApiResponse(responseCode = "400", description = "Rol inválido"),
			@ApiResponse(responseCode = "401", description = "Bearer JWT ausente o inválido"),
			@ApiResponse(responseCode = "403", description = "Acceso denegado: requiere rol `ADMIN`"),
			@ApiResponse(responseCode = "404", description = "Usuario no encontrado")
	})
	public AdminUserResponse updateRole(
			@Parameter(description = "UUID del usuario")
			@PathVariable UUID userId,
			@Valid @RequestBody UpdateRoleRequest request
	) {
		return adminUserService.updateRole(userId, request.role());
	}

	@PatchMapping("/{userId}/status")
	@Operation(
			summary = "Activar o suspender una cuenta",
			description = """
					**Finalidad:** habilitar o suspender temporalmente el acceso de una cuenta desde `/admin/usuarios`.
					**Seguridad:** impide que un administrador suspenda su propia cuenta. Mientras `enabled = false`, la cuenta no puede iniciar sesión ni renovar refresh tokens.
					"""
	)
	@ApiResponses({
			@ApiResponse(responseCode = "200", description = "Estado actualizado"),
			@ApiResponse(responseCode = "400", description = "Solicitud inválida o intento de auto-suspensión"),
			@ApiResponse(responseCode = "401", description = "Bearer JWT ausente o inválido"),
			@ApiResponse(responseCode = "403", description = "Acceso denegado: requiere rol `ADMIN`"),
			@ApiResponse(responseCode = "404", description = "Usuario no encontrado")
	})
	public AdminUserResponse updateStatus(
			@AuthenticationPrincipal AuthPrincipal principal,
			@Parameter(description = "UUID del usuario")
			@PathVariable UUID userId,
			@Valid @RequestBody UpdateStatusRequest request
	) {
		return adminUserService.updateStatus(principal.userId(), userId, request.enabled());
	}
}
