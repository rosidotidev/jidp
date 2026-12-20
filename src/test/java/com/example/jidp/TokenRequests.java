package com.example.jidp;

import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;

import java.nio.charset.StandardCharsets;
import java.util.Base64;

import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.security.oauth2.jwt.NimbusJwtDecoder;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.request.MockHttpServletRequestBuilder;

import com.jayway.jsonpath.JsonPath;
import com.nimbusds.jose.jwk.JWK;
import com.nimbusds.jose.jwk.JWKSet;
import com.nimbusds.jwt.SignedJWT;

/** Helpers to build token requests in tests. */
final class TokenRequests {

	private TokenRequests() {
	}

	/** A Client Credentials token request for the given client and scope, with HTTP Basic authentication. */
	static MockHttpServletRequestBuilder clientCredentials(String clientId, String secret, String scope) {
		String basic = Base64.getEncoder().encodeToString((clientId + ":" + secret).getBytes(StandardCharsets.UTF_8));
		return post("/oauth2/token")
			.header(HttpHeaders.AUTHORIZATION, "Basic " + basic)
			.contentType(MediaType.APPLICATION_FORM_URLENCODED)
			.param("grant_type", "client_credentials")
			.param("scope", scope);
	}

	/** The access token of a Client Credentials request that must succeed. */
	static String clientCredentialsToken(MockMvc mockMvc, String clientId, String secret, String scope)
			throws Exception {
		String body = mockMvc.perform(clientCredentials(clientId, secret, scope)).andReturn().getResponse()
			.getContentAsString();
		return JsonPath.read(body, "$.access_token");
	}

	/** The kid in the token's header. */
	static String kidOf(String token) throws Exception {
		return SignedJWT.parse(token).getHeader().getKeyID();
	}

	/**
	 * Verifies a token as a resource server would: the key named by its kid is taken from
	 * /oauth2/jwks. Fails if the JWKS has no such key or the signature is wrong.
	 */
	static Jwt verify(MockMvc mockMvc, String token) throws Exception {
		String jwks = mockMvc.perform(get("/oauth2/jwks")).andReturn().getResponse().getContentAsString();
		JWK key = JWKSet.parse(jwks).getKeyByKeyId(kidOf(token));
		if (key == null) {
			throw new AssertionError("No key " + kidOf(token) + " on /oauth2/jwks");
		}
		return NimbusJwtDecoder.withPublicKey(key.toRSAKey().toRSAPublicKey()).build().decode(token);
	}
}
