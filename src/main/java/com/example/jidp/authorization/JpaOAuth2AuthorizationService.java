package com.example.jidp.authorization;

import java.util.Map;
import java.util.function.Consumer;

import org.springframework.dao.DataRetrievalFailureException;
import org.springframework.security.jackson.SecurityJacksonModules;
import org.springframework.security.oauth2.core.AbstractOAuth2Token;
import org.springframework.security.oauth2.core.AuthorizationGrantType;
import org.springframework.security.oauth2.core.OAuth2AccessToken;
import org.springframework.security.oauth2.core.OAuth2RefreshToken;
import org.springframework.security.oauth2.core.endpoint.OAuth2ParameterNames;
import org.springframework.security.oauth2.core.oidc.OidcIdToken;
import org.springframework.security.oauth2.core.oidc.endpoint.OidcParameterNames;
import org.springframework.security.oauth2.server.authorization.OAuth2Authorization;
import org.springframework.security.oauth2.server.authorization.OAuth2AuthorizationCode;
import org.springframework.security.oauth2.server.authorization.OAuth2AuthorizationService;
import org.springframework.security.oauth2.server.authorization.OAuth2TokenType;
import org.springframework.security.oauth2.server.authorization.client.RegisteredClient;
import org.springframework.security.oauth2.server.authorization.client.RegisteredClientRepository;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.util.StringUtils;

import tools.jackson.core.type.TypeReference;
import tools.jackson.databind.json.JsonMapper;

/**
 * Stores the authorizations granted by jidp in the {@code oauth_authorization}
 * table, following the pattern Spring documents as "core services with JPA".
 * Active when {@code jidp.authorization-store} is {@code jpa} (the default).
 */
@Transactional
public class JpaOAuth2AuthorizationService implements OAuth2AuthorizationService {

	private static final TypeReference<Map<String, Object>> MAP = new TypeReference<>() { };

	private final AuthorizationRepository authorizations;

	private final RegisteredClientRepository registeredClients;

	private final JsonMapper json;

	public JpaOAuth2AuthorizationService(AuthorizationRepository authorizations,
			RegisteredClientRepository registeredClients) {
		this.authorizations = authorizations;
		this.registeredClients = registeredClients;
		this.json = JsonMapper.builder()
			.addModules(SecurityJacksonModules.getModules(getClass().getClassLoader()))
			.build();
	}

	@Override
	public void save(OAuth2Authorization authorization) {
		authorizations.save(toEntity(authorization));
	}

	@Override
	public void remove(OAuth2Authorization authorization) {
		authorizations.deleteById(authorization.getId());
	}

	@Override
	@Transactional(readOnly = true)
	public OAuth2Authorization findById(String id) {
		return authorizations.findById(id).map(this::toObject).orElse(null);
	}

	@Override
	@Transactional(readOnly = true)
	public OAuth2Authorization findByToken(String token, OAuth2TokenType tokenType) {
		if (tokenType == null) {
			return authorizations.findByAnyToken(token).map(this::toObject).orElse(null);
		}
		return switch (tokenType.getValue()) {
			case OAuth2ParameterNames.STATE -> authorizations.findByState(token).map(this::toObject).orElse(null);
			case OAuth2ParameterNames.CODE -> authorizations.findByAuthorizationCodeValue(token).map(this::toObject).orElse(null);
			case OAuth2ParameterNames.ACCESS_TOKEN -> authorizations.findByAccessTokenValue(token).map(this::toObject).orElse(null);
			case OAuth2ParameterNames.REFRESH_TOKEN -> authorizations.findByRefreshTokenValue(token).map(this::toObject).orElse(null);
			case OidcParameterNames.ID_TOKEN -> authorizations.findByOidcIdTokenValue(token).map(this::toObject).orElse(null);
			default -> null;
		};
	}

