package com.wattpay.wattpay_backend.provider.flutterwave;

import org.json.JSONArray;
import org.json.JSONObject;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import com.fasterxml.jackson.core.JsonProcessingException;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.wattpay.wattpay_backend.config.FlutterwaveConfig;
import com.wattpay.wattpay_backend.dto.Enums.TransactionStatus;
import com.wattpay.wattpay_backend.dto.Enums.TransactionType;
import com.wattpay.wattpay_backend.dto.requests.FlutterwaveWebhook;
import com.wattpay.wattpay_backend.dto.requests.VerifyAccountRequest;
import com.wattpay.wattpay_backend.dto.responses.VerifyAccountResponse;
import com.wattpay.wattpay_backend.model.ProcessedWebhook;
import com.wattpay.wattpay_backend.model.SweepBalance;
import com.wattpay.wattpay_backend.model.Transaction;
import com.wattpay.wattpay_backend.model.User;
import com.wattpay.wattpay_backend.model.UserDeviceToken;
import com.wattpay.wattpay_backend.model.Wallet;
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
import com.wattpay.wattpay_backend.repository.ProcessedWebhooksRepository;
import com.wattpay.wattpay_backend.repository.TransactionRepository;
import com.wattpay.wattpay_backend.repository.UserDeviceTokenRepository;
import com.wattpay.wattpay_backend.repository.UserRepository;
import com.wattpay.wattpay_backend.repository.WalletRepository;
import com.wattpay.wattpay_backend.service.FirebaseNotificationService;
import com.wattpay.wattpay_backend.service.SweepBalanceService;
import com.wattpay.wattpay_backend.service.WalletService;

import lombok.extern.slf4j.Slf4j;

import java.io.IOException;
import java.math.BigDecimal;
import java.net.URLEncoder;
import java.nio.charset.StandardCharsets;
import java.time.LocalDateTime;
import java.time.ZoneOffset;
import java.time.format.DateTimeFormatter;
import java.time.temporal.ChronoUnit;
import java.util.ArrayList;
import java.util.Collections;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;

@Slf4j
@Service
public class FlutterwaveService implements FlutterwaveBillProviderClient {

    private final FlutterwaveClient client;
    private final ObjectMapper mapper = new ObjectMapper();
    private final FlutterwaveConfig config;

    private final ProcessedWebhooksRepository processedWebhooksRepository;
    private final UserRepository userRepository;
    private final TransactionRepository transactionRepository;

    private final FirebaseNotificationService firebaseNotificationService;
    private final UserDeviceTokenRepository userDeviceTokenRepository;
    private final SweepBalanceService sweepBalanceService;
    private final WalletRepository walletRepository;
    private final WalletService walletService;
    

    @Value("${collection.bank-code}")
    private String collectionBankCode;

    @Value("${collection.account-number}")
    private String collectionAccountNumber;

    @Value("${collection.currency}")
    private String collectionCurrency;


    public FlutterwaveService(
            FlutterwaveClient client,
            FlutterwaveConfig config,
            ProcessedWebhooksRepository processedWebhooksRepository,
            UserRepository userRepository,
            TransactionRepository transactionRepository,
            FirebaseNotificationService firebaseNotificationService,
            UserDeviceTokenRepository userDeviceTokenRepository,
            SweepBalanceService sweepBalanceService,
            WalletRepository walletRepository,
            WalletService walletService
    ) {
        this.client = client;
        this.config = config;
        this.processedWebhooksRepository = processedWebhooksRepository;
        this.userRepository = userRepository;
        this.transactionRepository = transactionRepository;
        this.firebaseNotificationService = firebaseNotificationService;
        this.userDeviceTokenRepository = userDeviceTokenRepository;
        this.sweepBalanceService = sweepBalanceService;
        this.walletRepository = walletRepository;
        this.walletService = walletService;
    }

    @Override
    public BillCategoryResponse getCategories() throws IOException {
        JSONObject res = client.get("/top-bill-categories?country=NG", FlutterwaveEnvironment.LIVE);
        return mapper.readValue(res.toString(), BillCategoryResponse.class);
    }

    @Override
    public BillerResponse getBillers(String category, String country) throws IOException {
        String url = String.format("/bills/%s/billers?country=%s", category, country);
        JSONObject res = client.get(url, FlutterwaveEnvironment.LIVE);

        System.out.println("===getBillers res===");
        System.out.println(res);

        // Parse JSON into DTO
        ObjectMapper mapper = new ObjectMapper();
        return mapper.readValue(res.toString(), BillerResponse.class);
    }

    @Override
    public BillItemResponse getBillItems(String billerCode) throws IOException {
        String url = String.format("/billers/%s/items", billerCode);
        JSONObject res = client.get(url, FlutterwaveEnvironment.LIVE);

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

        JSONObject res = client.get(url, FlutterwaveEnvironment.LIVE);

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

        JSONObject res = client.post(url, payload, FlutterwaveEnvironment.LIVE);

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

        JSONObject res = client.get(url, FlutterwaveEnvironment.LIVE);

        System.out.println("===verifyBillStatus res===");
        System.out.println(res);

        ObjectMapper mapper = new ObjectMapper();
        return mapper.readValue(res.toString(), BillStatusResponse.class);
    }


