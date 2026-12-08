package com.vidzai.procurement.service;

import com.vidzai.procurement.dto.RequisitionRequest;
import com.vidzai.procurement.exception.BadRequestException;
import com.vidzai.procurement.exception.ResourceNotFoundException;
import com.vidzai.procurement.model.*;
import com.vidzai.procurement.repository.*;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;

/**
 * The WORKFLOW ENGINE (Module 2).
 *
 *  1. create()   -> requisition is saved as DRAFT
 *  2. submit()   -> approval chain is built from the amount, status = PENDING_APPROVAL
 *  3. approve()  -> current level approved; move to next level, or finish as APPROVED
 *     reject()   -> whole requisition becomes REJECTED
 */
@Service
public class RequisitionService {

    private final RequisitionRepository requisitions;
    private final UserRepository users;
    private final CategoryRepository categories;
    private final SupplierRepository suppliers;
    private final AuditService audit;
    private final NotificationService notifications;

    // values come from application.properties -> approval rules are configurable
    @Value("${procurement.approval.finance-threshold}")
    private BigDecimal financeThreshold;
    @Value("${procurement.approval.admin-threshold}")
    private BigDecimal adminThreshold;

    public RequisitionService(RequisitionRepository requisitions, UserRepository users,
                              CategoryRepository categories, SupplierRepository suppliers,
                              AuditService audit, NotificationService notifications) {
        this.requisitions = requisitions;
        this.users = users;
        this.categories = categories;
        this.suppliers = suppliers;
        this.audit = audit;
        this.notifications = notifications;
    }

    // ---------------------------------------------------------------- create
    @Transactional
    public Requisition create(RequisitionRequest req) {
        User requester = findUser(req.getRequesterId());
        Category category = categories.findById(req.getCategoryId())
                .orElseThrow(() -> new ResourceNotFoundException("Category not found"));

        Requisition pr = new Requisition();
        pr.setTitle(req.getTitle());
        pr.setDescription(req.getDescription());
        pr.setRequester(requester);
        pr.setDepartment(requester.getDepartment());   // department comes from the requester
        pr.setCategory(category);
        pr.setCreatedAt(LocalDateTime.now());
        pr.setStatus(RequisitionStatus.DRAFT);

        // an optional supplier must be an APPROVED one
        if (req.getSupplierId() != null) {
            Supplier supplier = suppliers.findById(req.getSupplierId())
                    .orElseThrow(() -> new ResourceNotFoundException("Supplier not found"));
            if (supplier.getStatus() != SupplierStatus.APPROVED)
                throw new BadRequestException("Supplier is not approved yet");
            pr.setSupplier(supplier);
        }

        // add the item lines and calculate the total
        BigDecimal total = BigDecimal.ZERO;
        for (RequisitionRequest.ItemRequest line : req.getItems()) {
            RequisitionItem item = new RequisitionItem();
            item.setItemName(line.getItemName());
            item.setQuantity(line.getQuantity());
            item.setUnitPrice(line.getUnitPrice());
            item.setRequisition(pr);
            pr.getItems().add(item);
            total = total.add(item.getLineTotal());
        }
        pr.setTotalAmount(total);

        pr = requisitions.save(pr);                              // now the id exists
        pr.setPrNumber(String.format("PR-%05d", pr.getId()));    // PR-00001, PR-00002 ...
        audit.log("REQUISITION_CREATED", "Requisition", pr.getId(), pr.getPrNumber() + " - " + pr.getTitle());
        return pr;
    }

    // ---------------------------------------------------------------- submit
    @Transactional
    public Requisition submit(Long id, Long userId) {
        Requisition pr = getById(id);

        if (!pr.getRequester().getId().equals(userId))
            throw new BadRequestException("Only the requester can submit this requisition");
        if (pr.getStatus() != RequisitionStatus.DRAFT)
            throw new BadRequestException("Only a DRAFT requisition can be submitted");

        // build approval chain: one ApprovalStep per required role
        int level = 1;
        for (Role role : buildApprovalChain(pr.getTotalAmount())) {
            ApprovalStep step = new ApprovalStep();
            step.setLevel(level++);
            step.setApproverRole(role);
            step.setRequisition(pr);
            pr.getSteps().add(step);
        }
        pr.setCurrentLevel(1);
        pr.setStatus(RequisitionStatus.PENDING_APPROVAL);
        audit.log("REQUISITION_SUBMITTED", "Requisition", pr.getId(), pr.getPrNumber());
        notifications.approvalNeeded(pr);   // email the level 1 approvers
        return pr;   // @Transactional saves the changes automatically
    }

