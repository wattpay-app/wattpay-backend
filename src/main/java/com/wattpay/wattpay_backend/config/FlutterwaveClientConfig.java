package com.wattpay.wattpay_backend.config;

import com.wattpay.wattpay_backend.provider.flutterwave.FlutterwaveTokenService;
import org.apache.http.conn.ssl.NoopHostnameVerifier;
import org.apache.http.impl.client.CloseableHttpClient;
import org.apache.http.impl.client.HttpClients;
import org.apache.http.impl.conn.PoolingHttpClientConnectionManager;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.http.client.HttpComponentsClientHttpRequestFactory;
import org.springframework.web.client.RestTemplate;

@Configuration
public class FlutterwaveClientConfig {

    @Value("${flutterwave.secret}")
    private String flutterwaveSecretKey;

    /**
     * -------------------------------------------------------------
     *  🔧 HTTP CLIENT WITH CONNECTION POOLING (Prevents SSL resets)
     * -------------------------------------------------------------
     */
    private RestTemplate buildTemplate(String bearerToken) {

        PoolingHttpClientConnectionManager cm = new PoolingHttpClientConnectionManager();
        cm.setMaxTotal(200);
        cm.setDefaultMaxPerRoute(50);

        CloseableHttpClient httpClient = HttpClients.custom()
                .setConnectionManager(cm)
                .setSSLHostnameVerifier(NoopHostnameVerifier.INSTANCE)
                .build();

        HttpComponentsClientHttpRequestFactory requestFactory =
                new HttpComponentsClientHttpRequestFactory(httpClient);

        requestFactory.setConnectTimeout(10000); // 10s
        requestFactory.setReadTimeout(15000);    // 15s

        RestTemplate restTemplate = new RestTemplate(requestFactory);

        // Inject static headers for security
        restTemplate.getInterceptors().add((request, body, execution) -> {
            request.getHeaders().set("Authorization", "Bearer " + bearerToken);
            request.getHeaders().set("Content-Type", "application/json");
            return execution.execute(request, body);
        });

        return restTemplate;
    }


    /**
     * -------------------------------------------------------------
     *  🔹 TEST REST CLIENT
     * -------------------------------------------------------------
     */
    @Bean
    public RestTemplate testClient() {
        return buildTemplate("TEST_KEY");
    }


    /**
     * -------------------------------------------------------------
     *  🔹 LIVE REST CLIENT
     * -------------------------------------------------------------
     */
    @Bean
    public RestTemplate liveClient() {
        return buildTemplate(flutterwaveSecretKey);
    }


    /**
     * -------------------------------------------------------------
     *  🔹 EXPERIENCE REST CLIENT (Dynamic token)
     * -------------------------------------------------------------
     */
    @Bean
    public RestTemplate expClient(FlutterwaveTokenService tokenService) {

        PoolingHttpClientConnectionManager cm = new PoolingHttpClientConnectionManager();
        cm.setMaxTotal(200);
        cm.setDefaultMaxPerRoute(50);

        CloseableHttpClient httpClient = HttpClients.custom()
                .setConnectionManager(cm)
                .setSSLHostnameVerifier(NoopHostnameVerifier.INSTANCE)
                .build();

        HttpComponentsClientHttpRequestFactory requestFactory =
                new HttpComponentsClientHttpRequestFactory(httpClient);

        requestFactory.setConnectTimeout(10000);
        requestFactory.setReadTimeout(15000);

        RestTemplate restTemplate = new RestTemplate(requestFactory);

        // Inject DYNAMIC token every request
        restTemplate.getInterceptors().add((request, body, execution) -> {
            String token = tokenService.getValidToken(); // refreshes token as needed
            request.getHeaders().setBearerAuth(token);
            request.getHeaders().set("Content-Type", "application/json");
            return execution.execute(request, body);
        });

        return restTemplate;
    }

}