    @Override
    public CheckPaymentResponse checkPaymentStatus(String txRef) throws IOException {
        String url = "/bills/" + txRef + "?verbose=1";
        JSONObject response = client.get(url, FlutterwaveEnvironment.LIVE);

        return mapper.readValue(response.toString(), CheckPaymentResponse.class);
    }

    
    /**
     * Create a Flutterwave customer and return FW Customer ID
     */
    public String createCustomer(String fullName, String email, String phone) throws Exception {

        // === NAME PROCESSING ===
        String[] nameParts = (fullName != null) ? fullName.trim().split("\s+") : new String[]{""};
        String firstName = nameParts.length > 0 ? nameParts[0] : "";
        String lastName = nameParts.length > 1 ? nameParts[nameParts.length - 1] : "";

        // Middle name rules
        String middleName = "";
        if (nameParts.length > 2) {
            middleName = nameParts[1].replaceAll("[^a-zA-Z\s,.'-]", "").trim();
            if (middleName.length() < 2) {
                middleName = null; // remove entirely
            }
        } else {
            middleName = null;
        }

        // === PHONE PROCESSING ===
        String cleanedPhone = phone != null ? phone.replaceAll("\\D", "") : "";

        // Nigerian numbers: remove leading zero if 11 digits
        if (cleanedPhone.startsWith("0") && cleanedPhone.length() == 11) {
            cleanedPhone = cleanedPhone.substring(1); // now 10 digits
        }

        // If still invalid (<7 or >10 digits) → fallback safe
        if (cleanedPhone.length() < 7 || cleanedPhone.length() > 10) {
            cleanedPhone = "0000000";
        }

        // === PAYLOAD ===
        Map<String, Object> payload = new HashMap<>();
        payload.put("email", email);

        Map<String, Object> nameMap = new HashMap<>();
        nameMap.put("first", firstName);
        nameMap.put("last", lastName);
        if (middleName != null) nameMap.put("middle", middleName);
        payload.put("name", nameMap);

        Map<String, Object> phoneMap = new HashMap<>();
        phoneMap.put("country_code", "234");
        phoneMap.put("number", cleanedPhone);
        payload.put("phone", phoneMap);

        // === HEADERS ===
        String traceId = FlutterwaveUtils.randomAlphanumeric(32);
        String idempotencyKey = FlutterwaveUtils.randomAlphanumeric(32);

        Map<String, String> headers = new HashMap<>();
        headers.put("Content-Type", "application/json");
        headers.put("accept", "application/json");
        headers.put("X-Trace-Id", traceId);
        headers.put("X-Idempotency-Key", idempotencyKey);

        // === REQUEST ===
        JSONObject res = client.post("/customers", new JSONObject(payload), headers, FlutterwaveEnvironment.EXPERIENCE);

        if (!"success".equalsIgnoreCase(res.optString("status"))) {
            throw new RuntimeException("Flutterwave create-customer error: " + res.toString());
        }

        return res.getJSONObject("data").getString("id");
    }


    /**
     * List Flutterwave customers with pagination
     *
     * @param page page number (1-based)
     * @param size number of customers per page
     * @return list of customers as Map<String,Object>
     * @throws IOException on network/JSON errors
     */
    public List<Map<String, Object>> listCustomers(int page, int size) throws IOException {
        // Build URL with query params
        String url = String.format("/customers?page=%d&size=%d", page, size);

        // Call Flutterwave API
        JSONObject res = client.get(url, FlutterwaveEnvironment.EXPERIENCE);

        if (!"success".equalsIgnoreCase(res.optString("status"))) {
            throw new RuntimeException("Flutterwave list customers error: " + res.toString());
        }

        JSONArray dataArray = res.optJSONArray("data");
        if (dataArray == null) {
            return Collections.emptyList();
        }

        List<Map<String, Object>> customers = new ArrayList<>();
        for (int i = 0; i < dataArray.length(); i++) {
            JSONObject custJson = dataArray.getJSONObject(i);

            // Convert JSONObject to Map
            Map<String, Object> customerMap = new HashMap<>();
            customerMap.put("id", custJson.optString("id"));
            customerMap.put("email", custJson.optString("email"));
            customerMap.put("phone", custJson.optJSONObject("phone"));
            customerMap.put("name", custJson.optJSONObject("name"));
            customerMap.put("address", custJson.optJSONObject("address"));
            customerMap.put("meta", custJson.optJSONObject("meta"));
            customerMap.put("created_datetime", custJson.optString("created_datetime"));

            customers.add(customerMap);
        }

        log.info("Fetched {} Flutterwave customers (page={}, size={})", customers.size(), page, size);
        return customers;
    }


