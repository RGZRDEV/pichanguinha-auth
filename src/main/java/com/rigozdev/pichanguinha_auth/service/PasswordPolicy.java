package com.rigozdev.pichanguinha_auth.service;

import com.rigozdev.pichanguinha_auth.exception.BadRequestException;

final class PasswordPolicy {

	private PasswordPolicy() {}

	static void validateStrongPassword(String password) {
		if (password == null || password.length() < 10 || password.length() > 128) {
			throw new BadRequestException("La contraseña debe tener entre 10 y 128 caracteres.");
		}
		boolean hasUpper = false;
		boolean hasLower = false;
		boolean hasDigitOrSymbol = false;
		for (int i = 0; i < password.length(); i++) {
			char c = password.charAt(i);
			if (Character.isUpperCase(c)) {
				hasUpper = true;
			} else if (Character.isLowerCase(c)) {
				hasLower = true;
			} else {
				hasDigitOrSymbol = true;
			}
		}
		if (!hasUpper || !hasLower || !hasDigitOrSymbol) {
			throw new BadRequestException(
					"La contraseña debe incluir al menos una mayúscula, una minúscula y un número o símbolo."
			);
		}
	}
}
