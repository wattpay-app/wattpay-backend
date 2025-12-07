package com.wattpay.wattpay_backend.provider.flutterwave;

import com.fasterxml.jackson.databind.ObjectMapper;
import io.netty.channel.ChannelOption;
import io.netty.handler.timeout.ReadTimeoutHandler;
import io.netty.handler.timeout.WriteTimeoutHandler;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Service;
import org.springframework.web.reactive.function.client.WebClient;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.http.client.reactive.ReactorClientHttpConnector;
import reactor.core.publisher.Mono;
import reactor.netty.http.client.HttpClient;
import reactor.util.retry.Retry;

import java.time.Duration;
import java.time.Instant;
import java.io.IOException;

@Slf4j
@Service
public class FlutterwaveTokenService {

    @Value("${flutterwave.client-id}")
    private String clientId;

    @Value("${flutterwave.client-secret}")
    private String clientSecret;

    private final WebClient webClient;
    private final ObjectMapper mapper = new ObjectMapper();

    private volatile String accessToken;
    private volatile Instant expiresAt;

    public FlutterwaveTokenService(WebClient.Builder builder) {

        // ✅ Stable Netty client to eliminate "Connection reset by peer"
        HttpClient httpClient = HttpClient.create()
                .option(ChannelOption.CONNECT_TIMEOUT_MILLIS, 8000)          // connection timeout
                .responseTimeout(Duration.ofSeconds(10))                    // server response timeout
                .doOnConnected(conn -> conn
                        .addHandlerLast(new ReadTimeoutHandler(10))        // read timeout
                        .addHandlerLast(new WriteTimeoutHandler(10)))      // write timeout
                .keepAlive(true)
                .compress(true);

        this.webClient = builder
                .baseUrl("https://idp.flutterwave.com")
                .defaultHeader(HttpHeaders.CONTENT_TYPE, MediaType.APPLICATION_FORM_URLENCODED_VALUE)
                .clientConnector(new ReactorClientHttpConnector(httpClient))  // ✔ correct connector
                .build();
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

    @Scheduled(fixedDelay = 50 * 60 * 1000)
    public void scheduledRefresh() {
        try {
            refreshToken();
        } catch (Exception e) {
            log.error("❌ Scheduled token refresh failed", e);
        }
    }

    private synchronized void refreshToken() {

        log.info("🔄 Refreshing Flutterwave access token...");

        String form = "client_id=" + clientId +
                      "&client_secret=" + clientSecret +
                      "&grant_type=client_credentials";

        String response = webClient.post()
                .uri("/realms/flutterwave/protocol/openid-connect/token")
                .bodyValue(form)
                .retrieve()
                .bodyToMono(String.class)

                // 🔥 Retry transient connection failures
                .retryWhen(
                        Retry.backoff(3, Duration.ofMillis(500))
                                .filter(ex -> ex instanceof IOException ||
                                              ex instanceof IllegalStateException)
                                .onRetryExhaustedThrow((retry, signal) ->
                                        new RuntimeException("Flutterwave token service unreachable"))
                )

                // 🔥 Prevents hangs
                .timeout(Duration.ofSeconds(15))

                .block();

        if (response == null) {
            throw new RuntimeException("Empty response from Flutterwave token API");
        }

        try {
            var json = mapper.readTree(response);

            this.accessToken = json.get("access_token").asText();
            int expiresInSec = json.get("expires_in").asInt();
            this.expiresAt = Instant.now().plusSeconds(expiresInSec);

            log.info("✅ Token Acquired (expires in {} sec)", expiresInSec);

        } catch (Exception e) {
            log.error("❌ Failed to parse token response: {}", response, e);
            throw new RuntimeException("Invalid Flutterwave token response", e);
        }
    }
}
