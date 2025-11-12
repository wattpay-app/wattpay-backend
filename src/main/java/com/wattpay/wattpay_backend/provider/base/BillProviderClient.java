package com.wattpay.wattpay_backend.provider.base;

import java.util.List;
import com.wattpay.wattpay_backend.provider.providus.dto.*;

public interface BillProviderClient {
    List<CategoryResponse> getCategories();
    List<BillResponse> getBillsByCategoryId(Long categoryId);
    FieldResponse getFieldsByBillId(Long billId);
    ValidateResponse validateCustomer(ValidateRequest request);
    PaymentResponse makePayment(PaymentRequest request);
    PaymentInquiryResponse checkPaymentStatus(String txnRef);
}

