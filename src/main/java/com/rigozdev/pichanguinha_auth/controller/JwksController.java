package com.rigozdev.pichanguinha_auth.controller;

import com.rigozdev.pichanguinha_auth.security.RsaKeyProvider;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.responses.ApiResponse;
import io.swagger.v3.oas.annotations.tags.Tag;
import java.util.Map;
import org.springframework.http.MediaType;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@Tag(name = "JWKS Discovery", description = "Publicación estándar de claves públicas RSA para validación stateless de JWTs")
public class JwksController {

	private final RsaKeyProvider keyProvider;

	public JwksController(RsaKeyProvider keyProvider) {
		this.keyProvider = keyProvider;
	}

	@GetMapping(value = "/.well-known/jwks.json", produces = MediaType.APPLICATION_JSON_VALUE)
	@Operation(
			summary = "Obtener JSON Web Key Set (JWKS) público",
			description = "Expone únicamente los parámetros públicos (`kty`, `kid`, `alg=RS256`, `n`, `e`) sin componente privado para que `pichanguinha-fc` verifique firmas JWT sin compartir secretos."
	)
	@ApiResponse(responseCode = "200", description = "JWKS público obtenido")
	public Map<String, Object> jwks() {
		return keyProvider.publicJwkSet().toJSONObject(true);
	}
}
