package com.wattpay.wattpay_backend.service;

import java.util.Map;

import org.springframework.stereotype.Service;

import com.wattpay.wattpay_backend.config.ECitizenClient;
import com.wattpay.wattpay_backend.config.MonoClient;
import com.wattpay.wattpay_backend.dto.requests.BvnMethodVerifyRequest;
import com.wattpay.wattpay_backend.dto.requests.BvnOtpRequest;
import com.wattpay.wattpay_backend.dto.requests.NinKycInitiateRequest;
import com.wattpay.wattpay_backend.dto.requests.NinKycSendOtpRequest;
import com.wattpay.wattpay_backend.dto.requests.NinKycVerifyOtpRequest;
import com.wattpay.wattpay_backend.dto.requests.VerifyAccountRequest;
import com.wattpay.wattpay_backend.dto.responses.BvnDetailsResponse;
import com.wattpay.wattpay_backend.dto.responses.BvnInitiateResponse;
import com.wattpay.wattpay_backend.dto.responses.MonoAccountLookupResponse;
import com.wattpay.wattpay_backend.dto.responses.MonoBanksResponse;
import com.wattpay.wattpay_backend.dto.responses.VerifyAccountResponse;

import com.wattpay.wattpay_backend.dto.requests.NinMethodVerifyRequest;
import com.wattpay.wattpay_backend.dto.requests.NinOtpRequest;
import com.wattpay.wattpay_backend.dto.responses.NinDetailsResponse;
import com.wattpay.wattpay_backend.dto.responses.NinInitiateResponse;

import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;

@Slf4j
@Service
@RequiredArgsConstructor
public class AccountVerificationService {

        private final MonoClient monoClient;
        private final ECitizenClient eCitizenClient;

        public VerifyAccountResponse verifyAccount(VerifyAccountRequest request) {

                log.debug("🔍 Starting account verification | bankName='{}', accountNumber='{}'",
                        request.getBankName(),
                        maskAccountNumber(request.getAccountNumber())
                );

                // 1. Fetch banks
                log.debug("📡 Fetching supported banks from Mono");
                MonoBanksResponse banksResponse = monoClient.fetchBanks();

                log.debug("🏦 Retrieved {} banks from Mono",
                        banksResponse.getData().getBanks().size()
                );

                MonoBanksResponse.Bank matchedBank = banksResponse.getData().getBanks()
                        .stream()
                        .filter(bank ->
                                bank.getName().equalsIgnoreCase(request.getBankName().trim()))
                        .findFirst()
                        .orElseThrow(() -> {
                                log.warn("❌ Bank not supported: '{}'", request.getBankName());
                                return new IllegalArgumentException("Bank not supported");
                        });

                log.debug("✅ Matched bank | name='{}', nipCode='{}'",
                        matchedBank.getName(),
                        matchedBank.getNipCode()
                );

                // 2. Lookup account using nip_code
                log.debug("🔎 Looking up account via Mono | nipCode='{}', accountNumber='{}'",
                        matchedBank.getNipCode(),
                        maskAccountNumber(request.getAccountNumber())
                );

                MonoAccountLookupResponse accountResponse =
                        monoClient.lookupAccount(
                                matchedBank.getNipCode(),
                                request.getAccountNumber()
                        );

                log.debug("📥 Mono account lookup response | status='{}'",
                        accountResponse.getStatus()
                );

                if (!"successful".equalsIgnoreCase(accountResponse.getStatus())) {
                        log.error("❌ Account lookup failed | response={}", accountResponse);
                        throw new IllegalStateException("Account lookup failed");
                }

                log.debug("✅ Account verified successfully | name='{}', bank='{}'",
                        accountResponse.getData().getName(),
                        accountResponse.getData().getBank().getName()
                );

                // 3. Map response
                VerifyAccountResponse response = new VerifyAccountResponse(
                        accountResponse.getData().getName(),
                        accountResponse.getData().getAccountNumber(),
                        accountResponse.getData().getBank().getName(),
                        accountResponse.getData().getBank().getCode()
                );

                log.debug("📤 VerifyAccountResponse built successfully");

                return response;
        }


        private String maskAccountNumber(String accountNumber) {
                if (accountNumber == null || accountNumber.length() < 4) {
                        return "****";
                }
                return "****" + accountNumber.substring(accountNumber.length() - 4);
        }



        /** STEP 1 */
        public BvnInitiateResponse initiate(String bvn) {
                log.info("🔐 Initiating BVN verification");
                return monoClient.initiateBvn(bvn);
        }

        /** STEP 2 */
        public void sendOtp(BvnMethodVerifyRequest request) {
                log.info("📨 Sending BVN OTP via {}", request.getMethod());
                monoClient.sendBvnOtp(
                        request.getSessionId(),
                        request.getMethod(),
                        request.getPhoneNumber()
                );
        }

        /** STEP 3 */
        public BvnDetailsResponse verifyOtp(BvnOtpRequest request) {
                log.info("✅ Verifying BVN OTP");
                return monoClient.verifyBvnOtp(
                        request.getSessionId(),
                        request.getOtp()
                );
        }
        

        public Map initiateNin(NinKycInitiateRequest request) {
                log.info("🔐 Initiating NIN KYC via eCitizen");
                return eCitizenClient.initiateNinKyc(request);
        }

        public Map sendNinOtp(NinKycSendOtpRequest request) {
                log.info("📨 Sending NIN OTP via eCitizen | method={}", request.getMethod());
                return eCitizenClient.sendNinOtp(request);
        }

        public Map verifyNinOtp(NinKycVerifyOtpRequest request) {
                log.info("✅ Verifying NIN OTP via eCitizen");
                return eCitizenClient.verifyNinOtp(request);
        }

}

