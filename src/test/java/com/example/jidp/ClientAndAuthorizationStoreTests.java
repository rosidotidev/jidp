package com.example.jidp;

import static com.example.jidp.TokenRequests.clientCredentials;
import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.security.oauth2.core.AuthorizationGrantType;
import org.springframework.security.oauth2.server.authorization.OAuth2Authorization;
import org.springframework.security.oauth2.server.authorization.OAuth2AuthorizationService;
import org.springframework.security.oauth2.server.authorization.OAuth2TokenType;
import org.springframework.security.oauth2.server.authorization.client.RegisteredClient;
import org.springframework.security.oauth2.server.authorization.client.RegisteredClientRepository;
import org.springframework.test.web.servlet.MockMvc;

import com.example.jidp.authorization.AuthorizationRepository;
import com.example.jidp.authorization.JpaOAuth2AuthorizationService;
import com.example.jidp.client.Client;
import com.example.jidp.client.ClientRepository;
import com.jayway.jsonpath.JsonPath;

@SpringBootTest
@AutoConfigureMockMvc
class ClientAndAuthorizationStoreTests {

	@Autowired
	MockMvc mockMvc;

	@Autowired
	RegisteredClientRepository registeredClients;

	@Autowired
	ClientRepository clients;

	@Autowired
	OAuth2AuthorizationService authorizationService;

	@Autowired
	AuthorizationRepository authorizations;

	@Test
	void registeredClientIsReadFromTheDatabase() {
		RegisteredClient client = registeredClients.findByClientId("cc-client");

		assertThat(client).isNotNull();
		assertThat(client.getAuthorizationGrantTypes()).containsExactly(AuthorizationGrantType.CLIENT_CREDENTIALS);
		assertThat(client.getScopes()).containsExactlyInAnyOrder("api.read", "api.write");
		assertThat(client.getTokenSettings().getAccessTokenTimeToLive()).hasSeconds(300);
		assertThat(registeredClients.findById(client.getId()).getClientId()).isEqualTo("cc-client");
	}

	@Test
	void aScopeChangedInTheDatabaseAppliesWithoutRestart() throws Exception {
		mockMvc.perform(clientCredentials("cc-client", "cc-secret", "api.write")).andExpect(status().isOk());

		Client client = clients.findByClientId("cc-client").orElseThrow();
		String originalScopes = client.getScopes();
		try {
			client.setScopes("api.read");
			clients.save(client);

			mockMvc.perform(clientCredentials("cc-client", "cc-secret", "api.write"))
				.andExpect(status().isBadRequest())
				.andExpect(jsonPath("$.error").value("invalid_scope"));
		}
		finally {
			client.setScopes(originalScopes);
			clients.save(client);
		}
	}

	@Test
	void anIssuedTokenIsStoredInTheDatabase() throws Exception {
		assertThat(authorizationService).isInstanceOf(JpaOAuth2AuthorizationService.class);

		String body = mockMvc.perform(clientCredentials("cc-client", "cc-secret", "api.read"))
			.andExpect(status().isOk())
			.andReturn().getResponse().getContentAsString();
		String accessToken = JsonPath.read(body, "$.access_token");

		assertThat(authorizations.findByAccessTokenValue(accessToken)).hasValueSatisfying(row -> {
			assertThat(row.getPrincipalName()).isEqualTo("cc-client");
			assertThat(row.getAuthorizationGrantType()).isEqualTo("client_credentials");
			assertThat(row.getAccessTokenScopes()).isEqualTo("api.read");
		});
		OAuth2Authorization authorization = authorizationService.findByToken(accessToken, OAuth2TokenType.ACCESS_TOKEN);
		assertThat(authorization).isNotNull();
		assertThat(authorization.getAccessToken().getToken().getTokenValue()).isEqualTo(accessToken);
	}
}
