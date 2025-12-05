package com.wattpay.wattpay_backend.provider.flutterwave;

import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Service;
import org.springframework.web.reactive.function.client.WebClient;
import reactor.core.publisher.Mono;

import java.time.Instant;

@Slf4j
@Service
public class FlutterwaveTokenService {

    @Value("${flutterwave.client-id}")
    private String clientId;

    @Value("${flutterwave.client-secret}")
    private String clientSecret;

    private final WebClient webClient;

    private volatile String accessToken;
    private volatile Instant expiresAt;

    public FlutterwaveTokenService(WebClient.Builder builder) {
        this.webClient = builder.baseUrl("https://idp.flutterwave.com").build();
    }

    /**
     * Lazily get a valid token. Will refresh if null or expired.
     */
    public synchronized String getValidToken() {
        if (accessToken == null || Instant.now().isAfter(expiresAt.minusSeconds(60))) {
            try {
                refreshToken();
            } catch (Exception e) {
                log.error("❌ Failed to refresh Flutterwave token", e);
                // fallback: return existing token if available
                if (accessToken == null) {
                    throw new RuntimeException("No valid Flutterwave token available");
                }
            }
        }
        return accessToken;
    }

    /**
     * Auto-refresh token every 50 minutes
     */
    @Scheduled(fixedDelay = 50 * 60 * 1000) // 50 minutes
    public void scheduledRefresh() {
        try {
            refreshToken();
        } catch (Exception e) {
            log.error("❌ Scheduled token refresh failed", e);
        }
    }

    private synchronized void refreshToken() {
        log.info("🔄 Refreshing Flutterwave access token...");

        Mono<String> tokenMono = webClient.post()
                .uri("/realms/flutterwave/protocol/openid-connect/token")
                .header("Content-Type", "application/x-www-form-urlencoded")
                .bodyValue("client_id=" + clientId +
                           "&client_secret=" + clientSecret +
                           "&grant_type=client_credentials")
                .retrieve()
                .bodyToMono(String.class);

        String response = tokenMono.block(); // blocking call, ok in service

        try {
            var json = new com.fasterxml.jackson.databind.ObjectMapper().readTree(response);
            this.accessToken = json.get("access_token").asText();
            int expiresInSec = json.get("expires_in").asInt();
            this.expiresAt = Instant.now().plusSeconds(expiresInSec);

            log.info("✅ New Flutterwave Token Acquired: {}", accessToken);
            log.info("✅ Expires in {} sec", expiresInSec);
        } catch (Exception e) {
            log.error("❌ Failed to parse token response: {}", response, e);
            throw new RuntimeException("Failed to parse Flutterwave token", e);
        }
    }
}
