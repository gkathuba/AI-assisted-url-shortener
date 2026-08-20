package com.example.shortener.domain;

import java.util.Optional;
import org.springframework.data.jpa.repository.JpaRepository;

public interface LinkRepository extends JpaRepository<Link, String> {
    Optional<Link> findByIdempotencyKey(String idempotencyKey);
}
