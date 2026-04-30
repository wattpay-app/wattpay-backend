package com.wattpay.wattpay_backend.repository;

import org.springframework.data.jpa.repository.JpaRepository;
import com.wattpay.wattpay_backend.model.SupportTicket;

public interface SupportTicketRepository extends JpaRepository<SupportTicket, Long> {
}