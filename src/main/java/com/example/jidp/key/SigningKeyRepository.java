package com.example.jidp.key;

import java.util.Optional;

import org.springframework.data.jpa.repository.JpaRepository;

public interface SigningKeyRepository extends JpaRepository<SigningKey, Long> {

	Optional<SigningKey> findByName(String name);
}
