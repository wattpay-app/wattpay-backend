package com.wattpay.wattpay_backend.provider.flutterwave;

import java.time.Instant;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.beans.factory.annotation.Qualifier;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.HttpEntity;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.stereotype.Service;
import org.springframework.util.LinkedMultiValueMap;
import org.springframework.util.MultiValueMap;
import org.springframework.web.client.RestTemplate;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;

@Service
public class FlutterwaveTokenService {

    private static final Logger log = LoggerFactory.getLogger(FlutterwaveTokenService.class);

    private final RestTemplate restTemplate;
    private final ObjectMapper mapper = new ObjectMapper();

    @Value("${flutterwave.client-id}")
    private String clientId;

    @Value("${flutterwave.client-secret}")
    private String clientSecret;

    private String accessToken;
    private Instant expiresAt = Instant.EPOCH;

    @Autowired
    public FlutterwaveTokenService(
            @Qualifier("flutterwaveRestTemplate") RestTemplate restTemplate
    ) {
        this.restTemplate = restTemplate;
    }

    public String getAccessToken() {
        // If we're still valid for 60s, return existing
        if (accessToken != null && Instant.now().isBefore(expiresAt.minusSeconds(60))) {
            return accessToken;
        }
        return refreshToken();
    }

    public synchronized String getValidToken() {
        if (accessToken == null || Instant.now().isAfter(expiresAt.minusSeconds(60))) {
            try {
                refreshToken();
            } catch (Exception e) {
                log.error("❌ Token refresh failed", e);
                if (accessToken == null) {
                    throw new RuntimeException("No valid Flutterwave token available");
                }
            }
        }
        return accessToken;
    }

    private synchronized String refreshToken() {
        // Double check inside lock
        if (accessToken != null && Instant.now().isBefore(expiresAt.minusSeconds(60))) {
            return accessToken;
        }

        log.info("🔄 Refreshing Flutterwave access token...");

        String url = "https://idp.flutterwave.com/realms/flutterwave/protocol/openid-connect/token";

        HttpHeaders headers = new HttpHeaders();
        headers.setContentType(MediaType.APPLICATION_FORM_URLENCODED);

        MultiValueMap<String, String> form = new LinkedMultiValueMap<>();
        form.add("client_id", clientId);
        form.add("client_secret", clientSecret);
        form.add("grant_type", "client_credentials");

        HttpEntity<MultiValueMap<String, String>> entity = new HttpEntity<>(form, headers);

        try {
            String response = restTemplate.postForObject(url, entity, String.class);

            if (response == null) {
                throw new RuntimeException("Received empty response from Flutterwave token API");
            }

            JsonNode json = mapper.readTree(response);
            this.accessToken = json.get("access_token").asText();
            int expiresIn = json.get("expires_in").asInt();

            this.expiresAt = Instant.now().plusSeconds(expiresIn);

            log.info("✅ Token refreshed successfully. Expires in {} seconds", expiresIn);

            return this.accessToken;

        } catch (Exception e) {
            log.error("❌ Error refreshing Flutterwave access token: {}", e.getMessage(), e);
            throw new RuntimeException("Failed to refresh Flutterwave access token", e);
        }
    }
}
