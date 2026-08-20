package com.example.shortener.domain;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import java.time.Instant;

@Entity
@Table(name = "links")
public class Link {
    @Id @Column(length = 32, nullable = false)
    private String alias;
    @Column(length = 2048, nullable = false)
    private String destination;
    @Column(nullable = false, updatable = false)
    private Instant createdAt;
    private Instant expiresAt;
    private Instant deletedAt;
    @Column(unique = true, length = 128)
    private String idempotencyKey;
    @Column(length = 64)
    private String requestHash;

    protected Link() {}

    public Link(String alias, String destination, Instant createdAt, Instant expiresAt,
                String idempotencyKey, String requestHash) {
        this.alias = alias;
        this.destination = destination;
        this.createdAt = createdAt;
        this.expiresAt = expiresAt;
        this.idempotencyKey = idempotencyKey;
        this.requestHash = requestHash;
    }

    public boolean inactive() {
        return deletedAt != null || (expiresAt != null && !expiresAt.isAfter(Instant.now()));
    }
    public void delete() { if (deletedAt == null) deletedAt = Instant.now(); }
    public String getAlias() { return alias; }
    public String getDestination() { return destination; }
    public Instant getCreatedAt() { return createdAt; }
    public Instant getExpiresAt() { return expiresAt; }
    public Instant getDeletedAt() { return deletedAt; }
    public String getRequestHash() { return requestHash; }
}
