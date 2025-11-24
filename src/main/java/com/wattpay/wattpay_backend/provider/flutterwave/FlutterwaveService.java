package com.wattpay.wattpay_backend.provider.flutterwave;

import org.json.JSONObject;
import org.springframework.stereotype.Service;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.wattpay.wattpay_backend.provider.base.FlutterwaveBillProviderClient;
import com.wattpay.wattpay_backend.provider.flutterwave.dto.BillCategoryResponse;
import com.wattpay.wattpay_backend.provider.flutterwave.dto.BillItemResponse;
import com.wattpay.wattpay_backend.provider.flutterwave.dto.BillPaymentRequest;
import com.wattpay.wattpay_backend.provider.flutterwave.dto.BillPaymentResponse;
import com.wattpay.wattpay_backend.provider.flutterwave.dto.BillStatusResponse;
import com.wattpay.wattpay_backend.provider.flutterwave.dto.BillValidateRequest;
import com.wattpay.wattpay_backend.provider.flutterwave.dto.BillValidateResponse;
import com.wattpay.wattpay_backend.provider.flutterwave.dto.BillerResponse;
import com.wattpay.wattpay_backend.provider.flutterwave.dto.CheckPaymentResponse;

import java.io.IOException;
import java.util.UUID;

@Service
public class FlutterwaveService implements FlutterwaveBillProviderClient {

    private final FlutterwaveClient client;
    private final ObjectMapper mapper = new ObjectMapper();

    public FlutterwaveService(FlutterwaveClient client) {
        this.client = client;
    }

    @Override
    public BillCategoryResponse getCategories() throws IOException {
        JSONObject res = client.get("/top-bill-categories?country=NG");
        return mapper.readValue(res.toString(), BillCategoryResponse.class);
    }

    @Override
    public BillerResponse getBillers(String category, String country) throws IOException {
        String url = String.format("/bills/%s/billers?country=%s", category, country);
        JSONObject res = client.get(url);

        System.out.println("===getBillers res===");
        System.out.println(res);

        // Parse JSON into DTO
        ObjectMapper mapper = new ObjectMapper();
        return mapper.readValue(res.toString(), BillerResponse.class);
    }

    @Override
    public BillItemResponse getBillItems(String billerCode) throws IOException {
        String url = String.format("/billers/%s/items", billerCode);
        JSONObject res = client.get(url);

        ObjectMapper mapper = new ObjectMapper();
        return mapper.readValue(res.toString(), BillItemResponse.class);
    }


    @Override
    public BillValidateResponse validateCustomer(BillValidateRequest request) throws IOException {
        String url = String.format(
            "/bill-items/%s/validate?customer=%s",
            request.getCode(),
            request.getCustomer()
        );

        System.out.println("===url===");
        System.out.println(url);

        JSONObject res = client.get(url);

        System.out.println("===validateCustomer res===");
        System.out.println(res);

        ObjectMapper mapper = new ObjectMapper();
        return mapper.readValue(res.toString(), BillValidateResponse.class);
    }



    @Override
    public BillPaymentResponse payBill(BillPaymentRequest req) throws IOException {
        String url = String.format(
            "/billers/%s/items/%s/payment",
            req.getBillerCode(),
            req.getItemCode()
        );

        JSONObject payload = new JSONObject();
        payload.put("country", "NG");
        payload.put("customer_id", req.getCustomerId());
        payload.put("amount", req.getAmount());
        payload.put("reference", UUID.randomUUID().toString());
        payload.put(
            "callback_url",
            (req.getCallbackUrl() != null && !req.getCallbackUrl().isEmpty())
                ? req.getCallbackUrl()
                : "https://api.wattpay.ng/api/v1/flutterwave/callback"
        );

        System.out.println("===payBill url===");
        System.out.println(url);
        System.out.println("===payBill payload===");
        System.out.println(payload);

        JSONObject res = client.post(url, payload);

        if (res == null) {
            throw new RuntimeException("Flutterwave returned NULL response. Check API URL or Headers.");
        }

        System.out.println("===payBill res===");
        System.out.println(res);

        ObjectMapper mapper = new ObjectMapper();
        BillPaymentResponse response;
        try {
            response = mapper.readValue(res.toString(), BillPaymentResponse.class);
        } catch (Exception ex) {
            // fallback: wrap raw response if structure changes
            response = new BillPaymentResponse();
            response.setStatus("unknown");
            response.setMessage("Unrecognized Flutterwave response");
        }

        // keep a rawResponse string field for persistence
        response.setRawResponse(res.toString());
        return response;
    }

    @Override
    public BillStatusResponse verifyBillStatus(String reference) throws IOException {
        String url = String.format("/bills/%s?verbose=1", reference);

        System.out.println("===verifyBillStatus url===");
        System.out.println(url);

        JSONObject res = client.get(url);

        System.out.println("===verifyBillStatus res===");
        System.out.println(res);

        ObjectMapper mapper = new ObjectMapper();
        return mapper.readValue(res.toString(), BillStatusResponse.class);
    }



    // @Override
    // public Object checkPaymentStatus(String reference) throws IOException {
    //     JSONObject res = client.get("/bills/" + reference + "?verbose=1");
    //     return res.toString();
    // }

    @Override
    public CheckPaymentResponse checkPaymentStatus(String txRef) throws IOException {
        String url = "/bills/" + txRef + "?verbose=1";
        JSONObject response = client.get(url);

        return mapper.readValue(response.toString(), CheckPaymentResponse.class);
    }

}
