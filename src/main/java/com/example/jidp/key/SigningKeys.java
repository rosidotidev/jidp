package com.example.jidp.key;

import java.nio.charset.StandardCharsets;
import java.security.GeneralSecurityException;
import java.security.KeyFactory;
import java.security.KeyPair;
import java.security.KeyPairGenerator;
import java.security.interfaces.RSAPrivateCrtKey;
import java.security.interfaces.RSAPublicKey;
import java.security.spec.PKCS8EncodedKeySpec;
import java.security.spec.RSAPublicKeySpec;
import java.time.Instant;
import java.util.Base64;
import java.util.List;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;
import java.util.function.Supplier;

import org.springframework.stereotype.Service;
import org.springframework.transaction.PlatformTransactionManager;
import org.springframework.transaction.TransactionDefinition;
import org.springframework.transaction.support.TransactionTemplate;

import com.example.jidp.client.Client;
import com.example.jidp.client.ClientRepository;
import com.nimbusds.jose.JOSEException;
import com.nimbusds.jose.JWSAlgorithm;
import com.nimbusds.jose.jwk.JWK;
import com.nimbusds.jose.jwk.JWKSet;
import com.nimbusds.jose.jwk.KeyUse;
import com.nimbusds.jose.jwk.RSAKey;

/**
 * The signing key registry: entries with a logical name, a kid and an RSA key. A client
 * refers to an entry by its logical name; several clients can share one entry (same kid).
 * The keys are cached in memory as a JWK set; change them through this class (admin API),
 * not with SQL, or restart jidp.
 */
@Service
public class SigningKeys {

	private static final String PEM_BEGIN = "-----BEGIN PRIVATE KEY-----";

	private static final String PEM_END = "-----END PRIVATE KEY-----";

	private final SigningKeyRepository keys;

	private final ClientRepository clients;

	private final TransactionTemplate transaction;

	/** All the keys (private parts included), or null when they must be read again. */
	private volatile JWKSet cache;

	/** The kid of each logical name, to avoid a key query for every token. */
	private final Map<String, String> kids = new ConcurrentHashMap<>();

	public SigningKeys(SigningKeyRepository keys, ClientRepository clients,
			PlatformTransactionManager transactionManager) {
		this.keys = keys;
		this.clients = clients;
		// Its own transaction, committed before the caches are cleared, even when called
		// from inside another transaction (e.g. the admin API).
		this.transaction = new TransactionTemplate(transactionManager);
		this.transaction.setPropagationBehavior(TransactionDefinition.PROPAGATION_REQUIRES_NEW);
	}

	/** All the entries; {@code /oauth2/jwks} publishes their public parts. */
	public JWKSet jwkSet() {
		JWKSet current = cache;
		if (current == null) {
			List<JWK> all = keys.findAll().stream().<JWK>map(SigningKeys::toRsaKey).toList();
			current = new JWKSet(all);
			cache = current;
		}
		return current;
	}

	/**
	 * The kid that signs the tokens of a client: the kid of the entry named by the client. A
	 * client without a logical name gets an entry of its own, named after its client id.
	 */
	public String kidOfClient(String clientId) {
		return kidOfName(logicalNameOf(clientId));
	}

	/** The kid of the entry with this logical name. */
	public String kidOfName(String name) {
		String kid = kids.get(name);
		if (kid == null) {
			kid = keys.findByName(name).orElseThrow(() -> new IllegalArgumentException("No signing key " + name)).getKid();
			kids.put(name, kid);
		}
		return kid;
	}

	/** The logical name of a client, assigning an entry of its own when it has none. */
	private String logicalNameOf(String clientId) {
		Client client = clients.findByClientId(clientId).orElseThrow(() -> new IllegalArgumentException("No client " + clientId));
		if (client.getSigningKey() != null) {
			return client.getSigningKey();
		}
		return change(() -> {
			Client current = clients.findByClientId(clientId).orElseThrow();
			if (current.getSigningKey() == null) {
				current.setSigningKey(entryNamed(clientId).getName());
			}
			return current.getSigningKey();
		});
	}

	/** The entry with this name, created (with a new key) when missing; for a client's own entry. */
	public String ensureEntry(String name) {
		return change(() -> entryNamed(name).getName());
	}

	private SigningKey entryNamed(String name) {
		return keys.findByName(name).orElseGet(() -> create(name));
	}