    public List<Map<String, Object>> fetchUssdBanks() {
        try {
            String traceId = FlutterwaveUtils.randomAlphanumeric(32);

            // Build headers
            Map<String, String> headers = new HashMap<>();
            headers.put("Content-Type", "application/json");
            headers.put("X-Trace-Id", traceId);

            // Call Flutterwave API
            JSONObject response = client.get("/banks?country=NG", headers, FlutterwaveEnvironment.EXPERIENCE);

            if (!"success".equalsIgnoreCase(response.optString("status"))) {
                throw new RuntimeException("Failed to fetch USSD banks: " + response);
            }

            JSONArray array = response.optJSONArray("data");
            if (array == null) return List.of();

            List<Map<String, Object>> banks = new ArrayList<>();

            for (int i = 0; i < array.length(); i++) {
                JSONObject obj = array.getJSONObject(i);

                Map<String, Object> bank = new HashMap<>();
                bank.put("id", obj.optString("id"));
                bank.put("code", obj.optString("code"));
                bank.put("name", obj.optString("name"));

                banks.add(bank);
            }

            return banks;

        } catch (Exception e) {
            throw new RuntimeException("Error fetching USSD banks: " + e.getMessage());
        }
    }


    public Map<String, Object> createUssdPaymentMethod(String accountBank) {
        try {
            String traceId = FlutterwaveUtils.randomAlphanumeric(32);
            String idempotencyKey = FlutterwaveUtils.randomAlphanumeric(32);

            JSONObject body = new JSONObject();
            body.put("type", "ussd");

            JSONObject ussd = new JSONObject();
            ussd.put("account_bank", accountBank);
            body.put("ussd", ussd);

            // Headers
            Map<String, String> headers = new HashMap<>();
            headers.put("Content-Type", "application/json");
            headers.put("X-Trace-Id", traceId);
            headers.put("X-Idempotency-Key", idempotencyKey);

            // Call Flutterwave API
            JSONObject response = client.post("/payment-methods", body, headers, FlutterwaveEnvironment.EXPERIENCE);

            if (!"success".equalsIgnoreCase(response.optString("status"))) {
                throw new RuntimeException("Failed to create USSD payment method: " + response);
            }

            return response.getJSONObject("data").toMap();
        } catch (Exception e) {
            throw new RuntimeException("Error creating USSD payment method: " + e.getMessage());
        }
    }

    
    public Map<String, Object> createCardPaymentMethod(String customerId, Map<String, Object> payload) {
        try {
            log.debug("🔒 Creating card payment method for customerId: {}", customerId);
            log.debug("🔒 Raw payload: {}", payload);

            String encryptionKey = config.getEncryptionKey();

            log.debug("🔑 Using AES key (masked): {}****{}", encryptionKey.substring(0,4), encryptionKey.substring(encryptionKey.length()-4));

            if (encryptionKey == null || encryptionKey.isEmpty()) {
                throw new RuntimeException("Flutterwave encryption key is missing");
            }

            String nonce = EncryptionService.generateNonce(12);
            log.debug("🔑 Generated nonce: {}", nonce);

            String encryptedCardNumber = EncryptionService.encrypt(payload.get("card_number").toString(), nonce, encryptionKey);
            String encryptedExpMonth = EncryptionService.encrypt(payload.get("expiry_month").toString(), nonce, encryptionKey);
            String encryptedExpYear = EncryptionService.encrypt(payload.get("expiry_year").toString(), nonce, encryptionKey);
            String encryptedCvv = EncryptionService.encrypt(payload.get("cvv").toString(), nonce, encryptionKey);

            log.debug("🔒 Encrypted card details created");

            JSONObject req = new JSONObject();
            req.put("type", "card");

            JSONObject card = new JSONObject();
            card.put("encrypted_card_number", encryptedCardNumber);
            card.put("encrypted_expiry_month", encryptedExpMonth);
            card.put("encrypted_expiry_year", encryptedExpYear);
            card.put("encrypted_cvv", encryptedCvv);
            card.put("nonce", nonce);

            req.put("card", card);
            req.put("customer", customerId);

            String traceId = FlutterwaveUtils.randomAlphanumeric(32);
            String idempotencyKey = FlutterwaveUtils.randomAlphanumeric(32);

            Map<String, String> extraHeaders = Map.of(
                    "X-Trace-Id", traceId,
                    "X-Idempotency-Key", idempotencyKey
            );

            log.debug("📤 Sending request to Flutterwave: {} with headers: {}", req, extraHeaders);

            JSONObject response = client.post("/payment-methods", req, extraHeaders, FlutterwaveEnvironment.EXPERIENCE);

            log.debug("📥 Response from Flutterwave: {}", response);

            return response.toMap();

        } catch (Exception ex) {
            log.error("❌ Failed to create encrypted card payment method", ex);
            throw new RuntimeException("Failed to create encrypted card payment method: " + ex.getMessage(), ex);
        }
    }


