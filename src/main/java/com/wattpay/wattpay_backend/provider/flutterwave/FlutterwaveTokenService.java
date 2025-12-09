package com.wattpay.wattpay_backend.provider.flutterwave;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import lombok.RequiredArgsConstructor;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;
import org.springframework.util.LinkedMultiValueMap;
import org.springframework.web.reactive.function.client.WebClient;
import reactor.util.retry.Retry;

import java.time.Duration;
import java.time.Instant;

@Service
@RequiredArgsConstructor
public class FlutterwaveTokenService {

    private static final Logger log = LoggerFactory.getLogger(FlutterwaveTokenService.class);

    private final WebClient flutterwaveTokenClient;
    private final ObjectMapper mapper = new ObjectMapper();

    @Value("${flutterwave.client-id}")
    private String clientId;

    @Value("${flutterwave.client-secret}")
    private String clientSecret;

    // Thread-safe token storage
    private volatile String accessToken;
    private volatile Instant expiresAt = Instant.EPOCH;

    public String getValidToken() {
        Instant now = Instant.now();

        // Fast path – token is still valid
        if (accessToken != null && now.isBefore(expiresAt.minusSeconds(60))) {
            return accessToken;
        }

        // Slow path – need to refresh
        synchronized (this) {
            // Double-checked locking – another thread might have refreshed already
            if (accessToken != null && now.isBefore(expiresAt.minusSeconds(60))) {
                return accessToken;
            }
            refreshTokenBlocking();
            return accessToken;
        }
    }

    private void refreshTokenBlocking() {
        log.info("Refreshing Flutterwave Experience API access token...");

        var form = new LinkedMultiValueMap<String, String>();
        form.add("grant_type", "client_credentials");
        form.add("client_id", clientId);
        form.add("client_secret", clientSecret);

        try {
            String response = flutterwaveTokenClient.post()
                    .uri("/realms/flutterwave/protocol/openid-connect/token")
                    .contentType(org.springframework.http.MediaType.APPLICATION_FORM_URLENCODED)
                    .bodyValue(form)
                    .retrieve()
                    .onStatus(
                        status -> status.is4xxClientError() || status.is5xxServerError(),
                        resp -> resp.bodyToMono(String.class)
                                .map(body -> new RuntimeException(
                                    "Flutterwave token endpoint error: " + resp.statusCode() + " – " + body))
                    )
                    .bodyToMono(String.class)
                    .retryWhen(Retry.backoff(3, Duration.ofSeconds(2))
                            .maxBackoff(Duration.ofSeconds(10))
                            .jitter(0.3))
                    .block(Duration.ofSeconds(20));

            if (response == null || response.isBlank()) {
                throw new RuntimeException("Empty response from Flutterwave IDP");
            }

            JsonNode json = mapper.readTree(response);
            String newToken = json.path("access_token").asText();
            int expiresIn = json.path("expires_in").asInt(3600);

            if (newToken.isBlank()) {
                throw new RuntimeException("access_token missing in Flutterwave response");
            }

            this.accessToken = newToken;
            this.expiresAt = Instant.now().plusSeconds(expiresIn);

            log.info("Flutterwave token refreshed successfully. Valid for {} seconds", expiresIn);

        } catch (Exception e) {
            log.error("Failed to refresh Flutterwave token", e);

            // If we have an old token, keep using it temporarily
            if (accessToken != null) {
                log.warn("Continuing with stale token due to refresh failure");
                return;
            }

            // First-time failure → fatal
            throw new IllegalStateException("Unable to obtain Flutterwave access token on startup", e);
        }
    }
}