package com.example.jidp;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;

import java.nio.charset.StandardCharsets;
import java.util.Base64;

import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.mock.web.MockHttpSession;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.MvcResult;
import org.springframework.test.web.servlet.request.MockHttpServletRequestBuilder;
import org.springframework.web.util.UriComponentsBuilder;

/** The steps of the Authorization Code flow, as a browser and a client app would do them. */
final class AuthorizationCodeSteps {

	static final String CLIENT_ID = "ac-client";

	static final String CLIENT_SECRET = "ac-secret";

	static final String REDIRECT_URI = "http://127.0.0.1:8080/callback";

	/** PKCE pair (S256) from RFC 7636, appendix B. */
	static final String CODE_VERIFIER = "dBjftJeZ4CVP-mB92K27uhbUJU1p1r_wW1gFWFOEjXk";

	static final String CODE_CHALLENGE = "E9Melhoa2OwvFrEMTJguCHaoeK1t8URWbuGJSstw-cM";

	private AuthorizationCodeSteps() {
	}

	/** Logs a user of ac-client in, as a browser sent to the login page by ac-client, and returns the session. */
	static MockHttpSession login(MockMvc mockMvc, String username, String password) throws Exception {
		return login(mockMvc, authorize(CLIENT_ID, REDIRECT_URI, "openid", CODE_CHALLENGE), username, password);
	}

	/**
	 * Logs a user in as a browser does: the authorization request of an application leads to the login
	 * page, then the form is posted. Returns the browser session.
	 */
	static MockHttpSession login(MockMvc mockMvc, MockHttpServletRequestBuilder authorizeRequest, String username,
			String password) throws Exception {
		MockHttpSession session = new MockHttpSession();
		mockMvc.perform(authorizeRequest.session(session).accept(MediaType.TEXT_HTML));
		MvcResult result = mockMvc
			.perform(post("/login").session(session).param("username", username).param("password", password))
			.andReturn();
		assertThat(result.getResponse().getRedirectedUrl()).contains("/oauth2/authorize");
		return (MockHttpSession) result.getRequest().getSession(false);
	}

	/**
	 * An authorization request; codeChallenge may be null (no PKCE). The parameters go in the query
	 * string, because the Authorization Server reads them from there for a GET.
	 */
	static MockHttpServletRequestBuilder authorize(String clientId, String redirectUri, String scope,
			String codeChallenge) {
		UriComponentsBuilder uri = UriComponentsBuilder.fromPath("/oauth2/authorize")
			.queryParam("response_type", "code")
			.queryParam("client_id", clientId)
			.queryParam("redirect_uri", redirectUri)
			.queryParam("scope", scope)
			.queryParam("state", "some-state");
		if (codeChallenge != null) {
			uri.queryParam("code_challenge", codeChallenge).queryParam("code_challenge_method", "S256");
		}
		return get(uri.encode().build().toUri());
	}

	/** Runs the authorization request for a logged-in user and returns the code sent to the redirect URI. */
	static String authorizationCode(MockMvc mockMvc, MockHttpSession session, String codeChallenge) throws Exception {
		String location = mockMvc
			.perform(authorize(CLIENT_ID, REDIRECT_URI, "openid profile api.read", codeChallenge).session(session))
			.andReturn().getResponse().getRedirectedUrl();
		assertThat(location).startsWith(REDIRECT_URI);
		var query = UriComponentsBuilder.fromUriString(location).build().getQueryParams();
		assertThat(query.getFirst("state")).isEqualTo("some-state");
		assertThat(query.getFirst("code")).isNotBlank();
		return query.getFirst("code");
	}

	/** Exchanges a code at the token endpoint as ac-client; codeVerifier may be null. */
	static MockHttpServletRequestBuilder exchange(String code, String codeVerifier) {
		MockHttpServletRequestBuilder request = tokenRequest()
			.param("grant_type", "authorization_code")
			.param("code", code)
			.param("redirect_uri", REDIRECT_URI);
		if (codeVerifier != null) {
			request.param("code_verifier", codeVerifier);
		}
		return request;
	}

	/** A refresh token request as ac-client. */
	static MockHttpServletRequestBuilder refresh(String refreshToken) {
		return tokenRequest().param("grant_type", "refresh_token").param("refresh_token", refreshToken);
	}

	private static MockHttpServletRequestBuilder tokenRequest() {
		String basic = Base64.getEncoder()
			.encodeToString((CLIENT_ID + ":" + CLIENT_SECRET).getBytes(StandardCharsets.UTF_8));
		return post("/oauth2/token")
			.header(HttpHeaders.AUTHORIZATION, "Basic " + basic)
			.contentType(MediaType.APPLICATION_FORM_URLENCODED);
	}
}
