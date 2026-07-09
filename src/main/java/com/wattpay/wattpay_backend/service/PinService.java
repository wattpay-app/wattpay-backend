package com.wattpay.wattpay_backend.service;

import org.springframework.security.crypto.bcrypt.BCryptPasswordEncoder;
import org.springframework.stereotype.Service;

import com.wattpay.wattpay_backend.model.User;
import com.wattpay.wattpay_backend.repository.UserRepository;

@Service
public class PinService {

    private final UserRepository userRepository;
    private final BCryptPasswordEncoder passwordEncoder;

    public PinService(UserRepository userRepository,
                      BCryptPasswordEncoder passwordEncoder) {
        this.userRepository = userRepository;
        this.passwordEncoder = passwordEncoder;
    }

    public boolean validatePin(String email, String pin) {

        User user = userRepository.findByEmail(email)
                .orElseThrow(() -> new RuntimeException("User not found"));

        return passwordEncoder.matches(pin, user.getTransactionPin());
    }

    /// --------------------------------
    /// SET PIN (FIRST TIME)
    /// --------------------------------
    public void setPin(String userEmail, String pin) {

        // 1️⃣ Validate PIN is not null, not empty, and exactly 4 digits
        if (pin == null || pin.trim().isEmpty() || pin.length() != 4 || !pin.matches("\\d{4}")) {
            throw new RuntimeException("PIN must be a 4-digit number and cannot be empty");
        }

        // 2️⃣ Fetch user
        User user = userRepository.findByEmail(userEmail)
                .orElseThrow(() -> new RuntimeException("User not found"));

        // 3️⃣ Check if PIN already exists
        if (user.getTransactionPin() != null && !user.getTransactionPin().isEmpty()) {
            throw new RuntimeException("PIN already set. Use update PIN.");
        }

        // 4️⃣ Hash and save PIN
        String hashedPin = passwordEncoder.encode(pin);
        user.setTransactionPin(hashedPin);

        userRepository.save(user);
    }

    /// --------------------------------
    /// UPDATE PIN
    /// --------------------------------
    public void updatePin(String userEmail, String currentPin, String newPin) {

        if (newPin == null || newPin.length() != 4) {
            throw new RuntimeException("New PIN must be 4 digits");
        }

        User user = userRepository.findByEmail(userEmail)
                .orElseThrow(() -> new RuntimeException("User not found"));

        if (!passwordEncoder.matches(currentPin, user.getTransactionPin())) {
            throw new RuntimeException("Current PIN is incorrect");
        }

        String hashedPin = passwordEncoder.encode(newPin);

        user.setTransactionPin(hashedPin);

        userRepository.save(user);
    }
}