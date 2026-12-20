package com.example.jidp;

import static com.example.jidp.AdminApiTests.adminToken;
import static com.example.jidp.AdminApiTests.withToken;
import static com.example.jidp.TokenRequests.clientCredentialsToken;
import static com.example.jidp.TokenRequests.kidOf;
import static com.example.jidp.TokenRequests.verify;
import static org.assertj.core.api.Assertions.assertThat;
import static org.hamcrest.Matchers.hasItem;
import static org.hamcrest.Matchers.not;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.transaction.PlatformTransactionManager;

import com.example.jidp.client.Client;
import com.example.jidp.client.ClientRepository;
import com.example.jidp.key.SigningKeyRepository;
import com.example.jidp.key.SigningKeys;
import com.jayway.jsonpath.JsonPath;

/** The signing key registry: clients choose a logical name, tokens carry that entry's kid. */
@SpringBootTest
@AutoConfigureMockMvc
class SigningKeyTests {

	private static final String[] TEST_CLIENTS = { "api-key-test-a", "api-key-test-b", "api-key-test-c" };

	@Autowired
	MockMvc mockMvc;

	@Autowired
	SigningKeyRepository keyRepository;

	@Autowired
	PlatformTransactionManager transactionManager;

	@Autowired
	ClientRepository clients;

	@Autowired
	SigningKeys signingKeys;

	/** Client Credentials clients of this test (secrets secret-a, secret-b), without a logical name. */
	@BeforeEach
	void createTestClients() {
		createClient("api-key-test-a", "secret-a");
		createClient("api-key-test-b", "secret-b");
	}

	@AfterEach
	void deleteTestClients() {
		for (String clientId : TEST_CLIENTS) {
			clients.findByClientId(clientId).ifPresent(clients::delete);
		}
		keyRepository.findAll().stream()
			.filter(key -> key.getName().startsWith("api-key-test") || key.getName().startsWith("shared-test"))
			.forEach(keyRepository::delete);
	}

	private void createClient(String clientId, String secret) {
		Client client = new Client();
		client.setClientId(clientId);
		client.setClientSecret("{noop}" + secret);
		client.setClientName("Created by SigningKeyTests");
		client.setAuthenticationMethods("client_secret_basic");
		client.setGrantTypes("client_credentials");
		client.setScopes("api.read");
		client.setAccessTokenTtlSeconds(300);
		clients.save(client);
	}

	private String addEntry(String admin, String name) throws Exception {
		String body = mockMvc.perform(withToken(post("/api/keys"), admin)
				.contentType(MediaType.APPLICATION_JSON).content("{\"name\":\"" + name + "\"}"))
			.andExpect(status().isCreated())
			.andReturn().getResponse().getContentAsString();
		return JsonPath.read(body, "$.kid");
	}

	private void useEntry(String clientId, String name) {
		Client client = clients.findByClientId(clientId).orElseThrow();
		client.setSigningKey(name);
		clients.save(client);
	}

	private String token(String clientId, String secret) throws Exception {
		return clientCredentialsToken(mockMvc, clientId, secret, "api.read");
	}

	@Test
	void clientsWithTheSameLogicalNameGetTheSameKidAndAnotherNameAnotherKid() throws Exception {
		String admin = adminToken(mockMvc);
		String sharedKid = addEntry(admin, "shared-test-1");
		String otherKid = addEntry(admin, "shared-test-2");
		useEntry("api-key-test-a", "shared-test-1");
		useEntry("api-key-test-b", "shared-test-1");

		String tokenA = token("api-key-test-a", "secret-a");
		String tokenB = token("api-key-test-b", "secret-b");
		assertThat(kidOf(tokenA)).isEqualTo(sharedKid).isEqualTo(kidOf(tokenB));
		assertThat(verify(mockMvc, tokenA).getSubject()).isEqualTo("api-key-test-a");
		assertThat(verify(mockMvc, tokenB).getSubject()).isEqualTo("api-key-test-b");

		useEntry("api-key-test-b", "shared-test-2");
		String tokenB2 = token("api-key-test-b", "secret-b");
		assertThat(kidOf(tokenB2)).isEqualTo(otherKid).isNotEqualTo(sharedKid);
		verify(mockMvc, tokenB2);

		mockMvc.perform(get("/oauth2/jwks"))
			.andExpect(jsonPath("$.keys[*].kid", hasItem(sharedKid)))
			.andExpect(jsonPath("$.keys[*].kid", hasItem(otherKid)))
			.andExpect(jsonPath("$.keys[0].d").doesNotExist());
	}

