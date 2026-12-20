package com.example.jidp;

import static com.example.jidp.AuthorizationCodeSteps.CODE_CHALLENGE;
import static com.example.jidp.AuthorizationCodeSteps.CODE_VERIFIER;
import static com.example.jidp.AuthorizationCodeSteps.REDIRECT_URI;
import static com.example.jidp.AuthorizationCodeSteps.authorizationCode;
import static com.example.jidp.AuthorizationCodeSteps.authorize;
import static com.example.jidp.AuthorizationCodeSteps.exchange;
import static com.example.jidp.AuthorizationCodeSteps.login;
import static com.example.jidp.AuthorizationCodeSteps.refresh;
import static com.example.jidp.TokenRequests.clientCredentials;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import java.nio.charset.StandardCharsets;
import java.time.Instant;
import java.time.temporal.ChronoUnit;
import java.util.Base64;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.http.MediaType;
import org.springframework.mock.web.MockHttpSession;
import org.springframework.security.oauth2.server.authorization.OAuth2Authorization;
import org.springframework.security.oauth2.server.authorization.OAuth2AuthorizationCode;
import org.springframework.security.oauth2.server.authorization.OAuth2AuthorizationService;
import org.springframework.security.oauth2.server.authorization.OAuth2TokenType;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.ResultActions;

/**
 * Error cases of both flows, with the seed clients and users. The happy paths are in
 * {@link ClientCredentialsFlowTests} and {@link AuthorizationCodeFlowTests}.
 */
@SpringBootTest
@AutoConfigureMockMvc
class ErrorCaseTests {

	private static final OAuth2TokenType CODE = new OAuth2TokenType("code");

	@Autowired
	MockMvc mockMvc;

	@Autowired
	OAuth2AuthorizationService authorizationService;

	// --- client authentication -------------------------------------------------------------

	@Test
	void wrongClientSecret() throws Exception {
		expectError(mockMvc.perform(clientCredentials("cc-client", "wrong-secret", "api.read")), 401, "invalid_client");
		expectError(mockMvc.perform(post("/oauth2/token")
				.header("Authorization", basic("ac-client", "wrong-secret"))
				.contentType(MediaType.APPLICATION_FORM_URLENCODED)
				.param("grant_type", "authorization_code")
				.param("code", "any-code")
				.param("redirect_uri", REDIRECT_URI)), 401, "invalid_client");
	}

	@Test
	void unknownClient() throws Exception {
		expectError(mockMvc.perform(clientCredentials("no-such-client", "secret", "api.read")), 401, "invalid_client");

		MockHttpSession session = login(mockMvc, "alice", "alice-password");
		mockMvc.perform(authorize("no-such-client", REDIRECT_URI, "openid", CODE_CHALLENGE).session(session))
			.andExpect(status().isBadRequest());
	}

	// --- grant types and scopes ------------------------------------------------------------

	@Test
	void grantTypeNotAllowedForTheClient() throws Exception {
		// ac-client may not use Client Credentials...
		expectError(mockMvc.perform(clientCredentials("ac-client", "ac-secret", "api.read")), 400, "unauthorized_client");
		// ...and cc-client may not use Authorization Code (it has no redirect URI either).
		MockHttpSession session = login(mockMvc, "alice", "alice-password");
		mockMvc.perform(authorize("cc-client", REDIRECT_URI, "api.read", CODE_CHALLENGE).session(session))
			.andExpect(status().isBadRequest());
	}

	@Test
	void unsupportedGrantType() throws Exception {
		expectError(mockMvc.perform(post("/oauth2/token")
				.header("Authorization", basic("cc-client", "cc-secret"))
				.contentType(MediaType.APPLICATION_FORM_URLENCODED)
				.param("grant_type", "password")
				.param("username", "alice")
				.param("password", "alice-password")), 400, "unsupported_grant_type");
	}

	@Test
	void scopeNotAllowedForTheClient() throws Exception {
		expectError(mockMvc.perform(clientCredentials("cc-client", "cc-secret", "admin")), 400, "invalid_scope");
	}

	// --- redirect URI ----------------------------------------------------------------------

	@Test
	void wrongRedirectUri() throws Exception {
		MockHttpSession session = login(mockMvc, "alice", "alice-password");
		mockMvc.perform(authorize("ac-client", "http://127.0.0.1:8080/other", "openid", CODE_CHALLENGE).session(session))
			.andExpect(status().isBadRequest());

		// At the token endpoint the redirect URI must be the one used in the authorization request.
		String code = authorizationCode(mockMvc, session, CODE_CHALLENGE);
		expectError(mockMvc.perform(post("/oauth2/token")
				.header("Authorization", basic("ac-client", "ac-secret"))
				.contentType(MediaType.APPLICATION_FORM_URLENCODED)
				.param("grant_type", "authorization_code")
				.param("code", code)
				.param("redirect_uri", "http://127.0.0.1:8080/other")
				.param("code_verifier", CODE_VERIFIER)), 400, "invalid_grant");
	}

	// --- PKCE ------------------------------------------------------------------------------

	@Test
	void missingPkceVerifier() throws Exception {
		String code = authorizationCode(mockMvc, login(mockMvc, "alice", "alice-password"), CODE_CHALLENGE);
		expectError(mockMvc.perform(exchange(code, null)), 400, "invalid_grant");
	}

	@Test
	void wrongPkceVerifier() throws Exception {
		String code = authorizationCode(mockMvc, login(mockMvc, "alice", "alice-password"), CODE_CHALLENGE);
		expectError(mockMvc.perform(exchange(code, "a-wrong-verifier-that-is-long-enough-to-be-valid-0123")), 400,
				"invalid_grant");
	}

	// --- authorization code and refresh token ----------------------------------------------

	@Test
	void reusedAuthorizationCode() throws Exception {
		String code = authorizationCode(mockMvc, login(mockMvc, "alice", "alice-password"), CODE_CHALLENGE);
		mockMvc.perform(exchange(code, CODE_VERIFIER)).andExpect(status().isOk());

		expectError(mockMvc.perform(exchange(code, CODE_VERIFIER)), 400, "invalid_grant");
	}

	@Test
	void expiredAuthorizationCode() throws Exception {
		String code = authorizationCode(mockMvc, login(mockMvc, "alice", "alice-password"), CODE_CHALLENGE);

		// Codes live 5 minutes: move this one into the past instead of waiting.
		OAuth2Authorization authorization = authorizationService.findByToken(code, CODE);
		Instant past = Instant.now().minus(10, ChronoUnit.MINUTES);
		authorizationService.save(OAuth2Authorization.from(authorization)
			.token(new OAuth2AuthorizationCode(code, past, past.plus(5, ChronoUnit.MINUTES)))
			.build());

		expectError(mockMvc.perform(exchange(code, CODE_VERIFIER)), 400, "invalid_grant");
	}

	@Test
	void unknownAuthorizationCode() throws Exception {
		expectError(mockMvc.perform(exchange("no-such-code", CODE_VERIFIER)), 400, "invalid_grant");
	}

	@Test
	void unknownRefreshToken() throws Exception {
		expectError(mockMvc.perform(refresh("no-such-refresh-token")), 400, "invalid_grant");
	}

	// --- helpers ---------------------------------------------------------------------------

	private static void expectError(ResultActions result, int status, String error) throws Exception {
		result.andExpect(status().is(status)).andExpect(jsonPath("$.error").value(error));
	}

	private static String basic(String clientId, String secret) {
		return "Basic " + Base64.getEncoder().encodeToString((clientId + ":" + secret).getBytes(StandardCharsets.UTF_8));
	}
}
