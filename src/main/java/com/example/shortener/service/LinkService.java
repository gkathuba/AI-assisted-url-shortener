package com.example.shortener.service;

import com.example.shortener.api.Models;
import com.example.shortener.domain.ClickEvent;
import com.example.shortener.domain.ClickRepository;
import com.example.shortener.domain.Link;
import com.example.shortener.domain.LinkRepository;
import java.net.InetAddress;
import java.net.URI;
import java.net.UnknownHostException;
import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.SecureRandom;
import java.time.Instant;
import java.util.HexFormat;
import java.util.Locale;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.http.HttpStatus;
import org.springframework.scheduling.annotation.Async;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
public class LinkService {
    public record Result(LinkViewState state, Models.LinkView view) {
        public enum LinkViewState { CREATED, REPLAYED }
    }
    private static final String ALPHABET = "ABCDEFGHIJKLMNOPQRSTUVWXYZabcdefghijklmnopqrstuvwxyz0123456789-_";
    private static final SecureRandom RANDOM = new SecureRandom();
    private final LinkRepository links;
    private final ClickRepository clicks;
    private final String base;

    public LinkService(LinkRepository links, ClickRepository clicks,
                       @Value("${shortener.base-url:http://localhost:8080}") String base) {
        this.links = links;
        this.clicks = clicks;
        this.base = base.replaceAll("/+$", "");
    }

    @Transactional
    public Result create(Models.Create request, String idempotencyKey) {
        String destination = validate(request.url());
        String key = validateIdempotencyKey(idempotencyKey);
        String requestHash = hash(destination + "\n" + request.customAlias() + "\n" + request.expiresAt());
        if (key != null) {
            var existing = links.findByIdempotencyKey(key);
            if (existing.isPresent()) {
                if (!requestHash.equals(existing.get().getRequestHash()))
                    throw err("idempotency_conflict", "Idempotency key was used for a different request", HttpStatus.CONFLICT);
                return new Result(Result.LinkViewState.REPLAYED, view(existing.get()));
            }
        }
        String alias = request.customAlias() == null ? randomAlias() : request.customAlias();
        if (links.existsById(alias)) throw err("alias_conflict", "Alias is already in use", HttpStatus.CONFLICT);
        try {
            Link link = links.saveAndFlush(new Link(alias, destination, Instant.now(), request.expiresAt(), key, requestHash));
            return new Result(Result.LinkViewState.CREATED, view(link));
        } catch (DataIntegrityViolationException conflict) {
            throw err("conflict", "Alias or idempotency key is already in use", HttpStatus.CONFLICT);
        }
    }

    @Transactional(readOnly = true)
    public Link get(String alias, boolean activeOnly) {
        Link link = links.findById(alias).orElseThrow(() -> err("not_found", "Link was not found", HttpStatus.NOT_FOUND));
        if (activeOnly && link.inactive()) throw err("gone", "Link is no longer active", HttpStatus.GONE);
        return link;
    }

    @Transactional
    public void delete(String alias) { get(alias, false).delete(); }

    @Async
    @Transactional
    public void click(String alias, String referrer, String userAgent, String ip) {
        clicks.save(new ClickEvent(alias, trimTo(referrer, 512), trimTo(userAgent, 512), hash(ip).substring(0, 32)));
    }

    @Transactional(readOnly = true)
    public Models.Analytics analytics(String alias) {
        Link link = get(alias, false);
        var recent = clicks.findTop20ByAliasOrderByClickedAtDesc(alias).stream()
                .map(c -> new Models.ClickView(c.getClickedAt(), c.getReferrer(), c.getUserAgent())).toList();
        return new Models.Analytics(alias, clicks.countByAlias(alias), link.getCreatedAt(), recent);
    }

    public Models.LinkView view(Link link) {
        return new Models.LinkView(link.getAlias(), link.getDestination(), link.getCreatedAt(),
                link.getExpiresAt(), link.getDeletedAt(), base + "/" + link.getAlias());
    }

    private String validate(String raw) {
        try {
            URI uri = URI.create(raw);
            String scheme = uri.getScheme() == null ? "" : uri.getScheme().toLowerCase(Locale.ROOT);
            if (!(scheme.equals("http") || scheme.equals("https")) || uri.getHost() == null || uri.getUserInfo() != null)
                throw new IllegalArgumentException();
            String host = uri.getHost();
            if (host.equalsIgnoreCase("localhost") || host.endsWith(".localhost")) throw new IllegalArgumentException();
            if (host.matches("^[0-9.]+$") || host.contains(":")) {
                InetAddress address = InetAddress.getByName(host);
                if (address.isAnyLocalAddress() || address.isLoopbackAddress() || address.isLinkLocalAddress()
                        || address.isSiteLocalAddress() || address.isMulticastAddress()) throw new IllegalArgumentException();
            }
            return uri.toASCIIString();
        } catch (IllegalArgumentException | SecurityException | UnknownHostException invalid) {
            throw err("invalid_url", "URL must be an absolute public HTTP(S) URL without credentials", HttpStatus.BAD_REQUEST);
        }
    }

    private static String validateIdempotencyKey(String value) {
        if (value == null || value.isBlank()) return null;
        if (value.length() > 128)
            throw err("invalid_idempotency_key", "Idempotency-Key must not exceed 128 characters", HttpStatus.BAD_REQUEST);
        return value;
    }

    private static String randomAlias() {
        StringBuilder value = new StringBuilder(8);
        for (int i = 0; i < 8; i++) value.append(ALPHABET.charAt(RANDOM.nextInt(ALPHABET.length())));
        return value.toString();
    }
    private static String trimTo(String value, int max) {
        if (value == null || value.isBlank()) return null;
        return value.length() <= max ? value : value.substring(0, max);
    }
    private static String hash(String value) {
        try { return HexFormat.of().formatHex(MessageDigest.getInstance("SHA-256").digest(String.valueOf(value).getBytes(StandardCharsets.UTF_8))); }
        catch (Exception impossible) { throw new IllegalStateException(impossible); }
    }
    private static ServiceException err(String code, String message, HttpStatus status) { return new ServiceException(code, message, status); }
}
