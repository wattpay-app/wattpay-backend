package com.wattpay.wattpay_backend.repository;

import com.wattpay.wattpay_backend.dto.Enums.TransactionStatus;
import com.wattpay.wattpay_backend.model.Transaction;
import com.wattpay.wattpay_backend.model.User;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.Collection;
import java.util.List;
import java.util.Optional;

import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;

public interface TransactionRepository extends JpaRepository<Transaction, Long> {

    List<Transaction> findByUserOrderByCreatedAtDesc(User user);

    Optional<Transaction> findByReference(String reference);

    Optional<Transaction> findByProviderReference(String txRef);

    Optional<Transaction> findByProviderReferenceAndUser(String providerReference, User user);

    List<Transaction> findByUserAndStatusNotOrderByCreatedAtDesc(User user, TransactionStatus status);

    boolean existsByProviderReference(String providerReference);

    @Query("""
        SELECT t
        FROM Transaction t
        WHERE t.user = :user
        AND t.paymentType = 'PAYOUT'
        AND t.status IN :statuses
        ORDER BY t.createdAt DESC
    """)
    List<Transaction> findRecentPayouts(
        @Param("user") User user,
        @Param("statuses") Collection<TransactionStatus> statuses,
        Pageable pageable
    );

    boolean existsByProviderAndProviderReferenceAndStatus(
        String provider,
        String providerReference,
        TransactionStatus status
    );

    @Query("""
        SELECT COALESCE(SUM(t.amount + COALESCE(t.serviceFee, 0)), 0)
        FROM Transaction t
        WHERE t.user = :user
        AND t.type = 'DEBIT'
        AND t.status = 'SUCCESS'
        AND t.createdAt >= :start
        AND t.createdAt < :end
    """)
    BigDecimal sumSuccessfulDebitAmountBetween(
        @Param("user") User user,
        @Param("start") LocalDateTime start,
        @Param("end") LocalDateTime end
    );

    Page<Transaction> findByUserAndStatusNot(
            User user,
            TransactionStatus status,
            Pageable pageable
    );

    List<Transaction> findByUserAndStatusNotAndCreatedAtBetweenOrderByCreatedAtDesc(
        User user,
        TransactionStatus status,
        LocalDateTime startDate,
        LocalDateTime endDate
    );

    long countBy();

    long countByStatus(TransactionStatus status);

    @Query("""
        SELECT DATE(t.createdAt), COUNT(t)
        FROM Transaction t
        WHERE t.createdAt >= :from
        GROUP BY DATE(t.createdAt)
        ORDER BY DATE(t.createdAt)
    """)
    List<Object[]> countTransactionsByDay(@Param("from") LocalDateTime from);

    @Query("""
        SELECT MONTH(t.createdAt), COUNT(t)
        FROM Transaction t
        WHERE YEAR(t.createdAt) = :year
        GROUP BY MONTH(t.createdAt)
        ORDER BY MONTH(t.createdAt)
    """)
    List<Object[]> countTransactionsByMonth(@Param("year") int year);

    @Query("""
        SELECT DATE(t.createdAt), t.paymentType, COUNT(t)
        FROM Transaction t
        WHERE t.createdAt >= :from
        GROUP BY DATE(t.createdAt), t.paymentType
    """)
    List<Object[]> countByDayAndPaymentType(
            @Param("from") LocalDateTime from
    );

    @Query("""
        SELECT
            EXTRACT(MONTH FROM t.createdAt),
            t.type,
            COUNT(t)
        FROM Transaction t
        WHERE t.createdAt BETWEEN :from AND :to
        GROUP BY EXTRACT(MONTH FROM t.createdAt), t.type
        ORDER BY EXTRACT(MONTH FROM t.createdAt)
    """)
    List<Object[]> countQuarterlyInflowOutflow(
            @Param("from") LocalDateTime from,
            @Param("to") LocalDateTime to
    );


    @Query("""
        select
        extract(month from t.createdAt) as month,
        t.type,
        count(t.id),
        sum(t.amount)
        from Transaction t
        where t.createdAt between :from and :to
        group by extract(month from t.createdAt), t.type
        order by extract(month from t.createdAt)
    """)
    List<Object[]> aggregateQuarterlyFlow(
        @Param("from") LocalDateTime from,
        @Param("to") LocalDateTime to
    );

    @Query("""
        SELECT COALESCE(SUM(t.amount), 0)
        FROM Transaction t
        WHERE t.user = :user
        AND t.type = 'CREDIT'
        AND t.status != 'CANCELLED'
    """)
    BigDecimal getTotalInflow(@Param("user") User user);

    @Query("""
        SELECT COALESCE(SUM(t.amount), 0)
        FROM Transaction t
        WHERE t.user = :user
        AND t.type = 'DEBIT'
        AND t.status != 'CANCELLED'
    """)
    BigDecimal getTotalOutflow(@Param("user") User user);

    boolean existsByReference(String reference);
}
