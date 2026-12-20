package com.example.jidp;

import static com.example.jidp.AuthorizationCodeSteps.CODE_CHALLENGE;
import static com.example.jidp.AuthorizationCodeSteps.CODE_VERIFIER;
import static com.example.jidp.AuthorizationCodeSteps.authorize;
import static com.example.jidp.AuthorizationCodeSteps.login;
import static org.assertj.core.api.Assertions.assertThat;
import static org.hamcrest.Matchers.containsString;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import java.nio.charset.StandardCharsets;
import java.util.Base64;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.http.MediaType;
import org.springframework.mock.web.MockHttpSession;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.web.util.UriComponentsBuilder;

/** The fake client page /demo/callback.html, the second redirect URI of ac-client. */
@SpringBootTest
@AutoConfigureMockMvc
class DemoCallbackPageTests {

	static final String DEMO_CALLBACK = "http://127.0.0.1:9000/demo/callback.html";

	@Autowired
	MockMvc mockMvc;

	@Test
	void thePageIsServedWithoutLogin() throws Exception {
		mockMvc.perform(get("/demo/callback.html").accept(MediaType.TEXT_HTML))
			.andExpect(status().isOk())
			.andExpect(content().string(containsString("Demo callback")));
	}

	@Test
	void acClientIsSentToTheDemoPageAndItsCodeWorks() throws Exception {
		MockHttpSession session = login(mockMvc, "alice", "alice-password");

		String location = mockMvc.perform(authorize("ac-client", DEMO_CALLBACK, "openid api.read", CODE_CHALLENGE)
				.session(session))
			.andReturn().getResponse().getRedirectedUrl();
		assertThat(location).startsWith(DEMO_CALLBACK + "?code=");

		// The same exchange as the curl command the page shows.
		String code = UriComponentsBuilder.fromUriString(location).build().getQueryParams().getFirst("code");
		mockMvc.perform(post("/oauth2/token")
				.header("Authorization", "Basic " + Base64.getEncoder()
					.encodeToString("ac-client:ac-secret".getBytes(StandardCharsets.UTF_8)))
				.contentType(MediaType.APPLICATION_FORM_URLENCODED)
				.param("grant_type", "authorization_code")
				.param("code", code)
				.param("redirect_uri", DEMO_CALLBACK)
				.param("code_verifier", CODE_VERIFIER))
			.andExpect(status().isOk())
			.andExpect(jsonPath("$.access_token").isString())
			.andExpect(jsonPath("$.refresh_token").isString());
	}
}
