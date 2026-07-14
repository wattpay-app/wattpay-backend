package com.wattpay.wattpay_backend.service.Admin;

import com.wattpay.wattpay_backend.dto.Enums.TransactionStatus;
import com.wattpay.wattpay_backend.dto.Enums.TransactionType;
import com.wattpay.wattpay_backend.dto.responses.FailedTransactionMonitorDto;
import com.wattpay.wattpay_backend.dto.responses.AdminReferralMonitorDto;
import com.wattpay.wattpay_backend.dto.responses.KycReviewDto;
import com.wattpay.wattpay_backend.dto.responses.ReconciliationDashboardResponse;
import com.wattpay.wattpay_backend.model.Transaction;
import com.wattpay.wattpay_backend.model.User;
import com.wattpay.wattpay_backend.repository.BillPaymentRepository;
import com.wattpay.wattpay_backend.repository.SweepBalanceRepository;
import com.wattpay.wattpay_backend.repository.TransactionRepository;
import com.wattpay.wattpay_backend.repository.UserRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.Comparator;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.stream.Collectors;

@Service
@RequiredArgsConstructor
public class AdminOperationsService {

    private final TransactionRepository transactionRepository;
    private final UserRepository userRepository;
    private final BillPaymentRepository billPaymentRepository;
    private final SweepBalanceRepository sweepBalanceRepository;

    public List<FailedTransactionMonitorDto> failedTransactions(
            LocalDate from,
            LocalDate to,
            String provider,
            String status,
            BigDecimal minAmount,
            BigDecimal maxAmount,
            String user
    ) {
        LocalDateTime fromDate = from != null ? from.atStartOfDay() : null;
        LocalDateTime toDate = to != null ? to.plusDays(1).atStartOfDay() : null;
        String providerFilter = normalize(provider);
        String userFilter = normalize(user);
        TransactionStatus statusFilter = parseStatus(status);

        return transactionRepository.findAll()
                .stream()
                .filter(tx -> statusFilter != null ? tx.getStatus() == statusFilter : tx.getStatus() == TransactionStatus.FAILED)
                .filter(tx -> fromDate == null || !safeDate(tx).isBefore(fromDate))
                .filter(tx -> toDate == null || safeDate(tx).isBefore(toDate))
                .filter(tx -> providerFilter == null || normalize(tx.getProvider()).contains(providerFilter))
                .filter(tx -> minAmount == null || tx.getAmount().compareTo(minAmount) >= 0)
                .filter(tx -> maxAmount == null || tx.getAmount().compareTo(maxAmount) <= 0)
                .filter(tx -> userFilter == null || userMatches(tx, userFilter))
                .sorted(Comparator.comparing(this::safeDate).reversed())
                .map(this::toFailedDto)
                .toList();
    }

    public ReconciliationDashboardResponse reconciliation() {
        List<Transaction> transactions = transactionRepository.findAll();

        BigDecimal inflow = sumByType(transactions, TransactionType.CREDIT);
        BigDecimal outflow = sumByType(transactions, TransactionType.DEBIT);

        Map<String, List<Transaction>> byProvider = transactions.stream()
                .collect(Collectors.groupingBy(tx -> tx.getProvider() == null || tx.getProvider().isBlank() ? "INTERNAL" : tx.getProvider()));

        List<ReconciliationDashboardResponse.ProviderTotal> providerTotals = byProvider.entrySet()
                .stream()
                .map(entry -> new ReconciliationDashboardResponse.ProviderTotal(
                        entry.getKey(),
                        entry.getValue().stream().map(Transaction::getAmount).reduce(BigDecimal.ZERO, BigDecimal::add),
                        entry.getValue().size()
                ))
                .sorted(Comparator.comparing(ReconciliationDashboardResponse.ProviderTotal::getTotalAmount).reversed())
                .toList();

        return new ReconciliationDashboardResponse(
                inflow,
                outflow,
                transactions.stream().filter(tx -> tx.getStatus() == TransactionStatus.PENDING).count(),
                transactions.stream().filter(tx -> tx.getStatus() == TransactionStatus.FAILED).count(),
                billPaymentRepository.findByStatus("PENDING").size(),
                billPaymentRepository.findByStatus("FAILED").size(),
                sweepBalanceRepository.findAll().stream().filter(s -> "PENDING".equalsIgnoreCase(s.getStatus())).count(),
                sweepBalanceRepository.findAll().stream().filter(s -> "FAILED".equalsIgnoreCase(s.getStatus())).count(),
                providerTotals
        );
    }

    public List<KycReviewDto> kycReviews() {
        return userRepository.findAll()
                .stream()
                .filter(this::isCustomer)
                .sorted(Comparator.comparing(User::getCreatedAt, Comparator.nullsLast(Comparator.naturalOrder())).reversed())
                .map(user -> new KycReviewDto(
                        user.getId(),
                        user.getEmail(),
                        user.getFullName(),
                        user.getPhone(),
                        user.isVerified(),
                        user.isEnabled(),
                        user.getBvn() != null && !user.getBvn().isBlank(),
                        user.getNin() != null && !user.getNin().isBlank(),
                        user.getKycTier(),
                        user.getKycStatus(),
                        user.isNinVerified(),
                        user.isBvnVerified(),
                        user.isAddressVerified(),
                        user.isSelfieVerified(),
                        user.isIdDocumentVerified(),
                        user.isProofOfAddressVerified(),
                        user.isComplianceApproved(),
                        user.getTierUpdatedAt(),
                        user.getRiskLevel(),
                        user.getProfileImageUrl(),
                        user.getCreatedAt()
                ))
                .toList();
    }

