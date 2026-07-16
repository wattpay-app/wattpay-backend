package com.wattpay.wattpay_backend.model;

import jakarta.persistence.*;
import lombok.*;

@Entity
@Table(name = "app_versions")
@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class AppVersion {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    private String latestVersion;
    private String androidLatestVersion;
    private String iosLatestVersion;

    private Boolean forceUpdate;

    private String title;

    @Column(length = 1000)
    private String message;

    private String androidUpdateUrl;
    private String iosUpdateUrl;
    private String fallbackUpdateUrl;

    private Boolean active;

}
