package com.example.jidp;

import static org.assertj.core.api.Assertions.assertThat;

import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.context.SpringBootTest.WebEnvironment;
import org.springframework.boot.test.web.server.LocalServerPort;

/** The H2 console login form shows jidp's own database, not H2's generic in-memory default. */
@SpringBootTest(webEnvironment = WebEnvironment.RANDOM_PORT)
class H2ConsoleSettingsTests {

	@LocalServerPort
	int port;

	@Value("${spring.datasource.url}")
	String datasourceUrl;

	@Test
	void theLoginFormShowsTheJidpDatabase() throws Exception {
		HttpClient http = HttpClient.newHttpClient();
		String base = "http://localhost:" + port + "/h2-console/";

		String index = http.send(HttpRequest.newBuilder(URI.create(base)).build(),
				HttpResponse.BodyHandlers.ofString()).body();
		Matcher session = Pattern.compile("jsessionid=[a-z0-9]+").matcher(index);
		assertThat(session.find()).isTrue();

		String loginForm = http.send(HttpRequest.newBuilder(URI.create(base + "login.jsp?" + session.group())).build(),
				HttpResponse.BodyHandlers.ofString()).body();

		assertThat(datasourceUrl).startsWith("jdbc:h2:file:");
		assertThat(loginForm).contains("name=\"url\" value=\"" + datasourceUrl + "\"")
			.contains("name=\"user\" value=\"sa\"");
	}
}
