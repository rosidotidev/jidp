package com.example.jidp;

import static com.example.jidp.TokenRequests.clientCredentials;
import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.security.oauth2.jwt.NimbusJwtDecoder;
import org.springframework.test.web.servlet.MockMvc;

import com.jayway.jsonpath.JsonPath;
import com.nimbusds.jose.jwk.JWKSet;
import com.nimbusds.jose.jwk.RSAKey;
import com.nimbusds.jwt.SignedJWT;

@SpringBootTest
@AutoConfigureMockMvc
class ClientCredentialsFlowTests {

	@Autowired
	MockMvc mockMvc;

	@Test
	void theSeedClientGetsAJwtSignedWithTheKeyPublishedOnJwks() throws Exception {
		String body = mockMvc.perform(clientCredentials("cc-client", "cc-secret", "api.read api.write"))
			.andExpect(status().isOk())
			.andExpect(jsonPath("$.token_type").value("Bearer"))
			.andExpect(jsonPath("$.expires_in").isNumber())
			.andExpect(jsonPath("$.refresh_token").doesNotExist())
			.andReturn().getResponse().getContentAsString();
		String accessToken = JsonPath.read(body, "$.access_token");

		String jwks = mockMvc.perform(get("/oauth2/jwks"))
			.andExpect(status().isOk())
			.andReturn().getResponse().getContentAsString();
		// The JWKS holds one key per application: take the one named by the token's kid.
		String kid = SignedJWT.parse(accessToken).getHeader().getKeyID();
		RSAKey publicKey = JWKSet.parse(jwks).getKeyByKeyId(kid).toRSAKey();
		assertThat(publicKey.isPrivate()).isFalse();

		// decode() verifies the RS256 signature with the published public key.
		Jwt jwt = NimbusJwtDecoder.withPublicKey(publicKey.toRSAPublicKey()).build().decode(accessToken);

		assertThat(jwt.getHeaders()).containsEntry("alg", "RS256").containsEntry("kid", publicKey.getKeyID());
		assertThat(jwt.getSubject()).isEqualTo("cc-client");
		assertThat(jwt.getClaimAsStringList("scope")).containsExactlyInAnyOrder("api.read", "api.write");
	}

	@Test
	void aWrongSecretGets401() throws Exception {
		mockMvc.perform(clientCredentials("cc-client", "wrong-secret", "api.read"))
			.andExpect(status().isUnauthorized())
			.andExpect(jsonPath("$.error").value("invalid_client"));
	}
}
