package com.example.jidp;

import static com.example.jidp.AuthorizationCodeSteps.CODE_CHALLENGE;
import static com.example.jidp.AuthorizationCodeSteps.CODE_VERIFIER;
import static com.example.jidp.AuthorizationCodeSteps.authorizationCode;
import static com.example.jidp.AuthorizationCodeSteps.authorize;
import static com.example.jidp.AuthorizationCodeSteps.exchange;
import static com.example.jidp.AuthorizationCodeSteps.login;
import static org.assertj.core.api.Assertions.assertThat;
import static org.hamcrest.Matchers.hasItem;
import static org.hamcrest.Matchers.not;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.options;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.header;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.mock.web.MockHttpSession;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.request.MockHttpServletRequestBuilder;
import org.springframework.web.util.UriComponentsBuilder;

import com.example.jidp.client.ClientRepository;
import com.example.jidp.user.AppUserRepository;
import com.jayway.jsonpath.JsonPath;

/** The admin API /api/clients and /api/users, used by the admin app (clients/jidp-admin). */
@SpringBootTest
@AutoConfigureMockMvc
class AdminApiTests {

	static final String ADMIN_APP = "http://127.0.0.1:4200/";

	@Autowired
	MockMvc mockMvc;

	@Autowired
	ClientRepository clients;

	@Autowired
	AppUserRepository users;

	/** The admin app's login: Authorization Code + PKCE as the public client jidp-admin, user admin. */
	String adminToken() throws Exception {
		return adminToken(mockMvc);
	}

	static String adminToken(MockMvc mockMvc) throws Exception {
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
		return JsonPath.read(body, "$.access_token");
	}

	String aliceToken() throws Exception {
		String code = authorizationCode(mockMvc, login(mockMvc, "alice", "alice-password"), CODE_CHALLENGE);
		String body = mockMvc.perform(exchange(code, CODE_VERIFIER)).andReturn().getResponse().getContentAsString();
		return JsonPath.read(body, "$.access_token");
	}

	static MockHttpServletRequestBuilder withToken(MockHttpServletRequestBuilder request, String token) {
		return request.header(HttpHeaders.AUTHORIZATION, "Bearer " + token);
	}

	@Test
	void withoutATokenTheApiAnswers401() throws Exception {
		mockMvc.perform(get("/api/clients")).andExpect(status().isUnauthorized());
		mockMvc.perform(get("/api/users")).andExpect(status().isUnauthorized());
	}

	@Test
	void aUserWithoutRoleAdminGets403() throws Exception {
		String token = aliceToken();
		mockMvc.perform(withToken(get("/api/clients"), token)).andExpect(status().isForbidden());
		mockMvc.perform(withToken(get("/api/users"), token)).andExpect(status().isForbidden());
	}

	@Test
	void aClientCredentialsTokenGets403() throws Exception {
		String body = mockMvc.perform(TokenRequests.clientCredentials("cc-client", "cc-secret", "api.read"))
			.andReturn().getResponse().getContentAsString();
		mockMvc.perform(withToken(get("/api/clients"), JsonPath.read(body, "$.access_token")))
			.andExpect(status().isForbidden());
	}

	@Test
	void theAdminListsAddsChangesAndDeletesClients() throws Exception {
		String token = adminToken();
		mockMvc.perform(withToken(get("/api/clients"), token))
			.andExpect(status().isOk())
			.andExpect(jsonPath("$[*].clientId", hasItem("cc-client")))
			.andExpect(jsonPath("$[0].clientSecret").doesNotExist());

		String created = mockMvc.perform(withToken(post("/api/clients"), token)
				.contentType(MediaType.APPLICATION_JSON)
				.content("""
						{"clientId":"api-test-client","clientSecret":"api-test-secret","clientName":"Created by a test",
						 "authenticationMethods":"client_secret_basic","grantTypes":"client_credentials",
						 "scopes":"api.read","accessTokenTtlSeconds":300}"""))
			.andExpect(status().isCreated())
			.andReturn().getResponse().getContentAsString();
		Integer id = JsonPath.read(created, "$.id");
		try {
			// The new client works at once, with its secret.
			mockMvc.perform(TokenRequests.clientCredentials("api-test-client", "api-test-secret", "api.read"))
				.andExpect(status().isOk());
			assertThat(clients.findByClientId("api-test-client").orElseThrow().getClientSecret()).startsWith("{bcrypt}");

			mockMvc.perform(withToken(put("/api/clients/" + id), token)
					.contentType(MediaType.APPLICATION_JSON)
					.content("""
							{"clientId":"api-test-client","clientName":"Changed by a test",
							 "authenticationMethods":"client_secret_basic","grantTypes":"client_credentials",
							 "scopes":"api.read,api.write","accessTokenTtlSeconds":600}"""))
				.andExpect(status().isOk())
				.andExpect(jsonPath("$.clientName").value("Changed by a test"));
			// An empty secret keeps the old one.
			mockMvc.perform(TokenRequests.clientCredentials("api-test-client", "api-test-secret", "api.write"))
				.andExpect(status().isOk());

			mockMvc.perform(withToken(post("/api/clients"), token)
					.contentType(MediaType.APPLICATION_JSON)
					.content("""
							{"clientId":"api-test-client","clientName":"x","authenticationMethods":"none",
							 "grantTypes":"authorization_code"}"""))
				.andExpect(status().isConflict());
		}
		finally {
			mockMvc.perform(withToken(delete("/api/clients/" + id), token)).andExpect(status().isNoContent());
		}
		assertThat(clients.findByClientId("api-test-client")).isEmpty();
	}

