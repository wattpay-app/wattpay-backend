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
                                FirebaseMessaging.getInstance()
                                        .sendEachForMulticast(message); // ✅ NOT deprecated

                        System.out.println(
                                "✅ Sent to " + response.getSuccessCount() +
                                " devices, ❌ failed: " + response.getFailureCount()
                        );

                        // 🔥 Optional: handle failed tokens
                        for (int i = 0; i < response.getResponses().size(); i++) {
                        if (!response.getResponses().get(i).isSuccessful()) {
                                FirebaseMessagingException ex =
                                        response.getResponses().get(i).getException();

                                System.err.println(
                                        "❌ Token failed → " + ex.getMessagingErrorCode()
                                );
                        }
                        }

                } catch (FirebaseMessagingException e) {
                        e.printStackTrace();
                }
        }

}
