package com.example.shortener.api;

import com.fasterxml.jackson.annotation.JsonIgnoreProperties;
import jakarta.validation.constraints.Future;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;
import java.time.Instant;
import java.util.List;

public final class Models {
    private Models() {}

    @JsonIgnoreProperties(ignoreUnknown = false)
    public record Create(
            @NotBlank @Size(max = 2048) String url,
            @Pattern(regexp = "^[A-Za-z0-9_-]{4,32}$") String customAlias,
            @Future Instant expiresAt) {}

    public record LinkView(String alias, String destination, Instant createdAt,
                           Instant expiresAt, Instant deletedAt, String shortUrl) {}
    public record ClickView(Instant clickedAt, String referrer, String userAgent) {}
    public record Analytics(String alias, long totalClicks, Instant createdAt,
                            List<ClickView> recentClicks) {
        public Analytics {
            recentClicks = List.copyOf(recentClicks);
        }
    }
    public record ErrorDetail(String code, String message, String requestId) {}
    public record ErrorBody(ErrorDetail error) {}
}
