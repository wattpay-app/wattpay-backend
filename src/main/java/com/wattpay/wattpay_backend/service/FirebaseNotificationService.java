package com.wattpay.wattpay_backend.service;

import com.google.firebase.messaging.*;
import com.wattpay.wattpay_backend.model.UserDeviceToken;
import com.wattpay.wattpay_backend.repository.UserDeviceTokenRepository;

import lombok.extern.slf4j.Slf4j;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;

import java.util.List;
import java.util.Map;
import java.util.stream.Collectors;

@Slf4j
@Service
@RequiredArgsConstructor
public class FirebaseNotificationService {

        private final UserDeviceTokenRepository userDeviceTokenRepository;

        public void sendCreditNotification(
                List<UserDeviceToken> devices,
                String amount,
                String newBalance
                ) {
                List<UserDeviceToken> validDevices = devices.stream()
                        .filter(device -> device.getFcmToken() != null && !device.getFcmToken().isBlank())
                        .collect(Collectors.toList());
                List<String> tokens = validDevices.stream()
                        .map(UserDeviceToken::getFcmToken)
                        .collect(Collectors.toList());

                if (tokens.isEmpty()) {
                        log.warn("⚠ No FCM tokens found for user");
                        return;
                }

                MulticastMessage message = MulticastMessage.builder()
                        .setNotification(Notification.builder()
                                .setTitle("Wallet Credited")
                                .setBody("₦" + amount + " has been added to your wallet")
                                .build()
                        )
                        .putData("type", "WALLET_CREDIT  ✅")
                        .putData("amount", amount)
                        .putData("balance", newBalance)
                        .addAllTokens(tokens)
                        .build();

                try {
                        BatchResponse response =
                                FirebaseMessaging.getInstance().sendEachForMulticast(message);

                        log.info("📨 Push sent → success={}, failed={}",
                                response.getSuccessCount(),
                                response.getFailureCount());

                        for (int i = 0; i < response.getResponses().size(); i++) {
                        if (!response.getResponses().get(i).isSuccessful()) {
                                handleFailedToken(tokens.get(i), response.getResponses().get(i).getException());
                        }
                        }

                } catch (FirebaseMessagingException e) {
                        log.error("❌ Failed to send FCM push", e);
                }
        }


        public void sendPayoutSuccess(
                List<UserDeviceToken> devices,
                String amount,
                String recipient
        ) {
                send(devices,
                        "Transfer Successful ✅",
                        "₦" + amount + " sent to " + recipient,
                        Map.of(
                                "type", "PAYOUT_SUCCESS",
                                "amount", amount
                        )
                );
        }

        public void sendPayoutRefund(
                List<UserDeviceToken> devices,
                String amount,
                String balance
        ) {
                send(devices,
                        "Transfer Failed ❌",
                        "₦" + amount + " has been refunded to your wallet",
                        Map.of(
                                "type", "PAYOUT_REFUND",
                                "amount", amount,
                                "balance", balance
                        )
                );
        }


        private void send(List<UserDeviceToken> devices,String title,String body,Map<String, String> data) {
                List<UserDeviceToken> validDevices = devices.stream()
                        .filter(device -> device.getFcmToken() != null && !device.getFcmToken().isBlank())
                        .toList();
                List<String> tokens = validDevices.stream()
                        .map(UserDeviceToken::getFcmToken)
                        .toList();

                if (tokens.isEmpty()) {
                        log.warn("⚠ No valid FCM tokens");
                        return;
                }

                MulticastMessage.Builder builder = MulticastMessage.builder()
                        .setNotification(Notification.builder()
                                .setTitle(title)
                                .setBody(body)
                                .build())
                        .addAllTokens(tokens);

                data.forEach(builder::putData);

                try {
                        BatchResponse response =
                                FirebaseMessaging.getInstance()
                                        .sendEachForMulticast(builder.build());

                        log.info("📨 Push sent → success={}, failed={}",
                                response.getSuccessCount(),
                                response.getFailureCount());

                        for (int i = 0; i < response.getResponses().size(); i++) {
                        if (!response.getResponses().get(i).isSuccessful()) {
                                handleFailedToken(tokens.get(i), response.getResponses().get(i).getException());
                        }
                        }

                } catch (FirebaseMessagingException e) {
                        log.error("❌ FCM send error", e);
                }
        }

        private void handleFailedToken(String failedToken, FirebaseMessagingException ex) {
                MessagingErrorCode errorCode = ex != null ? ex.getMessagingErrorCode() : null;

                log.warn("❌ Token failed: {} → {}", failedToken, errorCode);

                if (errorCode == MessagingErrorCode.UNREGISTERED ||
                        errorCode == MessagingErrorCode.INVALID_ARGUMENT) {
                        try {
                                userDeviceTokenRepository.deleteByFcmToken(failedToken);
                                log.info("🧹 Removed invalid FCM token: {}", failedToken);
                        } catch (Exception cleanupError) {
                                log.error("Failed to remove invalid FCM token", cleanupError);
                        }
                }
        }


        public void sendBillPaymentSuccess(
                List<UserDeviceToken> devices,
                String billName,
                String amount
        ) {
                send(
                devices,
                "Bill Payment Successful ✅",
                "Your ₦" + amount + " " + billName + " bill was paid successfully",
                Map.of(
                        "type", "BILL_PAYMENT_SUCCESS",
                        "amount", amount,
                        "bill", billName
                )
                );
        }

        public void sendCashbackReward(
                List<UserDeviceToken> devices,
                String amount
        ) {
                send(
                        devices,
                        "Cashback Earned 🎉",
                        "You earned ₦" + amount + " cashback on your bill payment",
                        Map.of(
                                "type", "CASHBACK_REWARD",
                                "amount", amount
                        )
                );
        }

        public void sendReferralReward(
                List<UserDeviceToken> devices,
                String amount
        ) {
                send(
                        devices,
                        "Referral Reward 🎁",
                        "You earned ₦" + amount + " from your referral",
                        Map.of(
                                "type", "REFERRAL_REWARD",
                                "amount", amount
                        )
                );
        }

        public void sendAdminAccountControlUpdate(
                List<UserDeviceToken> devices,
                String tier,
                String walletBalanceLimit
        ) {
                String limitText = walletBalanceLimit == null
                        ? "unlimited wallet balance"
                        : "a wallet balance limit of ₦" + walletBalanceLimit;

                send(
                        devices,
                        "Account Limits Updated",
                        "Your account is now " + tier + " with " + limitText + ".",
                        Map.of(
                                "type", "ACCOUNT_LIMITS_UPDATED",
                                "tier", tier,
                                "walletBalanceLimit", walletBalanceLimit != null ? walletBalanceLimit : ""
                        )
                );
        }

        public void sendTierUpgradeReviewUpdate(
                List<UserDeviceToken> devices,
                String status,
                String tier,
                String walletBalanceLimit
        ) {
                boolean approved = "APPROVED".equalsIgnoreCase(status);
                String limitText = walletBalanceLimit == null || walletBalanceLimit.isBlank()
                        ? "unlimited wallet balance"
                        : "a wallet balance limit of ₦" + walletBalanceLimit;

                send(
                        devices,
                        approved ? "Tier Upgrade Approved" : "Tier Upgrade Rejected",
                        approved
                                ? "Your account is now " + tier + " with " + limitText + "."
                                : "Your tier upgrade request was not approved. Please review and try again.",
                        Map.of(
                                "type", "TIER_UPGRADE_REVIEWED",
                                "status", status,
                                "tier", tier,
                                "walletBalanceLimit", walletBalanceLimit != null ? walletBalanceLimit : ""
                        )
                );
        }
}
