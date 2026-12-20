package com.example.jidp.config;

import java.util.ArrayList;
import java.util.List;
import java.util.stream.Collectors;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.core.annotation.Order;
import org.springframework.http.MediaType;
import org.springframework.security.config.Customizer;
import org.springframework.security.config.annotation.web.builders.HttpSecurity;
import org.springframework.security.config.annotation.web.configurers.HeadersConfigurer;
import org.springframework.security.config.http.SessionCreationPolicy;
import org.springframework.security.core.GrantedAuthority;
import org.springframework.security.crypto.factory.PasswordEncoderFactories;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.security.oauth2.server.authorization.OAuth2TokenType;
import org.springframework.security.oauth2.server.authorization.token.JwtEncodingContext;
import org.springframework.security.oauth2.server.authorization.token.OAuth2TokenCustomizer;
import org.springframework.security.oauth2.server.resource.authentication.JwtAuthenticationConverter;
import org.springframework.security.oauth2.server.resource.authentication.JwtGrantedAuthoritiesConverter;
import org.springframework.security.web.SecurityFilterChain;
import org.springframework.security.web.context.SecurityContextHolderFilter;
import org.springframework.security.web.util.matcher.MediaTypeRequestMatcher;
import org.springframework.web.cors.CorsConfiguration;
import org.springframework.web.cors.CorsConfigurationSource;
import org.springframework.web.cors.UrlBasedCorsConfigurationSource;

import com.example.jidp.key.SigningKeys;
import com.example.jidp.login.ApplicationLoginEntryPoint;
import com.example.jidp.login.ApplicationSwitchFilter;
import com.example.jidp.login.LoginApplication;
import com.example.jidp.user.AppUserRepository;

/**
 * Three security filter chains:
 * <ol>
 * <li>the Spring Authorization Server endpoints (token, authorize, JWKS, discovery...);</li>
 * <li>the admin API {@code /api/**}: access tokens of users with role ADMIN only;</li>
 * <li>everything else: the H2 console (open, it is a test tool) and the static HTML login pages.</li>
 * </ol>
 */
@Configuration
public class SecurityConfig {

	private static final String H2_CONSOLE = "/h2-console/**";

	/** The default static login page (src/main/resources/static); it posts to {@link #LOGIN}. */
	static final String LOGIN_PAGE = LoginApplication.DEFAULT_LOGIN_PAGE;

	/** The login pages of single applications, {@code /login/<client_id>.html}. */
	static final String APPLICATION_LOGIN_PAGES = "/login/*.html";

	/** Shown after a failed login: the login page with an error message. */
	static final String LOGIN_ERROR_PAGE = "/login-error.html";

	/** Claim of the access token that lists the user's roles, e.g. {@code ["ADMIN"]}. */
	static final String ROLES_CLAIM = "roles";

	/** Where the login form is posted. */
	static final String LOGIN = "/login";

	@Bean
	@Order(1)
	SecurityFilterChain authorizationServerSecurityFilterChain(HttpSecurity http, AppUserRepository users)
			throws Exception {
		http.oauth2AuthorizationServer(authorizationServer -> {
			http.securityMatcher(authorizationServer.getEndpointsMatcher());
			authorizationServer.oidc(Customizer.withDefaults());
		});
		http.authorizeHttpRequests(requests -> requests.anyRequest().authenticated());
		// The OIDC userinfo endpoint is called with an access token.
		http.oauth2ResourceServer(resourceServer -> resourceServer.jwt(Customizer.withDefaults()));
		// Browsers that are not logged in are sent to the login page of the application (client_id).
		http.exceptionHandling(exceptions -> exceptions.defaultAuthenticationEntryPointFor(
				new ApplicationLoginEntryPoint(), new MediaTypeRequestMatcher(MediaType.TEXT_HTML)));
		// Browser apps on their own server (the Angular clients) call discovery, JWKS, token and userinfo.
		http.cors(Customizer.withDefaults());
		// A browser logged in as a user of another application must log in again.
		http.addFilterAfter(new ApplicationSwitchFilter(users), SecurityContextHolderFilter.class);
		return http.build();
	}

