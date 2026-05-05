package com.wattpay.wattpay_backend.config;

import com.wattpay.wattpay_backend.dto.requests.NinKycInitiateRequest;
import com.wattpay.wattpay_backend.dto.requests.NinKycSendOtpRequest;
import com.wattpay.wattpay_backend.dto.requests.NinKycVerifyOtpRequest;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;

import java.time.OffsetDateTime;
import java.util.Map;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.MediaType;
import org.springframework.stereotype.Service;
import org.springframework.web.reactive.function.client.WebClient;

@Slf4j
@Service
@RequiredArgsConstructor
public class ECitizenClient {

    private final WebClient.Builder webClientBuilder;

    @Value("${ecitizen.base-url}")
    private String baseUrl;

    @Value("${ecitizen.email}")
    private String email;

    @Value("${ecitizen.password}")
    private String password;

    private String cachedToken;
    private long tokenExpiryTime; // epoch millis

    private WebClient client() {
        return webClientBuilder
                .baseUrl(baseUrl)
                .build();
    }

    private String getToken() {
        long now = System.currentTimeMillis();

        if (cachedToken != null && now < tokenExpiryTime) {
            return cachedToken;
        }

        log.info("🔐 Fetching new eCitizen token...");

        Map<String, String> payload = Map.of(
                "email", email,
                "password", password
        );

        Map response = client()
                .post()
                .uri("/auth/generate-token")
                .contentType(MediaType.APPLICATION_JSON)
                .bodyValue(payload)
                .retrieve()
                .bodyToMono(Map.class)
                .block();

        if (response == null) {
            throw new IllegalStateException("Unable to authenticate with eCitizen");
        }

        Object token = response.get("jwtToken");

        if (token == null && response.get("data") instanceof Map data) {
            token = data.get("jwtToken");
        }

        if (token == null) {
            throw new IllegalStateException("eCitizen jwtToken not found");
        }

        cachedToken = token.toString();

        Object expirationDate = response.get("expirationDate");

        if (expirationDate == null && response.get("data") instanceof Map data) {
            expirationDate = data.get("expirationDate");
        }

        if (expirationDate != null) {
            tokenExpiryTime = OffsetDateTime
                    .parse(expirationDate.toString())
                    .toInstant()
                    .toEpochMilli()
                    - (5 * 60 * 1000); // refresh 5 minutes early
        } else {
            tokenExpiryTime = System.currentTimeMillis() + (19 * 60 * 60 * 1000);
        }

        log.info("✅ eCitizen token cached until {}", expirationDate);

        return cachedToken;
    }

    private String bearerToken() {
        return "Bearer " + getToken();
    }

    public Map initiateNinKyc(NinKycInitiateRequest request) {
        try {
            return callInitiate(request);
        } catch (Exception e) {
            log.warn("⚠ Token might be expired. Refreshing...");

            clearToken(); // 🔥 THIS is where it's used
            return callInitiate(request);
        }
    }

    private Map callInitiate(NinKycInitiateRequest request) {
        return client()
                .post()
                .uri("/kyc/nin/initiate")
                .header("Authorization", bearerToken())
                .contentType(MediaType.APPLICATION_JSON)
                .bodyValue(request)
                .retrieve()
                .bodyToMono(Map.class)
                .block();
    }

    public Map sendNinOtp(NinKycSendOtpRequest request) {
        try {
            return callSendNinOtp(request);
        } catch (Exception e) {
            log.warn("⚠ eCitizen token might be expired while sending NIN OTP. Refreshing...");

            clearToken();
            return callSendNinOtp(request);
        }
    }

    private Map callSendNinOtp(NinKycSendOtpRequest request) {
        log.info("📨 Calling eCitizen NIN send OTP");

        return client()
                .post()
                .uri("/kyc/nin/send-otp")
                .header("Authorization", bearerToken())
                .contentType(MediaType.APPLICATION_JSON)
                .bodyValue(request)
                .retrieve()
                .bodyToMono(Map.class)
                .block();
    }

    public Map verifyNinOtp(NinKycVerifyOtpRequest request) {
        try {
            return callVerifyNinOtp(request);
        } catch (Exception e) {
            log.warn("⚠ eCitizen token might be expired while verifying NIN OTP. Refreshing...");

            clearToken();
            return callVerifyNinOtp(request);
        }
    }

    private Map callVerifyNinOtp(NinKycVerifyOtpRequest request) {
        log.info("✅ Calling eCitizen NIN verify OTP");

        return client()
                .post()
                .uri("/kyc/nin/verify")
                .header("Authorization", bearerToken())
                .contentType(MediaType.APPLICATION_JSON)
                .bodyValue(request)
                .retrieve()
                .bodyToMono(Map.class)
                .block();
    }

    public void clearToken() {
        cachedToken = null;
        tokenExpiryTime = 0;
    }
}