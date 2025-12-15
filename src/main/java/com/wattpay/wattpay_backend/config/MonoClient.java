package com.wattpay.wattpay_backend.config;

import java.util.Map;

import org.springframework.beans.factory.annotation.Qualifier;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.MediaType;
import org.springframework.stereotype.Service;
import org.springframework.web.reactive.function.client.WebClient;

import com.wattpay.wattpay_backend.dto.responses.MonoAccountLookupResponse;
import com.wattpay.wattpay_backend.dto.responses.MonoBanksResponse;


@Service
public class MonoClient {

    private final WebClient webClient;

    public MonoClient(@Qualifier("monoWebClient") WebClient webClient) {
        this.webClient = webClient;
    }

    @Value("${mono.secret-key}")
    private String monoSecretKey;

    public MonoBanksResponse fetchBanks() {
        return webClient
                .get()
                .uri("/lookup/banks")
                .retrieve()
                .onStatus(
                status -> status.is4xxClientError() || status.is5xxServerError(),
                response -> response.bodyToMono(String.class)
            .map(body -> new RuntimeException("Mono API error: " + body))
)

                .bodyToMono(MonoBanksResponse.class)
                .block();
    }


    public MonoAccountLookupResponse lookupAccount(String nipCode, String accountNumber) {
        Map<String, String> payload = Map.of(
                "nip_code", nipCode,
                "account_number", accountNumber
        );

        return webClient
                .post()
                .uri("/lookup/account-number")
                .contentType(MediaType.APPLICATION_JSON)
                .bodyValue(payload)
                .retrieve()
                .bodyToMono(MonoAccountLookupResponse.class)
                .block();
    }


}
