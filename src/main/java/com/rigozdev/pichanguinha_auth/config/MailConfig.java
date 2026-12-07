package com.rigozdev.pichanguinha_auth.config;

import com.rigozdev.pichanguinha_auth.mail.EmailSender;
import com.rigozdev.pichanguinha_auth.mail.LoggingEmailSender;
import com.rigozdev.pichanguinha_auth.mail.ResendEmailSender;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

@Configuration
public class MailConfig {

	private static final Logger log = LoggerFactory.getLogger(MailConfig.class);

	@Bean
	public EmailSender emailSender(AppProperties appProperties) {
		var mail = appProperties.mail();
		if (mail != null
				&& "resend".equalsIgnoreCase(mail.provider() == null ? "" : mail.provider().trim())
				&& mail.resendApiKey() != null
				&& !mail.resendApiKey().isBlank()) {
			String from = (mail.from() != null && !mail.from().isBlank())
					? mail.from().trim()
					: "no-reply@pichanguinha.cl";
			log.info("Configured ResendEmailSender (from={})", from);
			return new ResendEmailSender(mail.resendApiKey().trim(), from);
		}
		log.info("Configured LoggingEmailSender for local/development password reset links.");
		return new LoggingEmailSender();
	}
}
