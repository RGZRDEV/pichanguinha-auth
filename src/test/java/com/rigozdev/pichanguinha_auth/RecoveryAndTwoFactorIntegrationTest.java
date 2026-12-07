package com.rigozdev.pichanguinha_auth;

import static org.assertj.core.api.Assertions.assertThat;
import static org.hamcrest.Matchers.hasSize;
import static org.hamcrest.Matchers.is;
import static org.hamcrest.Matchers.notNullValue;
import static org.hamcrest.Matchers.nullValue;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.header;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.rigozdev.pichanguinha_auth.mail.EmailSender;
import com.rigozdev.pichanguinha_auth.security.RefreshCookieHelper;
import com.rigozdev.pichanguinha_auth.security.TotpService;
import jakarta.servlet.http.Cookie;
import java.net.URLDecoder;
import java.nio.charset.StandardCharsets;
import java.time.Instant;
import java.util.List;
import java.util.Map;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.json.JsonParserFactory;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.context.DynamicPropertyRegistry;
import org.springframework.test.context.DynamicPropertySource;
import org.springframework.test.context.bean.override.mockito.MockitoSpyBean;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.MvcResult;

@SpringBootTest
@AutoConfigureMockMvc
@ActiveProfiles("test")
class RecoveryAndTwoFactorIntegrationTest {

	@Autowired
	private MockMvc mockMvc;

	@Autowired
	private TotpService totpService;

	@MockitoSpyBean
	private EmailSender emailSender;

	@DynamicPropertySource
	static void isolatedDatabase(DynamicPropertyRegistry registry) {
		registry.add(
				"spring.datasource.url",
				() -> "jdbc:h2:mem:pichanguinha_auth_recovery_test;MODE=PostgreSQL;DATABASE_TO_LOWER=TRUE;DEFAULT_NULL_ORDERING=HIGH;DB_CLOSE_DELAY=-1"
		);
	}

	@Test
	void passwordRecoveryFlowResetsPasswordRevokesSessionsAndPreventsEnumeration() throws Exception {
		// 1. Correo inexistente devuelve 200 sin enviar correo
		mockMvc.perform(post("/api/v1/auth/forgot-password")
						.contentType(MediaType.APPLICATION_JSON)
						.content("""
								{"email":"nadie@pichanguinha.cl"}
								"""))
				.andExpect(status().isOk());
		verifyNoInteractions(emailSender);

		// 2. Registrar cuenta real (entrega refresh cookie)
		MvcResult registerRes = mockMvc.perform(post("/api/v1/auth/register")
						.contentType(MediaType.APPLICATION_JSON)
						.content("""
								{
								  "email": "recupera@pichanguinha.cl",
								  "username": "recupera_fc",
								  "displayName": "Hincha Recupera",
								  "password": "OldStrongPassword1!"
								}
								"""))
				.andExpect(status().isCreated())
				.andReturn();

		Cookie initialRefreshCookie = registerRes.getResponse().getCookie(RefreshCookieHelper.COOKIE_NAME);
		assertThat(initialRefreshCookie).isNotNull();

		// 3. Solicitar recuperación y capturar token enviado al EmailSender
		mockMvc.perform(post("/api/v1/auth/forgot-password")
						.contentType(MediaType.APPLICATION_JSON)
						.content("""
								{"email":"recupera@pichanguinha.cl"}
								"""))
				.andExpect(status().isOk());

		ArgumentCaptor<String> urlCaptor = ArgumentCaptor.forClass(String.class);
		verify(emailSender, times(1))
				.sendPasswordResetEmail(eq("recupera@pichanguinha.cl"), eq("Hincha Recupera"), urlCaptor.capture());

		String resetUrl = urlCaptor.getValue();
		assertThat(resetUrl).contains("/reset-password?token=");
		String encodedToken = resetUrl.substring(resetUrl.indexOf("token=") + "token=".length());
		String rawResetToken = URLDecoder.decode(encodedToken, StandardCharsets.UTF_8);

		// 4. Restablecer contraseña
		mockMvc.perform(post("/api/v1/auth/reset-password")
						.contentType(MediaType.APPLICATION_JSON)
						.content("""
								{"token":"%s","newPassword":"NewStrongPassword2@"}
								""".formatted(rawResetToken)))
				.andExpect(status().isOk());

		// 5. No se puede reutilizar el token ni usar la sesión antigua ni la clave antigua
		mockMvc.perform(post("/api/v1/auth/reset-password")
						.contentType(MediaType.APPLICATION_JSON)
						.content("""
								{"token":"%s","newPassword":"AnotherPassword3#"}
								""".formatted(rawResetToken)))
				.andExpect(status().isBadRequest());

		mockMvc.perform(post("/api/v1/auth/refresh")
						.cookie(initialRefreshCookie))
				.andExpect(status().isUnauthorized());

		mockMvc.perform(post("/api/v1/auth/login")
						.contentType(MediaType.APPLICATION_JSON)
						.content("""
								{"identifier":"recupera@pichanguinha.cl","password":"OldStrongPassword1!"}
								"""))
				.andExpect(status().isUnauthorized());

		// 6. Iniciar sesión con la nueva contraseña funciona
		mockMvc.perform(post("/api/v1/auth/login")
						.contentType(MediaType.APPLICATION_JSON)
						.content("""
								{"identifier":"recupera@pichanguinha.cl","password":"NewStrongPassword2@"}
								"""))
				.andExpect(status().isOk())
				.andExpect(jsonPath("$.accessToken", notNullValue()));
	}

