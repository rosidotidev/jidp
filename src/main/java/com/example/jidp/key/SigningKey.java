package com.example.jidp.key;

import java.time.Instant;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.Lob;
import jakarta.persistence.Table;

/**
 * An entry of the signing key registry, stored in the {@code signing_key} table: a logical
 * name, the {@code kid} and the RSA key. Clients refer to an entry by its logical name
 * ({@code oauth_client.signing_key}); several clients can use the same entry, so the same kid.
 * All the entries are published on {@code /oauth2/jwks}.
 */
@Entity
@Table(name = "signing_key")
public class SigningKey {

	@Id
	@GeneratedValue(strategy = GenerationType.IDENTITY)
	private Long id;

	/**
	 * The logical name chosen in a client, e.g. {@code company-default}. Unique. Required (checked
	 * by SigningKeys; nullable in the schema only so that an older database can get the column).
	 */
	@Column(unique = true, length = 100)
	private String name;

	/** The key id, the {@code kid} in the token header: the RFC 7638 thumbprint of the key. */
	@Column(nullable = false, unique = true, length = 100)
	private String kid;

	/** The private key, PEM (PKCS#8). Fake test keys only: jidp is not for production. */
	@Lob
	@Column(nullable = false)
	private String privateKeyPem;

	@Column(nullable = false)
	private Instant createdAt;

	public Long getId() { return id; }
	public void setId(Long id) { this.id = id; }
	public String getName() { return name; }
	public void setName(String name) { this.name = name; }
	public String getKid() { return kid; }
	public void setKid(String kid) { this.kid = kid; }
	public String getPrivateKeyPem() { return privateKeyPem; }
	public void setPrivateKeyPem(String privateKeyPem) { this.privateKeyPem = privateKeyPem; }
	public Instant getCreatedAt() { return createdAt; }
	public void setCreatedAt(Instant createdAt) { this.createdAt = createdAt; }
}
