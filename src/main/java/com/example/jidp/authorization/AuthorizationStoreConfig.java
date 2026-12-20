package com.example.jidp.authorization;

import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.security.oauth2.server.authorization.InMemoryOAuth2AuthorizationService;
import org.springframework.security.oauth2.server.authorization.OAuth2AuthorizationService;
import org.springframework.security.oauth2.server.authorization.client.RegisteredClientRepository;

/**
 * Chooses where authorizations (codes and issued tokens) are stored, with the
 * property {@code jidp.authorization-store}:
 * <ul>
 * <li>{@code jpa} (default): in the {@code oauth_authorization} table, visible in the H2 console;</li>
 * <li>{@code memory}: in memory only, faster for performance runs.</li>
 * </ul>
 */
@Configuration
public class AuthorizationStoreConfig {

	@Bean
	@ConditionalOnProperty(name = "jidp.authorization-store", havingValue = "jpa", matchIfMissing = true)
	OAuth2AuthorizationService jpaAuthorizationService(AuthorizationRepository authorizations,
			RegisteredClientRepository registeredClients) {
		return new JpaOAuth2AuthorizationService(authorizations, registeredClients);
	}

	@Bean
	@ConditionalOnProperty(name = "jidp.authorization-store", havingValue = "memory")
	OAuth2AuthorizationService inMemoryAuthorizationService() {
		return new InMemoryOAuth2AuthorizationService();
	}
}
