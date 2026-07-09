package com.wattpay.wattpay_backend.model;

import jakarta.persistence.*;
import lombok.*;

@Entity
@Table(name = "user_meters")
@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class UserMeter {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    private String billerCode;
    private String billerName;
    private String itemCode;
    private String itemName;
    private String meterName;
    private String meterNumber;
    private String meterAddress;
    private String meterType;
    private String accountNumber;
    private String customerType;
    private String phoneNumber;
    private String emailAddress;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "user_id")
    private User user;
}
