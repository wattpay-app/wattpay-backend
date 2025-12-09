package com.wattpay.wattpay_backend.provider.providus;


import com.wattpay.wattpay_backend.provider.base.BillProviderClient;
import com.wattpay.wattpay_backend.provider.providus.dto.*;

import lombok.extern.slf4j.Slf4j;

import org.springframework.stereotype.Component;
import org.springframework.web.reactive.function.client.WebClient;
import java.util.List;

@Slf4j
@Component
public class ProvidusClient implements BillProviderClient {

    private final WebClient providusWebClient;

    public ProvidusClient(WebClient providusWebClient) {
        this.providusWebClient = providusWebClient;
    }

    @Override
    public List<CategoryResponse> getCategories() {
        return providusWebClient.get()
                .uri("/categories")
                .retrieve()
                .bodyToFlux(CategoryResponse.class)
                .collectList()
                .block();
    }

    @Override
    public List<BillResponse> getBillsByCategoryId(Long categoryId) {
        return providusWebClient.get()
                .uri("/bill/assigned/byCategoryId/{id}", categoryId)
                .retrieve()
                .bodyToFlux(BillResponse.class)
                .collectList()
                .block();
    }

    @Override
    public FieldResponse getFieldsByBillId(Long billId) {
        return providusWebClient.get()
                .uri("/field/assigned/byBillId/{billId}", billId)
                .retrieve()
                .bodyToMono(FieldResponse.class)
                .block();
    }

    @Override
    public ValidateResponse validateCustomer(ValidateRequest request) {
        // Build the URL for logging
        String url = "/validate/" + request.getBillId() + "/customer";
        log.debug("Sending POST request to Providus Validate API: URL={}, payload={}", url, request);

        try {
            ValidateResponse response = providusWebClient.post()
                    .uri(url)
                    .bodyValue(request)
                    .retrieve()
                    .bodyToMono(ValidateResponse.class)
                    .block();

            log.debug("Received response from Providus Validate API: {}", response);
            return response;
        } catch (Exception e) {
            log.error("Error calling Providus Validate API: URL={}, payload={}, error={}", url, request, e.getMessage(), e);
            throw e;
        }
    }

    @Override
    public PaymentResponse makePayment(PaymentRequest request) {
        return providusWebClient.post()
                .uri("/makepayment")
                .bodyValue(request)
                .retrieve()
                .bodyToMono(PaymentResponse.class)
                .block();
    }

    @Override
    public PaymentInquiryResponse checkPaymentStatus(String txnRef) {
        return providusWebClient.get()
                .uri(uriBuilder -> uriBuilder
                        .path("/makepayment/enquiry")
                        .queryParam("txn_ref", txnRef)
                        .build())
                .retrieve()
                .bodyToMono(PaymentInquiryResponse.class)
                .block();
    }
}