    /** The rule: bigger amount = more approvers. Limits are set in application.properties. */
    private List<Role> buildApprovalChain(BigDecimal total) {
        List<Role> chain = new ArrayList<>();
        chain.add(Role.MANAGER);
        if (total.compareTo(financeThreshold) > 0) chain.add(Role.FINANCE);
        if (total.compareTo(adminThreshold) > 0) chain.add(Role.ADMIN);
        return chain;
    }

    // ------------------------------------------------------- approve / reject
    @Transactional
    public Requisition approve(Long id, Long userId, String comments) {
        return decide(id, userId, true, comments);
    }

    @Transactional
    public Requisition reject(Long id, Long userId, String comments) {
        return decide(id, userId, false, comments);
    }

    private Requisition decide(Long id, Long userId, boolean approved, String comments) {
        Requisition pr = getById(id);
        User approver = findUser(userId);

        if (pr.getStatus() != RequisitionStatus.PENDING_APPROVAL)
            throw new BadRequestException("This requisition is not waiting for approval");

        ApprovalStep step = currentStep(pr);
        String problem = whyCannotAct(pr, step, approver);
        if (problem != null) throw new BadRequestException(problem);

        // record the decision on this level
        step.setActedBy(approver);
        step.setComments(comments);
        step.setActedAt(LocalDateTime.now());

        if (!approved) {
            step.setStatus(StepStatus.REJECTED);
            pr.setStatus(RequisitionStatus.REJECTED);
        } else {
            step.setStatus(StepStatus.APPROVED);
            boolean lastLevel = step.getLevel() == pr.getSteps().size();
            if (lastLevel) pr.setStatus(RequisitionStatus.APPROVED);
            else pr.setCurrentLevel(pr.getCurrentLevel() + 1);   // route to the next approver
        }
        audit.log(approved ? "REQUISITION_APPROVED" : "REQUISITION_REJECTED", "Requisition", pr.getId(),
                pr.getPrNumber() + " level " + step.getLevel() + " -> " + pr.getStatus());

        // email alerts
        if (!approved) {
            notifications.decision(pr, false, comments, approver);
        } else if (pr.getStatus() == RequisitionStatus.APPROVED) {
            notifications.decision(pr, true, comments, approver);
            notifications.readyForOrder(pr);
        } else {
            notifications.approvalNeeded(pr);   // next level's approvers
        }
        return pr;
    }

    /** Returns a message explaining why this user cannot act, or null if they can. */
    private String whyCannotAct(Requisition pr, ApprovalStep step, User user) {
        if (user.getRole() != step.getApproverRole())
            return "This level needs a " + step.getApproverRole() + " to approve";
        if (user.getId().equals(pr.getRequester().getId()))
            return "You cannot approve your own requisition";
        if (user.getRole() == Role.MANAGER && !sameDepartment(user, pr))
            return "A manager can only approve requisitions of their own department";
        return null;
    }

    private boolean sameDepartment(User user, Requisition pr) {
        return user.getDepartment() != null && pr.getDepartment() != null
                && user.getDepartment().getId().equals(pr.getDepartment().getId());
    }

    private ApprovalStep currentStep(Requisition pr) {
        return pr.getSteps().stream()
                .filter(s -> s.getLevel() == pr.getCurrentLevel())
                .findFirst()
                .orElseThrow(() -> new BadRequestException("No active approval level"));
    }

    // --------------------------------------------------------------- queries
    public Requisition getById(Long id) {
        return requisitions.findById(id)
                .orElseThrow(() -> new ResourceNotFoundException("Requisition " + id + " not found"));
    }

    public List<Requisition> listByRequester(Long userId) {
        return requisitions.findByRequesterIdOrderByIdDesc(userId);
    }

    /** Requisitions that are waiting for THIS user's approval right now (the "inbox"). */
    public List<Requisition> pendingFor(Long userId) {
        User user = findUser(userId);
        List<Requisition> inbox = new ArrayList<>();
        for (Requisition pr : requisitions.findByStatus(RequisitionStatus.PENDING_APPROVAL)) {
            if (whyCannotAct(pr, currentStep(pr), user) == null) inbox.add(pr);
        }
        return inbox;
    }

    private User findUser(Long id) {
        return users.findById(id).orElseThrow(() -> new ResourceNotFoundException("User " + id + " not found"));
    }
}
