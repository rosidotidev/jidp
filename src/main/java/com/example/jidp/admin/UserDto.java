package com.example.jidp.admin;

import com.fasterxml.jackson.annotation.JsonProperty;

import com.example.jidp.user.AppUser;

/**
 * A user as the admin API reads and writes it. The password is write-only: it is sent in
 * plain text, stored hashed, and never returned. On update an empty password keeps the old one.
 * {@code clientId} is the application the user belongs to; a missing {@code enabled} means true.
 */
public record UserDto(Long id, String username, @JsonProperty(access = JsonProperty.Access.WRITE_ONLY) String password,
		String roles, Boolean enabled, String clientId) {

	static UserDto of(AppUser user) {
		return new UserDto(user.getId(), user.getUsername(), null, user.getRoles(), user.isEnabled(), user.getClientId());
	}
}