    public Map<String, Object> createCharge(Map<String, Object> payload) {
        try {
            String traceId = (String) payload.get("X-Trace-Id");
            String idempotencyKey = (String) payload.get("X-Idempotency-Key");

            // Headers
            Map<String, String> headers = new HashMap<>();
            headers.put("Content-Type", "application/json");
            headers.put("X-Trace-Id", traceId);
            headers.put("X-Idempotency-Key", idempotencyKey);

            JSONObject body = new JSONObject(payload);

            // Call Flutterwave API
            JSONObject response = client.post("/charges", body, headers, FlutterwaveEnvironment.EXPERIENCE);

            if (!"success".equalsIgnoreCase(response.optString("status"))) {
                throw new RuntimeException("Failed to create charge: " + response);
            }

            return response.getJSONObject("data").toMap();
        } catch (Exception e) {
            throw new RuntimeException("Error creating charge: " + e.getMessage(), e);
        }
    }


    public Map<String, Object> updateCharge(
        String chargeId,
        String traceId,
        String idempotencyKey,
        Map<String, Object> payload
    ) {
        try {
            log.debug("🔄 Updating charge {} with payload: {}", chargeId, payload);

            // ====== Build Headers ======
            Map<String, String> headers = new HashMap<>();
            headers.put("Content-Type", "application/json");
            if (traceId != null) headers.put("X-Trace-Id", traceId);
            if (idempotencyKey != null) headers.put("X-Idempotency-Key", idempotencyKey);

            // ====== Extract authorization block ======
            Map<String, Object> authorization = (Map<String, Object>) payload.get("authorization");
            String type = authorization.get("type").toString().toLowerCase();

            log.debug("🔐 Authorization type detected: {}", type);

            // ====== Prepare encrypted PIN if needed ======
            if (type.equals("pin")) {

                log.debug("🔐 PIN authorization detected, encrypting PIN...");

                // Extract raw PIN from payload
                Map<String, Object> pinBlock = (Map<String, Object>) authorization.get("pin");
                String rawPin = pinBlock.get("pin").toString();

                // Get AES key
                String encryptionKey = config.getEncryptionKey();
                if (encryptionKey == null || encryptionKey.isEmpty()) {
                    throw new RuntimeException("Flutterwave encryption key is missing");
                }

                String nonce = EncryptionService.generateNonce(12);
                log.debug("🔑 Generated nonce: {}", nonce);

                String encryptedPin = EncryptionService.encrypt(rawPin, nonce, encryptionKey);

                log.debug("🔒 Encrypted pin: {}", encryptedPin);

                // Replace PIN block with encrypted format
                JSONObject pinJson = new JSONObject();
                pinJson.put("nonce", nonce);
                pinJson.put("encrypted_pin", encryptedPin);

                authorization.put("pin", pinJson.toMap());
            }

            // ====== Convert updated payload to JSON ======
            JSONObject body = new JSONObject(payload);

            log.debug("📦 Final updateCharge Payload to Flutterwave: {}", body);

            // ====== Execute PUT ======
            String url = "/charges/" + chargeId;
            JSONObject response = client.put(url, body, headers, FlutterwaveEnvironment.EXPERIENCE);

            log.debug("📥 Flutterwave updateCharge Response: {}", response);

            if (!"success".equalsIgnoreCase(response.optString("status"))) {
                throw new RuntimeException("Failed to update charge: " + response);
            }

            return response.getJSONObject("data").toMap();

        } catch (Exception e) {
            log.error("❌ Error updating charge", e);
            throw new RuntimeException("Error verifying charge: " + e.getMessage(), e);
        }
    }

    
    public Map<String, Object> verifyCharge(String chargeId, String traceId, String idempotencyKey) {
        try {
            // Build headers (same structure as createCharge)
            Map<String, String> headers = new HashMap<>();
            headers.put("Content-Type", "application/json");

            if (traceId != null) headers.put("X-Trace-Id", traceId);
            if (idempotencyKey != null) headers.put("X-Idempotency-Key", idempotencyKey);

            // Prepare URL
            String url = "/charges/" + chargeId;

            // Call Flutterwave API using the same client
            JSONObject response = client.get(url, headers, FlutterwaveEnvironment.EXPERIENCE);

            // Validate response
            if (!"success".equalsIgnoreCase(response.optString("status"))) {
                throw new RuntimeException("Failed to verify charge: " + response);
            }

            // Return the charge data
            return response.getJSONObject("data").toMap();

        } catch (Exception e) {
            throw new RuntimeException("Error verifying charge: " + e.getMessage(), e);
        }
    }


