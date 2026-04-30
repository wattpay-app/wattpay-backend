package com.wattpay.wattpay_backend.controller;

import com.wattpay.wattpay_backend.dto.requests.CreateSupportTicketRequest;
import com.wattpay.wattpay_backend.model.SupportTicket;
import com.wattpay.wattpay_backend.model.User;
import com.wattpay.wattpay_backend.repository.SupportTicketRepository;
import com.wattpay.wattpay_backend.repository.UserRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.Authentication;
import org.springframework.web.bind.annotation.*;

import java.util.Map;

@RestController
@RequestMapping("/api/v1/support")
@RequiredArgsConstructor
public class SupportController {

    private final SupportTicketRepository supportTicketRepository;
    private final UserRepository userRepository;

    @PostMapping("/tickets")
    public ResponseEntity<?> createTicket(
            Authentication authentication,
            @RequestBody CreateSupportTicketRequest request
    ) {
        User user = userRepository.findByEmail(authentication.getName())
                .orElseThrow(() -> new RuntimeException("User not found"));

        if (request.getCategory() == null || request.getCategory().isBlank()) {
            throw new IllegalArgumentException("Category is required");
        }

        if (request.getSubject() == null || request.getSubject().trim().length() < 4) {
            throw new IllegalArgumentException("Subject is too short");
        }

        if (request.getDescription() == null || request.getDescription().trim().length() < 10) {
            throw new IllegalArgumentException("Description is too short");
        }

        SupportTicket ticket = SupportTicket.builder()
                .userId(user.getId())
                .fullName(user.getFullName())
                .email(user.getEmail())
                .category(request.getCategory().trim())
                .subject(request.getSubject().trim())
                .description(request.getDescription().trim())
                .status("OPEN")
                .build();

        ticket = supportTicketRepository.save(ticket);

        return ResponseEntity.ok(Map.of(
                "status", "success",
                "message", "Support request submitted successfully",
                "ticketId", ticket.getId()
        ));
    }
}