package com.wattpay.wattpay_backend.config;

import com.wattpay.wattpay_backend.provider.flutterwave.FlutterwaveTokenService;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.web.reactive.function.client.ClientRequest;
import org.springframework.web.reactive.function.client.ExchangeFilterFunction;
import org.springframework.web.reactive.function.client.WebClient;
import reactor.core.publisher.Mono;

@Configuration
public class FlutterwaveClientConfig {

    @Value("${flutterwave.secret}")
    private String flutterwaveSecretKey;

    /* -------------------------------------------------------------
     *  TEST CLIENT (Static Key)
     * ------------------------------------------------------------- */
    @Bean
    public WebClient testClient(WebClient.Builder builder) {
        return builder
                .baseUrl("https://api.flutterwave.com/v3")
                .defaultHeader("Authorization", "Bearer TEST_KEY")
                .defaultHeader(HttpHeaders.CONTENT_TYPE, MediaType.APPLICATION_JSON_VALUE)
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
                .build();
    }

    /* -------------------------------------------------------------
     *  EXPERIENCE CLIENT (Dynamic Bearer Token)
     * ------------------------------------------------------------- */
    @Bean
    public WebClient expClient(
            WebClient.Builder builder,
            FlutterwaveTokenService tokenService
    ) {

        return builder
                .baseUrl("https://f4bexperience.flutterwave.com")
                .defaultHeader(HttpHeaders.CONTENT_TYPE, MediaType.APPLICATION_JSON_VALUE)

                // 🔥 Add dynamic Authorization header before every request
                .filter(ExchangeFilterFunction.ofRequestProcessor(request -> {
                    String token = tokenService.getValidToken();

                    ClientRequest newRequest = ClientRequest.from(request)
                            .headers(headers -> headers.setBearerAuth(token))
                            .build();

                    return Mono.just(newRequest);
                }))

                .build();
    }
}
