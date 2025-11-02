package com.wattpay.wattpay_backend.provider.providus;


import com.wattpay.wattpay_backend.provider.providus.dto.*;
import org.springframework.stereotype.Service;
import java.util.List;

@Service
public class ProvidusService {

    private final ProvidusClient client;

    public ProvidusService(ProvidusClient client) {
        this.client = client;
    }

    public List<CategoryResponse> getCategories() {
        return client.getCategories();
    }

    public List<BillResponse> getBillsByCategory(Long categoryId) {
        return client.getBillsByCategoryId(categoryId);
    }

    public FieldResponse getFields(Long billId) {
        return client.getFieldsByBillId(billId);
    }

    public ValidateResponse validateCustomer(ValidateRequest req) {
        return client.validateCustomer(req);
    }

    public PaymentResponse makePayment(PaymentRequest req) {
        return client.makePayment(req);
    }

    public PaymentInquiryResponse checkPaymentStatus(String txnRef) {
        return client.checkPaymentStatus(txnRef);
    }
}
