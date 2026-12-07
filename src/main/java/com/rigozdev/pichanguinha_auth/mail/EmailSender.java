package com.rigozdev.pichanguinha_auth.mail;

public interface EmailSender {
	void sendPasswordResetEmail(String toEmail, String displayName, String resetUrl);
}
