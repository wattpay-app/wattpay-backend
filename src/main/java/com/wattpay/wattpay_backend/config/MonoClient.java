package com.wattpay.wattpay_backend.config;

import java.util.Map;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.MediaType;
import org.springframework.stereotype.Service;
import org.springframework.web.reactive.function.client.WebClient;

import com.wattpay.wattpay_backend.dto.responses.MonoAccountLookupResponse;
import com.wattpay.wattpay_backend.dto.responses.MonoBanksResponse;

import lombok.RequiredArgsConstructor;

@Service
@RequiredArgsConstructor
public class MonoClient {

    private final WebClient webClient;

    @Value("${mono.secret-key}")
    private String monoSecretKey;

    public MonoBanksResponse fetchBanks() {
        return webClient.get()
                .uri("https://api.withmono.com/v3/lookup/banks")
                .header("mono-sec-key", monoSecretKey)
                .accept(MediaType.APPLICATION_JSON)
                .retrieve()
                .bodyToMono(MonoBanksResponse.class)
                .block();
    }

    public MonoAccountLookupResponse lookupAccount(String nipCode, String accountNumber) {
        Map<String, String> payload = Map.of(
                "nip_code", nipCode,
                "account_number", accountNumber
        );

        return webClient.post()
                .uri("https://api.withmono.com/v3/lookup/account-number")
                .header("mono-sec-key", monoSecretKey)
                .contentType(MediaType.APPLICATION_JSON)
                .accept(MediaType.APPLICATION_JSON)
                .bodyValue(payload)
                .retrieve()
                .bodyToMono(MonoAccountLookupResponse.class)
                .block();
    }
}
