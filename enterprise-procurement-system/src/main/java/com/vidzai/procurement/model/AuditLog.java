package com.vidzai.procurement.model;

import jakarta.persistence.*;
import java.time.LocalDateTime;

/** One line of the audit trail: WHO did WHAT and WHEN. */
@Entity
@Table(name = "audit_logs")
public class AuditLog {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    private String performedBy;
    private String action;        // e.g. REQUISITION_APPROVED
    private String entityType;    // e.g. Requisition
    private Long entityId;

    @Column(length = 500)
    private String details;

    private LocalDateTime createdAt;

    public AuditLog() { }
    public AuditLog(String performedBy, String action, String entityType, Long entityId, String details) {
        this.performedBy = performedBy;
        this.action = action;
        this.entityType = entityType;
        this.entityId = entityId;
        this.details = details != null && details.length() > 500 ? details.substring(0, 500) : details;
        this.createdAt = LocalDateTime.now();
    }

    public Long getId() { return id; }
    public String getPerformedBy() { return performedBy; }
    public String getAction() { return action; }
    public String getEntityType() { return entityType; }
    public Long getEntityId() { return entityId; }
    public String getDetails() { return details; }
    public LocalDateTime getCreatedAt() { return createdAt; }
}
