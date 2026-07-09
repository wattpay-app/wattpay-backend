package com.wattpay.wattpay_backend.provider.base;

import java.io.IOException;

import com.wattpay.wattpay_backend.provider.flutterwave.dto.BillItemResponse;
import com.wattpay.wattpay_backend.provider.flutterwave.dto.BillPaymentRequest;
import com.wattpay.wattpay_backend.provider.flutterwave.dto.BillStatusResponse;
import com.wattpay.wattpay_backend.provider.flutterwave.dto.BillValidateRequest;

public interface FlutterwaveBillProviderClient {
    Object getCategories() throws Exception;
    Object validateCustomer(BillValidateRequest payload) throws Exception;
    Object payBill(BillPaymentRequest req) throws Exception;
    Object checkPaymentStatus(String reference) throws Exception;
    Object getBillers(String category, String country) throws IOException;
    BillItemResponse getBillItems(String billerCode) throws IOException;
    BillStatusResponse verifyBillStatus(String reference) throws IOException;
}

