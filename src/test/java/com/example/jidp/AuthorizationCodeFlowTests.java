package com.example.jidp;

import static com.example.jidp.AuthorizationCodeSteps.CODE_CHALLENGE;
import static com.example.jidp.AuthorizationCodeSteps.CODE_VERIFIER;
import static com.example.jidp.AuthorizationCodeSteps.authorizationCode;
import static com.example.jidp.AuthorizationCodeSteps.authorize;
import static com.example.jidp.AuthorizationCodeSteps.exchange;
import static com.example.jidp.AuthorizationCodeSteps.login;
import static com.example.jidp.AuthorizationCodeSteps.refresh;
import static org.hamcrest.Matchers.containsString;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.redirectedUrl;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.mock.web.MockHttpSession;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.web.util.UriComponentsBuilder;

import com.example.jidp.client.Client;
import com.example.jidp.client.ClientRepository;
import com.example.jidp.user.AppUser;
import com.example.jidp.user.AppUserRepository;
import com.jayway.jsonpath.JsonPath;

@SpringBootTest
@AutoConfigureMockMvc
class AuthorizationCodeFlowTests {

	@Autowired
	MockMvc mockMvc;

	@Autowired
	ClientRepository clients;

	@Autowired
	AppUserRepository users;

	@Test
	void fullFlowWithPkceAndRefresh() throws Exception {
		// The browser is not logged in: jidp sends it to the login page.
		mockMvc.perform(authorize(AuthorizationCodeSteps.CLIENT_ID, AuthorizationCodeSteps.REDIRECT_URI,
				"openid api.read", CODE_CHALLENGE).accept(MediaType.TEXT_HTML))
			.andExpect(redirectedUrl("/login.html"));

		MockHttpSession session = login(mockMvc, "alice", "alice-password");
		String code = authorizationCode(mockMvc, session, CODE_CHALLENGE);

		String tokens = mockMvc.perform(exchange(code, CODE_VERIFIER))
			.andExpect(status().isOk())
			.andExpect(jsonPath("$.access_token").isString())
			.andExpect(jsonPath("$.refresh_token").isString())
			.andExpect(jsonPath("$.id_token").isString())
			.andReturn().getResponse().getContentAsString();

		Jwt accessToken = decode(JsonPath.read(tokens, "$.access_token"));
		assertThat(accessToken.getSubject()).isEqualTo("alice");
		assertThat(accessToken.getHeaders()).containsEntry("alg", "RS256");
		assertThat(decode(JsonPath.read(tokens, "$.id_token")).getAudience()).containsExactly("ac-client");

		String refreshed = mockMvc.perform(refresh(JsonPath.read(tokens, "$.refresh_token")))
			.andExpect(status().isOk())
			.andReturn().getResponse().getContentAsString();
		String newAccessToken = JsonPath.read(refreshed, "$.access_token");
		assertThat(newAccessToken).isNotEqualTo(JsonPath.read(tokens, "$.access_token"));
		assertThat(decode(newAccessToken).getSubject()).isEqualTo("alice");

		// The access token is accepted by the OIDC userinfo endpoint.
		mockMvc.perform(get("/userinfo").header(HttpHeaders.AUTHORIZATION, "Bearer " + newAccessToken))
			.andExpect(status().isOk())
			.andExpect(jsonPath("$.sub").value("alice"));
	}

	@Test
	void aConfidentialClientMayOmitPkce() throws Exception {
		MockHttpSession session = login(mockMvc, "bob", "bob-password");
		String code = authorizationCode(mockMvc, session, null);

		mockMvc.perform(exchange(code, null))
			.andExpect(status().isOk())
			.andExpect(jsonPath("$.access_token").isString());
	}

	@Test
	void aWrongRedirectUriIsRejected() throws Exception {
		MockHttpSession session = login(mockMvc, "alice", "alice-password");

		// jidp must not redirect to an unregistered URI: it answers 400 itself.
		mockMvc.perform(authorize(AuthorizationCodeSteps.CLIENT_ID, "http://evil.example/callback", "openid",
				CODE_CHALLENGE).session(session))
			.andExpect(status().isBadRequest());
	}

	@Test
	void consentCanBeTurnedOnPerClient() throws Exception {
		Client client = clients.findByClientId(AuthorizationCodeSteps.CLIENT_ID).orElseThrow();
		try {
			client.setRequireConsent(true);
			clients.save(client);
			MockHttpSession session = login(mockMvc, "alice", "alice-password");

			// Instead of a code, the user gets the consent page of Spring Authorization Server.
			mockMvc.perform(authorize(AuthorizationCodeSteps.CLIENT_ID, AuthorizationCodeSteps.REDIRECT_URI,
					"openid api.read", CODE_CHALLENGE).session(session))
				.andExpect(status().isOk())
				.andExpect(content()
					.string(containsString("Consent required")));
		}
		finally {
			client.setRequireConsent(false);
			clients.save(client);
		}
	}

	@Test
	void aPublicClientMustUsePkce() throws Exception {
		Client publicClient = new Client();
		publicClient.setClientId("public-test-client");
		publicClient.setClientName("Public client created by a test");
		publicClient.setAuthenticationMethods("none");
		publicClient.setGrantTypes("authorization_code");
		publicClient.setRedirectUris(AuthorizationCodeSteps.REDIRECT_URI);
		publicClient.setScopes("openid,api.read");
		publicClient.setAccessTokenTtlSeconds(300);
		publicClient = clients.save(publicClient);
		AppUser publicClientUser = new AppUser();
		publicClientUser.setUsername("public-test-user");
		publicClientUser.setPassword("{noop}public-test-password");
		publicClientUser.setRoles("USER");
		publicClientUser.setEnabled(true);
		publicClientUser.setClientId("public-test-client");
		publicClientUser = users.save(publicClientUser);
		try {
			MockHttpSession session = login(mockMvc, authorize("public-test-client", AuthorizationCodeSteps.REDIRECT_URI,
					"openid", CODE_CHALLENGE), "public-test-user", "public-test-password");

			String withoutPkce = mockMvc.perform(authorize("public-test-client", AuthorizationCodeSteps.REDIRECT_URI,
					"openid", null).session(session))
				.andReturn().getResponse().getRedirectedUrl();
			assertThat(withoutPkce).startsWith(AuthorizationCodeSteps.REDIRECT_URI).contains("error=invalid_request");

			String location = mockMvc.perform(authorize("public-test-client", AuthorizationCodeSteps.REDIRECT_URI,
					"openid", CODE_CHALLENGE).session(session))
				.andReturn().getResponse().getRedirectedUrl();
			String code = UriComponentsBuilder.fromUriString(location).build().getQueryParams().getFirst("code");

			mockMvc.perform(post("/oauth2/token")
					.contentType(MediaType.APPLICATION_FORM_URLENCODED)
					.param("grant_type", "authorization_code")
					.param("client_id", "public-test-client")
					.param("code", code)
					.param("redirect_uri", AuthorizationCodeSteps.REDIRECT_URI)
					.param("code_verifier", CODE_VERIFIER))
				.andExpect(status().isOk())
				.andExpect(jsonPath("$.access_token").isString());
		}
		finally {
			users.delete(publicClientUser);
			clients.delete(publicClient);
		}
	}

	private Jwt decode(String token) throws Exception {
		return TokenRequests.verify(mockMvc, token);
	}
}
