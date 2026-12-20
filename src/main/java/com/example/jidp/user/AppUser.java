package com.example.jidp.user;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.Table;

/**
 * A user who can log in through the jidp login page, stored in the
 * {@code app_user} table. Roles are a comma-separated string, e.g. {@code USER,ADMIN}.
 * Each user belongs to one application (one OAuth client, {@code client_id}) and can
 * log in only to it.
 */
@Entity
@Table(name = "app_user")
public class AppUser {

	@Id
	@GeneratedValue(strategy = GenerationType.IDENTITY)
	private Long id;

	@Column(nullable = false, unique = true, length = 100)
	private String username;

	/** Hashed password with its encoder prefix, e.g. {@code {bcrypt}...}. */
	@Column(nullable = false, length = 200)
	private String password;

	@Column(nullable = false, length = 200)
	private String roles;

	@Column(nullable = false)
	private boolean enabled;

	/** The application (OAuth client id) the user belongs to; a user without one cannot log in. */
	@Column(length = 100)
	private String clientId;

	public Long getId() { return id; }
	public void setId(Long id) { this.id = id; }
	public String getUsername() { return username; }
	public void setUsername(String username) { this.username = username; }
	public String getPassword() { return password; }
	public void setPassword(String password) { this.password = password; }
	public String getRoles() { return roles; }
	public void setRoles(String roles) { this.roles = roles; }
	public boolean isEnabled() { return enabled; }
	public void setEnabled(boolean enabled) { this.enabled = enabled; }
	public String getClientId() { return clientId; }
	public void setClientId(String clientId) { this.clientId = clientId; }
}
