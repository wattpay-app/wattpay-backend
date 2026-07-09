package com.wattpay.wattpay_backend.repository;

import com.wattpay.wattpay_backend.model.AppVersion;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.Optional;

public interface AppVersionRepository extends JpaRepository<AppVersion, Long> {
    Optional<AppVersion> findFirstByActiveTrueOrderByIdDesc();
}