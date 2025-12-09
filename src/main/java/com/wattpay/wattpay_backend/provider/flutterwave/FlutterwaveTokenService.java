package com.wattpay.wattpay_backend.provider.flutterwave;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import lombok.extern.slf4j.Slf4j;
import org.apache.http.impl.client.CloseableHttpClient;
import org.apache.http.impl.client.HttpClients;
import org.apache.http.impl.conn.PoolingHttpClientConnectionManager;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.context.annotation.Bean;
import org.springframework.http.*;
import org.springframework.http.client.HttpComponentsClientHttpRequestFactory;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Service;
import org.springframework.web.client.RestTemplate;

import java.time.Instant;

@Slf4j
@Service
public class FlutterwaveTokenService {

    @Value("${flutterwave.client-id}")
    private String clientId;

    @Value("${flutterwave.client-secret}")
    private String clientSecret;

    private volatile String accessToken;
    private volatile Instant expiresAt;

    private final RestTemplate restTemplate;
    private final ObjectMapper mapper = new ObjectMapper();

    public FlutterwaveTokenService() {
        this.restTemplate = buildRestTemplate();
    }

    /**
     * -------------------------------------------------------------
     *  🔧 Build stable RestTemplate with pooled connections
     * -------------------------------------------------------------
     */
    private RestTemplate buildRestTemplate() {

        PoolingHttpClientConnectionManager cm = new PoolingHttpClientConnectionManager();
        cm.setMaxTotal(200);
        cm.setDefaultMaxPerRoute(40);

        CloseableHttpClient httpClient = HttpClients.custom()
                .setConnectionManager(cm)
                .disableCookieManagement()
                .build();

        HttpComponentsClientHttpRequestFactory requestFactory =
                new HttpComponentsClientHttpRequestFactory(httpClient);

        // Timeouts
        requestFactory.setConnectTimeout(8000);
        requestFactory.setReadTimeout(10000);

        return new RestTemplate(requestFactory);
    }

    /**
     * -------------------------------------------------------------
     *  🔹 Get valid token (auto-refreshes when expiring)
     * -------------------------------------------------------------
     */
    public synchronized String getValidToken() {

        if (accessToken == null || Instant.now().isAfter(expiresAt.minusSeconds(60))) {
            refreshToken();
        }

        return accessToken;
    }

    /**
     * -------------------------------------------------------------
     *  🔹 Scheduled refresh (every 50 min)
     * -------------------------------------------------------------
     */
    @Scheduled(fixedDelay = 50 * 60 * 1000)
    public void scheduledRefresh() {
        try {
            refreshToken();
        } catch (Exception e) {
            log.error("❌ Scheduled token refresh failed", e);
        }
    }

    /**
     * -------------------------------------------------------------
     *  🔥 Refresh token using RestTemplate
     * -------------------------------------------------------------
     */
    private synchronized void refreshToken() {

        log.info("🔄 Refreshing Flutterwave access token...");

        String url = "https://idp.flutterwave.com/realms/flutterwave/protocol/openid-connect/token";

        HttpHeaders headers = new HttpHeaders();
        headers.setContentType(MediaType.APPLICATION_FORM_URLENCODED);

        // correct form body
        String form = "client_id=" + clientId
                + "&client_secret=" + clientSecret
                + "&grant_type=client_credentials";

        HttpEntity<String> requestEntity = new HttpEntity<>(form, headers);

        ResponseEntity<String> response;

        try {
            response = restTemplate.exchange(
                    url,
                    HttpMethod.POST,
                    requestEntity,
                    String.class
            );
        } catch (Exception ex) {
            log.error("❌ Token refresh request failed", ex);

            if (accessToken == null)
                throw new RuntimeException("No valid Flutterwave token available");

            return; // fallback to old token
        }

        if (response.getBody() == null) {
            throw new RuntimeException("Empty response from Flutterwave token API");
        }

        try {
            JsonNode json = mapper.readTree(response.getBody());

            this.accessToken = json.get("access_token").asText();
            int expiresIn = json.get("expires_in").asInt();
            this.expiresAt = Instant.now().plusSeconds(expiresIn);

            log.info("✅ Token acquired successfully (expires in {} sec)", expiresIn);

        } catch (Exception e) {
            log.error("❌ Unable to parse token response: {}", response.getBody(), e);
            throw new RuntimeException("Invalid Flutterwave token response", e);
        }
    }
}
