package com.example.jidp;

import static com.example.jidp.AdminApiTests.ADMIN_APP;
import static com.example.jidp.AuthorizationCodeSteps.CODE_CHALLENGE;
import static com.example.jidp.AuthorizationCodeSteps.CODE_VERIFIER;
import static com.example.jidp.AuthorizationCodeSteps.authorize;
import static com.example.jidp.AuthorizationCodeSteps.login;
import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.http.MediaType;
import org.springframework.mock.web.MockHttpSession;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.request.MockHttpServletRequestBuilder;
import org.springframework.web.util.UriComponentsBuilder;

import com.jayway.jsonpath.JsonPath;

/** OIDC RP-initiated logout ({@code /connect/logout}) as the admin app (jidp-admin) uses it. */
@SpringBootTest
@AutoConfigureMockMvc
class LogoutTests {

	@Autowired
	MockMvc mockMvc;

	/** Logs admin in to the admin app; returns the browser session and the ID token. */
	private record LoggedIn(MockHttpSession session, String idToken) {
	}

	private LoggedIn loginToAdminApp() throws Exception {
		MockHttpSession session = login(mockMvc, authorize("jidp-admin", ADMIN_APP, "openid", CODE_CHALLENGE),
				"admin", "admin-password");
		String location = mockMvc.perform(authorize("jidp-admin", ADMIN_APP, "openid", CODE_CHALLENGE).session(session))
			.andReturn().getResponse().getRedirectedUrl();
		assertThat(location).startsWith(ADMIN_APP + "?code=");
		String code = UriComponentsBuilder.fromUriString(location).build().getQueryParams().getFirst("code");
		String body = mockMvc.perform(post("/oauth2/token")
				.contentType(MediaType.APPLICATION_FORM_URLENCODED)
				.param("grant_type", "authorization_code")
				.param("client_id", "jidp-admin")
				.param("code", code)
				.param("redirect_uri", ADMIN_APP)
				.param("code_verifier", CODE_VERIFIER))
			.andExpect(status().isOk())
			.andReturn().getResponse().getContentAsString();
		return new LoggedIn(session, JsonPath.read(body, "$.id_token"));
	}

	/** The logout request; the parameters go in the query string, where the Authorization Server reads them for a GET. */
	private static MockHttpServletRequestBuilder logout(String idToken, String postLogoutRedirectUri) {
		return get(UriComponentsBuilder.fromPath("/connect/logout")
			.queryParam("id_token_hint", idToken)
			.queryParam("post_logout_redirect_uri", postLogoutRedirectUri)
			.encode().build().toUri());
	}

	@Test
	void discoveryShowsTheLogoutEndpoint() throws Exception {
		mockMvc.perform(get("/.well-known/openid-configuration"))
			.andExpect(jsonPath("$.end_session_endpoint").value("http://localhost/connect/logout"));
	}

	@Test
	void logoutEndsTheSessionAndGoesBackToTheAdminApp() throws Exception {
		LoggedIn loggedIn = loginToAdminApp();

		String location = mockMvc.perform(logout(loggedIn.idToken(), ADMIN_APP).session(loggedIn.session()))
			.andReturn().getResponse().getRedirectedUrl();
		assertThat(location).isEqualTo(ADMIN_APP);
		assertThat(loggedIn.session().isInvalid()).isTrue();

		// The browser comes back to the admin app, which asks for a code again: jidp shows the login page.
		String next = mockMvc.perform(authorize("jidp-admin", ADMIN_APP, "openid", CODE_CHALLENGE)
				.accept(MediaType.TEXT_HTML))
			.andReturn().getResponse().getRedirectedUrl();
		assertThat(next).endsWith("/login.html");
	}

	@Test
	void anUnregisteredPostLogoutRedirectUriIsRefused() throws Exception {
		LoggedIn loggedIn = loginToAdminApp();
		mockMvc.perform(logout(loggedIn.idToken(), "http://127.0.0.1:4200/somewhere-else").session(loggedIn.session()))
			.andExpect(status().isBadRequest());
		assertThat(loggedIn.session().isInvalid()).isFalse();
	}
}
