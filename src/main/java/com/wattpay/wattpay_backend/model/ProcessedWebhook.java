package com.wattpay.wattpay_backend.model;

import jakarta.persistence.*;
import lombok.*;

@Entity
@Table(
    name = "processed_webhooks",
    indexes = {
        @Index(name = "idx_webhook_id", columnList = "webhookId", unique = true)
    }
)
@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class ProcessedWebhook {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(nullable = false, unique = true)
    private String webhookId;

    @Column(nullable = false)
    private Long timestamp;
}