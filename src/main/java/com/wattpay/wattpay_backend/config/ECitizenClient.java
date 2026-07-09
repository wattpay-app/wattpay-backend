package com.wattpay.wattpay_backend.config;

import com.wattpay.wattpay_backend.dto.requests.NinKycInitiateRequest;
import com.wattpay.wattpay_backend.dto.requests.NinKycSendOtpRequest;
import com.wattpay.wattpay_backend.dto.requests.NinKycVerifyOtpRequest;
import lombok.extern.slf4j.Slf4j;

import java.time.OffsetDateTime;
import java.util.Map;

import org.springframework.beans.factory.annotation.Qualifier;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.MediaType;
import org.springframework.stereotype.Service;
import org.springframework.web.reactive.function.client.WebClient;

@Slf4j
@Service
public class ECitizenClient {

    private final WebClient webClient;

    private String cachedToken;
    private long tokenExpiryTime;

    @Value("${ecitizen.base-url}")
    private String baseUrl;

    @Value("${ecitizen.email}")
    private String email;

    @Value("${ecitizen.password}")
    private String password;

    public ECitizenClient(@Qualifier("eCitizenWebClient") WebClient webClient) {
        this.webClient = webClient;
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

        Map response = webClient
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
                    - (5 * 60 * 1000);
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
            log.warn("⚠ eCitizen token might be expired while initiating NIN KYC. Refreshing...", e);
            clearToken();
            return callInitiate(request);
        }
    }

    private Map callInitiate(NinKycInitiateRequest request) {
        log.info("🔐 Calling eCitizen NIN initiate");

        return webClient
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
            log.warn("⚠ eCitizen token might be expired while sending NIN OTP. Refreshing...", e);
            clearToken();
            return callSendNinOtp(request);
        }
    }

    private Map callSendNinOtp(NinKycSendOtpRequest request) {
        log.info("📨 Calling eCitizen NIN send OTP");

        return webClient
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
            log.warn("⚠ eCitizen token might be expired while verifying NIN OTP. Refreshing...", e);
            clearToken();
            return callVerifyNinOtp(request);
        }
    }

    private Map callVerifyNinOtp(NinKycVerifyOtpRequest request) {
        log.info("✅ Calling eCitizen NIN verify OTP");

        return webClient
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