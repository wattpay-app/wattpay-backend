package com.wattpay.wattpay_backend.service;

import org.springframework.stereotype.Service;

import com.wattpay.wattpay_backend.config.MonoClient;
import com.wattpay.wattpay_backend.dto.requests.VerifyAccountRequest;
import com.wattpay.wattpay_backend.dto.responses.MonoAccountLookupResponse;
import com.wattpay.wattpay_backend.dto.responses.MonoBanksResponse;
import com.wattpay.wattpay_backend.dto.responses.VerifyAccountResponse;

import lombok.RequiredArgsConstructor;

@Service
@RequiredArgsConstructor
public class AccountVerificationService {

    private final MonoClient monoClient;

    public VerifyAccountResponse verifyAccount(VerifyAccountRequest request) {

        // 1. Fetch banks
        MonoBanksResponse banksResponse = monoClient.fetchBanks();

        MonoBanksResponse.Bank matchedBank = banksResponse.getData().getBanks()
                .stream()
                .filter(bank ->
                        bank.getName().equalsIgnoreCase(request.getBankName().trim()))
                .findFirst()
                .orElseThrow(() ->
                        new IllegalArgumentException("Bank not supported"));

        // 2. Lookup account using nip_code
        MonoAccountLookupResponse accountResponse =
                monoClient.lookupAccount(matchedBank.getNipCode(), request.getAccountNumber());

        if (!"successful".equalsIgnoreCase(accountResponse.getStatus())) {
            throw new IllegalStateException("Account lookup failed");
        }

        // 3. Map response
        return new VerifyAccountResponse(
                accountResponse.getData().getName(),
                accountResponse.getData().getAccountNumber(),
                accountResponse.getData().getBank().getName(),
                accountResponse.getData().getBank().getCode()
        );
    }
}

