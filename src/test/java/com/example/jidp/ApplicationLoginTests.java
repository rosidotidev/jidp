package com.example.jidp;

import static com.example.jidp.AuthorizationCodeSteps.authorize;
import static com.example.jidp.AuthorizationCodeSteps.login;
import static org.assertj.core.api.Assertions.assertThat;
import static org.hamcrest.Matchers.containsString;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.redirectedUrl;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;
import static org.springframework.security.test.web.servlet.response.SecurityMockMvcResultMatchers.unauthenticated;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.http.MediaType;
import org.springframework.mock.web.MockHttpSession;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.request.MockHttpServletRequestBuilder;

/** Each application (client) has its own login page and its own users: app1 and app2 from the seed data. */
@SpringBootTest
@AutoConfigureMockMvc
class ApplicationLoginTests {

	static final String DEMO_CALLBACK = "http://127.0.0.1:9000/demo/callback.html";

	@Autowired
	MockMvc mockMvc;

	static MockHttpServletRequestBuilder authorizeApp(String clientId) {
		return authorize(clientId, DEMO_CALLBACK, "openid", null).accept(MediaType.TEXT_HTML);
	}

	@Test
	void eachApplicationShowsItsOwnLoginPage() throws Exception {
		mockMvc.perform(authorizeApp("app1")).andExpect(redirectedUrl("/login/app1.html"));
		mockMvc.perform(authorizeApp("app2")).andExpect(redirectedUrl("/login/app2.html"));
		mockMvc.perform(get("/login/app1.html"))
			.andExpect(status().isOk())
			.andExpect(content().string(containsString("App 1")))
			.andExpect(content().string(containsString("action=\"/login\"")));
		mockMvc.perform(get("/login/app2.html"))
			.andExpect(status().isOk())
			.andExpect(content().string(containsString("App 2")));
	}

	@Test
	void anApplicationWithoutItsOwnPageUsesTheDefaultLoginPage() throws Exception {
		mockMvc.perform(authorize("ac-client", AuthorizationCodeSteps.REDIRECT_URI, "openid", null)
				.accept(MediaType.TEXT_HTML))
			.andExpect(redirectedUrl("/login.html"));
	}

	@Test
	void eachApplicationAcceptsItsOwnUsers() throws Exception {
		assertCodeIssued("app1", login(mockMvc, authorizeApp("app1"), "app1-user", "app1-password"));
		assertCodeIssued("app2", login(mockMvc, authorizeApp("app2"), "app2-user", "app2-password"));
	}

	@Test
	void aUserOfApp1IsRefusedOnApp2() throws Exception {
		MockHttpSession session = new MockHttpSession();
		mockMvc.perform(authorizeApp("app2").session(session));
		mockMvc.perform(post("/login").session(session).param("username", "app1-user").param("password", "app1-password"))
			.andExpect(redirectedUrl("/login-error.html"))
			.andExpect(unauthenticated());
		// ...and alice (ac-client) too.
		mockMvc.perform(post("/login").session(session).param("username", "alice").param("password", "alice-password"))
			.andExpect(redirectedUrl("/login-error.html"));
	}

	@Test
	void aBrowserLoggedInToApp1MustLogInAgainForApp2() throws Exception {
		MockHttpSession session = login(mockMvc, authorizeApp("app1"), "app1-user", "app1-password");
		mockMvc.perform(authorizeApp("app2").session(session))
			.andExpect(redirectedUrl("/login/app2.html"));
		// After logging in as an app2 user, app2 gets its code.
		mockMvc.perform(post("/login").session(session).param("username", "app2-user").param("password", "app2-password"))
			.andExpect(status().is3xxRedirection());
		assertCodeIssued("app2", session);
	}

	@Test
	void aClientIdThatIsNotASafeNameUsesTheDefaultPage() {
		assertThat(com.example.jidp.login.LoginApplication.loginPage("../index")).isEqualTo("/login.html");
		assertThat(com.example.jidp.login.LoginApplication.loginPage(null)).isEqualTo("/login.html");
	}

	private void assertCodeIssued(String clientId, MockHttpSession session) throws Exception {
		String location = mockMvc.perform(authorizeApp(clientId).session(session))
			.andReturn().getResponse().getRedirectedUrl();
		assertThat(location).startsWith(DEMO_CALLBACK + "?code=");
	}
}
