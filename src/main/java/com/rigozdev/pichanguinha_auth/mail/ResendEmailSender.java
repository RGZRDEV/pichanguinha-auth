package com.rigozdev.pichanguinha_auth.mail;

import java.time.Duration;
import java.util.List;
import java.util.Map;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.http.client.SimpleClientHttpRequestFactory;
import org.springframework.web.client.RestClient;

public class ResendEmailSender implements EmailSender {

	private final RestClient restClient;
	private final String fromEmail;

	public ResendEmailSender(String apiKey, String fromEmail) {
		var requestFactory = new SimpleClientHttpRequestFactory();
		requestFactory.setConnectTimeout(Duration.ofSeconds(4));
		requestFactory.setReadTimeout(Duration.ofSeconds(8));
		this.restClient = RestClient.builder()
				.baseUrl("https://api.resend.com")
				.requestFactory(requestFactory)
				.defaultHeader(HttpHeaders.AUTHORIZATION, "Bearer " + apiKey)
				.defaultHeader(HttpHeaders.CONTENT_TYPE, MediaType.APPLICATION_JSON_VALUE)
				.build();
		this.fromEmail = fromEmail;
	}

	@Override
	public void sendPasswordResetEmail(String toEmail, String displayName, String resetUrl) {
		String safeName = escapeHtml(displayName == null || displayName.isBlank() ? "hincha" : displayName.trim());
		String safeUrl = escapeHtml(resetUrl);

		String html = """
				<div style="font-family:Inter,system-ui,sans-serif;max-width:520px;margin:0 auto;padding:24px;background:#0f172a;color:#e2e8f0;border-radius:12px;">
				  <h2 style="margin:0 0 12px;color:#86efac;">Pichanguinha FC — Restablecer contraseña</h2>
				  <p>Hola %s,</p>
				  <p>Recibimos una solicitud para restablecer tu contraseña. Este enlace es válido por <strong>30 minutos</strong> y de un solo uso:</p>
				  <p style="margin:24px 0;">
				    <a href="%s" style="display:inline-block;padding:12px 20px;background:#22c55e;color:#052e16;font-weight:700;text-decoration:none;border-radius:8px;">
				      Definir nueva contraseña
				    </a>
				  </p>
				  <p style="font-size:13px;color:#94a3b8;">Si no solicitaste este cambio, puedes ignorar este correo.</p>
				</div>
				""".formatted(safeName, safeUrl);

		Map<String, Object> body = Map.of(
				"from", fromEmail,
				"to", List.of(toEmail),
				"subject", "Pichanguinha FC — Restablece tu contraseña",
				"html", html,
				"text", "Hola " + (displayName != null ? displayName : "hincha")
						+ ", usa este enlace (valido por 30 min) para restablecer tu contraseña: " + resetUrl
		);

		restClient.post()
				.uri("/emails")
				.body(body)
				.retrieve()
				.toBodilessEntity();
	}

	private static String escapeHtml(String value) {
		return value
				.replace("&", "&amp;")
				.replace("<", "&lt;")
				.replace(">", "&gt;")
				.replace("\"", "&quot;")
				.replace("'", "&#39;");
	}
}
