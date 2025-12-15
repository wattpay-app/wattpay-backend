package com.wattpay.wattpay_backend.config;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.web.reactive.function.client.WebClient;

@Configuration
public class MonoWebClientConfig {

    @Bean(name = "monoWebClient")
    public WebClient monoWebClient(
            WebClient.Builder builder,
            @Value("${mono.secret-key}") String monoSecretKey
    ) {
        return builder
                .baseUrl("https://api.withmono.com/v3")
                .defaultHeader(HttpHeaders.ACCEPT, MediaType.APPLICATION_JSON_VALUE)
                .defaultHeader("mono-sec-key", monoSecretKey)
                .build();
    }
}