	@Bean
	@Order(2)
	SecurityFilterChain adminApiSecurityFilterChain(HttpSecurity http) throws Exception {
		JwtGrantedAuthoritiesConverter roles = new JwtGrantedAuthoritiesConverter();
		roles.setAuthoritiesClaimName(ROLES_CLAIM);
		roles.setAuthorityPrefix("ROLE_");
		JwtAuthenticationConverter tokenToUser = new JwtAuthenticationConverter();
		tokenToUser.setJwtGrantedAuthoritiesConverter(roles);

		http.securityMatcher("/api/**");
		http.authorizeHttpRequests(requests -> requests.anyRequest().hasRole("ADMIN"));
		http.oauth2ResourceServer(resourceServer -> resourceServer.jwt(jwt -> jwt.jwtAuthenticationConverter(tokenToUser)));
		http.sessionManagement(session -> session.sessionCreationPolicy(SessionCreationPolicy.STATELESS));
		http.csrf(csrf -> csrf.disable());
		http.cors(Customizer.withDefaults());
		return http.build();
	}

	@Bean
	@Order(3)
	SecurityFilterChain defaultSecurityFilterChain(HttpSecurity http) throws Exception {
		http.authorizeHttpRequests(requests -> requests
			.requestMatchers(H2_CONSOLE, LOGIN_PAGE, LOGIN_ERROR_PAGE, APPLICATION_LOGIN_PAGES, "/login.css", "/login-default.css", "/jidp-logo.svg", "/demo/**")
				.permitAll()
			.anyRequest().authenticated());
		// The H2 console and the static login page post forms without a CSRF token;
		// the console runs in frames.
		http.csrf(csrf -> csrf.ignoringRequestMatchers(H2_CONSOLE, LOGIN));
		http.headers(headers -> headers.frameOptions(HeadersConfigurer.FrameOptionsConfig::sameOrigin));
		// Users come from the app_user table (AppUserDetailsService).
		http.formLogin(form -> form
			.loginPage(LOGIN_PAGE)
			.loginProcessingUrl(LOGIN)
			.failureUrl(LOGIN_ERROR_PAGE)
			.permitAll());
		return http.build();
	}

	/**
	 * Every JWT (access and ID token) is signed with the registry entry of its client: the customizer
	 * puts that entry's kid in the header, and the encoder picks the key with that kid.
	 * Access tokens issued to a logged-in user also carry the user's roles, used by the admin API.
	 */
	@Bean
	OAuth2TokenCustomizer<JwtEncodingContext> jwtCustomizer(SigningKeys signingKeys) {
		return context -> {
			context.getJwsHeader().keyId(signingKeys.kidOfClient(context.getRegisteredClient().getClientId()));
			if (!OAuth2TokenType.ACCESS_TOKEN.equals(context.getTokenType())) {
				return;
			}
			List<String> roles = context.getPrincipal().getAuthorities().stream()
				.map(GrantedAuthority::getAuthority)
				.filter(authority -> authority != null && authority.startsWith("ROLE_"))
				.map(authority -> authority.substring("ROLE_".length()))
				// An ArrayList: the authorization (with its claims) is stored as JSON, and Spring
				// Security's Jackson modules read back only well-known collection types.
				.collect(Collectors.toCollection(ArrayList::new));
			if (!roles.isEmpty()) {
				context.getClaims().claim(ROLES_CLAIM, roles);
			}
		};
	}

	/** Hashes new secrets and passwords as {@code {bcrypt}...}, and reads all the usual prefixes. */
	@Bean
	PasswordEncoder passwordEncoder() {
		return PasswordEncoderFactories.createDelegatingPasswordEncoder();
	}

	/** Origins of the browser apps allowed to call jidp (property {@code jidp.cors.allowed-origins}). */
	@Bean
	CorsConfigurationSource corsConfigurationSource(@Value("${jidp.cors.allowed-origins}") List<String> origins) {
		CorsConfiguration cors = new CorsConfiguration();
		cors.setAllowedOrigins(origins);
		cors.setAllowedMethods(List.of("GET", "POST", "PUT", "DELETE", "OPTIONS"));
		cors.setAllowedHeaders(List.of("*"));
		UrlBasedCorsConfigurationSource source = new UrlBasedCorsConfigurationSource();
		source.registerCorsConfiguration("/**", cors);
		return source;
	}
}