    /**
     * Create a Flutterwave Virtual Account and return VA ID
     */
    public JSONObject createVirtualAccount(
        String customerId,
        String reference,
        String narration,
        String currency,
        double amount,
        String accountType,
        String bvn,
        String nin
    ) throws Exception {

        log.info("🏦 Creating Flutterwave virtual account");
        log.info(
                "➡️ customerId={} | reference={} | amount={} | currency={} | accountType={} | narration={}",
                customerId,
                reference,
                amount,
                currency,
                accountType,
                narration
        );

        // === PAYLOAD ===
        Map<String, Object> payload = new HashMap<>();
        payload.put("reference", reference != null ? reference : UUID.randomUUID().toString());
        payload.put("customer_id", customerId);
        payload.put("amount", amount);
        payload.put("currency", currency != null ? currency : "NGN");
        payload.put("account_type", accountType != null ? accountType : "static");
        payload.put("narration", narration);

        if (bvn != null && !bvn.isBlank()) {
            payload.put("bvn", bvn);
            log.info("➡️ Using BVN: ****{}", bvn.substring(Math.max(0, bvn.length() - 4)));
        }

        if (nin != null && !nin.isBlank()) {
            payload.put("nin", nin);
            log.info("➡️ Using NIN: ****{}", nin.substring(Math.max(0, nin.length() - 4)));
        }

        log.debug("📦 Flutterwave VA payload: {}", payload);

        // === HEADERS ===
        String traceId = FlutterwaveUtils.randomAlphanumeric(32);
        String idempotencyKey = FlutterwaveUtils.randomAlphanumeric(32);

        Map<String, String> headers = new HashMap<>();
        headers.put("Content-Type", "application/json");
        headers.put("accept", "application/json");
        headers.put("X-Trace-Id", traceId);
        headers.put("X-Idempotency-Key", idempotencyKey);

        log.debug(
                "🪪 Headers | traceId={} | idempotencyKey={}",
                traceId,
                idempotencyKey
        );

        try {

            // === REQUEST ===
            JSONObject res = client.post(
                    "/virtual-accounts",
                    new JSONObject(payload),
                    headers,
                    FlutterwaveEnvironment.EXPERIENCE
            );

            log.info("⬅️ Flutterwave response: {}", res);

            if (!"success".equalsIgnoreCase(res.optString("status"))) {

                log.error("❌ Flutterwave create virtual account failed: {}", res);

                throw new RuntimeException(
                        "Flutterwave create-virtual-account error: " + res
                );
            }

            JSONObject data = res.getJSONObject("data");

            log.info(
                    "✅ Virtual account created | accountNumber={} | bankName={}",
                    data.optString("account_number"),
                    data.optString("bank_name")
            );

            return data;

        } catch (Exception e) {

            log.error(
                    "❌ Error creating Flutterwave virtual account | customerId={} | message={}",
                    customerId,
                    e.getMessage(),
                    e
            );

            throw e;
        }
    }

    /**
     * Flutterwave Webhook
     * @throws JsonProcessingException 
    */
    public void handleWebhookEvent(FlutterwaveWebhook webhook) throws JsonProcessingException {

        log.info("Received Flutterwave Webhook: {}", webhook.getType());

        String eventType = webhook.getType();
        FlutterwaveWebhook.WebhookData data = webhook.getData();

        if (data == null) return;

        String flwTransactionId = data.getId();

        // ------------------------------
        // 1. Idempotency Check
        // ------------------------------
        if (alreadyProcessed(flwTransactionId)) {
            log.info("Webhook already processed: {}", flwTransactionId);
            return;
        }

        switch (eventType) {

            case "charge.completed":
                if ("succeeded".equalsIgnoreCase(data.getStatus())) {
                    processSuccessfulPayment(data);
                }
                break;

            case "transfer.disburse":
                processPayoutWebhook(data);
                break;

            default:
                log.warn("Unhandled webhook event type: {}", eventType);
        }

        // Mark webhook transaction as processed
        markAsProcessed(flwTransactionId, webhook.getTimestamp());
    }

    // ------------------------------
    // Actual business logic
    // ------------------------------

