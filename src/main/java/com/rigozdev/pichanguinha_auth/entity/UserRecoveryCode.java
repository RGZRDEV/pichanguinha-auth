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
@Table(name = "user_recovery_codes")
public class UserRecoveryCode {

	@Id
	private UUID id;

	@ManyToOne(fetch = FetchType.LAZY, optional = false)
	@JoinColumn(name = "user_id", nullable = false)
	private UserAccount user;

	@Column(name = "code_hash", nullable = false, length = 255)
	private String codeHash;

	@Column(name = "used_at")
	private Instant usedAt;

	@Column(name = "created_at", nullable = false)
	private Instant createdAt;

	protected UserRecoveryCode() {}

	public UserRecoveryCode(UUID id, UserAccount user, String codeHash, Instant createdAt) {
		this.id = id;
		this.user = user;
		this.codeHash = codeHash;
		this.createdAt = createdAt;
	}

	public UUID getId() { return id; }
	public UserAccount getUser() { return user; }
	public String getCodeHash() { return codeHash; }
	public Instant getUsedAt() { return usedAt; }
	public Instant getCreatedAt() { return createdAt; }

	public void markUsed(Instant now) {
		this.usedAt = now;
	}
}
