package com.rigozdev.pichanguinha_auth.entity;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import java.time.Instant;
import java.util.UUID;

@Entity
@Table(name = "users")
public class UserAccount {

	@Id
	private UUID id;

	@Column(nullable = false, unique = true, length = 160)
	private String email;

	@Column(nullable = false, unique = true, length = 40)
	private String username;

	@Column(name = "display_name", nullable = false, length = 80)
	private String displayName;

	@Column(name = "password_hash", nullable = false, length = 255)
	private String passwordHash;

	@Enumerated(EnumType.STRING)
	@Column(nullable = false, length = 20)
	private UserRole role;

	@Column(name = "preferred_competition_code", length = 16)
	private String preferredCompetitionCode;

	@Column(length = 240)
	private String bio;

	@Column(name = "time_format", nullable = false, length = 8)
	private String timeFormat = "24h";

	@Column(name = "preferred_theme", length = 10)
	private String preferredTheme;

	@Column(name = "totp_enabled", nullable = false)
	private boolean totpEnabled;

	@Column(name = "totp_secret_encrypted", length = 255)
	private String totpSecretEncrypted;

	@Column(nullable = false)
	private boolean enabled;

	@Column(name = "created_at", nullable = false)
	private Instant createdAt;

	@Column(name = "updated_at", nullable = false)
	private Instant updatedAt;

	@Column(name = "last_login_at")
	private Instant lastLoginAt;

	protected UserAccount() {}

	public UserAccount(
			UUID id,
			String email,
			String username,
			String displayName,
			String passwordHash,
			UserRole role,
			Instant now
	) {
		this.id = id;
		this.email = email;
		this.username = username;
		this.displayName = displayName;
		this.passwordHash = passwordHash;
		this.role = role;
		this.timeFormat = "24h";
		this.totpEnabled = false;
		this.enabled = true;
		this.createdAt = now;
		this.updatedAt = now;
	}

	public UUID getId() { return id; }
	public String getEmail() { return email; }
	public String getUsername() { return username; }
	public String getDisplayName() { return displayName; }
	public String getPasswordHash() { return passwordHash; }
	public UserRole getRole() { return role; }
	public String getPreferredCompetitionCode() { return preferredCompetitionCode; }
	public String getBio() { return bio; }
	public String getTimeFormat() { return timeFormat; }
	public String getPreferredTheme() { return preferredTheme; }
	public boolean isTotpEnabled() { return totpEnabled; }
	public String getTotpSecretEncrypted() { return totpSecretEncrypted; }
	public boolean isEnabled() { return enabled; }
	public Instant getCreatedAt() { return createdAt; }
	public Instant getUpdatedAt() { return updatedAt; }
	public Instant getLastLoginAt() { return lastLoginAt; }

	public void updateProfile(String displayName, String bio, String preferredCompetitionCode, Instant now) {
		this.displayName = displayName;
		this.bio = bio;
		this.preferredCompetitionCode = preferredCompetitionCode;
		this.updatedAt = now;
	}

	public void updatePreferences(String timeFormat, String preferredTheme, Instant now) {
		if (timeFormat != null && !timeFormat.isBlank()) {
			this.timeFormat = timeFormat;
		}
		if (preferredTheme != null && !preferredTheme.isBlank()) {
			this.preferredTheme = preferredTheme;
		}
		this.updatedAt = now;
	}

	public void setPreferredCompetitionCode(String preferredCompetitionCode, Instant now) {
		this.preferredCompetitionCode = preferredCompetitionCode;
		this.updatedAt = now;
	}

	public void changePasswordHash(String passwordHash, Instant now) {
		this.passwordHash = passwordHash;
		this.updatedAt = now;
	}

	public void recordLogin(Instant now) {
		this.lastLoginAt = now;
		this.updatedAt = now;
	}

	public void updateRole(UserRole role, Instant now) {
		this.role = role;
		this.updatedAt = now;
	}

	public void setEnabled(boolean enabled, Instant now) {
		this.enabled = enabled;
		this.updatedAt = now;
	}

	public void setPendingTotpSecret(String encryptedSecret, Instant now) {
		this.totpSecretEncrypted = encryptedSecret;
		this.totpEnabled = false;
		this.updatedAt = now;
	}

	public void enableTotp(Instant now) {
		this.totpEnabled = true;
		this.updatedAt = now;
	}

	public void disableTotp(Instant now) {
		this.totpEnabled = false;
		this.totpSecretEncrypted = null;
		this.updatedAt = now;
	}
}
