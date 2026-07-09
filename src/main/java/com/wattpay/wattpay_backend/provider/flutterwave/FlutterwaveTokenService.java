package com.wattpay.wattpay_backend.provider.flutterwave;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import lombok.RequiredArgsConstructor;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.MediaType;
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

    // This is the HTTP/1.1-only client that fixes Connection reset by peer
    private final WebClient flutterwaveTokenClient;

    private final ObjectMapper mapper = new ObjectMapper();

    @Value("${flutterwave.client-id}")
    private String clientId;

    @Value("${flutterwave.client-secret}")
    private String clientSecret;

    // Volatile for thread-safe visibility
    private volatile String accessToken;
    private volatile Instant expiresAt = Instant.EPOCH;

    /**
     * Returns a valid access token — refreshes automatically if needed.
     */
    public String getValidToken() {
        // Check if current token is still valid
        if (accessToken != null && Instant.now().isBefore(expiresAt.minusSeconds(60))) {
            log.debug("Reusing existing Flutterwave token, expires in {} seconds",
                    Duration.between(Instant.now(), expiresAt).getSeconds());
            return accessToken;
        }

        synchronized (this) {
            // Double-check inside synchronized block
            if (accessToken != null && Instant.now().isBefore(expiresAt.minusSeconds(60))) {
                log.debug("Reusing existing Flutterwave token after synchronized check, expires in {} seconds",
                        Duration.between(Instant.now(), expiresAt).getSeconds());
                return accessToken;
            }

            log.info("Refreshing Flutterwave Experience API access token from idp.flutterwave.com...");
            refreshTokenBlocking();
            log.info("New Flutterwave token obtained successfully, expires at {}", expiresAt);
            return accessToken; // will be non-null after successful refresh
        }
    }

    private void refreshTokenBlocking() {
        var form = new LinkedMultiValueMap<String, String>();
        form.add("grant_type", "client_credentials");
        form.add("client_id", clientId);
        form.add("client_secret", clientSecret);

        try {
            String response = flutterwaveTokenClient.post()
                    .uri("/realms/flutterwave/protocol/openid-connect/token")
                    .contentType(MediaType.APPLICATION_FORM_URLENCODED)
                    .bodyValue(form)
                    .retrieve()
                    .onStatus(
                            status -> status.is4xxClientError() || status.is5xxServerError(),
                            resp -> resp.bodyToMono(String.class)
                                    .map(body -> new RuntimeException(
                                            "Flutterwave IDP error: " + resp.statusCode() + " — " + body))
                    )
                    .bodyToMono(String.class)
                    .retryWhen(Retry.backoff(4, Duration.ofSeconds(2))
                            .maxBackoff(Duration.ofSeconds(10))
                            .jitter(0.3)
                            .doAfterRetry(rs -> log.warn("Retry {}/4 after failure: {}", 
                                    rs.totalRetries(), rs.failure().getMessage()))
                    )
                    .block(Duration.ofSeconds(20));

            if (response == null || response.isBlank()) {
                throw new RuntimeException("Empty response from Flutterwave IDP");
            }

            JsonNode json = mapper.readTree(response);
            String newToken = json.path("access_token").asText(null);
            int expiresIn = json.path("expires_in").asInt(3600);

            if (newToken == null || newToken.isBlank()) {
                throw new RuntimeException("Missing access_token in Flutterwave response: " + response);
            }

            this.accessToken = newToken;
            this.expiresAt = Instant.now().plusSeconds(expiresIn);

            log.info("Flutterwave token refreshed successfully. Valid for {} seconds", expiresIn);
            log.info("Flutterwave token refreshed successfully. Token: ", newToken);

        } catch (Exception e) {
            log.error("Failed to refresh Flutterwave access token", e);

            if (accessToken != null) {
                log.warn("Continuing with stale token valid until {}", expiresAt);
                return; // don’t crash the app
            }

            throw new IllegalStateException("Cannot obtain Flutterwave access token on startup — check client-id/secret", e);
        }
    }

}