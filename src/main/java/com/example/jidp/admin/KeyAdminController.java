package com.example.jidp.admin;

import java.time.Instant;
import java.util.Comparator;
import java.util.List;

import org.springframework.http.HttpStatus;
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

import com.example.jidp.key.SigningKey;
import com.example.jidp.key.SigningKeys;

/** Admin API for the signing key registry; only for users with role ADMIN. */
@RestController
@RequestMapping("/api/keys")
public class KeyAdminController {

	/** An entry as the API shows it: never the private part. The kid is generated, read-only. */
	public record KeyDto(Long id, String name, String kid, int clients, Instant createdAt) {
	}

	/** The body of add and rename: the logical name. */
	public record KeyName(String name) {
	}

	private final SigningKeys signingKeys;

	public KeyAdminController(SigningKeys signingKeys) {
		this.signingKeys = signingKeys;
	}

	@GetMapping
	public List<KeyDto> list() {
		return signingKeys.all().stream()
			.sorted(Comparator.comparing(SigningKey::getName))
			.map(this::dto)
			.toList();
	}

	/** A new entry: a new key with a generated kid. */
	@PostMapping
	@ResponseStatus(HttpStatus.CREATED)
	public KeyDto add(@RequestBody KeyName body) {
		return dto(call(() -> signingKeys.add(body.name())));
	}

	/** Renames the entry; the clients that use it follow. */
	@PutMapping("/{id}")
	public KeyDto rename(@PathVariable long id, @RequestBody KeyName body) {
		return dto(call(() -> signingKeys.rename(id, body.name())));
	}

	/** Deletes an entry that no client uses. */
	@DeleteMapping("/{id}")
	@ResponseStatus(HttpStatus.NO_CONTENT)
	public void delete(@PathVariable long id) {
		call(() -> {
			signingKeys.delete(id);
			return null;
		});
	}

	private KeyDto dto(SigningKey key) {
		return new KeyDto(key.getId(), key.getName(), key.getKid(), signingKeys.clientCount(key.getName()),
				key.getCreatedAt());
	}

	private static <T> T call(java.util.function.Supplier<T> work) {
		try {
			return work.get();
		}
		catch (IllegalArgumentException ex) {
			throw new ResponseStatusException(
					ex.getMessage() != null && ex.getMessage().startsWith("No ") ? HttpStatus.NOT_FOUND : HttpStatus.BAD_REQUEST,
					ex.getMessage());
		}
		catch (IllegalStateException ex) {
			throw new ResponseStatusException(HttpStatus.CONFLICT, ex.getMessage());
		}
	}
}
