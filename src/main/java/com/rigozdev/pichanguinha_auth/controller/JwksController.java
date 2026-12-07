package com.rigozdev.pichanguinha_auth.controller;

import com.rigozdev.pichanguinha_auth.security.RsaKeyProvider;
import java.util.Map;
import org.springframework.http.MediaType;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
public class JwksController {

	private final RsaKeyProvider keyProvider;

	public JwksController(RsaKeyProvider keyProvider) {
		this.keyProvider = keyProvider;
	}

	@GetMapping(value = "/.well-known/jwks.json", produces = MediaType.APPLICATION_JSON_VALUE)
	public Map<String, Object> jwks() {
		return keyProvider.publicJwkSet().toJSONObject(true);
	}
}
