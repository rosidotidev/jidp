package com.example.jidp.admin;

import com.fasterxml.jackson.annotation.JsonProperty;

import com.example.jidp.client.Client;

/**
 * A client as the admin API reads and writes it. The secret is write-only: it is sent in
 * plain text, stored hashed, and never returned. On update an empty secret keeps the old one.
 * Missing values: TTLs 300 and 0 seconds, PKCE and consent off. {@code signingKey} is the logical
 * name of the client's signing key registry entry (empty: an entry of its own, named after the
 * client id); {@code kid} (read-only) is that entry's key id.
 */
public record ClientDto(Long id, String clientId, @JsonProperty(access = JsonProperty.Access.WRITE_ONLY) String clientSecret,
		String clientName, String authenticationMethods, String grantTypes, String redirectUris, String scopes,
		Integer accessTokenTtlSeconds, Integer refreshTokenTtlSeconds, Boolean requirePkce, Boolean requireConsent,
		String signingKey, @JsonProperty(access = JsonProperty.Access.READ_ONLY) String kid) {

	static ClientDto of(Client client, String kid) {
		return new ClientDto(client.getId(), client.getClientId(), null, client.getClientName(),
				client.getAuthenticationMethods(), client.getGrantTypes(), client.getRedirectUris(), client.getScopes(),
				client.getAccessTokenTtlSeconds(), client.getRefreshTokenTtlSeconds(), client.isRequirePkce(),
				client.isRequireConsent(), client.getSigningKey(), kid);
	}
}