    public List<AdminReferralMonitorDto> referralMonitor() {
        return userRepository.findAll()
                .stream()
                .filter(this::isCustomer)
                .map(this::toReferralMonitorDto)
                .filter(dto -> dto.getTotalReferrals() > 0
                        || (dto.getReferralRewardBalance() != null && dto.getReferralRewardBalance().compareTo(BigDecimal.ZERO) > 0)
                        || (dto.getReferralCode() != null && !dto.getReferralCode().isBlank()))
                .sorted(Comparator.comparing(AdminReferralMonitorDto::getQualifiedReferrals)
                        .thenComparing(AdminReferralMonitorDto::getTotalReferrals)
                        .thenComparing(AdminReferralMonitorDto::getJoinedAt, Comparator.nullsLast(Comparator.naturalOrder()))
                        .reversed())
                .toList();
    }

    private AdminReferralMonitorDto toReferralMonitorDto(User user) {
        List<User> referredUsers = userRepository.findByReferredBy(user);
        List<AdminReferralMonitorDto.ReferredUserDto> referredDtos = referredUsers.stream()
                .sorted(Comparator.comparing(User::getCreatedAt, Comparator.nullsLast(Comparator.naturalOrder())).reversed())
                .map(referredUser -> AdminReferralMonitorDto.ReferredUserDto.builder()
                        .userId(referredUser.getId())
                        .email(referredUser.getEmail())
                        .fullName(referredUser.getFullName())
                        .phone(referredUser.getPhone())
                        .qualified(hasSuccessfulBillPayment(referredUser))
                        .joinedAt(referredUser.getCreatedAt())
                        .build())
                .toList();

        long qualifiedReferrals = referredDtos.stream()
                .filter(dto -> Boolean.TRUE.equals(dto.getQualified()))
                .count();
        int eligibleMilestones = (int) (qualifiedReferrals / 5);
        int paidMilestones = user.getReferralMilestonesPaid() == null ? 0 : user.getReferralMilestonesPaid();
        int progressInCurrentMilestone = (int) (qualifiedReferrals % 5);
        int nextMilestoneRemaining = progressInCurrentMilestone == 0 && qualifiedReferrals > 0
                ? 5
                : 5 - progressInCurrentMilestone;

        return AdminReferralMonitorDto.builder()
                .userId(user.getId())
                .email(user.getEmail())
                .fullName(user.getFullName())
                .phone(user.getPhone())
                .referralCode(user.getReferralCode())
                .referralRewardBalance(user.getReferralRewardBalance() != null ? user.getReferralRewardBalance() : BigDecimal.ZERO)
                .totalReferrals((long) referredUsers.size())
                .qualifiedReferrals(qualifiedReferrals)
                .referralMilestonesPaid(paidMilestones)
                .eligibleMilestones(eligibleMilestones)
                .unpaidMilestones(Math.max(eligibleMilestones - paidMilestones, 0))
                .nextMilestoneRemaining(nextMilestoneRemaining)
                .nextMilestoneReward(BigDecimal.valueOf(1000L))
                .joinedAt(user.getCreatedAt())
                .referredUsers(referredDtos)
                .build();
    }

    private FailedTransactionMonitorDto toFailedDto(Transaction tx) {
        return new FailedTransactionMonitorDto(
                tx.getId(),
                tx.getReference(),
                tx.getDescription(),
                tx.getAmount(),
                tx.getType(),
                tx.getPaymentType(),
                tx.getPaymentMethod(),
                tx.getStatus(),
                tx.getProvider(),
                tx.getProviderReference(),
                tx.getTimestamp(),
                tx.getUser() != null ? tx.getUser().getId() : null,
                tx.getUser() != null ? tx.getUser().getEmail() : null,
                retryState(tx),
                refundState(tx)
        );
    }

    private BigDecimal sumByType(List<Transaction> transactions, TransactionType type) {
        return transactions.stream()
                .filter(tx -> tx.getType() == type)
                .map(Transaction::getAmount)
                .reduce(BigDecimal.ZERO, BigDecimal::add);
    }

    private boolean isCustomer(User user) {
        return user.getRoles() != null && user.getRoles().stream().anyMatch(role -> role.getId() == 1);
    }

    private TransactionStatus parseStatus(String status) {
        if (status == null || status.isBlank()) return null;
        try {
            return TransactionStatus.valueOf(status.trim().toUpperCase(Locale.ROOT));
        } catch (IllegalArgumentException ignored) {
            return null;
        }
    }

    private String normalize(String value) {
        return value == null || value.isBlank() ? null : value.trim().toLowerCase(Locale.ROOT);
    }

    private boolean hasSuccessfulBillPayment(User user) {
        return billPaymentRepository.existsByUserIdAndStatus(user.getId(), "SUCCESS");
    }

    private boolean userMatches(Transaction tx, String userFilter) {
        if (tx.getUser() == null) return false;
        String email = normalize(tx.getUser().getEmail());
        return String.valueOf(tx.getUser().getId()).contains(userFilter)
                || (email != null && email.contains(userFilter));
    }

    private LocalDateTime safeDate(Transaction tx) {
        return tx.getTimestamp() != null ? tx.getTimestamp() : tx.getCreatedAt();
    }

    private String retryState(Transaction tx) {
        String metadata = tx.getMetadata();
        if (metadata != null && metadata.toLowerCase(Locale.ROOT).contains("retry")) return "RETRY_RECORDED";
        return tx.getStatus() == TransactionStatus.FAILED ? "NOT_RETRIED" : "N/A";
    }

    private String refundState(Transaction tx) {
        String metadata = tx.getMetadata();
        if (metadata != null && metadata.toLowerCase(Locale.ROOT).contains("refund")) return "REFUND_RECORDED";
        return tx.getType() == TransactionType.DEBIT && tx.getStatus() == TransactionStatus.FAILED ? "REVIEW_REQUIRED" : "N/A";
    }
}
