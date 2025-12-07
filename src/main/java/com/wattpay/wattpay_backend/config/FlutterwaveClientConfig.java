package com.wattpay.wattpay_backend.config;

import com.wattpay.wattpay_backend.provider.flutterwave.FlutterwaveTokenService;
import io.netty.channel.ChannelOption;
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
import reactor.netty.http.client.HttpClient;
import reactor.util.retry.Retry;

import java.io.IOException;
import java.time.Duration;

@Configuration
public class FlutterwaveClientConfig {

    @Value("${flutterwave.secret}")
    private String flutterwaveSecretKey;

    /* -------------------------------------------------------------
     *  🔧 NETWORK SETTINGS - Prevent SSL handshake failures
     * ------------------------------------------------------------- */
    private HttpClient httpClient() {
        return HttpClient.create()
                .option(ChannelOption.CONNECT_TIMEOUT_MILLIS, 8000)
                .responseTimeout(Duration.ofSeconds(10))
                .doOnConnected(conn -> conn
                        .addHandlerLast(new ReadTimeoutHandler(10))
                        .addHandlerLast(new WriteTimeoutHandler(10))
                );
    }

    /* -------------------------------------------------------------
     *  🔹 TEST CLIENT (Static Test Key)
     * ------------------------------------------------------------- */
    @Bean
    public WebClient testClient(WebClient.Builder builder) {
        return builder
                .baseUrl("https://api.flutterwave.com/v3")
                .defaultHeader(HttpHeaders.AUTHORIZATION, "Bearer TEST_KEY")
                .defaultHeader(HttpHeaders.CONTENT_TYPE, MediaType.APPLICATION_JSON_VALUE)
                .clientConnector(new ReactorClientHttpConnector(httpClient()))
                .build();
    }

    /* -------------------------------------------------------------
     *  🔹 LIVE CLIENT (Static Secret Key)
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
     *  🔹 EXPERIENCE CLIENT (Dynamic Bearer Token + Retry)
     * ------------------------------------------------------------- */
    @Bean
    public WebClient expClient(
            WebClient.Builder builder,
            FlutterwaveTokenService tokenService
    ) {
        return builder
                .baseUrl("https://f4bexperience.flutterwave.com")
                .defaultHeader(HttpHeaders.CONTENT_TYPE, MediaType.APPLICATION_JSON_VALUE)

                // Inject dynamic Bearer token
                .filter(ExchangeFilterFunction.ofRequestProcessor(request -> {
                    String token = tokenService.getValidToken();
                    ClientRequest newRequest = ClientRequest.from(request)
                            .headers(h -> h.setBearerAuth(token))
                            .build();
                    return Mono.just(newRequest);
                }))

                // Retry transient connection issues with exponential backoff
                .filter(ExchangeFilterFunction.ofResponseProcessor(resp ->
                        Mono.just(resp)
                                .retryWhen(Retry.backoff(3, Duration.ofMillis(500))
                                        .filter(throwable ->
                                                throwable instanceof IOException ||
                                                throwable instanceof reactor.netty.http.client.PrematureCloseException
                                        ))
                ))

                .clientConnector(new ReactorClientHttpConnector(httpClient()))
                .build();
    }
}
