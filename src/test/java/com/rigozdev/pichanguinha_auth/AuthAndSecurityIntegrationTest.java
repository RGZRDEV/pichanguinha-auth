package com.rigozdev.pichanguinha_auth;

import static org.assertj.core.api.Assertions.assertThat;
import static org.hamcrest.Matchers.containsString;
import static org.hamcrest.Matchers.hasSize;
import static org.hamcrest.Matchers.is;
import static org.hamcrest.Matchers.notNullValue;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.patch;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.header;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.nimbusds.jose.util.JSONObjectUtils;
import com.rigozdev.pichanguinha_auth.entity.UserAccount;
import com.rigozdev.pichanguinha_auth.repository.RefreshTokenRepository;
import com.rigozdev.pichanguinha_auth.repository.UserAccountRepository;
import com.rigozdev.pichanguinha_auth.security.RefreshCookieHelper;
import jakarta.servlet.http.Cookie;
import java.util.Map;
import java.util.UUID;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.json.JsonParserFactory;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.MvcResult;

@SpringBootTest
@AutoConfigureMockMvc
@ActiveProfiles("test")
class AuthAndSecurityIntegrationTest {

	@Autowired
	private MockMvc mockMvc;

	@Autowired
	private UserAccountRepository userRepository;

	@Autowired
	private RefreshTokenRepository refreshTokenRepository;

	@BeforeEach
	void cleanDb() {
		refreshTokenRepository.deleteAll();
		userRepository.deleteAll();
	}

	@Test
	void exposesPublicJwksWithoutPrivateKeyAndHealthEndpoint() throws Exception {
		mockMvc.perform(get("/api/v1/health"))
				.andExpect(status().isOk())
				.andExpect(jsonPath("$.status", is("UP")))
				.andExpect(jsonPath("$.service", is("pichanguinha-auth")))
				.andExpect(jsonPath("$.algorithm", is("RS256")));

		MvcResult jwksRes = mockMvc.perform(get("/.well-known/jwks.json"))
				.andExpect(status().isOk())
				.andExpect(jsonPath("$.keys", hasSize(1)))
				.andExpect(jsonPath("$.keys[0].kty", is("RSA")))
				.andExpect(jsonPath("$.keys[0].kid", notNullValue()))
				.andExpect(jsonPath("$.keys[0].n", notNullValue()))
				.andExpect(jsonPath("$.keys[0].e", notNullValue()))
				.andReturn();

		Map<String, Object> body = JSONObjectUtils.parse(jwksRes.getResponse().getContentAsString());
		assertThat(jwksRes.getResponse().getContentAsString()).doesNotContain("\"d\"");
		assertThat(body).containsKey("keys");
	}