	@Test
	void twoFactorSetupEnableLoginChallengeBackupCodesAndDisableFlow() throws Exception {
		// 1. Registrar usuario
		MvcResult regRes = mockMvc.perform(post("/api/v1/auth/register")
						.contentType(MediaType.APPLICATION_JSON)
						.content("""
								{
								  "email": "totp@pichanguinha.cl",
								  "username": "totp_user",
								  "displayName": "Hincha 2FA",
								  "password": "StrongTotpPassword1!"
								}
								"""))
				.andExpect(status().isCreated())
				.andReturn();

		String accessToken = extractAccessToken(regRes);

		// 2. Iniciar setup 2FA
		MvcResult setupRes = mockMvc.perform(post("/api/v1/me/2fa/setup")
						.header(HttpHeaders.AUTHORIZATION, "Bearer " + accessToken))
				.andExpect(status().isOk())
				.andExpect(jsonPath("$.secret", notNullValue()))
				.andExpect(jsonPath("$.otpauthUri", notNullValue()))
				.andReturn();

		Map<String, Object> setupMap = parseJsonMap(setupRes);
		String secret = (String) setupMap.get("secret");
		String codeNow = totpService.generateCode(secret, Instant.now());

		// 3. Activar 2FA con código TOTP válido -> devuelve 8 códigos de respaldo
		MvcResult enableRes = mockMvc.perform(post("/api/v1/me/2fa/enable")
						.header(HttpHeaders.AUTHORIZATION, "Bearer " + accessToken)
						.contentType(MediaType.APPLICATION_JSON)
						.content("""
								{"code":"%s"}
								""".formatted(codeNow)))
				.andExpect(status().isOk())
				.andExpect(jsonPath("$.totpEnabled", is(true)))
				.andExpect(jsonPath("$.recoveryCodes", hasSize(8)))
				.andReturn();

		@SuppressWarnings("unchecked")
		List<String> recoveryCodes = (List<String>) parseJsonMap(enableRes).get("recoveryCodes");
		assertThat(recoveryCodes).hasSize(8);

		// 4. Login pide challengeToken (sin accessToken ni cookie Set-Cookie)
		MvcResult loginRes = mockMvc.perform(post("/api/v1/auth/login")
						.contentType(MediaType.APPLICATION_JSON)
						.content("""
								{"identifier":"totp@pichanguinha.cl","password":"StrongTotpPassword1!"}
								"""))
				.andExpect(status().isOk())
				.andExpect(jsonPath("$.requiresTwoFactor", is(true)))
				.andExpect(jsonPath("$.challengeToken", notNullValue()))
				.andExpect(jsonPath("$.accessToken", is(nullValue())))
				.andExpect(header().doesNotExist(HttpHeaders.SET_COOKIE))
				.andReturn();

		String challengeToken = (String) parseJsonMap(loginRes).get("challengeToken");

		// 5. Challenge token NO puede usarse como access token en endpoints /me
		mockMvc.perform(get("/api/v1/me/profile")
						.header(HttpHeaders.AUTHORIZATION, "Bearer " + challengeToken))
				.andExpect(status().isUnauthorized());

		// 6. Completar 2FA con código TOTP
		String loginOtp = totpService.generateCode(secret, Instant.now());
		MvcResult verifiedRes = mockMvc.perform(post("/api/v1/auth/2fa/verify")
						.contentType(MediaType.APPLICATION_JSON)
						.content("""
								{"challengeToken":"%s","code":"%s"}
								""".formatted(challengeToken, loginOtp)))
				.andExpect(status().isOk())
				.andExpect(jsonPath("$.accessToken", notNullValue()))
				.andExpect(jsonPath("$.user.totpEnabled", is(true)))
				.andExpect(header().exists(HttpHeaders.SET_COOKIE))
				.andReturn();

		String verifiedAccessToken = extractAccessToken(verifiedRes);

		// 7. Verificar login usando 1 código de respaldo (y confirmar que no se puede reutilizar)
		MvcResult loginForBackup = mockMvc.perform(post("/api/v1/auth/login")
						.contentType(MediaType.APPLICATION_JSON)
						.content("""
								{"identifier":"totp_user","password":"StrongTotpPassword1!"}
								"""))
				.andExpect(status().isOk())
				.andReturn();
		String challenge2 = (String) parseJsonMap(loginForBackup).get("challengeToken");
		String firstBackupCode = recoveryCodes.getFirst();

		mockMvc.perform(post("/api/v1/auth/2fa/verify")
						.contentType(MediaType.APPLICATION_JSON)
						.content("""
								{"challengeToken":"%s","code":"%s"}
								""".formatted(challenge2, firstBackupCode)))
				.andExpect(status().isOk())
				.andExpect(jsonPath("$.accessToken", notNullValue()));

		mockMvc.perform(post("/api/v1/auth/2fa/verify")
						.contentType(MediaType.APPLICATION_JSON)
						.content("""
								{"challengeToken":"%s","code":"%s"}
								""".formatted(challenge2, firstBackupCode)))
				.andExpect(status().isUnauthorized());

		// 8. Verificar estado de códigos restantes (7) y luego desactivar 2FA
		mockMvc.perform(get("/api/v1/me/2fa/status")
						.header(HttpHeaders.AUTHORIZATION, "Bearer " + verifiedAccessToken))
				.andExpect(status().isOk())
				.andExpect(jsonPath("$.totpEnabled", is(true)))
				.andExpect(jsonPath("$.remainingRecoveryCodes", is(7)));

		mockMvc.perform(post("/api/v1/me/2fa/disable")
						.header(HttpHeaders.AUTHORIZATION, "Bearer " + verifiedAccessToken)
						.contentType(MediaType.APPLICATION_JSON)
						.content("""
								{"currentPassword":"StrongTotpPassword1!","code":"%s"}
								""".formatted(recoveryCodes.get(1))))
				.andExpect(status().isNoContent());

		mockMvc.perform(get("/api/v1/me/2fa/status")
						.header(HttpHeaders.AUTHORIZATION, "Bearer " + verifiedAccessToken))
				.andExpect(status().isOk())
				.andExpect(jsonPath("$.totpEnabled", is(false)))
				.andExpect(jsonPath("$.remainingRecoveryCodes", is(0)));
	}

	private static String extractAccessToken(MvcResult res) throws Exception {
		return (String) parseJsonMap(res).get("accessToken");
	}

	private static Map<String, Object> parseJsonMap(MvcResult res) throws Exception {
		return JsonParserFactory.getJsonParser().parseMap(res.getResponse().getContentAsString());
	}
}
