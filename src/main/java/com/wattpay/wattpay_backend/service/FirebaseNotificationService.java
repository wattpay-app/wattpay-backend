package com.wattpay.wattpay_backend.service;

import com.google.firebase.messaging.*;
import com.wattpay.wattpay_backend.model.UserDeviceToken;

import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;

import java.util.List;
import java.util.Map;
import java.util.stream.Collectors;

@Slf4j
@Service
public class FirebaseNotificationService {

    public void sendCreditNotification(
            List<UserDeviceToken> devices,
            String amount,
            String newBalance
    ) {
        List<String> tokens = devices.stream()
                .map(UserDeviceToken::getFcmToken)
                .filter(token -> token != null && !token.isBlank())
                .collect(Collectors.toList());

        if (tokens.isEmpty()) {
            log.warn("⚠ No FCM tokens found for user");
            return;
        }

        MulticastMessage message = MulticastMessage.builder()
                .setNotification(Notification.builder()
                        .setTitle("Wallet Credited 💰")
                        .setBody("₦" + amount + " has been added to your wallet")
                        .build()
                )
                .putData("type", "WALLET_CREDIT")
                .putData("amount", amount)
                .putData("balance", newBalance)
                .addAllTokens(tokens)
                .build();

        try {
            BatchResponse response =
                    FirebaseMessaging.getInstance().sendMulticast(message);

            log.info("📨 Push sent → success={}, failed={}",
                    response.getSuccessCount(),
                    response.getFailureCount());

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


    /* shared private sender */
    private void send(
            List<UserDeviceToken> devices,
            String title,
            String body,
            Map<String, String> data
    ) {
        var tokens = devices.stream()
                .map(UserDeviceToken::getFcmToken)
                .filter(t -> t != null && !t.isBlank())
                .toList();

        if (tokens.isEmpty()) return;

        MulticastMessage.Builder builder = MulticastMessage.builder()
                .setNotification(Notification.builder()
                        .setTitle(title)
                        .setBody(body)
                        .build())
                .addAllTokens(tokens);

        data.forEach(builder::putData);

        try {
            FirebaseMessaging.getInstance().sendMulticast(builder.build());
        } catch (FirebaseMessagingException e) {
            log.error("❌ Push failed", e);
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

}