	@Test
	void registerLoginAndRefreshRotationWithReuseDetection() throws Exception {
		MvcResult regResult = mockMvc.perform(post("/api/v1/auth/register")
						.contentType(MediaType.APPLICATION_JSON)
						.content("""
								{
								  "email": "Hincha@Pichanguinha.cl",
								  "username": "hincha_cl",
								  "displayName": "Hincha Chileno",
								  "password": "MiClaveSegura123!"
								}
								"""))
				.andExpect(status().isCreated())
				.andExpect(header().string(HttpHeaders.SET_COOKIE, containsString("HttpOnly")))
				.andExpect(header().string(HttpHeaders.SET_COOKIE, containsString("SameSite=Lax")))
				.andExpect(jsonPath("$.accessToken", notNullValue()))
				.andExpect(jsonPath("$.user.email", is("hincha@pichanguinha.cl")))
				.andExpect(jsonPath("$.user.role", is("USER")))
				.andReturn();

		Cookie initialRefreshCookie = regResult.getResponse().getCookie(RefreshCookieHelper.COOKIE_NAME);
		assertThat(initialRefreshCookie).isNotNull();
		assertThat(initialRefreshCookie.isHttpOnly()).isTrue();

		UserAccount saved = userRepository.findByEmailIgnoreCase("hincha@pichanguinha.cl").orElseThrow();
		assertThat(saved.getPasswordHash()).startsWith("$argon2id$");

		// Duplicate email must fail with 409 Conflict
		mockMvc.perform(post("/api/v1/auth/register")
						.contentType(MediaType.APPLICATION_JSON)
						.content("""
								{
								  "email": "hincha@pichanguinha.cl",
								  "username": "otro_user",
								  "displayName": "Otro",
								  "password": "MiClaveSegura123!"
								}
								"""))
				.andExpect(status().isConflict());

		// Login via username succeeds; wrong password returns generic 401
		mockMvc.perform(post("/api/v1/auth/login")
						.contentType(MediaType.APPLICATION_JSON)
						.content("""
								{ "identifier": "hincha_cl", "password": "WrongPassword123!" }
								"""))
				.andExpect(status().isUnauthorized())
				.andExpect(jsonPath("$.detail", is("Credenciales inválidas.")));

		MvcResult loginResult = mockMvc.perform(post("/api/v1/auth/login")
						.contentType(MediaType.APPLICATION_JSON)
						.content("""
								{ "identifier": "hincha_cl", "password": "MiClaveSegura123!" }
								"""))
				.andExpect(status().isOk())
				.andExpect(jsonPath("$.accessToken", notNullValue()))
				.andReturn();

		Cookie loginCookie = loginResult.getResponse().getCookie(RefreshCookieHelper.COOKIE_NAME);
		assertThat(loginCookie).isNotNull();

		// Refresh rotates token and returns a new cookie
		MvcResult refreshResult = mockMvc.perform(post("/api/v1/auth/refresh").cookie(loginCookie))
				.andExpect(status().isOk())
				.andExpect(jsonPath("$.accessToken", notNullValue()))
				.andReturn();

		Cookie rotatedCookie = refreshResult.getResponse().getCookie(RefreshCookieHelper.COOKIE_NAME);
		assertThat(rotatedCookie).isNotNull();
		assertThat(rotatedCookie.getValue()).isNotEqualTo(loginCookie.getValue());

		// Replaying old loginCookie triggers family revocation (so subsequent use of rotatedCookie ALSO fails!)
		mockMvc.perform(post("/api/v1/auth/refresh").cookie(loginCookie))
				.andExpect(status().isUnauthorized());

		mockMvc.perform(post("/api/v1/auth/refresh").cookie(rotatedCookie))
				.andExpect(status().isUnauthorized());
	}

