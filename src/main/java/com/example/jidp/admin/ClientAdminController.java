package com.example.jidp.admin;

import java.util.List;

import org.springframework.http.HttpStatus;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.util.StringUtils;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.server.ResponseStatusException;

import com.example.jidp.client.Client;
import com.example.jidp.client.ClientRepository;
import com.example.jidp.key.SigningKeys;

/** Admin API for the {@code oauth_client} table; only for users with role ADMIN (see SecurityConfig). */
@RestController
@RequestMapping("/api/clients")
@Transactional
public class ClientAdminController {

	private final ClientRepository clients;

	private final PasswordEncoder passwordEncoder;

	private final SigningKeys signingKeys;

	public ClientAdminController(ClientRepository clients, PasswordEncoder passwordEncoder, SigningKeys signingKeys) {
		this.clients = clients;
		this.passwordEncoder = passwordEncoder;
		this.signingKeys = signingKeys;
	}

	@GetMapping
	public List<ClientDto> list() {
		return clients.findAll().stream().map(this::dto).toList();
	}

	/** The client with the kid of its signing key entry. */
	private ClientDto dto(Client client) {
		return ClientDto.of(client, signingKeys.kidOfName(client.getSigningKey()));
	}

	@PostMapping
	@ResponseStatus(HttpStatus.CREATED)
	public ClientDto create(@RequestBody ClientDto body) {
		check(body);
		if (clients.findByClientId(body.clientId()).isPresent()) {
			throw new ResponseStatusException(HttpStatus.CONFLICT, "Client id already used: " + body.clientId());
		}
		Client client = new Client();
		copy(body, client);
		return dto(clients.save(client));
	}

	@PutMapping("/{id}")
	public ClientDto update(@PathVariable Long id, @RequestBody ClientDto body) {
		check(body);
		Client client = clients.findById(id).orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND));
		clients.findByClientId(body.clientId()).filter(other -> !other.getId().equals(id)).ifPresent(other -> {
			throw new ResponseStatusException(HttpStatus.CONFLICT, "Client id already used: " + body.clientId());
		});
		copy(body, client);
		return dto(clients.save(client));
	}

	@DeleteMapping("/{id}")
	@ResponseStatus(HttpStatus.NO_CONTENT)
	public void delete(@PathVariable Long id) {
		clients.findById(id).ifPresent(client -> {
			clients.delete(client);
		});
	}

	private static void check(ClientDto body) {
		if (!StringUtils.hasText(body.clientId()) || !StringUtils.hasText(body.clientName())
				|| !StringUtils.hasText(body.authenticationMethods()) || !StringUtils.hasText(body.grantTypes())) {
			throw new ResponseStatusException(HttpStatus.BAD_REQUEST,
					"clientId, clientName, authenticationMethods and grantTypes are required");
		}
	}

	/**
	 * The logical name the client will use: the one given (it must be in the registry), else the
	 * one it has, else an entry of its own named after its client id.
	 */
	private String signingKeyName(ClientDto body, Client client) {
		if (StringUtils.hasText(body.signingKey())) {
			String name = body.signingKey().trim();
			if (!signingKeys.exists(name)) {
				throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Unknown signing key: " + name);
			}
			return name;
		}
		return client.getSigningKey() != null ? client.getSigningKey() : signingKeys.ensureEntry(client.getClientId());
	}

	private void copy(ClientDto body, Client client) {
		client.setClientId(body.clientId().trim());
		client.setClientName(body.clientName());
		client.setAuthenticationMethods(body.authenticationMethods());
		client.setGrantTypes(body.grantTypes());
		client.setRedirectUris(StringUtils.hasText(body.redirectUris()) ? body.redirectUris() : null);
		client.setScopes(StringUtils.hasText(body.scopes()) ? body.scopes() : null);
		client.setAccessTokenTtlSeconds(body.accessTokenTtlSeconds() != null ? body.accessTokenTtlSeconds() : 300);
		client.setRefreshTokenTtlSeconds(body.refreshTokenTtlSeconds() != null ? body.refreshTokenTtlSeconds() : 0);
		client.setRequirePkce(Boolean.TRUE.equals(body.requirePkce()));
		client.setRequireConsent(Boolean.TRUE.equals(body.requireConsent()));
		client.setSigningKey(signingKeyName(body, client));
		if (StringUtils.hasText(body.clientSecret())) {
			client.setClientSecret(passwordEncoder.encode(body.clientSecret()));
		}
	}
}