	@Test
	void aClientWithoutLogicalNameGetsAnEntryNamedAfterItsClientId() throws Exception {
		String kid = kidOf(token("api-key-test-a", "secret-a"));
		assertThat(clients.findByClientId("api-key-test-a").orElseThrow().getSigningKey()).isEqualTo("api-key-test-a");
		assertThat(keyRepository.findByName("api-key-test-a").orElseThrow().getKid()).isEqualTo(kid);
		// The seed clients have their own entries too, different from each other.
		assertThat(kidOf(token("api-key-test-a", "secret-a"))).isNotEqualTo(kidOf(clientCredentialsToken(mockMvc, "cc-client", "cc-secret", "api.read")));
	}

	@Test
	void theRegistryIsStoredSoItStaysTheSameAfterARestart() throws Exception {
		String kid = kidOf(token("api-key-test-a", "secret-a"));
		SigningKeys afterRestart = new SigningKeys(keyRepository, clients, transactionManager);
		assertThat(afterRestart.kidOfClient("api-key-test-a")).isEqualTo(kid);
		assertThat(afterRestart.jwkSet().getKeyByKeyId(kid)).isNotNull();
		assertThat(keyRepository.findByName("api-key-test-a").orElseThrow().getPrivateKeyPem())
			.startsWith("-----BEGIN PRIVATE KEY-----");
	}

	@Test
	void renamingAnEntryUpdatesItsClientsAndAnUsedEntryCannotBeDeleted() throws Exception {
		String admin = adminToken(mockMvc);
		String kid = addEntry(admin, "shared-test-3");
		useEntry("api-key-test-a", "shared-test-3");
		Long id = keyRepository.findByName("shared-test-3").orElseThrow().getId();

		mockMvc.perform(withToken(delete("/api/keys/" + id), admin)).andExpect(status().isConflict());

		mockMvc.perform(withToken(put("/api/keys/" + id), admin)
				.contentType(MediaType.APPLICATION_JSON).content("{\"name\":\"shared-test-4\"}"))
			.andExpect(status().isOk())
			.andExpect(jsonPath("$.name").value("shared-test-4"))
			.andExpect(jsonPath("$.kid").value(kid))
			.andExpect(jsonPath("$.clients").value(1));
		assertThat(clients.findByClientId("api-key-test-a").orElseThrow().getSigningKey()).isEqualTo("shared-test-4");
		assertThat(kidOf(token("api-key-test-a", "secret-a"))).isEqualTo(kid);

		// A name already used is refused; once no client uses the entry it can be deleted.
		mockMvc.perform(withToken(put("/api/keys/" + id), admin)
				.contentType(MediaType.APPLICATION_JSON).content("{\"name\":\"cc-client\"}"))
			.andExpect(status().isConflict());
		useEntry("api-key-test-a", "api-key-test-a");
		mockMvc.perform(withToken(delete("/api/keys/" + id), admin)).andExpect(status().isNoContent());
		mockMvc.perform(get("/oauth2/jwks")).andExpect(jsonPath("$.keys[*].kid", not(hasItem(kid))));
	}

	@Test
	void theClientApiTakesALogicalNameAndShowsItWithTheKid() throws Exception {
		String admin = adminToken(mockMvc);
		String kid = addEntry(admin, "shared-test-5");
		String create = """
				{"clientId":"api-key-test-c","clientSecret":"secret-c","clientName":"Key test",
				 "authenticationMethods":"client_secret_basic","grantTypes":"client_credentials",
				 "scopes":"api.read","signingKey":"%s"}""";
		mockMvc.perform(withToken(post("/api/clients"), admin).contentType(MediaType.APPLICATION_JSON)
				.content(create.formatted("no-such-entry")))
			.andExpect(status().isBadRequest());
		mockMvc.perform(withToken(post("/api/clients"), admin).contentType(MediaType.APPLICATION_JSON)
				.content(create.formatted("shared-test-5")))
			.andExpect(status().isCreated())
			.andExpect(jsonPath("$.signingKey").value("shared-test-5"))
			.andExpect(jsonPath("$.kid").value(kid));
		assertThat(kidOf(token("api-key-test-c", "secret-c"))).isEqualTo(kid);

		// Without a logical name the client gets an entry of its own.
		mockMvc.perform(withToken(post("/api/clients"), admin).contentType(MediaType.APPLICATION_JSON)
				.content("""
						{"clientId":"api-key-test-d","clientSecret":"x","clientName":"Own key",
						 "authenticationMethods":"client_secret_basic","grantTypes":"client_credentials"}"""))
			.andExpect(status().isCreated())
			.andExpect(jsonPath("$.signingKey").value("api-key-test-d"))
			.andExpect(jsonPath("$.kid").isString());
		clients.findByClientId("api-key-test-d").ifPresent(clients::delete);
		keyRepository.findByName("api-key-test-d").ifPresent(keyRepository::delete);
		mockMvc.perform(withToken(get("/api/keys"), admin))
			.andExpect(jsonPath("$[*].name", hasItem("shared-test-5")));
	}
}
