package com.wattpay.wattpay_backend.controller;

import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestHeader;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import com.wattpay.wattpay_backend.service.SessionService;

import lombok.RequiredArgsConstructor;

@RestController
@RequestMapping("/api/session")
@RequiredArgsConstructor
public class SessionController {

    private final SessionService sessionService;

    @PostMapping("/heartbeat")
    public ResponseEntity<Void> heartbeat(
            @RequestHeader("X-Session-Id") String sessionId
    ) {
        sessionService.heartbeat(sessionId);
        return ResponseEntity.ok().build();
    }
    

    @PostMapping("/close")
    public ResponseEntity<Void> closeSession(
            @RequestHeader("X-Session-Id") String sessionId
    ) {
        System.out.println("Closing session with ID: " + sessionId);
        sessionService.closeSession(sessionId);
        return ResponseEntity.ok().build();
    }


}