    private void processSuccessfulPayment(FlutterwaveWebhook.WebhookData data) throws JsonProcessingException {

        // ----------- BASIC EVENT INFO ---------------
        log.info("🔔 Webhook: Processing successful payment {}", data.getId());

        String chargeId = data.getId();
        String traceId = FlutterwaveUtils.randomAlphanumeric(32);
        String idempotencyKey = FlutterwaveUtils.randomAlphanumeric(32);

        // Extract basic fields from webhook
        BigDecimal webhookAmount = BigDecimal.valueOf(data.getAmount());
        String reference = data.getReference();
        String customerFwId = data.getCustomer().getId(); // Correct path if using your DTO

        log.debug("🔍 Webhook chargeId={}, reference={}, amount={}, fwCustomerId={}",
                chargeId, reference, webhookAmount, customerFwId);

        // ----------- FIND USER (early) ---------------
        User user = userRepository.findByFwCustomerId(customerFwId)
                .orElseThrow(() -> {
                    log.error("❌ No user found for fwCustomerId {}", customerFwId);
                    return new RuntimeException("User not found for fwCustomerId: " + customerFwId);
                });

        // ----------- SAVE TRANSACTION AS PENDING FIRST ---------------
        Transaction tx = Transaction.builder()
                .reference(reference)
                .description("Wallet Top-up")
                .amount(webhookAmount)
                .type(TransactionType.CREDIT)
                .paymentType("TOPUP")
                .paymentMethod("UNKNOWN") // update later after verify
                .status(TransactionStatus.PENDING)
                .provider("FLUTTERWAVE")
                .providerReference(chargeId)
                .timestamp(LocalDateTime.now())
                .user(user)
                .metadata(mapper.writeValueAsString(data)) // Save webhook JSON
                .build();

        tx = transactionRepository.save(tx);

        log.info("🟡 Transaction saved as PENDING: {}", tx.getReference());

        // ----------- CALL VERIFY CHARGE ---------------
        log.info("📡 Calling verifyCharge for {}", chargeId);
        Map<String, Object> verifyResponse = verifyCharge(chargeId, traceId, idempotencyKey);

        log.debug("📨 Raw verifyCharge response = {}", verifyResponse);

        // ---------- FW RETURNS A SINGLE FLAT OBJECT ----------
        Map<String, Object> charge = verifyResponse;

        log.debug("🔍 Parsed verifyCharge charge object = {}", charge);

        String status = (String) charge.get("status");
        BigDecimal verifiedAmount = new BigDecimal(String.valueOf(charge.get("amount")));
        // String reference = (String) charge.get("reference");
        // String customerId = (String) charge.get("customer_id");

        Map<String, Object> pm = (Map<String, Object>) charge.get("payment_method_details");
        String paymentMethod = pm != null ? (String) pm.get("type") : "UNKNOWN";

        log.info("🔎 Verified Charge → status={}, amount={}, method={}",
                status, verifiedAmount, paymentMethod);

        // ----------- UPDATE TRANSACTION PAYMENT METHOD ---------------
        tx.setPaymentMethod(paymentMethod);

        // ----------- CHECK STATUS ---------------
        if (!"succeeded".equalsIgnoreCase(status)) {
                    log.warn("⚠ verifyCharge shows charge {} NOT successful → marking FAILED", chargeId);

                    tx.setStatus(TransactionStatus.FAILED);
                    tx.setCompletedAt(LocalDateTime.now());
                    tx.setMetadata(mapper.writeValueAsString(charge));
                    transactionRepository.save(tx);
                    return;
        }

        if (transactionRepository.existsByProviderAndProviderReferenceAndStatus(
                "FLUTTERWAVE",
                chargeId,
                TransactionStatus.SUCCESS
        )) {
            log.warn("⚠️ Flutterwave charge already credited | chargeId={}", chargeId);
            return;
        }

        // ----------- CREDIT WALLET (ONLY AFTER VERIFIED SUCCESS) ---------------
        Wallet wallet = walletRepository.findByUserId(user.getId())
                .orElseThrow(() -> {
                    log.error("❌ Wallet not found for user {}", user.getEmail());
                    return new RuntimeException("Wallet not found");
                });

        BigDecimal oldBalance = wallet.getBalance();
        BigDecimal newBalance = oldBalance.add(verifiedAmount);

        // wallet.setBalance(newBalance);
        // walletRepository.save(wallet);
        walletService.creditWallet(
            user.getId(),
            verifiedAmount,
            "Wallet Top-up",
            "TOPUP"
        );

        log.info("💰 Wallet funded {} → balance {} → {}",
        verifiedAmount, oldBalance, newBalance);

        // // ----------- SEND PUSH NOTIFICATION ---------------
        // List<UserDeviceToken> devices = userDeviceTokenRepository.findAllByUser(user);

        // firebaseNotificationService.sendCreditNotification(
        //         devices,
        //         verifiedAmount.toPlainString(),
        //         newBalance.toPlainString()
        // );

        // ----------- FINALIZE TRANSACTION AS SUCCESS ---------------
        tx.setStatus(TransactionStatus.SUCCESS);
        tx.setProviderReference(chargeId);
        tx.setProvider("FLUTTERWAVE");
        tx.setCompletedAt(LocalDateTime.now());
        tx.setMetadata(mapper.writeValueAsString(charge));
        transactionRepository.save(tx);

        log.info("🟢 Transaction SUCCESS: {}", tx.getReference());


    }

    // ------------------------------
    // Idempotency helpers
    // ------------------------------

    private boolean alreadyProcessed(String webhookId) {
        return processedWebhooksRepository.existsByWebhookId(webhookId);
    }

    public void markAsProcessed(String webhookId, long timestamp) {
        processedWebhooksRepository.save(
            ProcessedWebhook.builder()
                .webhookId(webhookId)
                .timestamp(timestamp)
                .build()
        );
    }


