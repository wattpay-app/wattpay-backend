package com.wattpay.wattpay_backend.service;

import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;

import com.wattpay.wattpay_backend.dto.requests.UserMeterRequest;
import com.wattpay.wattpay_backend.dto.responses.UserMeterDTO;
import com.wattpay.wattpay_backend.model.User;
import com.wattpay.wattpay_backend.model.UserMeter;
import com.wattpay.wattpay_backend.repository.UserMeterRepository;
import com.wattpay.wattpay_backend.repository.UserRepository;

import lombok.RequiredArgsConstructor;

import java.util.List;
import java.util.stream.Collectors;

@Service
@RequiredArgsConstructor
public class UserMeterService {

    private final UserRepository userRepository;
    private final UserMeterRepository userMeterRepository;

        @Transactional
        public UserMeterDTO saveUserMeter(String email, UserMeterRequest request) {
                User user = userRepository.findByEmail(email)
                        .orElseThrow(() -> new RuntimeException("User not found"));

                String meterNumber = normalizeMeterNumber(request.getMeterNumber());

                UserMeter meter = UserMeter.builder()
                        .billerCode(request.getBillerCode())
                        .billerName(request.getBillerName())
                        .itemCode(request.getItemCode())
                        .itemName(request.getItemName())
                        .meterName(request.getMeterName())
                        .meterNumber(meterNumber)
                        .meterAddress(request.getMeterAddress())
                        .meterType(request.getMeterType())
                        .accountNumber(request.getAccountNumber())
                        .customerType(request.getCustomerType())
                        .emailAddress(request.getEmailAddress())
                        .phoneNumber(request.getPhoneNumber())
                        .user(user)
                        .build();

                UserMeter saved = userMeterRepository.save(meter);
                return toDto(saved);
        }

        private String normalizeMeterNumber(String meterNumber) {
                if (meterNumber == null || meterNumber.isBlank()) {
                        throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Meter number is required");
                }

                String normalized = meterNumber.trim();
                if (!normalized.matches("\\d{11,}")) {
                        throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Meter number must be at least 11 digits");
                }

                return normalized;
        }

        public List<UserMeterDTO> getUserMeters(String email) {
                User user = userRepository.findByEmail(email)
                        .orElseThrow(() -> new RuntimeException("User not found"));

                return userMeterRepository.findByUser(user)
                        .stream()
                        .map(this::toDto)
                        .collect(Collectors.toList());
        }

        @Transactional
        public void deleteUserMeter(String email, Long meterId) {
                User user = userRepository.findByEmail(email)
                        .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "User not found"));

                UserMeter meter = userMeterRepository.findByIdAndUser(meterId, user)
                        .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Meter not found"));

                userMeterRepository.delete(meter);
        }

        private UserMeterDTO toDto(UserMeter meter) {
                return UserMeterDTO.builder()
                        .id(meter.getId())
                        .billerCode(meter.getBillerCode())
                        .billerName(meter.getBillerName())
                        .itemCode(meter.getItemCode())
                        .itemName(meter.getItemName())
                        .meterName(meter.getMeterName())
                        .meterNumber(meter.getMeterNumber())
                        .meterAddress(meter.getMeterAddress())
                        .meterType(meter.getMeterType())
                        .build();
        }
}
