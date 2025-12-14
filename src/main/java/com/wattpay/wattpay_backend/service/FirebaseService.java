package com.wattpay.wattpay_backend.service;

import com.google.firebase.messaging.*;
import org.springframework.stereotype.Service;

import java.util.List;

@Service
public class FirebaseService {

    /**
     * Standard notification (shows UI)
     */
    public void sendNotification(
            List<String> tokens,
            String title,
            String body
    ) {
        MulticastMessage message = MulticastMessage.builder()
                .setNotification(
                        Notification.builder()
                                .setTitle(title)
                                .setBody(body)
                                .build()
                )
                .addAllTokens(tokens)
                .build();

        send(message);
    }

    /**
     * Silent push (background sync)
     */
    public void sendSilent(
            List<String> tokens,
            String type,
            String userId
    ) {
        MulticastMessage message = MulticastMessage.builder()
                .putData("type", type)
                .putData("userId", userId)
                .addAllTokens(tokens)
                .build();

        send(message);
    }

    private void send(MulticastMessage message) {
        try {
            BatchResponse response =
                    FirebaseMessaging.getInstance().sendMulticast(message);

            System.out.println("✅ Sent to " + response.getSuccessCount()
                    + " devices, ❌ failed: " + response.getFailureCount());

        } catch (FirebaseMessagingException e) {
            e.printStackTrace();
        }
    }
}