    // ------------------------------
    // Outflow
    // ------------------------------
    public Map<String, Object> initiatePayout(Map<String, Object> payoutRequest, String traceId, String idempotencyKey) {
        try {
            // String traceId = FlutterwaveUtils.randomAlphanumeric(32);
            // String idempotencyKey = FlutterwaveUtils.randomAlphanumeric(32);

            // Build headers
            Map<String, String> headers = new HashMap<>();
            headers.put("Content-Type", "application/json");
            headers.put("X-Trace-Id", traceId);
            headers.put("X-Idempotency-Key", idempotencyKey);

            log.info("📤 Initiating payout with TraceId={} and IdempotencyKey={}", traceId, idempotencyKey);
            log.debug("📦 Payout Payload: {}", payoutRequest);

            // Convert to JSON
            JSONObject body = new JSONObject(payoutRequest);

            // Hit Flutterwave /direct-transfers endpoint
            JSONObject response = client.post(
                    "/direct-transfers",
                    body,
                    headers,
                    FlutterwaveEnvironment.EXPERIENCE
            );

            log.info("📥 Flutterwave payout response: {}", response);

            if (!"success".equalsIgnoreCase(response.optString("status"))) {
                throw new RuntimeException("Flutterwave payout failed: " + response);
            }

            return response.getJSONObject("data").toMap();

        } catch (Exception e) {
            log.error("❌ Error initiating payout", e);
            throw new RuntimeException("Error initiating payout: " + e.getMessage(), e);
        }
    }

    
    public Map<String, Object> getBanks(String country) {
        try {
            // Build query string
            String endpoint = "/banks?country=" + country;

            // Headers
            Map<String, String> headers = new HashMap<>();
            headers.put("Content-Type", "application/json");

            log.info("📤 Fetching banks for country={}", country);

            JSONObject response = client.get(
                    endpoint,
                    headers,
                    FlutterwaveEnvironment.EXPERIENCE
            );

            // log.info("📥 Flutterwave banks response: {}", response);

            // Validate status
            if (!"success".equalsIgnoreCase(response.optString("status"))) {
                throw new RuntimeException("Failed to fetch banks: " + response);
            }

            // Convert "data" array to Java List<Map<String,Object>>
            return Map.of(
                    "status", "success",
                    "banks", response.getJSONArray("data").toList()
            );

        } catch (Exception e) {
            log.error("❌ Error retrieving banks", e);
            throw new RuntimeException("Error retrieving banks: " + e.getMessage(), e);
        }
    }


    @Transactional
    public void processPayoutWebhook(FlutterwaveWebhook.WebhookData data) throws JsonProcessingException {

        log.info("🔔 Webhook: Processing payout {}", data.getId());
        log.debug("📦 Full payout webhook payload: {}", mapper.writeValueAsString(data));

        String reference = data.getReference();
        String fwStatus = data.getStatus();
        BigDecimal amount = BigDecimal.valueOf(data.getAmount());

        // -----------------------------
        // 1. Find the original payout transaction
        // -----------------------------
        Transaction tx = transactionRepository.findByReference(reference)
                .orElseThrow(() -> {
                    log.error("❌ No transaction found for payout reference {}", reference);
                    return new RuntimeException("Payout transaction not found: " + reference);
                });

        User user = tx.getUser();

        List<UserDeviceToken> senderDevices =
            userDeviceTokenRepository.findLatestByUser(user);

        log.info("🧾 Found payout tx={} user={} amount={} type={}",
                tx.getId(), user.getEmail(), amount, fwStatus);

        // -----------------------------
        // 2. SUCCESS handling
        // -----------------------------
        if ("SUCCESSFUL".equalsIgnoreCase(fwStatus)) {

            tx.setStatus(TransactionStatus.SUCCESS);
            tx.setCompletedAt(LocalDateTime.now());
            tx.setMetadata(mapper.writeValueAsString(data));
            transactionRepository.save(tx);

            String accountNumber = null;

            if (data.getBank() != null) {
                accountNumber = data.getBank().getAccountNumber();
            }

            // Fallback (optional but recommended)
            if (accountNumber == null || accountNumber.isBlank()) {
                accountNumber = "your bank account";
            }

            
            try {
                // 🔔 PUSH: sender
                firebaseNotificationService.sendPayoutSuccess(
                        senderDevices,
                        amount.toPlainString(),
                        // tx.getRecipientName() // or bank name / account
                        accountNumber
                );
            } catch (Exception e) {
                log.error("❌ Push failed (ignored)", e);
            }

            log.info("🟢 Payout SUCCESS | ref={} | amount={}", reference, amount);
            return;
        }

        // -----------------------------
        // 3. FAILED handling → refund wallet
        // -----------------------------
        log.warn("🔴 Payout FAILED | ref={} | restoring wallet", reference);

        // refund wallet only if method = WALLET
        if ("WALLET".equalsIgnoreCase(tx.getPaymentMethod())) {

            Optional<Wallet> walletOpt = walletRepository.findByUserId(user.getId());

            if (walletOpt.isEmpty()) {
                log.error("❌ Wallet not found for user {}", user.getEmail());
                throw new RuntimeException("Wallet not found for refund");
            }

            Wallet wallet = walletOpt.get();

            BigDecimal oldBalance = wallet.getBalance();
            BigDecimal updatedBalance = oldBalance.add(amount);

            // wallet.setBalance(updatedBalance);
            // walletRepository.save(wallet);
            walletService.creditWallet(
                user.getId(),
                amount,
                "Payout refund",
                "REVERSAL"
            );

            log.info("💰 Wallet refunded | before={} | after={}", oldBalance, updatedBalance);

            try {
                // 🔔 PUSH: refund
                firebaseNotificationService.sendPayoutRefund(
                        senderDevices,
                        amount.toPlainString(),
                        updatedBalance.toPlainString()
                );
            } catch (Exception e) {
                log.error("❌ Push failed (ignored)", e);
            }
        }

        tx.setStatus(TransactionStatus.FAILED);
        tx.setCompletedAt(LocalDateTime.now());
        tx.setMetadata(mapper.writeValueAsString(data));
        transactionRepository.save(tx);

        log.info("❌ Payout marked FAILED in DB | ref={}", reference);
    }


