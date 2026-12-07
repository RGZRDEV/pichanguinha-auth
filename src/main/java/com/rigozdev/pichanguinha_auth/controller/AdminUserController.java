package com.rigozdev.pichanguinha_auth.controller;

import com.rigozdev.pichanguinha_auth.dto.AdminUserResponse;
import com.rigozdev.pichanguinha_auth.dto.PageResponse;
import com.rigozdev.pichanguinha_auth.dto.UpdateRoleRequest;
import com.rigozdev.pichanguinha_auth.dto.UpdateStatusRequest;
import com.rigozdev.pichanguinha_auth.security.AuthPrincipal;
import com.rigozdev.pichanguinha_auth.service.AdminUserService;
import io.swagger.v3.oas.annotations.security.SecurityRequirement;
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
@SecurityRequirement(name = "BearerAuth")
public class AdminUserController {

	private final AdminUserService adminUserService;

	public AdminUserController(AdminUserService adminUserService) {
		this.adminUserService = adminUserService;
	}

	@GetMapping
	public PageResponse<AdminUserResponse> listUsers(
			@RequestParam(defaultValue = "0") int page,
			@RequestParam(defaultValue = "20") int size,
			@RequestParam(required = false) String q
	) {
		return adminUserService.listUsers(page, size, q);
	}

	@PatchMapping("/{userId}/role")
	public AdminUserResponse updateRole(
			@PathVariable UUID userId,
			@Valid @RequestBody UpdateRoleRequest request
	) {
		return adminUserService.updateRole(userId, request.role());
	}

	@PatchMapping("/{userId}/status")
	public AdminUserResponse updateStatus(
			@AuthenticationPrincipal AuthPrincipal principal,
			@PathVariable UUID userId,
			@Valid @RequestBody UpdateStatusRequest request
	) {
		return adminUserService.updateStatus(principal.userId(), userId, request.enabled());
	}
}
