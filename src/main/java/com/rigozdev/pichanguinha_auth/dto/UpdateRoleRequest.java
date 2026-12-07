package com.rigozdev.pichanguinha_auth.dto;

import com.rigozdev.pichanguinha_auth.entity.UserRole;
import jakarta.validation.constraints.NotNull;

public record UpdateRoleRequest(@NotNull UserRole role) {}
