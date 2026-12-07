package com.rigozdev.pichanguinha_auth.dto;

public record AuthTokenResponse(
		String accessToken,
		UserProfileResponse user,
		boolean requiresTwoFactor,
		String challengeToken
) {
	public static AuthTokenResponse authenticated(String accessToken, UserProfileResponse user) {
		return new AuthTokenResponse(accessToken, user, false, null);
	}

	public static AuthTokenResponse twoFactorRequired(String challengeToken) {
		return new AuthTokenResponse(null, null, true, challengeToken);
	}
}