	@Test
	void profileSessionsPasswordChangeAndAdminRoleControls() throws Exception {
		// Register regular USER
		MvcResult userReg = mockMvc.perform(post("/api/v1/auth/register")
						.header("User-Agent", "Mozilla/5.0 TestBrowser")
						.contentType(MediaType.APPLICATION_JSON)
						.content("""
								{
								  "email": "user1@pichanguinha.cl",
								  "username": "user_uno",
								  "displayName": "Usuario Uno",
								  "password": "ClaveUserUno123!"
								}
								"""))
				.andExpect(status().isCreated())
				.andReturn();

		Map<String, Object> userBody = JSONObjectUtils.parse(userReg.getResponse().getContentAsString());
		String userJwt = (String) userBody.get("accessToken");
		String userId = (String) JSONObjectUtils.getJSONObject(userBody, "user").get("id");
		Cookie userCookie = userReg.getResponse().getCookie(RefreshCookieHelper.COOKIE_NAME);

		// Profile update works, and USER cannot access admin endpoint (403)
		mockMvc.perform(patch("/api/v1/me/profile")
						.header(HttpHeaders.AUTHORIZATION, "Bearer " + userJwt)
						.contentType(MediaType.APPLICATION_JSON)
						.content("""
								{ "displayName": "Usuario Actualizado", "bio": "Hincha de la U", "preferredCompetitionCode": "chi" }
								"""))
				.andExpect(status().isOk())
				.andExpect(jsonPath("$.displayName", is("Usuario Actualizado")))
				.andExpect(jsonPath("$.preferredCompetitionCode", is("CHI")));

		mockMvc.perform(get("/api/v1/me/sessions")
						.header(HttpHeaders.AUTHORIZATION, "Bearer " + userJwt)
						.cookie(userCookie))
				.andExpect(status().isOk())
				.andExpect(jsonPath("$", hasSize(1)))
				.andExpect(jsonPath("$[0].current", is(true)))
				.andExpect(jsonPath("$[0].userAgent", containsString("TestBrowser")));

		mockMvc.perform(get("/api/v1/admin/users")
						.header(HttpHeaders.AUTHORIZATION, "Bearer " + userJwt))
				.andExpect(status().isForbidden());

		// Register bootstrap ADMIN (email matches app.auth.bootstrap-admin-email in application-test.properties)
		MvcResult adminReg = mockMvc.perform(post("/api/v1/auth/register")
						.contentType(MediaType.APPLICATION_JSON)
						.content("""
								{
								  "email": "admin@pichanguinha.cl",
								  "username": "super_admin",
								  "displayName": "Admin Pichanguinha",
								  "password": "AdminPassword123!"
								}
								"""))
				.andExpect(status().isCreated())
				.andExpect(jsonPath("$.user.role", is("ADMIN")))
				.andReturn();

		Map<String, Object> adminBody = JSONObjectUtils.parse(adminReg.getResponse().getContentAsString());
		String adminJwt = (String) adminBody.get("accessToken");
		String adminId = (String) JSONObjectUtils.getJSONObject(adminBody, "user").get("id");

		// Admin lists paginated users and promotes user1
		mockMvc.perform(get("/api/v1/admin/users?page=0&size=10&q=user_uno")
						.header(HttpHeaders.AUTHORIZATION, "Bearer " + adminJwt))
				.andExpect(status().isOk())
				.andExpect(jsonPath("$.totalItems", is(1)))
				.andExpect(jsonPath("$.items[0].username", is("user_uno")));

		// Cannot demote last active ADMIN
		mockMvc.perform(patch("/api/v1/admin/users/{id}/role", UUID.fromString(adminId))
						.header(HttpHeaders.AUTHORIZATION, "Bearer " + adminJwt)
						.contentType(MediaType.APPLICATION_JSON)
						.content("""
								{ "role": "USER" }
								"""))
				.andExpect(status().isBadRequest());

		mockMvc.perform(patch("/api/v1/admin/users/{id}/role", UUID.fromString(userId))
						.header(HttpHeaders.AUTHORIZATION, "Bearer " + adminJwt)
						.contentType(MediaType.APPLICATION_JSON)
						.content("""
								{ "role": "ADMIN" }
								"""))
				.andExpect(status().isOk())
				.andExpect(jsonPath("$.role", is("ADMIN")));

		// Password change revokes existing refresh session
		mockMvc.perform(put("/api/v1/me/password")
						.header(HttpHeaders.AUTHORIZATION, "Bearer " + userJwt)
						.contentType(MediaType.APPLICATION_JSON)
						.content("""
								{ "currentPassword": "ClaveUserUno123!", "newPassword": "NuevaClaveSegura456!" }
								"""))
				.andExpect(status().isNoContent());

		mockMvc.perform(post("/api/v1/auth/refresh").cookie(userCookie))
				.andExpect(status().isUnauthorized());

		// Also verify revoking a specific session works for admin's session
		Cookie adminCookie = adminReg.getResponse().getCookie(RefreshCookieHelper.COOKIE_NAME);
		MvcResult sessionsRes = mockMvc.perform(get("/api/v1/me/sessions")
						.header(HttpHeaders.AUTHORIZATION, "Bearer " + adminJwt)
						.cookie(adminCookie))
				.andExpect(status().isOk())
				.andReturn();
		var sessionsList = JsonParserFactory.getJsonParser().parseList(sessionsRes.getResponse().getContentAsString());
		String sessionId = (String) ((Map<?, ?>) sessionsList.getFirst()).get("id");

		mockMvc.perform(delete("/api/v1/me/sessions/{id}", sessionId)
						.header(HttpHeaders.AUTHORIZATION, "Bearer " + adminJwt))
				.andExpect(status().isNoContent());

		mockMvc.perform(post("/api/v1/auth/refresh").cookie(adminCookie))
				.andExpect(status().isUnauthorized());
	}

