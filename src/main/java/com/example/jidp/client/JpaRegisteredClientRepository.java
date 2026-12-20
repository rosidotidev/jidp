package com.example.jidp.client;

import java.time.Duration;
import java.util.Set;

import org.springframework.security.oauth2.core.AuthorizationGrantType;
import org.springframework.security.oauth2.core.ClientAuthenticationMethod;
import org.springframework.security.oauth2.server.authorization.client.RegisteredClient;
import org.springframework.security.oauth2.server.authorization.client.RegisteredClientRepository;
import org.springframework.security.oauth2.server.authorization.settings.ClientSettings;
import org.springframework.security.oauth2.server.authorization.settings.TokenSettings;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.util.StringUtils;

/**
 * Lets Spring Authorization Server read its clients from the {@code oauth_client}
 * table. The client is read at every request, so a change made in the H2
 * console applies at once, without a restart.
 */
@Component
@Transactional(readOnly = true)
public class JpaRegisteredClientRepository implements RegisteredClientRepository {

	private final ClientRepository clients;

	public JpaRegisteredClientRepository(ClientRepository clients) {
		this.clients = clients;
	}

	@Override
	public RegisteredClient findById(String id) {
		return clients.findById(Long.valueOf(id)).map(JpaRegisteredClientRepository::toRegisteredClient).orElse(null);
	}

	@Override
	public RegisteredClient findByClientId(String clientId) {
		return clients.findByClientId(clientId).map(JpaRegisteredClientRepository::toRegisteredClient).orElse(null);
	}

	/**
	 * Clients are managed with SQL or the admin API, not through the Authorization Server. The
	 * Authorization Server saves a client only to re-hash its secret (e.g. a {@code {noop}} secret
	 * becomes {@code {bcrypt}} after the first login): only the secret is updated.
	 */
	@Override
	@Transactional
	public void save(RegisteredClient registeredClient) {
		Client client = clients.findByClientId(registeredClient.getClientId())
			.orElseThrow(() -> new UnsupportedOperationException(
					"jidp clients are added with SQL or the admin API, not by the Authorization Server"));
		client.setClientSecret(registeredClient.getClientSecret());
	}

	static RegisteredClient toRegisteredClient(Client client) {
		TokenSettings.Builder tokenSettings = TokenSettings.builder()
			.accessTokenTimeToLive(Duration.ofSeconds(client.getAccessTokenTtlSeconds()));
		if (client.getRefreshTokenTtlSeconds() > 0) {
			tokenSettings.refreshTokenTimeToLive(Duration.ofSeconds(client.getRefreshTokenTtlSeconds()));
		}
		Set<String> authenticationMethods = split(client.getAuthenticationMethods());
		// A public client (no secret) must always use PKCE; for confidential clients it is optional.
		boolean requirePkce = client.isRequirePkce()
				|| authenticationMethods.contains(ClientAuthenticationMethod.NONE.getValue());
		return RegisteredClient.withId(String.valueOf(client.getId()))
			.clientId(client.getClientId())
			.clientSecret(client.getClientSecret())
			.clientName(client.getClientName())
			.clientAuthenticationMethods(methods -> authenticationMethods
				.forEach(method -> methods.add(new ClientAuthenticationMethod(method))))
			.authorizationGrantTypes(grantTypes -> split(client.getGrantTypes())
				.forEach(grantType -> grantTypes.add(new AuthorizationGrantType(grantType))))
			.redirectUris(uris -> uris.addAll(split(client.getRedirectUris())))
			.postLogoutRedirectUris(uris -> uris.addAll(split(client.getPostLogoutRedirectUris())))
			.scopes(scopes -> scopes.addAll(split(client.getScopes())))
			.clientSettings(ClientSettings.builder()
				.requireProofKey(requirePkce)
				.requireAuthorizationConsent(client.isRequireConsent())
				.build())
			.tokenSettings(tokenSettings.build())
			.build();
	}

	private static Set<String> split(String commaSeparated) {
		return StringUtils.commaDelimitedListToSet(commaSeparated == null ? "" : commaSeparated.replace(" ", ""));
	}
}
