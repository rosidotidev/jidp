package com.example.jidp.login;

import java.io.IOException;

import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;

import org.springframework.security.core.AuthenticationException;
import org.springframework.security.web.AuthenticationEntryPoint;

/** Sends a browser that is not logged in to the login page of the application in {@code client_id}. */
public class ApplicationLoginEntryPoint implements AuthenticationEntryPoint {

	@Override
	public void commence(HttpServletRequest request, HttpServletResponse response,
			AuthenticationException authException) throws IOException {
		String page = LoginApplication.loginPage(request.getParameter("client_id"));
		response.sendRedirect(request.getContextPath() + page);
	}
}
