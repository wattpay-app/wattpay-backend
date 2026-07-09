package com.wattpay.wattpay_backend.config;

import lombok.Getter;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.context.annotation.Configuration;

@Getter
@Configuration
public class FlutterwaveConfig {

    @Value("${flutterwave.public}")
    private String publicKey;

    @Value("${flutterwave.secret}")
    private String secretKey;

    @Value("${flutterwave.redirect-url}")
    private String redirectUrl;

    @Value("${flutterwave.bill-redirect-url}")
    private String billredirectUrl;

    @Value("${flutterwave.base-url}")
    private String baseUrl;

    @Value("${flutterwave.encryption-key}")
    private String encryptionKey;
}