	@Test
	void theAdminListsAddsChangesAndDeletesUsers() throws Exception {
		String token = adminToken();
		mockMvc.perform(withToken(get("/api/users"), token))
			.andExpect(status().isOk())
			.andExpect(jsonPath("$[*].username", hasItem("alice")))
			.andExpect(jsonPath("$[0].password").doesNotExist());

		String created = mockMvc.perform(withToken(post("/api/users"), token)
				.contentType(MediaType.APPLICATION_JSON)
				.content("""
						{"username":"api-test-user","password":"api-test-password","roles":"USER",
						 "enabled":true,"clientId":"app1"}"""))
			.andExpect(status().isCreated())
			.andExpect(jsonPath("$.clientId").value("app1"))
			.andReturn().getResponse().getContentAsString();
		Integer id = JsonPath.read(created, "$.id");
		try {
			assertThat(users.findByUsername("api-test-user").orElseThrow().getPassword()).startsWith("{bcrypt}");
			// The new user can log in to app1.
			login(mockMvc, ApplicationLoginTests.authorizeApp("app1"), "api-test-user", "api-test-password");

			mockMvc.perform(withToken(put("/api/users/" + id), token)
					.contentType(MediaType.APPLICATION_JSON)
					.content("""
							{"username":"api-test-user","roles":"USER","enabled":false,"clientId":"app1"}"""))
				.andExpect(status().isOk())
				.andExpect(jsonPath("$.enabled").value(false));

			mockMvc.perform(withToken(post("/api/users"), token)
					.contentType(MediaType.APPLICATION_JSON)
					.content("""
							{"username":"no-password","roles":"USER","enabled":true,"clientId":"app1"}"""))
				.andExpect(status().isBadRequest());
		}
		finally {
			mockMvc.perform(withToken(delete("/api/users/" + id), token)).andExpect(status().isNoContent());
		}
		mockMvc.perform(withToken(get("/api/users"), token))
			.andExpect(jsonPath("$[*].username", not(hasItem("api-test-user"))));
	}

	@Test
	void theAdminAppOriginMayCallJidpFromTheBrowser() throws Exception {
		mockMvc.perform(options("/oauth2/token")
				.header(HttpHeaders.ORIGIN, "http://127.0.0.1:4200")
				.header(HttpHeaders.ACCESS_CONTROL_REQUEST_METHOD, "POST"))
			.andExpect(header().string(HttpHeaders.ACCESS_CONTROL_ALLOW_ORIGIN, "http://127.0.0.1:4200"));
		mockMvc.perform(options("/api/clients")
				.header(HttpHeaders.ORIGIN, "http://127.0.0.1:4200")
				.header(HttpHeaders.ACCESS_CONTROL_REQUEST_METHOD, "GET")
				.header(HttpHeaders.ACCESS_CONTROL_REQUEST_HEADERS, "authorization"))
			.andExpect(header().string(HttpHeaders.ACCESS_CONTROL_ALLOW_ORIGIN, "http://127.0.0.1:4200"));
		mockMvc.perform(options("/oauth2/token")
				.header(HttpHeaders.ORIGIN, "http://evil.example")
				.header(HttpHeaders.ACCESS_CONTROL_REQUEST_METHOD, "POST"))
			.andExpect(header().doesNotExist(HttpHeaders.ACCESS_CONTROL_ALLOW_ORIGIN));
	}
}