	@Test
	void openApiDocsAndSwaggerUiExposeDocumentedEndpoints() throws Exception {
		mockMvc.perform(get("/v3/api-docs"))
				.andExpect(status().isOk())
				.andExpect(jsonPath("$.info.title", is("Pichanguinha Auth API")))
				.andExpect(jsonPath("$.info.version", notNullValue()))
				.andExpect(jsonPath("$.components.securitySchemes.BearerAuth.scheme", is("bearer")))
				.andExpect(jsonPath("$.components.securitySchemes.RefreshCookie.name", is(RefreshCookieHelper.COOKIE_NAME)))
				.andExpect(jsonPath("$.paths['/.well-known/jwks.json']", notNullValue()))
				.andExpect(jsonPath("$.paths['/api/v1/auth/login']", notNullValue()))
				.andExpect(jsonPath("$.paths['/api/v1/auth/2fa/verify']", notNullValue()))
				.andExpect(jsonPath("$.paths['/api/v1/auth/forgot-password']", notNullValue()))
				.andExpect(jsonPath("$.paths['/api/v1/me/2fa/setup']", notNullValue()))
				.andExpect(jsonPath("$.paths['/api/v1/me/preferences']", notNullValue()))
				.andExpect(jsonPath("$.paths['/api/v1/admin/users']", notNullValue()));

		mockMvc.perform(get("/swagger-ui/index.html"))
				.andExpect(status().isOk());
	}

	@Test
	void persistsUserTimeFormatAndThemePreferencesAcrossProfileReads() throws Exception {
		MvcResult regResult = mockMvc.perform(post("/api/v1/auth/register")
						.contentType(MediaType.APPLICATION_JSON)
						.content("""
								{
								  "email": "prefs@pichanguinha.cl",
								  "username": "hincha_prefs",
								  "displayName": "Hincha Prefs",
								  "password": "MiClaveSegura123!"
								}
								"""))
				.andExpect(status().isCreated())
				.andExpect(jsonPath("$.user.timeFormat", is("24h")))
				.andReturn();

		String jwt = (String) JsonParserFactory.getJsonParser()
				.parseMap(regResult.getResponse().getContentAsString())
				.get("accessToken");

		// Rejects invalid timeFormat / theme
		mockMvc.perform(patch("/api/v1/me/preferences")
						.header(HttpHeaders.AUTHORIZATION, "Bearer " + jwt)
						.contentType(MediaType.APPLICATION_JSON)
						.content("""
								{ "timeFormat": "99h" }
								"""))
				.andExpect(status().isBadRequest());

		// Updates timeFormat, preferredTheme and preferredCompetitionCode
		mockMvc.perform(patch("/api/v1/me/preferences")
						.header(HttpHeaders.AUTHORIZATION, "Bearer " + jwt)
						.contentType(MediaType.APPLICATION_JSON)
						.content("""
								{ "timeFormat": "12h", "preferredTheme": "light", "preferredCompetitionCode": "chi" }
								"""))
				.andExpect(status().isOk())
				.andExpect(jsonPath("$.timeFormat", is("12h")))
				.andExpect(jsonPath("$.preferredTheme", is("light")))
				.andExpect(jsonPath("$.preferredCompetitionCode", is("CHI")));

		// Reads persisted values back from GET /profile
		mockMvc.perform(get("/api/v1/me/profile")
						.header(HttpHeaders.AUTHORIZATION, "Bearer " + jwt))
				.andExpect(status().isOk())
				.andExpect(jsonPath("$.timeFormat", is("12h")))
				.andExpect(jsonPath("$.preferredTheme", is("light")))
				.andExpect(jsonPath("$.preferredCompetitionCode", is("CHI")));
	}
}
