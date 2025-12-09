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
import org.springframework.web.reactive.function.client.*;
import reactor.core.publisher.Mono;
import reactor.netty.http.HttpProtocol;
import reactor.netty.http.client.HttpClient;
import reactor.netty.resources.ConnectionProvider;
import reactor.util.retry.Retry;

import javax.net.ssl.SSLException;
import java.time.Duration;


/**
 * Optimized Flutterwave WebClient Config (HTTP/2 + Connection Pooling)
 * - Fixes TLS/SSL resets
 * - Max performance under load
 * - Fully modern: no RestTemplate anywhere
 */
@Configuration
public class FlutterwaveClientConfig {

    @Value("${flutterwave.secret}")
    private String flutterwaveSecretKey;

    /** Shared high-performance HTTP/2 client – reused by ALL WebClients below */
    private HttpClient httpClient() {
        return HttpClient.create(
                ConnectionProvider.builder("flutterwave-pool")
                        .maxConnections(300)
                        .pendingAcquireTimeout(Duration.ofSeconds(45))
                        .pendingAcquireMaxCount(-1)
                        .maxIdleTime(Duration.ofMinutes(20))
                        .maxLifeTime(Duration.ofHours(1))
                        .evictInBackground(Duration.ofMinutes(10))
                        .build()
        )
                .protocol(HttpProtocol.H2, HttpProtocol.HTTP11)
                .option(ChannelOption.CONNECT_TIMEOUT_MILLIS, 10_000)
                .option(ChannelOption.SO_KEEPALIVE, true)
                .option(ChannelOption.TCP_NODELAY, true)
                .option(EpollChannelOption.TCP_KEEPIDLE, 300)
                .option(EpollChannelOption.TCP_KEEPINTVL, 60)
                .option(EpollChannelOption.TCP_KEEPCNT, 5)
                .http2Settings(spec -> spec
                        .maxConcurrentStreams(1000)
                        .initialWindowSize(1 << 24)
                )
                .responseTimeout(Duration.ofSeconds(30))
                .secure(spec -> {
                    try {
                        spec.sslContext(SslContextBuilder.forClient()
                                        .protocols("TLSv1.3", "TLSv1.2")
                                        .build())
                            .handshakeTimeout(Duration.ofSeconds(15))
                            .closeNotifyFlushTimeout(Duration.ofSeconds(5))
                            .closeNotifyReadTimeout(Duration.ofSeconds(5));
                    } catch (SSLException e) {
                        throw new RuntimeException(e);
                    }
                })
                .doOnConnected(conn -> conn
                        .addHandlerLast(new ReadTimeoutHandler(30))
                        .addHandlerLast(new WriteTimeoutHandler(30))
                );
    }

    /* -------------------------------------------------------------
        *  TOKEN CLIENT – MUST use HTTP/1.1 only (idp.flutterwave.com breaks on HTTP/2)
        * ------------------------------------------------------------- */
       @Bean(name = "flutterwaveTokenClient")
        public WebClient flutterwaveTokenClient(WebClient.Builder builder) {
        return builder
                .baseUrl("https://idp.flutterwave.com")
                .clientConnector(new ReactorClientHttpConnector(
                        HttpClient.create()
                                .protocol(HttpProtocol.HTTP11)
                                .responseTimeout(Duration.ofSeconds(30))
                                .secure(spec -> {
                                        try {
                                        spec.sslContext(io.netty.handler.ssl.SslContextBuilder.forClient().build());
                                        } catch (SSLException e) {
                                        throw new RuntimeException("SSL configuration failed for Flutterwave token client", e);
                                        }
                                })
                ))
                .build();
        }
                

    /* -------------------------------------------------------------
     *  TEST CLIENT (Static Test Key)
     * ------------------------------------------------------------- */
    @Bean
    public WebClient testClient(WebClient.Builder builder) {
        return builder
                .baseUrl("https://api.flutterwave.com/v3")
                .defaultHeader(HttpHeaders.AUTHORIZATION, "Bearer FLWSECK_TEST-xxx") // replace
                .defaultHeader(HttpHeaders.CONTENT_TYPE, MediaType.APPLICATION_JSON_VALUE)
                .clientConnector(new ReactorClientHttpConnector(httpClient()))
                .build();
    }

    /* -------------------------------------------------------------
     *  LIVE CLIENT (Static Secret Key)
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
     *  EXPERIENCE CLIENT (Dynamic Bearer Token)
     * ------------------------------------------------------------- */
    @Bean
    public WebClient expClient(WebClient.Builder builder, FlutterwaveTokenService tokenService) {
        return builder
                .baseUrl("https://f4bexperience.flutterwave.com")
                .defaultHeader(HttpHeaders.CONTENT_TYPE, MediaType.APPLICATION_JSON_VALUE)
                .clientConnector(new ReactorClientHttpConnector(httpClient()))
                .filter(ExchangeFilterFunction.ofRequestProcessor(request -> {
                    String token = tokenService.getValidToken();
                    return Mono.just(ClientRequest.from(request)
                            .headers(h -> h.setBearerAuth(token))
                            .build());
                }))
                .filter((request, next) -> next.exchange(request)
                        .retryWhen(Retry.backoff(3, Duration.ofSeconds(1))
                                .filter(e -> e instanceof java.io.IOException ||
                                        e instanceof reactor.netty.http.client.PrematureCloseException)
                        ))
                .build();
    }
}