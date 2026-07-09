package com.wattpay.wattpay_backend.controller.Admin;

import com.wattpay.wattpay_backend.dto.responses.AdminAuditLogDto;
import com.wattpay.wattpay_backend.service.Admin.AdminAuditLogService;
import lombok.RequiredArgsConstructor;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

import java.util.List;

@RestController
@RequestMapping("/api/admin/audit-logs")
@RequiredArgsConstructor
public class AdminAuditLogController {

    private final AdminAuditLogService service;

    @GetMapping
    public ResponseEntity<List<AdminAuditLogDto>> list() {
        return ResponseEntity.ok(service.list());
    }
}
