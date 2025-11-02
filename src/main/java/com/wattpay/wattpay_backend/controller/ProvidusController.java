package com.wattpay.wattpay_backend.controller;


import com.wattpay.wattpay_backend.provider.providus.ProvidusService;
import com.wattpay.wattpay_backend.provider.providus.dto.*;
import org.springframework.web.bind.annotation.*;
import java.util.List;

@RestController
@RequestMapping("/api/providus")
public class ProvidusController {

    private final ProvidusService service;

    public ProvidusController(ProvidusService service) {
        this.service = service;
    }

    @GetMapping("/categories")
    public List<CategoryResponse> getCategories() {
        return service.getCategories();
    }

    @GetMapping("/bills/{categoryId}")
    public List<BillResponse> getBills(@PathVariable Long categoryId) {
        return service.getBillsByCategory(categoryId);
    }

    @GetMapping("/fields/{billId}")
    public FieldResponse getFields(@PathVariable Long billId) {
        return service.getFields(billId);
    }

    @PostMapping("/validate")
    public ValidateResponse validate(@RequestBody ValidateRequest req) {
        return service.validateCustomer(req);
    }

    @PostMapping("/payment")
    public PaymentResponse makePayment(@RequestBody PaymentRequest req) {
        return service.makePayment(req);
    }

    @GetMapping("/enquiry/{txnRef}")
    public PaymentInquiryResponse checkPaymentStatus(@PathVariable String txnRef) {
        return service.checkPaymentStatus(txnRef);
    }
}
