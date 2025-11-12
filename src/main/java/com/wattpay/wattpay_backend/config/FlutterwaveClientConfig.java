package com.wattpay.wattpay_backend.config;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.web.reactive.function.client.WebClient;

@Configuration
public class FlutterwaveClientConfig {

    @Value("${flutterwave.base-url:https://api.flutterwave.com/v3}")
    private String flutterwaveBaseUrl;

    @Value("${flutterwave.secret}")
    private String flutterwaveSecretKey;

    @Bean
    public WebClient flutterwaveWebClient(WebClient.Builder builder) {
        return builder
                .baseUrl(flutterwaveBaseUrl)
                .defaultHeader(HttpHeaders.AUTHORIZATION, "Bearer " + flutterwaveSecretKey)
                .defaultHeader(HttpHeaders.CONTENT_TYPE, MediaType.APPLICATION_JSON_VALUE)
                .build();
    }
}
