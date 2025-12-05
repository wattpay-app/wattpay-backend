package com.wattpay.wattpay_backend.provider.flutterwave;

import jakarta.annotation.PostConstruct;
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

    private String accessToken;
    private Instant expiresAt;

    public FlutterwaveTokenService(WebClient.Builder builder) {
        this.webClient = builder
                .baseUrl("https://idp.flutterwave.com")
                .build();
    }

    @PostConstruct
    public void init() {
        refreshToken();
    }

    public synchronized String getValidToken() {
        if (accessToken == null || Instant.now().isAfter(expiresAt.minusSeconds(60))) {
            refreshToken();
        }
        return accessToken;
    }

    @Scheduled(fixedDelay = 5000) // check every 5 sec
    public void autoRefresh() {
        getValidToken();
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

        String response = tokenMono.block();
        try {
            var json = new com.fasterxml.jackson.databind.ObjectMapper().readTree(response);

            this.accessToken = json.get("access_token").asText();
            int expiresInSec = json.get("expires_in").asInt();
            this.expiresAt = Instant.now().plusSeconds(expiresInSec);

            log.info("✅ New Flutterwave Token Acquired {}", json.get("access_token").asText());
            log.info("✅ expires in {} sec", expiresInSec);
        } catch (Exception e) {
            log.error("❌ Failed to parse token response: {}", response, e);
        }
    }
}
