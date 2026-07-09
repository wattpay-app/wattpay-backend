package com.wattpay.wattpay_backend.service;

import java.util.Map;

import org.springframework.stereotype.Service;
import org.springframework.web.client.RestTemplate;

import com.wattpay.wattpay_backend.config.CoralPayConfig;

import lombok.RequiredArgsConstructor;

@Service
@RequiredArgsConstructor
public class CoralPayService {

    private final RestTemplate restTemplate;
    private final CoralPayConfig config;

    public Object getBillerGroups() {
        String url = config.getBaseUrl() + "/biller-groups";
        return restTemplate.getForObject(url, Object.class);
    }

    public Object getBillersByGroupId(Long groupId) {
        String url = config.getBaseUrl() + "/billers/group/" + groupId;
        return restTemplate.getForObject(url, Object.class);
    }

    public Object getBillersBySlug(String slug) {
        String url = config.getBaseUrl() + "/billers/group/slug/" + slug;
        return restTemplate.getForObject(url, Object.class);
    }

    public Object getBillerPackages(Long billerId) {
        String url = config.getBaseUrl() + "/packages/biller/" + billerId;
        return restTemplate.getForObject(url, Object.class);
    }

    public Object customerLookup(Map<String, Object> payload) {
        String url = config.getBaseUrl() + "/transactions/customer-lookup";
        return restTemplate.postForObject(url, payload, Object.class);
    }

    public Object processPayment(Map<String, Object> payload) {
        String url = config.getBaseUrl() + "/transactions/process-payment";
        return restTemplate.postForObject(url, payload, Object.class);
    }

    public Object transactionLookup(String transactionId) {
        String url = config.getBaseUrl() + "/transactions/payment-lookup/?transactionId=" + transactionId;
        return restTemplate.getForObject(url, Object.class);
    }
}