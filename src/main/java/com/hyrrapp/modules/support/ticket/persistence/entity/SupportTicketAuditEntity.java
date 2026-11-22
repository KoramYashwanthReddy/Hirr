package com.hyrrapp.modules.support.ticket.persistence.entity;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

import java.time.Instant;

@Entity
@Table(name = "support_ticket_audits")
@Getter
@Setter
@NoArgsConstructor
public class SupportTicketAuditEntity {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;
    @Column(name = "audit_id", nullable = false, unique = true, length = 64, updatable = false)
    private String auditId;
    @Column(name = "ticket_id", updatable = false)
    private Long ticketId;
    @Column(name = "public_reference", nullable = false, length = 32, updatable = false)
    private String publicReference;
    @Column(name = "actor_user_id", nullable = false, updatable = false)
    private Long actorUserId;
    @Column(name = "actor_email", nullable = false, length = 128, updatable = false)
    private String actorEmail;
    @Column(nullable = false, length = 32, updatable = false)
    private String action;
    @Column(nullable = false, length = 32, updatable = false)
    private String outcome;
    @Column(columnDefinition = "TEXT", updatable = false)
    private String details;
    @Column(name = "client_ip", length = 64, updatable = false)
    private String clientIp;
    @Column(name = "timestamp", nullable = false, updatable = false)
    private Instant timestamp;
}
