package com.example.jidp;

import static org.assertj.core.api.Assertions.assertThat;

import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.context.SpringBootTest.WebEnvironment;
import org.springframework.boot.test.web.server.LocalServerPort;

import com.example.jidp.client.ClientRepository;
import com.example.jidp.user.AppUserRepository;

@SpringBootTest(webEnvironment = WebEnvironment.RANDOM_PORT)
class SeedDataTests {

	@Autowired
	ClientRepository clients;

	@Autowired
	AppUserRepository users;

	@LocalServerPort
	int port;

	@Test
	void seedClientsAreLoaded() {
		assertThat(clients.findByClientId("cc-client")).hasValueSatisfying(client -> {
			assertThat(client.getGrantTypes()).isEqualTo("client_credentials");
			assertThat(client.getClientSecret()).startsWith("{bcrypt}");
		});
		assertThat(clients.findByClientId("ac-client")).hasValueSatisfying(client -> {
			assertThat(client.getGrantTypes()).isEqualTo("authorization_code,refresh_token");
			assertThat(client.getRedirectUris()).isEqualTo("http://127.0.0.1:8080/callback,http://127.0.0.1:9000/demo/callback.html");
		});
	}

	@Test
	void seedUsersAreLoaded() {
		assertThat(users.findByUsername("alice")).hasValueSatisfying(user -> assertThat(user.isEnabled()).isTrue());
		assertThat(users.findByUsername("bob")).isPresent();
	}

	@Test
	void seedUsersBelongToAnApplication() {
		assertThat(users.findByUsername("alice").orElseThrow().getClientId()).isEqualTo("ac-client");
		assertThat(users.findByUsername("app1-user").orElseThrow().getClientId()).isEqualTo("app1");
		assertThat(users.findByUsername("app2-user").orElseThrow().getClientId()).isEqualTo("app2");
		assertThat(clients.findByClientId("app1")).isPresent();
		assertThat(clients.findByClientId("app2")).isPresent();
	}

	@Test
	void h2ConsoleIsReachableWithoutLogin() throws Exception {
		HttpResponse<String> response = HttpClient.newHttpClient().send(
				HttpRequest.newBuilder(URI.create("http://localhost:" + port + "/h2-console/")).build(),
				HttpResponse.BodyHandlers.ofString());
		assertThat(response.statusCode()).isEqualTo(200);
		assertThat(response.body()).containsIgnoringCase("h2");
	}
}
