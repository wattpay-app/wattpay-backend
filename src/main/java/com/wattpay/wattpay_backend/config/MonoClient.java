package com.wattpay.wattpay_backend.config;

import java.util.HashMap;
import java.util.Map;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Qualifier;
import org.springframework.http.MediaType;
import org.springframework.stereotype.Service;
import org.springframework.web.reactive.function.client.WebClient;

import com.wattpay.wattpay_backend.dto.responses.BvnDetailsResponse;
import com.wattpay.wattpay_backend.dto.responses.BvnInitiateResponse;
import com.wattpay.wattpay_backend.dto.responses.MonoAccountLookupResponse;
import com.wattpay.wattpay_backend.dto.responses.MonoBanksResponse;

@Service
public class MonoClient {

    private static final Logger log = LoggerFactory.getLogger(MonoClient.class);

    private final WebClient webClient;

    public MonoClient(@Qualifier("monoWebClient") WebClient webClient) {
        this.webClient = webClient;
    }

    public MonoBanksResponse fetchBanks() {
        log.debug("📡 Calling Mono: fetch banks");

        MonoBanksResponse response = webClient
                .get()
                .uri("/v3/lookup/banks")
                .retrieve()
                .bodyToMono(MonoBanksResponse.class)
                .block();

        log.debug("🏦 Mono banks fetched successfully");
        return response;
    }

    public MonoAccountLookupResponse lookupAccount(String nipCode, String accountNumber) {

        log.debug("🔎 Calling Mono: lookup account | nipCode={}, accountNumber={}",
                nipCode, maskAccountNumber(accountNumber)
        );

        Map<String, String> payload = Map.of(
                "nip_code", nipCode,
                "account_number", accountNumber
        );

        MonoAccountLookupResponse response = webClient
                .post()
                .uri("/v3/lookup/account-number")
                .contentType(MediaType.APPLICATION_JSON)
                .bodyValue(payload)
                .retrieve()
                .bodyToMono(MonoAccountLookupResponse.class)
                .block();

        log.debug("📥 Mono account lookup completed | status={}", response.getStatus());
        return response;
    }

    private String maskAccountNumber(String accountNumber) {
        if (accountNumber == null || accountNumber.length() < 4) {
            return "****";
        }
        return "****" + accountNumber.substring(accountNumber.length() - 4);
    }

    public BvnInitiateResponse initiateBvn(String bvn) {
        return webClient.post()
                .uri("/v2/lookup/bvn/initiate")
                .bodyValue(Map.of(
                        "bvn", bvn,
                        "scope", "identity"
                ))
                .retrieve()
                .bodyToMono(BvnInitiateResponse.class)
                .block();
    }

    public void sendBvnOtp(String sessionId, String method, String phoneNumber) {
        Map<String, Object> payload = new HashMap<>();
        payload.put("method", method);

        if ("phone".equals(method)) {
            payload.put("phone_number", phoneNumber);
        }

        webClient.post()
                .uri("/v2/lookup/bvn/verify")
                .header("x-session-id", sessionId)
                .bodyValue(payload)
                .retrieve()
                .toBodilessEntity()
                .block();
    }

    public BvnDetailsResponse verifyBvnOtp(String sessionId, String otp) {
        return webClient.post()
                .uri("/v2/lookup/bvn/details")
                .header("x-session-id", sessionId)
                .bodyValue(Map.of("otp", otp))
                .retrieve()
                .bodyToMono(BvnDetailsResponse.class)
                .block();
    }
}
