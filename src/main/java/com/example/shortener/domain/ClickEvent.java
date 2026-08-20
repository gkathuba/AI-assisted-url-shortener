package com.example.shortener.domain;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.Index;
import jakarta.persistence.Table;
import java.time.Instant;

@Entity
@Table(name = "click_events", indexes = @Index(name = "idx_click_alias_time", columnList = "alias,clickedAt"))
public class ClickEvent {
    @Id @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;
    @Column(length = 32, nullable = false)
    private String alias;
    @Column(nullable = false)
    private Instant clickedAt;
    @Column(length = 512)
    private String referrer;
    @Column(length = 512)
    private String userAgent;
    @Column(length = 32)
    private String ipHash;

    protected ClickEvent() {}
    public ClickEvent(String alias, String referrer, String userAgent, String ipHash) {
        this.alias = alias;
        this.clickedAt = Instant.now();
        this.referrer = referrer;
        this.userAgent = userAgent;
        this.ipHash = ipHash;
    }
    public Instant getClickedAt() { return clickedAt; }
    public String getReferrer() { return referrer; }
    public String getUserAgent() { return userAgent; }
}
