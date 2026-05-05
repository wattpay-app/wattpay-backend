package com.wattpay.wattpay_backend.config;

import io.netty.channel.ChannelOption;
import io.netty.channel.epoll.EpollChannelOption;
import io.netty.handler.ssl.SslContextBuilder;
import io.netty.handler.timeout.ReadTimeoutHandler;
import io.netty.handler.timeout.WriteTimeoutHandler;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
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
import io.netty.handler.ssl.util.InsecureTrustManagerFactory;
import javax.net.ssl.SSLException;
import java.time.Duration;

@Configuration
public class MonoWebClientConfig {

    private static final Logger log = LoggerFactory.getLogger(MonoWebClientConfig.class);

    @Value("${mono.secret-key}")
    private String monoSecretKey;

    @Value("${ecitizen.base-url}")
    private String eCitizenBaseUrl;

    /** Shared high-performance HTTP client (same pattern as Flutterwave) */
    private HttpClient httpClient() {
        return HttpClient.create(
                ConnectionProvider.builder("mono-pool")
                        .maxConnections(200)
                        .pendingAcquireTimeout(Duration.ofSeconds(30))
                        .pendingAcquireMaxCount(-1)
                        .maxIdleTime(Duration.ofMinutes(15))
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
     *  MONO API CLIENT
     * ------------------------------------------------------------- */
    @Bean(name = "monoWebClient")
    public WebClient monoWebClient(WebClient.Builder builder) {
        return builder
                .baseUrl("https://api.withmono.com")
                .defaultHeader(HttpHeaders.ACCEPT, MediaType.APPLICATION_JSON_VALUE)
                .defaultHeader("mono-sec-key", monoSecretKey)
                .clientConnector(new ReactorClientHttpConnector(httpClient()))
                .filter(logRequest())
                .filter(logResponse())
                .filter(retryFilter())
                .build();
    }

    /* -------------------------------------------------------------
    *  ECITIZEN API CLIENT
    * ------------------------------------------------------------- */
    @Bean(name = "eCitizenWebClient")
    public WebClient eCitizenWebClient(WebClient.Builder builder) {
        return builder
                .baseUrl(eCitizenBaseUrl)
                .defaultHeader(HttpHeaders.ACCEPT, MediaType.APPLICATION_JSON_VALUE)
                .defaultHeader(HttpHeaders.CONTENT_TYPE, MediaType.APPLICATION_JSON_VALUE)
                // .clientConnector(new ReactorClientHttpConnector(httpClient()))
                .clientConnector(new ReactorClientHttpConnector(eCitizenHttpClient()))
                .filter(eCitizenLogRequest())
                .filter(eCitizenLogResponse())
                .filter(retryFilter())
                .build();
    }

    private HttpClient eCitizenHttpClient() {
        return HttpClient.create(
                ConnectionProvider.builder("ecitizen-pool")
                        .maxConnections(100)
                        .pendingAcquireTimeout(Duration.ofSeconds(30))
                        .pendingAcquireMaxCount(-1)
                        .maxIdleTime(Duration.ofMinutes(10))
                        .maxLifeTime(Duration.ofHours(1))
                        .evictInBackground(Duration.ofMinutes(5))
                        .build()
        )
                .protocol(HttpProtocol.HTTP11)
                .option(ChannelOption.CONNECT_TIMEOUT_MILLIS, 30_000)
                .option(ChannelOption.SO_KEEPALIVE, true)
                .option(ChannelOption.TCP_NODELAY, true)
                .responseTimeout(Duration.ofSeconds(60))
                .secure(spec -> {
                    try {
                        spec.sslContext(
                                SslContextBuilder.forClient()
                                        .trustManager(InsecureTrustManagerFactory.INSTANCE)
                                        .protocols("TLSv1.3", "TLSv1.2")
                                        .build()
                        );
                    } catch (SSLException e) {
                        throw new RuntimeException(e);
                    }
                })
                .doOnConnected(conn -> conn
                        .addHandlerLast(new ReadTimeoutHandler(60))
                        .addHandlerLast(new WriteTimeoutHandler(60))
                );
    }

    /* -------------------------------------------------------------
     *  FILTERS
     * ------------------------------------------------------------- */
    private ExchangeFilterFunction logRequest() {
        return ExchangeFilterFunction.ofRequestProcessor(request -> {
            log.debug("➡️ Mono Request | {} {}", request.method(), request.url());
            return Mono.just(request);
        });
    }

    private ExchangeFilterFunction logResponse() {
        return ExchangeFilterFunction.ofResponseProcessor(response -> {
            log.debug("⬅️ Mono Response | HTTP {}", response.statusCode());
            return Mono.just(response);
        });
    }

    private ExchangeFilterFunction eCitizenLogRequest() {
        return ExchangeFilterFunction.ofRequestProcessor(request -> {
            log.debug("➡️ eCitizen Request | {} {}", request.method(), request.url());
            return Mono.just(request);
        });
    }

    private ExchangeFilterFunction eCitizenLogResponse() {
        return ExchangeFilterFunction.ofResponseProcessor(response -> {
            log.debug("⬅️ eCitizen Response | HTTP {}", response.statusCode());
            return Mono.just(response);
        });
    }

    private ExchangeFilterFunction retryFilter() {
        return (request, next) ->
                next.exchange(request)
                        .retryWhen(Retry.backoff(3, Duration.ofSeconds(1))
                                .filter(e ->
                                        e instanceof java.io.IOException ||
                                        e instanceof reactor.netty.http.client.PrematureCloseException
                                )
                        );
    }
}
