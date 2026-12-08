package com.vidzai.procurement.model;

import com.fasterxml.jackson.annotation.JsonIgnore;
import jakarta.persistence.*;
import java.time.LocalDateTime;

/** One level in the approval chain of a requisition (level 1, level 2 ...). */
@Entity
@Table(name = "approval_steps")
public class ApprovalStep {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    private int level;   // 1 = first approver, 2 = second ...

    @Enumerated(EnumType.STRING)
    private Role approverRole;   // which role must approve this level

    @Enumerated(EnumType.STRING)
    private StepStatus status = StepStatus.WAITING;

    @ManyToOne
    @JoinColumn(name = "approved_by_id")
    private User actedBy;        // who approved / rejected

    private String comments;
    private LocalDateTime actedAt;

    @JsonIgnore
    @ManyToOne
    @JoinColumn(name = "requisition_id")
    private Requisition requisition;

    public Long getId() { return id; }
    public void setId(Long id) { this.id = id; }
    public int getLevel() { return level; }
    public void setLevel(int level) { this.level = level; }
    public Role getApproverRole() { return approverRole; }
    public void setApproverRole(Role approverRole) { this.approverRole = approverRole; }
    public StepStatus getStatus() { return status; }
    public void setStatus(StepStatus status) { this.status = status; }
    public User getActedBy() { return actedBy; }
    public void setActedBy(User actedBy) { this.actedBy = actedBy; }
    public String getComments() { return comments; }
    public void setComments(String comments) { this.comments = comments; }
    public LocalDateTime getActedAt() { return actedAt; }
    public void setActedAt(LocalDateTime actedAt) { this.actedAt = actedAt; }
    public Requisition getRequisition() { return requisition; }
    public void setRequisition(Requisition requisition) { this.requisition = requisition; }
}
