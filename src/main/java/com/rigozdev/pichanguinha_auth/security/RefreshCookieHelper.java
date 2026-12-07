package com.rigozdev.pichanguinha_auth.security;

import com.rigozdev.pichanguinha_auth.config.AppProperties;
import jakarta.servlet.http.Cookie;
import jakarta.servlet.http.HttpServletRequest;
import java.time.Duration;
import org.springframework.http.ResponseCookie;
import org.springframework.stereotype.Component;

@Component
public class RefreshCookieHelper {

	public static final String COOKIE_NAME = "pichanguinha_refresh";

	private final boolean secure;
	private final String sameSite;
	private final String path;
	private final Duration maxAge;

	public RefreshCookieHelper(AppProperties appProperties) {
		var cookieProps = appProperties.auth().cookie();
		this.secure = cookieProps.secure();
		this.sameSite = (cookieProps.sameSite() != null && !cookieProps.sameSite().isBlank())
				? cookieProps.sameSite().trim()
				: "Lax";
		this.path = (cookieProps.path() != null && !cookieProps.path().isBlank())
				? cookieProps.path().trim()
				: "/api/v1/auth";
		long ttlDays = Math.max(1L, appProperties.auth().jwt().refreshTtlDays());
		this.maxAge = Duration.ofDays(ttlDays);
	}

	public ResponseCookie buildRefreshCookie(String rawToken) {
		return ResponseCookie.from(COOKIE_NAME, rawToken)
				.httpOnly(true)
				.secure(secure)
				.sameSite(sameSite)
				.path(path)
				.maxAge(maxAge)
				.build();
	}

	public ResponseCookie clearRefreshCookie() {
		return ResponseCookie.from(COOKIE_NAME, "")
				.httpOnly(true)
				.secure(secure)
				.sameSite(sameSite)
				.path(path)
				.maxAge(0)
				.build();
	}

	public String extractRefreshToken(HttpServletRequest request) {
		Cookie[] cookies = request.getCookies();
		if (cookies == null) {
			return null;
		}
		for (Cookie cookie : cookies) {
			if (COOKIE_NAME.equals(cookie.getName()) && cookie.getValue() != null && !cookie.getValue().isBlank()) {
				return cookie.getValue().trim();
			}
		}
		return null;
	}
}
