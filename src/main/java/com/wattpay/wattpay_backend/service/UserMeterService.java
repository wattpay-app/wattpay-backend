package com.wattpay.wattpay_backend.service;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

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

        UserMeter meter = UserMeter.builder()
                .billerCode(request.getBillerCode())
                .billerName(request.getBillerName())
                .itemCode(request.getItemCode())
                .itemName(request.getItemName())
                .meterName(request.getMeterName())
                .meterNumber(request.getMeterNumber())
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

    public List<UserMeterDTO> getUserMeters(String email) {
        User user = userRepository.findByEmail(email)
                .orElseThrow(() -> new RuntimeException("User not found"));

        return userMeterRepository.findByUser(user)
                .stream()
                .map(this::toDto)
                .collect(Collectors.toList());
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
