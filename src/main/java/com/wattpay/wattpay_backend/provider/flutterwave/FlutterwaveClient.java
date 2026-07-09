package com.wattpay.wattpay_backend.provider.flutterwave;

import org.json.JSONObject;
import org.springframework.stereotype.Component;
import org.springframework.web.reactive.function.client.WebClient;

import java.util.Map;

@Component
public class FlutterwaveClient {

    private final WebClient testClient;
    private final WebClient liveClient;
    private final WebClient expClient;

    public FlutterwaveClient(
            WebClient testClient,
            WebClient liveClient,
            WebClient expClient
    ) {
        this.testClient = testClient;
        this.liveClient = liveClient;
        this.expClient = expClient;
    }

    private WebClient pickClient(FlutterwaveEnvironment env) {
        return switch (env) {
            case TEST -> testClient;
            case LIVE -> liveClient;
            case EXPERIENCE -> expClient;
        };
    }

    /* -------------------------------------------------------------
     *  INTERNAL: Apply dynamic headers safely for ANY request type
     * ------------------------------------------------------------- */
    private WebClient.RequestHeadersSpec<?> applyHeaders(
            WebClient.RequestHeadersSpec<?> request,
            Map<String, String> headers
    ) {
        if (headers != null) {
            request.headers(httpHeaders -> {
                for (Map.Entry<String, String> entry : headers.entrySet()) {
                    httpHeaders.set(entry.getKey(), entry.getValue());
                }
            });
        }
        return request;
    }

    /* -------------------------------------------------------------
     *  GET with optional headers
     * ------------------------------------------------------------- */
    public JSONObject get(String url, Map<String, String> headers, FlutterwaveEnvironment env) {
        String response = applyHeaders(
                pickClient(env).get().uri(url),
                headers
        )
                .retrieve()
                .bodyToMono(String.class)
                .block();

        return new JSONObject(response);
    }

    // Backward-compatible GET without headers
    public JSONObject get(String url, FlutterwaveEnvironment env) {
        return get(url, null, env);
    }

    /* -------------------------------------------------------------
     *  POST with optional headers
     * ------------------------------------------------------------- */
    public JSONObject post(String url, JSONObject payload, Map<String, String> headers, FlutterwaveEnvironment env) {
        String response = applyHeaders(
                pickClient(env).post()
                        .uri(url)
                        .bodyValue(payload.toString()),
                headers
        )
                .retrieve()
                .bodyToMono(String.class)
                .block();

        return new JSONObject(response);
    }

    // Backward-compatible POST without custom headers
    public JSONObject post(String url, JSONObject payload, FlutterwaveEnvironment env) {
        return post(url, payload, null, env);
    }

    /* -------------------------------------------------------------
     *  PUT with optional headers
     * ------------------------------------------------------------- */
    public JSONObject put(String url, JSONObject payload, Map<String, String> headers, FlutterwaveEnvironment env) {
        String response = applyHeaders(
                pickClient(env).put()
                        .uri(url)
                        .bodyValue(payload.toString()),
                headers
        )
                .retrieve()
                .bodyToMono(String.class)
                .block();

        return new JSONObject(response);
    }

    // Backward-compatible PUT without headers
    public JSONObject put(String url, JSONObject payload, FlutterwaveEnvironment env) {
        return put(url, payload, null, env);
    }
}
