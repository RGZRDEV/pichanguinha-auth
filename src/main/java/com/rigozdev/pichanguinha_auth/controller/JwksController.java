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
			description = """
					**Finalidad:** endpoint estándar OpenID/JWKS consumido automáticamente por `pichanguinha-fc` (Resource Server) y verificable en navegador para comprobar que el servidor de identidad publica su llave RSA.
					**Qué hace por dentro:** expone **únicamente la parte pública** de la llave RSA-2048 activa (`kty`, `kid`, `alg=RS256`, `n`, `e`), sin componente privado. Así `pichanguinha-fc` puede validar firmas JWT de forma 100% autónoma sin consultar esta base de datos ni compartir secretos simétricos.
					"""
	)
	@ApiResponse(responseCode = "200", description = "JWKS público obtenido")
	public Map<String, Object> jwks() {
		return keyProvider.publicJwkSet().toJSONObject(true);
	}
}
