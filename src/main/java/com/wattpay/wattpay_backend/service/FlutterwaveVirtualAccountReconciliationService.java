package com.wattpay.wattpay_backend.service;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.wattpay.wattpay_backend.dto.Enums.TransactionStatus;
import com.wattpay.wattpay_backend.dto.Enums.TransactionType;
import com.wattpay.wattpay_backend.model.Transaction;
import com.wattpay.wattpay_backend.model.User;
import com.wattpay.wattpay_backend.model.Wallet;
import com.wattpay.wattpay_backend.provider.flutterwave.FlutterwaveService;
import com.wattpay.wattpay_backend.repository.TransactionRepository;
import com.wattpay.wattpay_backend.repository.UserRepository;
import com.wattpay.wattpay_backend.repository.WalletRepository;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.List;
import java.util.Map;

@Slf4j
@Service
@RequiredArgsConstructor
public class FlutterwaveVirtualAccountReconciliationService {

    private static final String PROVIDER = "FLUTTERWAVE";
    private static final int PAGE_SIZE = 10;

    private final WalletRepository walletRepository;
    private final UserRepository userRepository;
    private final TransactionRepository transactionRepository;
    private final FlutterwaveService flutterwaveService;
    private final WalletService walletService;
    private final ObjectMapper mapper = new ObjectMapper();

    /**
     * Runs every 5 minutes.
     * Gives Flutterwave a small delay window before reconciling.
     */
    @Scheduled(fixedDelay = 300000)
    public void reconcileVirtualAccountInflows() {
        List<Wallet> wallets =
                walletRepository.findByVirtualAccountIdIsNotNullAndFwCustomerIdIsNotNull();

        log.info("🔁 Flutterwave VA reconciliation started | wallets={}", wallets.size());

        for (Wallet wallet : wallets) {
            try {
                reconcileWallet(wallet.getId());
            } catch (Exception e) {
                log.warn("⚠️ Flutterwave VA reconciliation skipped | walletId={} userId={} reason={}",
                    wallet.getId(),
                    wallet.getUserId(),
                    e.getMessage());
            }
        }
    }

    @Transactional
    public void reconcileWallet(Long walletId) throws Exception {
        Wallet wallet = walletRepository.findById(walletId)
                .orElseThrow(() -> new RuntimeException("Wallet not found: " + walletId));

        LocalDateTime now = LocalDateTime.now();

        if (wallet.getLastReconciledAt() != null &&
            wallet.getLastReconciledAt().isAfter(now.minusMinutes(2))) {
            log.info("⏭ Skipping recently reconciled wallet | walletId={} userId={}",
                    wallet.getId(), wallet.getUserId());
            return;
        }

        LocalDateTime from = wallet.getLastReconciledAt() != null
                ? wallet.getLastReconciledAt().minusMinutes(5)
                : now.minusDays(2);

        LocalDateTime to = now.minusMinutes(1);


        int page = 1;

        while (true) {
            List<Map<String, Object>> charges =
                    flutterwaveService.listSuccessfulChargesByVirtualAccount(
                            wallet.getVirtualAccountId(),
                            from,
                            to,
                            page,
                            PAGE_SIZE
                    );

            if (charges.isEmpty()) {
                break;
            }

            for (Map<String, Object> charge : charges) {
                processCharge(wallet, charge);
            }

            if (charges.size() < PAGE_SIZE) {
                break;
            }

            page++;
        }

        wallet.setLastReconciledAt(now);
        walletRepository.save(wallet);

        log.info("✅ Flutterwave VA reconciliation completed | walletId={} userId={} from={} to={}",
                wallet.getId(), wallet.getUserId(), from, to);
    }

    private void processCharge(Wallet wallet, Map<String, Object> charge) throws Exception {
        Object idObj = charge.get("id");

        if (idObj == null) {
            log.warn("⚠️ Charge missing id, skipping");
            return;
        }

        String chargeId = idObj.toString();
        String status = String.valueOf(charge.get("status"));

        if (!"succeeded".equalsIgnoreCase(status)) {
            return;
        }

        boolean alreadyCredited =
                transactionRepository.existsByProviderAndProviderReferenceAndStatus(
                        PROVIDER,
                        chargeId,
                        TransactionStatus.SUCCESS
                );

        if (alreadyCredited) {
            log.info("⚠️ Flutterwave VA charge already credited | chargeId={}", chargeId);
            return;
        }

        BigDecimal amount = new BigDecimal(String.valueOf(charge.get("amount")));
        String reference = String.valueOf(charge.get("reference"));

        User user = userRepository.findById(wallet.getUserId())
                .orElseThrow(() -> new RuntimeException("User not found: " + wallet.getUserId()));

        walletService.creditWallet(
                user.getId(),
                amount,
                "Wallet Top-up via Flutterwave Virtual Account",
                "TOPUP"
        );

        Transaction tx = Transaction.builder()
                .reference("FLW-" + chargeId)
                .description("Wallet Top-up via Virtual Account")
                .amount(amount)
                .type(TransactionType.CREDIT)
                .paymentType("TOPUP")
                .paymentMethod("BANK_TRANSFER")
                .status(TransactionStatus.SUCCESS)
                .provider(PROVIDER)
                .providerReference(chargeId)
                .timestamp(LocalDateTime.now())
                .completedAt(LocalDateTime.now())
                .user(user)
                .metadata(mapper.writeValueAsString(charge))
                .build();

        transactionRepository.save(tx);

        log.info("🟢 Flutterwave VA inflow reconciled | user={} amount={} chargeId={}",
                user.getEmail(), amount, chargeId);
    }


}