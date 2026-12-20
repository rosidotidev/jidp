package com.example.jidp;

import static com.example.jidp.TokenRequests.clientCredentials;
import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.security.oauth2.server.authorization.InMemoryOAuth2AuthorizationService;
import org.springframework.security.oauth2.server.authorization.OAuth2AuthorizationService;
import org.springframework.test.web.servlet.MockMvc;

import com.example.jidp.authorization.AuthorizationRepository;

@SpringBootTest(properties = "jidp.authorization-store=memory")
@AutoConfigureMockMvc
class InMemoryAuthorizationStoreTests {

	@Autowired
	MockMvc mockMvc;

	@Autowired
	OAuth2AuthorizationService authorizationService;

	@Autowired
	AuthorizationRepository authorizations;

	@Test
	void tokensAreIssuedWithoutWritingAuthorizationRows() throws Exception {
		assertThat(authorizationService).isInstanceOf(InMemoryOAuth2AuthorizationService.class);
		long rowsBefore = authorizations.count();

		mockMvc.perform(clientCredentials("cc-client", "cc-secret", "api.read")).andExpect(status().isOk());

		assertThat(authorizations.count()).isEqualTo(rowsBefore);
	}
}
