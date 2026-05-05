package com.wattpay.wattpay_backend.repository;

import com.wattpay.wattpay_backend.model.User;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.time.LocalDateTime;
import java.util.List;
import java.util.Optional;

public interface UserRepository extends JpaRepository<User, Long> {
    Optional<User> findByEmail(String email);
    boolean existsByEmail(String email);
    Optional<User> findByFwCustomerId(String customerId);

    @Query("""
        SELECT u, w
        FROM User u
        JOIN u.roles r
        LEFT JOIN Wallet w ON w.userId = u.id
        WHERE r.id = 1
    """)
    List<Object[]> findAllCustomersWithWallet();
    // List<User> findAllCustomers();

    long countBy();

    @Query("""
        SELECT DATE(u.createdAt), COUNT(u)
        FROM User u
        WHERE u.createdAt >= :from
        GROUP BY DATE(u.createdAt)
        ORDER BY DATE(u.createdAt)
    """)
    List<Object[]> countUsersByDay(@Param("from") LocalDateTime from);

    @Query("""
        SELECT MONTH(u.createdAt), COUNT(u)
        FROM User u
        WHERE YEAR(u.createdAt) = :year
        GROUP BY MONTH(u.createdAt)
        ORDER BY MONTH(u.createdAt)
    """)
    List<Object[]> countUsersByMonth(@Param("year") int year);

    Optional<User> findByReferralCode(String referralCode);

    boolean existsByReferralCode(String referralCode);

    Long countByReferredBy(User referredBy);
    
    List<User> findByReferredBy(User referredBy);

    Optional<User> findByEmailIgnoreCase(String email);
}
