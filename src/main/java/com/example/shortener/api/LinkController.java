package com.example.shortener.api;

import com.example.shortener.domain.Link;
import com.example.shortener.service.LinkService;
import com.example.shortener.service.RateLimiter;
import com.example.shortener.service.ServiceException;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.validation.Valid;
import java.net.URI;
import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestHeader;
import org.springframework.web.bind.annotation.RestController;

@RestController
public class LinkController {
    private static final int CREATION_LOCK_STRIPES = 64;
    private final LinkService service;
    private final RateLimiter limiter;
    private final String admin;
    private final Object[] creationLocks = new Object[CREATION_LOCK_STRIPES];
    public LinkController(LinkService service, RateLimiter limiter, @Value("${shortener.admin-api-key:}") String admin) {
        this.service = service; this.limiter = limiter; this.admin = admin;
        for (int i = 0; i < creationLocks.length; i++) creationLocks[i] = new Object();
    }
    @PostMapping("/api/v1/links")
    public ResponseEntity<Models.LinkView> create(@Valid @RequestBody Models.Create request,
            @RequestHeader(value = "Idempotency-Key", required = false) String key, HttpServletRequest http) {
        limiter.check(http.getRemoteAddr());
        LinkService.Result result;
        String lockToken = key == null || key.isBlank() ? request.customAlias() : key;
        if (lockToken == null) {
            result = service.create(request, key);
        } else {
            Object lock = creationLocks[Math.floorMod(lockToken.hashCode(), creationLocks.length)];
            synchronized (lock) {
                result = service.create(request, key);
            }
        }
        HttpStatus status = result.state() == LinkService.Result.LinkViewState.CREATED ? HttpStatus.CREATED : HttpStatus.OK;
        return ResponseEntity.status(status).body(result.view());
    }
    @GetMapping("/api/v1/links/{alias}")
    public Models.LinkView get(@PathVariable String alias) { return service.view(service.get(alias, false)); }
    @GetMapping("/api/v1/links/{alias}/analytics")
    public Models.Analytics analytics(@PathVariable String alias) { return service.analytics(alias); }
    @DeleteMapping("/api/v1/links/{alias}")
    public ResponseEntity<Void> delete(@PathVariable String alias, @RequestHeader(value = "X-API-Key", required = false) String supplied) {
        if (admin.isBlank() || supplied == null || !MessageDigest.isEqual(admin.getBytes(StandardCharsets.UTF_8), supplied.getBytes(StandardCharsets.UTF_8)))
            throw new ServiceException("unauthorized", "A valid administrator API key is required", HttpStatus.UNAUTHORIZED);
        service.delete(alias);
        return ResponseEntity.noContent().build();
    }
    @GetMapping("/{alias:[A-Za-z0-9_-]{4,32}}")
    public ResponseEntity<Void> redirect(@PathVariable String alias, HttpServletRequest request) {
        Link link = service.get(alias, true);
        service.click(alias, request.getHeader("Referer"), request.getHeader("User-Agent"), request.getRemoteAddr());
        return ResponseEntity.status(HttpStatus.FOUND).location(URI.create(link.getDestination())).build();
    }
}
