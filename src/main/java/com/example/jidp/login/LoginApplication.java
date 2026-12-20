package com.example.jidp.login;

import java.util.regex.Pattern;

import jakarta.servlet.http.HttpServletRequest;

import org.springframework.core.io.ClassPathResource;
import org.springframework.security.web.savedrequest.HttpSessionRequestCache;
import org.springframework.security.web.savedrequest.SavedRequest;
import org.springframework.web.context.request.RequestContextHolder;
import org.springframework.web.context.request.ServletRequestAttributes;

/**
 * Which application (OAuth client) a login is for, and which login page it uses.
 * <p>
 * A browser reaches the login page from {@code /oauth2/authorize?client_id=...}; Spring
 * Security keeps that request in the session, so the login knows the application from it.
 */
public final class LoginApplication {

	/** The default login page, used by applications without their own page. */
	public static final String DEFAULT_LOGIN_PAGE = "/login.html";

	/** Client ids that can name a page: letters, digits, '-' and '_' only. */
	private static final Pattern SAFE_CLIENT_ID = Pattern.compile("[A-Za-z0-9_-]{1,100}");

	private static final HttpSessionRequestCache REQUEST_CACHE = new HttpSessionRequestCache();

	private LoginApplication() {
	}

	/** {@code /login/<clientId>.html} if that static page exists, otherwise {@link #DEFAULT_LOGIN_PAGE}. */
	public static String loginPage(String clientId) {
		if (clientId != null && SAFE_CLIENT_ID.matcher(clientId).matches()
				&& new ClassPathResource("static/login/" + clientId + ".html").exists()) {
			return "/login/" + clientId + ".html";
		}
		return DEFAULT_LOGIN_PAGE;
	}

	/** The client id of the authorization request saved in the current session, or null. */
	public static String currentClientId() {
		if (!(RequestContextHolder.getRequestAttributes() instanceof ServletRequestAttributes attributes)) {
			return null;
		}
		HttpServletRequest request = attributes.getRequest();
		SavedRequest saved = REQUEST_CACHE.getRequest(request, null);
		if (saved == null) {
			return null;
		}
		String[] clientIds = saved.getParameterValues("client_id");
		return (clientIds == null || clientIds.length == 0) ? null : clientIds[0];
	}
}
