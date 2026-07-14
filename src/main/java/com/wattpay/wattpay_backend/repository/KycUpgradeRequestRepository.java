package com.wattpay.wattpay_backend.repository;

import com.wattpay.wattpay_backend.dto.Enums.KycUpgradeRequestStatus;
import com.wattpay.wattpay_backend.model.KycUpgradeRequest;
import com.wattpay.wattpay_backend.model.User;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;
import java.util.Optional;

public interface KycUpgradeRequestRepository extends JpaRepository<KycUpgradeRequest, Long> {
    Optional<KycUpgradeRequest> findFirstByUserAndStatusOrderByCreatedAtDesc(User user, KycUpgradeRequestStatus status);
    Optional<KycUpgradeRequest> findFirstByUserOrderByCreatedAtDesc(User user);
    List<KycUpgradeRequest> findAllByStatusOrderByCreatedAtDesc(KycUpgradeRequestStatus status);
    List<KycUpgradeRequest> findAllByOrderByCreatedAtDesc();
}
