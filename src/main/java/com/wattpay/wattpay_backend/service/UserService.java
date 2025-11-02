package com.wattpay.wattpay_backend.service;

import com.wattpay.wattpay_backend.dto.requests.UserProfileUpdateRequest;
import com.wattpay.wattpay_backend.dto.responses.TransactionDTO;
import com.wattpay.wattpay_backend.dto.responses.UserProfileDTO;
import com.wattpay.wattpay_backend.model.Transaction;
import com.wattpay.wattpay_backend.model.TransactionType;
import com.wattpay.wattpay_backend.model.User;
import com.wattpay.wattpay_backend.repository.TransactionRepository;
import com.wattpay.wattpay_backend.repository.UserRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.security.core.userdetails.UsernameNotFoundException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.util.List;
import java.util.stream.Collectors;

@Service
@RequiredArgsConstructor
public class UserService {

    private final UserRepository userRepository;
    private final TransactionRepository transactionRepository;

    public User getUserByEmail(String email) {
        return userRepository.findByEmail(email)
                .orElseThrow(() -> new UsernameNotFoundException("User not found with email: " + email));
    }

    // ✅ Convert to DTO
    public UserProfileDTO getUserProfileDTO(String email) {
        User user = getUserByEmail(email);
        return UserProfileDTO.builder()
                .fullName(user.getFullName())
                .email(user.getEmail())
                .phone(user.getPhone())
                .profileImageUrl(user.getProfileImageUrl())
                .walletBalance(user.getWalletBalance())
                .transactions(
                        user.getTransactions() == null ? null :
                        user.getTransactions().stream()
                                .map(this::toTransactionDTO)
                                .collect(Collectors.toList())
                )
                .build();
    }

    private TransactionDTO toTransactionDTO(Transaction tx) {
        return TransactionDTO.builder()
                .reference(tx.getReference())
                .description(tx.getDescription())
                .amount(tx.getAmount())
                .type(tx.getType().name())
                .timestamp(tx.getTimestamp())
                .build();
    }


    @Transactional
    public User updateUserProfile(String email, UserProfileUpdateRequest request) {
        User user = getUserByEmail(email);

        if (request.getName() != null && !request.getName().isEmpty()) {
            user.setFullName(request.getName());
        }

        if (request.getPhone() != null && !request.getPhone().isEmpty()) {
            user.setPhone(request.getPhone());
        }

        return userRepository.save(user);
    }

    // 💳 Get user's transaction history
    public List<Transaction> getUserTransactions(String email) {
        User user = getUserByEmail(email);
        return transactionRepository.findByUserOrderByCreatedAtDesc(user);
    }

    // 💰 Add or deduct wallet balance
    @Transactional
    public User updateWalletBalance(String email, BigDecimal amount, String typeStr, String description) {
        User user = getUserByEmail(email);

        // parse transaction type safely
        TransactionType txType;
        try {
            txType = TransactionType.valueOf(typeStr.trim().toUpperCase());
        } catch (IllegalArgumentException ex) {
            throw new IllegalArgumentException("Invalid transaction type. Expected CREDIT or DEBIT");
        }

        // apply balance change
        if (txType == TransactionType.CREDIT) {
            user.setWalletBalance(user.getWalletBalance().add(amount));
        } else if (txType == TransactionType.DEBIT) {
            if (user.getWalletBalance().compareTo(amount) < 0) {
                throw new IllegalArgumentException("Insufficient balance");
            }
            user.setWalletBalance(user.getWalletBalance().subtract(amount));
        }

        // persist updated user
        final User savedUser = userRepository.save(user);

        // create and save transaction record
        Transaction tx = Transaction.builder()
                .user(savedUser)
                .amount(amount)
                .type(txType)              // << pass enum here, not a String
                .description(description)
                .reference("TXN-" + System.currentTimeMillis())
                .build();

        transactionRepository.save(tx);

        return savedUser;
    }

}
