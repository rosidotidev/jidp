package com.example.jidp.login;

import java.io.IOException;
import java.util.Objects;

import jakarta.servlet.FilterChain;
import jakarta.servlet.ServletException;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;

import org.springframework.security.authentication.AnonymousAuthenticationToken;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.web.filter.OncePerRequestFilter;

import com.example.jidp.user.AppUserRepository;

/**
 * On {@code /oauth2/authorize}: if the browser is logged in as a user of another
 * application, it is treated as not logged in, so it gets the login page of the
 * requested application instead of a code for the wrong user.
 */
public class ApplicationSwitchFilter extends OncePerRequestFilter {

	private final AppUserRepository users;

	public ApplicationSwitchFilter(AppUserRepository users) {
		this.users = users;
	}

	@Override
	protected boolean shouldNotFilter(HttpServletRequest request) {
		return !request.getRequestURI().equals(request.getContextPath() + "/oauth2/authorize")
				|| request.getParameter("client_id") == null;
	}

	@Override
	protected void doFilterInternal(HttpServletRequest request, HttpServletResponse response, FilterChain chain)
			throws ServletException, IOException {
		Authentication user = SecurityContextHolder.getContext().getAuthentication();
		if (user != null && user.isAuthenticated() && !(user instanceof AnonymousAuthenticationToken)) {
			String userApplication = users.findByUsername(user.getName()).map(u -> u.getClientId()).orElse(null);
			if (!Objects.equals(userApplication, request.getParameter("client_id"))) {
				// For this request only: the session keeps the old login until the user logs in again.
				SecurityContextHolder.clearContext();
			}
		}
		chain.doFilter(request, response);
	}
}
