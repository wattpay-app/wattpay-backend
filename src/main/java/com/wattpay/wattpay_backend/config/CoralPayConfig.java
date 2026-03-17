package com.wattpay.wattpay_backend.config;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.http.MediaType;
import org.springframework.http.client.support.BasicAuthenticationInterceptor;
import org.springframework.web.client.RestTemplate;

@Configuration
public class CoralPayConfig {

    @Value("${coralpay.base-url}")
    private String baseUrl;

    @Value("${coralpay.username}")
    private String username;

    @Value("${coralpay.password}")
    private String password;

    @Bean
    public RestTemplate coralPayRestTemplate() {

        RestTemplate restTemplate = new RestTemplate();

        restTemplate.getInterceptors()
            .add(new BasicAuthenticationInterceptor(username, password));

        restTemplate.getInterceptors().add((request, body, execution) -> {

            // Always accept JSON
            request.getHeaders().set("Accept", "application/json");

            // Only set Content-Type for POST/PUT requests
            if (request.getMethod().name().equals("POST")
                    || request.getMethod().name().equals("PUT")) {

                request.getHeaders().setContentType(MediaType.APPLICATION_JSON);
            }

            return execution.execute(request, body);
        });

        return restTemplate;
    }

    public String getBaseUrl() {
        return baseUrl;
    }
}