    public VerifyAccountResponse verifyAccount(VerifyAccountRequest request) {
        try {
            JSONObject payload = new JSONObject();
            payload.put("account_number", request.getAccountNumber());
            payload.put("account_bank", request.getBankCode());

            Map<String, String> headers = new HashMap<>();
            headers.put("Content-Type", "application/json");
            headers.put("Accept", "application/json");
            // headers.put("Authorization", "Bearer " + flutterwaveSecretKey);

            JSONObject response = client.post(
                    "/accounts/resolve",
                    payload,
                    headers,
                    FlutterwaveEnvironment.LIVE
            );

            if (!"success".equalsIgnoreCase(response.optString("status"))) {
                throw new RuntimeException("Account verification failed: " + response);
            }

            JSONObject data = response.getJSONObject("data");

            VerifyAccountResponse accountLookupResponse = new VerifyAccountResponse(
                    data.optString("account_name"),
                    data.optString("account_number"),
                    request.getBankName(),
                    request.getBankCode()
            );

            return accountLookupResponse;

        } catch (Exception e) {
            throw new RuntimeException("Unable to verify bank account: " + e.getMessage(), e);
        }
    }

    public List<Map<String, Object>> fetchChargesByCustomer(String customerId) {
        try {
            String endpoint = "/charges?customer_id=" + customerId;

            Map<String, String> headers = new HashMap<>();
            headers.put("Content-Type", "application/json");

            JSONObject response = client.get(
                    endpoint,
                    headers,
                    FlutterwaveEnvironment.LIVE
            );

            if (!"success".equalsIgnoreCase(response.optString("status"))) {
                throw new RuntimeException("Failed to fetch charges: " + response);
            }

            JSONArray data = response.getJSONArray("data");

            return data.toList().stream()
                    .map(obj -> (Map<String, Object>) obj)
                    .toList();

        } catch (Exception e) {
            log.error("❌ Error fetching Flutterwave charges for customer={}", customerId, e);
            throw new RuntimeException(e);
        }
    }


    public List<Map<String, Object>> listSuccessfulChargesByVirtualAccount(
        String virtualAccountId,
        LocalDateTime from,
        LocalDateTime to,
        int page,
        int size
    ) {
        try {

            String fromIso = from
                    .atOffset(ZoneOffset.UTC)
                    .truncatedTo(ChronoUnit.SECONDS)
                    .format(DateTimeFormatter.ISO_INSTANT);

            String toIso = to
                    .atOffset(ZoneOffset.UTC)
                    .truncatedTo(ChronoUnit.SECONDS)
                    .format(DateTimeFormatter.ISO_INSTANT);
                    

            String endpoint = String.format(
                "/charges?status=succeeded&virtual_account_id=%s&from=%s&to=%s&page=%d&size=%d",
                virtualAccountId,
                fromIso,
                toIso,
                page,
                size
            );

            log.info("🔍 FLW charges uri | uri={}", endpoint);

            String traceId = FlutterwaveUtils.randomAlphanumeric(32);

            

            Map<String, String> headers = new HashMap<>();
            headers.put("Content-Type", "application/json");
            headers.put("accept", "application/json");
            headers.put("X-Trace-Id", traceId);

            JSONObject response = client.get(
                    endpoint,
                    headers,
                    FlutterwaveEnvironment.EXPERIENCE 
            );

            if (!"success".equalsIgnoreCase(response.optString("status"))) {
                throw new RuntimeException("Failed to list Flutterwave charges: " + response);
            }

            JSONArray data = response.optJSONArray("data");

            if (data == null) {
                return List.of();
            }

            return data.toList()
                    .stream()
                    .map(item -> (Map<String, Object>) item)
                    .toList();

        } catch (Exception e) {
            log.warn("⚠️ Flutterwave VA charges request failed | virtualAccountId={} message={}",
                virtualAccountId,
                e.getMessage());
            throw new RuntimeException("Unable to list Flutterwave charges: " + e.getMessage(), e);
        }
    }


}
