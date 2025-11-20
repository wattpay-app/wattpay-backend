package com.wattpay.wattpay_backend.provider.flutterwave;

import org.json.JSONObject;
import org.springframework.stereotype.Component;
import org.springframework.web.reactive.function.client.WebClient;
import reactor.core.publisher.Mono;

import java.io.IOException;

@Component
public class FlutterwaveClient {

    private final WebClient webClient;

    public FlutterwaveClient(WebClient flutterwaveWebClient) {
        this.webClient = flutterwaveWebClient;
    }

    /**
     * Make a GET request to Flutterwave API
     */
    public JSONObject get(String endpoint) throws IOException {
        String response = webClient.get()
                .uri(endpoint)
                .retrieve()
                .bodyToMono(String.class)
                .block(); // blocking call to maintain compatibility with your service
        return new JSONObject(response);
    }

    /**
     * Make a POST request to Flutterwave API
     */
    // public JSONObject post(String endpoint, JSONObject payload) throws IOException {
    //     String response = webClient.post()
    //             .uri(endpoint)
    //             .bodyValue(payload.toString())
    //             .retrieve()
    //             .bodyToMono(String.class)
    //             .block(); // blocking call
    //     return new JSONObject(response);
    // }

    public JSONObject post(String endpoint, JSONObject payload) throws IOException {
        try {
            String response = webClient.post()
                    .uri(endpoint)
                    .bodyValue(payload.toString())
                    .retrieve()
                    .onStatus(
                            status -> status.is4xxClientError() || status.is5xxServerError(),
                            clientResponse -> clientResponse.bodyToMono(String.class)
                                    .flatMap(errorBody -> {
                                        System.out.println("===Flutterwave ERROR Response===");
                                        System.out.println(errorBody);
                                        return Mono.error(new RuntimeException(errorBody));
                                    })
                    )
                    .bodyToMono(String.class)
                    .block();

            System.out.println("===Flutterwave SUCCESS Response===");
            System.out.println(response);

            return new JSONObject(response);

        } catch (Exception ex) {

            System.out.println("===Flutterwave Exception Raw Body===");
            System.out.println(ex.getMessage());

            // Try converting the error body to JSON
            try {
                return new JSONObject(ex.getMessage());
            } catch (Exception e) {
                throw new IOException("Flutterwave request failed: " + ex.getMessage());
            }
        }
    }

}
