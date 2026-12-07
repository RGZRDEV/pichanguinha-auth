package com.rigozdev.pichanguinha_auth.entity;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.FetchType;
import jakarta.persistence.Id;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.ManyToOne;
import jakarta.persistence.Table;
import java.time.Instant;
import java.util.UUID;

@Entity
@Table(name = "refresh_tokens")
public class RefreshToken {

	@Id
	private UUID id;

	@ManyToOne(fetch = FetchType.LAZY, optional = false)
	@JoinColumn(name = "user_id", nullable = false)
	private UserAccount user;

	@Column(name = "token_hash", nullable = false, unique = true, length = 64)
	private String tokenHash;

	@Column(name = "family_id", nullable = false)
	private UUID familyId;

	@Column(name = "replaced_by_id")
	private UUID replacedById;

	@Column(name = "user_agent", length = 255)
	private String userAgent;

	@Column(name = "ip_address", length = 64)
	private String ipAddress;

	@Column(name = "expires_at", nullable = false)
	private Instant expiresAt;

	@Column(name = "revoked_at")
	private Instant revokedAt;

	@Column(name = "created_at", nullable = false)
	private Instant createdAt;

	protected RefreshToken() {}

	public RefreshToken(
			UUID id,
			UserAccount user,
			String tokenHash,
			UUID familyId,
			String userAgent,
			String ipAddress,
			Instant expiresAt,
			Instant createdAt
	) {
		this.id = id;
		this.user = user;
		this.tokenHash = tokenHash;
		this.familyId = familyId;
		this.userAgent = userAgent;
		this.ipAddress = ipAddress;
		this.expiresAt = expiresAt;
		this.createdAt = createdAt;
	}

	public UUID getId() { return id; }
	public UserAccount getUser() { return user; }
	public String getTokenHash() { return tokenHash; }
	public UUID getFamilyId() { return familyId; }
	public UUID getReplacedById() { return replacedById; }
	public String getUserAgent() { return userAgent; }
	public String getIpAddress() { return ipAddress; }
	public Instant getExpiresAt() { return expiresAt; }
	public Instant getRevokedAt() { return revokedAt; }
	public Instant getCreatedAt() { return createdAt; }

	public boolean isRevoked() {
		return revokedAt != null;
	}

	public boolean isExpired(Instant now) {
		return !expiresAt.isAfter(now);
	}

	public void revoke(Instant now) {
		if (this.revokedAt == null) {
			this.revokedAt = now;
		}
	}

	public void markRotated(UUID replacementId, Instant now) {
		this.replacedById = replacementId;
		if (this.revokedAt == null) {
			this.revokedAt = now;
		}
	}
}
