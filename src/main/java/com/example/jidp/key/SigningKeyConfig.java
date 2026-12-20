package com.example.jidp.key;

import org.springframework.boot.ApplicationRunner;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.jdbc.core.JdbcTemplate;

import com.example.jidp.client.ClientRepository;
import com.nimbusds.jose.jwk.source.JWKSource;
import com.nimbusds.jose.proc.SecurityContext;

/**
 * The keys that sign and verify the tokens: the entries of the registry, all published on
 * {@code /oauth2/jwks}. Which key signs a token is chosen by its {@code kid} (see the token
 * customizer in SecurityConfig).
 */
@Configuration
public class SigningKeyConfig {

	@Bean
	JWKSource<SecurityContext> jwkSource(SigningKeys keys) {
		return (selector, context) -> selector.select(keys.jwkSet());
	}

	/**
	 * At start-up: a database of the first version (one key per client: columns client_id and
	 * active) is converted, then every client without a logical name gets an entry of its own,
	 * so the admin app can show each kid.
	 */
	@Bean
	ApplicationRunner prepareSigningKeys(JdbcTemplate jdbc, ClientRepository clients, SigningKeys keys) {
		return args -> {
			migrateFirstVersion(jdbc);
			clients.findAll().forEach(client -> keys.kidOfClient(client.getClientId()));
		};
	}

	/**
	 * The active key of a client becomes the entry named after the client id and the client
	 * uses it, keeping its kid; each older key becomes an unused entry named
	 * {@code <clientId>-<first 8 characters of kid>} (still published until deleted).
	 */
	static void migrateFirstVersion(JdbcTemplate jdbc) {
		Integer old = jdbc.queryForObject("""
				SELECT COUNT(*) FROM INFORMATION_SCHEMA.COLUMNS
				WHERE TABLE_NAME = 'SIGNING_KEY' AND COLUMN_NAME = 'CLIENT_ID'""", Integer.class);
		if (old == null || old == 0) {
			return;
		}
		jdbc.update("UPDATE signing_key SET name = client_id WHERE name IS NULL AND active = TRUE");
		jdbc.update("UPDATE signing_key SET name = client_id || '-' || SUBSTRING(kid, 1, 8) WHERE name IS NULL");
		jdbc.update("""
				UPDATE oauth_client SET signing_key = client_id
				WHERE signing_key IS NULL AND EXISTS (SELECT 1 FROM signing_key WHERE name = oauth_client.client_id)""");
		jdbc.execute("ALTER TABLE signing_key DROP COLUMN client_id");
		jdbc.execute("ALTER TABLE signing_key DROP COLUMN active");
	}
}
