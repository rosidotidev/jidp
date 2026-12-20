package com.example.jidp.client;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.Table;

/**
 * An OAuth 2.0 client, stored in the {@code oauth_client} table.
 * List values (authentication methods, grant types, redirect URIs, scopes, post-logout redirect URIs)
 * are comma-separated strings, so they stay readable in the H2 console.
 */
@Entity
@Table(name = "oauth_client")
public class Client {

	@Id
	@GeneratedValue(strategy = GenerationType.IDENTITY)
	private Long id;

	/** The public identifier of the client, e.g. {@code cc-client}. */
	@Column(nullable = false, unique = true, length = 100)
	private String clientId;

	/** Hashed secret with its encoder prefix, e.g. {@code {bcrypt}...}; null for public clients. */
	@Column(length = 200)
	private String clientSecret;

	@Column(nullable = false, length = 200)
	private String clientName;

	/** E.g. {@code client_secret_basic,client_secret_post} or {@code none} for public clients. */
	@Column(nullable = false, length = 500)
	private String authenticationMethods;

	/** E.g. {@code client_credentials} or {@code authorization_code,refresh_token}. */
	@Column(nullable = false, length = 500)
	private String grantTypes;

	@Column(length = 1000)
	private String redirectUris;

	@Column(length = 1000)
	private String scopes;

	/** Where the browser may go back after logout (OIDC RP-initiated logout); comma-separated, or null. */
	@Column(length = 1000)
	private String postLogoutRedirectUris;

	@Column(nullable = false)
	private int accessTokenTtlSeconds;

	@Column(nullable = false)
	private int refreshTokenTtlSeconds;

	@Column(nullable = false)
	private boolean requirePkce;

	@Column(nullable = false)
	private boolean requireConsent;

	/** The logical name of the signing key registry entry whose key signs this client's tokens. */
	@Column(length = 100)
	private String signingKey;

	public Long getId() { return id; }
	public void setId(Long id) { this.id = id; }
	public String getClientId() { return clientId; }
	public void setClientId(String clientId) { this.clientId = clientId; }
	public String getClientSecret() { return clientSecret; }
	public void setClientSecret(String clientSecret) { this.clientSecret = clientSecret; }
	public String getClientName() { return clientName; }
	public void setClientName(String clientName) { this.clientName = clientName; }
	public String getAuthenticationMethods() { return authenticationMethods; }
	public void setAuthenticationMethods(String authenticationMethods) { this.authenticationMethods = authenticationMethods; }
	public String getGrantTypes() { return grantTypes; }
	public void setGrantTypes(String grantTypes) { this.grantTypes = grantTypes; }
	public String getRedirectUris() { return redirectUris; }
	public void setRedirectUris(String redirectUris) { this.redirectUris = redirectUris; }
	public String getScopes() { return scopes; }
	public void setScopes(String scopes) { this.scopes = scopes; }
	public String getPostLogoutRedirectUris() { return postLogoutRedirectUris; }
	public void setPostLogoutRedirectUris(String postLogoutRedirectUris) { this.postLogoutRedirectUris = postLogoutRedirectUris; }
	public int getAccessTokenTtlSeconds() { return accessTokenTtlSeconds; }
	public void setAccessTokenTtlSeconds(int accessTokenTtlSeconds) { this.accessTokenTtlSeconds = accessTokenTtlSeconds; }
	public int getRefreshTokenTtlSeconds() { return refreshTokenTtlSeconds; }
	public void setRefreshTokenTtlSeconds(int refreshTokenTtlSeconds) { this.refreshTokenTtlSeconds = refreshTokenTtlSeconds; }
	public boolean isRequirePkce() { return requirePkce; }
	public void setRequirePkce(boolean requirePkce) { this.requirePkce = requirePkce; }
	public boolean isRequireConsent() { return requireConsent; }
	public void setRequireConsent(boolean requireConsent) { this.requireConsent = requireConsent; }
	public String getSigningKey() { return signingKey; }
	public void setSigningKey(String signingKey) { this.signingKey = signingKey; }
}