	/** A new entry with a new key; the name must be unused. */
	public SigningKey add(String name) {
		String checked = checkName(name);
		return change(() -> {
			if (keys.findByName(checked).isPresent()) {
				throw new IllegalStateException("Signing key name already used: " + checked);
			}
			return create(checked);
		});
	}

	/** Renames an entry; the clients that use it follow. */
	public SigningKey rename(long id, String newName) {
		String checked = checkName(newName);
		return change(() -> {
			SigningKey key = find(id);
			String oldName = key.getName();
			if (!oldName.equals(checked)) {
				if (keys.findByName(checked).isPresent()) {
					throw new IllegalStateException("Signing key name already used: " + checked);
				}
				key.setName(checked);
				keys.saveAndFlush(key);
				clients.findBySigningKey(oldName).forEach(client -> client.setSigningKey(checked));
			}
			return key;
		});
	}

	/** Deletes an entry that no client uses. */
	public void delete(long id) {
		change(() -> {
			SigningKey key = find(id);
			int used = clients.findBySigningKey(key.getName()).size();
			if (used > 0) {
				throw new IllegalStateException(
						"Signing key " + key.getName() + " is used by " + used + " client(s) and cannot be deleted");
			}
			keys.delete(key);
			return null;
		});
	}

	public List<SigningKey> all() {
		return keys.findAll();
	}

	public boolean exists(String name) {
		return keys.findByName(name).isPresent();
	}

	public int clientCount(String name) {
		return clients.findBySigningKey(name).size();
	}

	private SigningKey find(long id) {
		return keys.findById(id).orElseThrow(() -> new IllegalArgumentException("No signing key " + id));
	}

	private static String checkName(String name) {
		if (name == null || name.isBlank() || name.trim().length() > 100) {
			throw new IllegalArgumentException("A logical name of 1 to 100 characters is required");
		}
		return name.trim();
	}

	/**
	 * Runs a change in its own transaction, one change at a time, and forgets the caches only
	 * after the commit, so a reader never caches a state without the change.
	 */
	private synchronized <T> T change(Supplier<T> work) {
		T result = transaction.execute(status -> work.get());
		cache = null;
		kids.clear();
		return result;
	}

	private SigningKey create(String name) {
		KeyPair keyPair = generate();
		SigningKey key = new SigningKey();
		key.setName(name);
		key.setPrivateKeyPem(toPem(keyPair));
		key.setKid(toRsaKey(key.getPrivateKeyPem()).getKeyID());
		key.setCreatedAt(Instant.now());
		return keys.saveAndFlush(key);
	}

	private static RSAKey toRsaKey(SigningKey key) {
		return toRsaKey(key.getPrivateKeyPem());
	}

	/** The JWK for a PEM private key; the key id is the RFC 7638 thumbprint, the same for the same key. */
	static RSAKey toRsaKey(String pem) {
		try {
			String body = pem.replace(PEM_BEGIN, "").replace(PEM_END, "").replaceAll("\\s", "");
			KeyFactory factory = KeyFactory.getInstance("RSA");
			RSAPrivateCrtKey privateKey = (RSAPrivateCrtKey) factory
				.generatePrivate(new PKCS8EncodedKeySpec(Base64.getDecoder().decode(body)));
			RSAPublicKey publicKey = (RSAPublicKey) factory
				.generatePublic(new RSAPublicKeySpec(privateKey.getModulus(), privateKey.getPublicExponent()));
			RSAKey key = new RSAKey.Builder(publicKey)
				.privateKey(privateKey)
				.keyUse(KeyUse.SIGNATURE)
				.algorithm(JWSAlgorithm.RS256)
				.build();
			return new RSAKey.Builder(key).keyIDFromThumbprint().build();
		}
		catch (GeneralSecurityException | JOSEException ex) {
			throw new IllegalStateException("Unreadable signing key", ex);
		}
	}

	private static String toPem(KeyPair keyPair) {
		String body = Base64.getMimeEncoder(64, "\n".getBytes(StandardCharsets.US_ASCII))
			.encodeToString(keyPair.getPrivate().getEncoded());
		return PEM_BEGIN + "\n" + body + "\n" + PEM_END + "\n";
	}

	private static KeyPair generate() {
		try {
			KeyPairGenerator generator = KeyPairGenerator.getInstance("RSA");
			generator.initialize(2048);
			return generator.generateKeyPair();
		}
		catch (GeneralSecurityException ex) {
			throw new IllegalStateException(ex);
		}
	}
}
