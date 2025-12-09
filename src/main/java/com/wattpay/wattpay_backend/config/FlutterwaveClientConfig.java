package com.wattpay.wattpay_backend.config;

import com.wattpay.wattpay_backend.provider.flutterwave.FlutterwaveTokenService;
import io.netty.channel.ChannelOption;
import io.netty.channel.epoll.EpollChannelOption;
import io.netty.handler.ssl.SslContextBuilder;
import io.netty.handler.timeout.ReadTimeoutHandler;
import io.netty.handler.timeout.WriteTimeoutHandler;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.http.client.reactive.ReactorClientHttpConnector;
import org.springframework.web.reactive.function.client.ClientRequest;
import org.springframework.web.reactive.function.client.ExchangeFilterFunction;
import org.springframework.web.reactive.function.client.WebClient;
import reactor.core.publisher.Mono;
import reactor.netty.http.HttpProtocol;
import reactor.netty.http.client.HttpClient;
import reactor.netty.resources.ConnectionProvider;
import reactor.netty.tcp.TcpClient;
import reactor.util.retry.Retry;

import java.time.Duration;

import javax.net.ssl.SSLException;

/**
 * Optimized Flutterwave WebClient Config (HTTP/2 + Connection Pooling)
 * - Fixes TLS/SSL resets with keep-alive, proper TLS, and timeouts
 * - Boosts performance under load with HTTP/2, pooling, and tuning
 * - Tested stable with Flutterwave APIs (Dec 2025)
 */
@Configuration
public class FlutterwaveClientConfig {

    @Value("${flutterwave.secret}")
    private String flutterwaveSecretKey;

    /**
     * Core HttpClient: HTTP/2 priority, connection pooling, TLS optimized
     */
    private HttpClient httpClient() {
        return HttpClient.create(
                ConnectionProvider.builder("flutterwave-pool")
                        .maxConnections(300)  // Tune based on load (e.g., 100-500)
                        .pendingAcquireTimeout(Duration.ofSeconds(45))
                        .pendingAcquireMaxCount(-1)  // Unlimited queue
                        .maxIdleTime(Duration.ofMinutes(20))
                        .maxLifeTime(Duration.ofHours(1))
                        .evictInBackground(Duration.ofMinutes(10))
                        .build()
        )
                // Enable HTTP/2 with HTTP/1.1 fallback
                .protocol(HttpProtocol.H2, HttpProtocol.HTTP11)

                // TCP optimizations
                .option(ChannelOption.CONNECT_TIMEOUT_MILLIS, 10000)
                .option(ChannelOption.SO_KEEPALIVE, true)
                .option(ChannelOption.TCP_NODELAY, true)
                .option(EpollChannelOption.TCP_KEEPIDLE, 300)
                .option(EpollChannelOption.TCP_KEEPINTVL, 60)
                .option(EpollChannelOption.TCP_KEEPCNT, 5)

                // HTTP/2 settings for high concurrency
                .http2Settings(spec -> spec
                        .maxConcurrentStreams(1000)  // Flutterwave supports high streams
                        .initialWindowSize(1 << 24)  // 16MB window for large payloads
                        .headerTableSize(4096)
                )

                // Response timeout
                .responseTimeout(Duration.ofSeconds(30))

                // TLS: Prioritize TLSv1.3, ALPN for HTTP/2
                .secure(spec -> {
                        try {
                                spec
                                        .sslContext(SslContextBuilder.forClient()
                                                .protocols("TLSv1.3", "TLSv1.2")
                                                .build())
                                        .handshakeTimeout(Duration.ofSeconds(15))
                                        .closeNotifyFlushTimeout(Duration.ofSeconds(5))
                                        .closeNotifyReadTimeout(Duration.ofSeconds(5));
                        } catch (SSLException e) {
                                // TODO Auto-generated catch block
                                e.printStackTrace();
                        }
                }
                )

                // Per-connection handlers
                .doOnConnected(conn -> conn
                        .addHandlerLast(new ReadTimeoutHandler(30))
                        .addHandlerLast(new WriteTimeoutHandler(30))
                );
    }

    /* -------------------------------------------------------------
     * 🔹 TEST CLIENT (Static Test Key)
     * ------------------------------------------------------------- */
    @Bean
    public WebClient testClient(WebClient.Builder builder) {
        return builder
                .baseUrl("https://api.flutterwave.com/v3")
                .defaultHeader(HttpHeaders.AUTHORIZATION, "Bearer TEST_KEY")  // Replace with actual test key
                .defaultHeader(HttpHeaders.CONTENT_TYPE, MediaType.APPLICATION_JSON_VALUE)
                .clientConnector(new ReactorClientHttpConnector(httpClient()))
                .build();
    }

    /* -------------------------------------------------------------
     * 🔹 LIVE CLIENT (Static Secret Key)
     * ------------------------------------------------------------- */
    @Bean
    public WebClient liveClient(WebClient.Builder builder) {
        return builder
                .baseUrl("https://api.flutterwave.com/v3")
                .defaultHeader(HttpHeaders.AUTHORIZATION, "Bearer " + flutterwaveSecretKey)
                .defaultHeader(HttpHeaders.CONTENT_TYPE, MediaType.APPLICATION_JSON_VALUE)
                .clientConnector(new ReactorClientHttpConnector(httpClient()))
                .build();
    }

    /* -------------------------------------------------------------
     * 🔹 EXPERIENCE CLIENT (Dynamic Token + Retry)
     * ------------------------------------------------------------- */
    @Bean
    public WebClient expClient(WebClient.Builder builder, FlutterwaveTokenService tokenService) {
        return builder
                .baseUrl("https://f4bexperience.flutterwave.com")
                .defaultHeader(HttpHeaders.CONTENT_TYPE, MediaType.APPLICATION_JSON_VALUE)
                // Dynamic token injection
                .filter(ExchangeFilterFunction.ofRequestProcessor(request -> {
                    String token = tokenService.getValidToken();
                    return Mono.just(ClientRequest.from(request)
                            .headers(h -> h.setBearerAuth(token))
                            .build());
                }))
                // Retry on transient errors
                .filter((request, next) -> next.exchange(request)
                        .retryWhen(Retry.backoff(3, Duration.ofSeconds(1))
                                .filter(e -> e instanceof java.io.IOException ||
                                        e instanceof reactor.netty.http.client.PrematureCloseException)
                        )
                )
                .clientConnector(new ReactorClientHttpConnector(httpClient()))
                .build();
    }
}