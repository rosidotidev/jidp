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

import com.example.jidp.user.AppUser;
import com.example.jidp.user.AppUserRepository;

/** Admin API for the {@code app_user} table; only for users with role ADMIN (see SecurityConfig). */
@RestController
@RequestMapping("/api/users")
@Transactional
public class UserAdminController {

	private final AppUserRepository users;

	private final PasswordEncoder passwordEncoder;

	public UserAdminController(AppUserRepository users, PasswordEncoder passwordEncoder) {
		this.users = users;
		this.passwordEncoder = passwordEncoder;
	}

	@GetMapping
	public List<UserDto> list() {
		return users.findAll().stream().map(UserDto::of).toList();
	}

	@PostMapping
	@ResponseStatus(HttpStatus.CREATED)
	public UserDto create(@RequestBody UserDto body) {
		check(body);
		if (!StringUtils.hasText(body.password())) {
			throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "password is required for a new user");
		}
		if (users.findByUsername(body.username()).isPresent()) {
			throw new ResponseStatusException(HttpStatus.CONFLICT, "User name already used: " + body.username());
		}
		AppUser user = new AppUser();
		copy(body, user);
		return UserDto.of(users.save(user));
	}

	@PutMapping("/{id}")
	public UserDto update(@PathVariable Long id, @RequestBody UserDto body) {
		check(body);
		AppUser user = users.findById(id).orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND));
		users.findByUsername(body.username()).filter(other -> !other.getId().equals(id)).ifPresent(other -> {
			throw new ResponseStatusException(HttpStatus.CONFLICT, "User name already used: " + body.username());
		});
		copy(body, user);
		return UserDto.of(users.save(user));
	}

	@DeleteMapping("/{id}")
	@ResponseStatus(HttpStatus.NO_CONTENT)
	public void delete(@PathVariable Long id) {
		users.deleteById(id);
	}

	private static void check(UserDto body) {
		if (!StringUtils.hasText(body.username()) || !StringUtils.hasText(body.roles())
				|| !StringUtils.hasText(body.clientId())) {
			throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "username, roles and clientId are required");
		}
	}

	private void copy(UserDto body, AppUser user) {
		user.setUsername(body.username().trim());
		user.setRoles(body.roles());
		user.setEnabled(!Boolean.FALSE.equals(body.enabled()));
		user.setClientId(body.clientId().trim());
		if (StringUtils.hasText(body.password())) {
			user.setPassword(passwordEncoder.encode(body.password()));
		}
	}
}
