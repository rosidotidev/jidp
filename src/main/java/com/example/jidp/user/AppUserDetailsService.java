package com.example.jidp.user;

import org.springframework.security.core.userdetails.User;
import org.springframework.security.core.userdetails.UserDetails;
import org.springframework.security.core.userdetails.UserDetailsService;
import org.springframework.security.core.userdetails.UsernameNotFoundException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.util.StringUtils;

import com.example.jidp.login.LoginApplication;

/**
 * Loads the users who log in through the login page from the {@code app_user}
 * table. The user is read at every login, so a change made in the H2 console
 * applies at once.
 * <p>
 * A user can log in only to the application (OAuth client) it belongs to: the
 * application is taken from the authorization request that led to the login page.
 * A login that does not come from an authorization request is refused.
 */
@Service
@Transactional(readOnly = true)
public class AppUserDetailsService implements UserDetailsService {

	private final AppUserRepository users;

	public AppUserDetailsService(AppUserRepository users) {
		this.users = users;
	}

	@Override
	public UserDetails loadUserByUsername(String username) {
		String application = LoginApplication.currentClientId();
		AppUser user = users.findByUsername(username)
			.filter(found -> found.getClientId() != null && found.getClientId().equals(application))
			.orElseThrow(() -> new UsernameNotFoundException("Unknown user for this application"));
		return User.withUsername(user.getUsername())
			.password(user.getPassword())
			.roles(StringUtils.commaDelimitedListToStringArray(user.getRoles().replace(" ", "")))
			.disabled(!user.isEnabled())
			.build();
	}
}
