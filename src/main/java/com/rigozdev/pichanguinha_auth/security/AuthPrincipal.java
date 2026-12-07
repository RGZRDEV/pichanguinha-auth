package com.rigozdev.pichanguinha_auth.security;

import com.rigozdev.pichanguinha_auth.entity.UserRole;
import java.util.UUID;

public record AuthPrincipal(
		UUID userId,
		String email,
		String username,
		UserRole role
) {}
