package com.example.jidp;

import static org.hamcrest.Matchers.containsString;
import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.redirectedUrl;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;
import static org.springframework.security.test.web.servlet.response.SecurityMockMvcResultMatchers.authenticated;
import static org.springframework.security.test.web.servlet.response.SecurityMockMvcResultMatchers.unauthenticated;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.http.MediaType;
import org.springframework.mock.web.MockHttpSession;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.util.ClassUtils;

import com.example.jidp.user.AppUser;
import com.example.jidp.user.AppUserRepository;

/** The static login page and the users read from the app_user table. */
@SpringBootTest
@AutoConfigureMockMvc
class LoginTests {

	@Autowired
	MockMvc mockMvc;

	@Autowired
	AppUserRepository users;

	@Test
	void theLoginPageIsStaticHtml() throws Exception {
		mockMvc.perform(get("/login.html"))
			.andExpect(status().isOk())
			.andExpect(content().contentTypeCompatibleWith(MediaType.TEXT_HTML))
			.andExpect(content().string(containsString("action=\"/login\"")))
			.andExpect(content().string(containsString("name=\"username\"")))
			.andExpect(content().string(containsString("name=\"password\"")))
			.andExpect(content().string(containsString("/jidp-logo.svg")))
			.andExpect(content().string(containsString("/login-default.css")));
		mockMvc.perform(get("/login-error.html"))
			.andExpect(status().isOk())
			.andExpect(content().string(containsString("Wrong user name or password.")))
			.andExpect(content().string(containsString("/jidp-logo.svg")))
			.andExpect(content().string(containsString("name=\"username\"")));
		mockMvc.perform(get("/jidp-logo.svg")).andExpect(status().isOk());
		mockMvc.perform(get("/login-default.css")).andExpect(status().isOk());
	}

	@Test
	void aBrowserThatIsNotLoggedInIsSentToTheLoginPage() throws Exception {
		mockMvc.perform(get("/").accept(MediaType.TEXT_HTML))
			.andExpect(status().is3xxRedirection())
			.andExpect(redirectedUrl("/login.html"));
	}

	@Test
	void aSeedUserLogsInWithoutCsrfToken() throws Exception {
		MockHttpSession session = new MockHttpSession();
		mockMvc.perform(AuthorizationCodeSteps.authorize("ac-client", AuthorizationCodeSteps.REDIRECT_URI, "openid",
				null).session(session).accept(MediaType.TEXT_HTML))
			.andExpect(redirectedUrl("/login.html"));
		mockMvc.perform(post("/login").session(session).param("username", "alice").param("password", "alice-password"))
			.andExpect(status().is3xxRedirection())
			.andExpect(authenticated().withUsername("alice").withRoles("USER"));
	}

	@Test
	void aLoginThatDoesNotComeFromAnApplicationIsRefused() throws Exception {
		mockMvc.perform(post("/login").param("username", "alice").param("password", "alice-password"))
			.andExpect(redirectedUrl("/login-error.html"))
			.andExpect(unauthenticated());
	}

	@Test
	void aWrongPasswordShowsTheErrorPage() throws Exception {
		mockMvc.perform(post("/login").param("username", "alice").param("password", "wrong"))
			.andExpect(status().is3xxRedirection())
			.andExpect(redirectedUrl("/login-error.html"))
			.andExpect(unauthenticated());
		mockMvc.perform(post("/login").param("username", "nobody").param("password", "x"))
			.andExpect(redirectedUrl("/login-error.html"))
			.andExpect(unauthenticated());
	}

	@Test
	void aDisabledUserCannotLogIn() throws Exception {
		AppUser bob = users.findByUsername("bob").orElseThrow();
		try {
			bob.setEnabled(false);
			users.save(bob);
			MockHttpSession session = new MockHttpSession();
			mockMvc.perform(AuthorizationCodeSteps.authorize("ac-client", AuthorizationCodeSteps.REDIRECT_URI,
					"openid", null).session(session).accept(MediaType.TEXT_HTML));
			mockMvc.perform(post("/login").session(session).param("username", "bob").param("password", "bob-password"))
				.andExpect(redirectedUrl("/login-error.html"))
				.andExpect(unauthenticated());
		}
		finally {
			bob.setEnabled(true);
			users.save(bob);
		}
	}

	@Test
	void thereIsNoTemplateEngine() {
		ClassLoader classLoader = getClass().getClassLoader();
		assertThat(ClassUtils.isPresent("org.thymeleaf.TemplateEngine", classLoader)).isFalse();
		assertThat(ClassUtils.isPresent("freemarker.template.Configuration", classLoader)).isFalse();
		assertThat(ClassUtils.isPresent("com.samskivert.mustache.Mustache", classLoader)).isFalse();
		assertThat(ClassUtils.isPresent("groovy.text.markup.MarkupTemplateEngine", classLoader)).isFalse();
	}
}