	private OAuth2Authorization toObject(Authorization entity) {
		RegisteredClient registeredClient = registeredClients.findById(entity.getRegisteredClientId());
		if (registeredClient == null) {
			throw new DataRetrievalFailureException("The client with id '" + entity.getRegisteredClientId()
					+ "' was not found in the oauth_client table.");
		}
		OAuth2Authorization.Builder builder = OAuth2Authorization.withRegisteredClient(registeredClient)
			.id(entity.getId())
			.principalName(entity.getPrincipalName())
			.authorizationGrantType(new AuthorizationGrantType(entity.getAuthorizationGrantType()))
			.authorizedScopes(StringUtils.commaDelimitedListToSet(entity.getAuthorizedScopes()))
			.attributes(attributes -> attributes.putAll(readMap(entity.getAttributes())));
		if (entity.getState() != null) {
			builder.attribute(OAuth2ParameterNames.STATE, entity.getState());
		}
		if (entity.getAuthorizationCodeValue() != null) {
			OAuth2AuthorizationCode code = new OAuth2AuthorizationCode(entity.getAuthorizationCodeValue(),
					entity.getAuthorizationCodeIssuedAt(), entity.getAuthorizationCodeExpiresAt());
			builder.token(code, metadata -> metadata.putAll(readMap(entity.getAuthorizationCodeMetadata())));
		}
		if (entity.getAccessTokenValue() != null) {
			OAuth2AccessToken accessToken = new OAuth2AccessToken(OAuth2AccessToken.TokenType.BEARER,
					entity.getAccessTokenValue(), entity.getAccessTokenIssuedAt(), entity.getAccessTokenExpiresAt(),
					StringUtils.commaDelimitedListToSet(entity.getAccessTokenScopes()));
			builder.token(accessToken, metadata -> metadata.putAll(readMap(entity.getAccessTokenMetadata())));
		}
		if (entity.getRefreshTokenValue() != null) {
			OAuth2RefreshToken refreshToken = new OAuth2RefreshToken(entity.getRefreshTokenValue(),
					entity.getRefreshTokenIssuedAt(), entity.getRefreshTokenExpiresAt());
			builder.token(refreshToken, metadata -> metadata.putAll(readMap(entity.getRefreshTokenMetadata())));
		}
		if (entity.getOidcIdTokenValue() != null) {
			OidcIdToken idToken = new OidcIdToken(entity.getOidcIdTokenValue(), entity.getOidcIdTokenIssuedAt(),
					entity.getOidcIdTokenExpiresAt(), readMap(entity.getOidcIdTokenClaims()));
			builder.token(idToken, metadata -> metadata.putAll(readMap(entity.getOidcIdTokenMetadata())));
		}
		return builder.build();
	}

	private Authorization toEntity(OAuth2Authorization authorization) {
		Authorization entity = new Authorization();
		entity.setId(authorization.getId());
		entity.setRegisteredClientId(authorization.getRegisteredClientId());
		entity.setPrincipalName(authorization.getPrincipalName());
		entity.setAuthorizationGrantType(authorization.getAuthorizationGrantType().getValue());
		entity.setAuthorizedScopes(StringUtils.collectionToCommaDelimitedString(authorization.getAuthorizedScopes()));
		entity.setAttributes(writeMap(authorization.getAttributes()));
		entity.setState(authorization.getAttribute(OAuth2ParameterNames.STATE));

		OAuth2Authorization.Token<OAuth2AuthorizationCode> code = authorization.getToken(OAuth2AuthorizationCode.class);
		setTokenValues(code, entity::setAuthorizationCodeValue, entity::setAuthorizationCodeIssuedAt,
				entity::setAuthorizationCodeExpiresAt, entity::setAuthorizationCodeMetadata);

		OAuth2Authorization.Token<OAuth2AccessToken> accessToken = authorization.getToken(OAuth2AccessToken.class);
		setTokenValues(accessToken, entity::setAccessTokenValue, entity::setAccessTokenIssuedAt,
				entity::setAccessTokenExpiresAt, entity::setAccessTokenMetadata);
		if (accessToken != null) {
			entity.setAccessTokenType(accessToken.getToken().getTokenType().getValue());
			entity.setAccessTokenScopes(StringUtils.collectionToCommaDelimitedString(accessToken.getToken().getScopes()));
		}

		OAuth2Authorization.Token<OAuth2RefreshToken> refreshToken = authorization.getToken(OAuth2RefreshToken.class);
		setTokenValues(refreshToken, entity::setRefreshTokenValue, entity::setRefreshTokenIssuedAt,
				entity::setRefreshTokenExpiresAt, entity::setRefreshTokenMetadata);

		OAuth2Authorization.Token<OidcIdToken> idToken = authorization.getToken(OidcIdToken.class);
		setTokenValues(idToken, entity::setOidcIdTokenValue, entity::setOidcIdTokenIssuedAt,
				entity::setOidcIdTokenExpiresAt, entity::setOidcIdTokenMetadata);
		if (idToken != null) {
			entity.setOidcIdTokenClaims(writeMap(idToken.getClaims()));
		}
		return entity;
	}

	private void setTokenValues(OAuth2Authorization.Token<? extends AbstractOAuth2Token> token, Consumer<String> value,
			Consumer<java.time.Instant> issuedAt, Consumer<java.time.Instant> expiresAt, Consumer<String> metadata) {
		if (token == null) {
			return;
		}
		AbstractOAuth2Token oauth2Token = token.getToken();
		value.accept(oauth2Token.getTokenValue());
		issuedAt.accept(oauth2Token.getIssuedAt());
		expiresAt.accept(oauth2Token.getExpiresAt());
		metadata.accept(writeMap(token.getMetadata()));
	}

	private Map<String, Object> readMap(String data) {
		return data == null || data.isBlank() ? Map.of() : json.readValue(data, MAP);
	}

	private String writeMap(Map<String, Object> data) {
		return json.writeValueAsString(data);
	}
}
