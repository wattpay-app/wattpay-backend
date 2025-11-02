package com.wattpay.wattpay_backend.config;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.web.reactive.function.client.WebClient;

import java.nio.charset.StandardCharsets;
import java.util.Base64;

@Configuration
public class WebClientConfig {

    @Value("${providus.base-url}")
    private String providusBaseUrl;

    @Value("${providus.username}")
    private String providusUsername;

    @Value("${providus.password}")
    private String providusPassword;

    @Bean
    public WebClient providusWebClient(WebClient.Builder builder) {
        String authHeader = "Basic " + Base64.getEncoder()
                .encodeToString((providusUsername + ":" + providusPassword)
                        .getBytes(StandardCharsets.UTF_8));

        return builder
                .baseUrl(providusBaseUrl)
                .defaultHeader(HttpHeaders.AUTHORIZATION, authHeader)
                .defaultHeader(HttpHeaders.CONTENT_TYPE, MediaType.APPLICATION_JSON_VALUE)
                .build();
    }
}
