package com.example.jidp.client;

import java.util.List;
import java.util.Optional;

import org.springframework.data.jpa.repository.JpaRepository;

public interface ClientRepository extends JpaRepository<Client, Long> {

	Optional<Client> findByClientId(String clientId);

	/** The clients that sign with the registry entry of this logical name. */
	List<Client> findBySigningKey(String signingKey);
}
