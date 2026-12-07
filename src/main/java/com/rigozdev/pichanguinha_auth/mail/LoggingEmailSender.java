package com.rigozdev.pichanguinha_auth.mail;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

public class LoggingEmailSender implements EmailSender {

	private static final Logger log = LoggerFactory.getLogger(LoggingEmailSender.class);

	@Override
	public void sendPasswordResetEmail(String toEmail, String displayName, String resetUrl) {
		log.info("[LOCAL EMAIL] Password reset requested for {} ({}): {}", displayName, toEmail, resetUrl);
	}
}
