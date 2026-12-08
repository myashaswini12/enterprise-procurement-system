package com.vidzai.procurement.service;

import com.vidzai.procurement.model.*;
import com.vidzai.procurement.repository.UserRepository;
import org.springframework.stereotype.Service;

/** Decides WHO gets an email and WHAT it says. EmailService does the actual sending. */
@Service
public class NotificationService {

    private final EmailService email;
    private final UserRepository users;

    public NotificationService(EmailService email, UserRepository users) {
        this.email = email;
        this.users = users;
    }

    /** A requisition is waiting at its current level: tell the people who can approve it. */
    public void approvalNeeded(Requisition pr) {
        ApprovalStep step = pr.getSteps().stream()
                .filter(s -> s.getLevel() == pr.getCurrentLevel())
                .findFirst().orElse(null);
        if (step == null) return;

        for (User approver : users.findByRole(step.getApproverRole())) {
            boolean isRequester = approver.getId().equals(pr.getRequester().getId());
            boolean otherDepartment = approver.getRole() == Role.MANAGER && !sameDepartment(approver, pr);
            if (isRequester || otherDepartment) continue;

            email.send(approver.getEmail(), "Approval needed: " + pr.getPrNumber(),
                    "Hello " + approver.getName() + ",\n\n"
                    + pr.getRequester().getName() + " submitted " + pr.getPrNumber() + " - " + pr.getTitle()
                    + " for Rs. " + pr.getTotalAmount() + ".\n"
                    + "It is waiting for your approval (level " + step.getLevel() + " of " + pr.getSteps().size() + ").\n\n"
                    + "Please sign in to the Procurement System and open the Approvals tab.");
        }
    }

    /** Tell the requester the final decision. */
    public void decision(Requisition pr, boolean approved, String comments, User decidedBy) {
        String result = approved ? "APPROVED" : "REJECTED";
        email.send(pr.getRequester().getEmail(), pr.getPrNumber() + " was " + result.toLowerCase(),
                "Hello " + pr.getRequester().getName() + ",\n\n"
                + "Your requisition " + pr.getPrNumber() + " - " + pr.getTitle() + " was " + result
                + " by " + decidedBy.getName() + " (" + decidedBy.getRole() + ").\n"
                + (comments != null && !comments.isBlank() ? "Comment: " + comments + "\n" : "")
                + (approved ? "\nFinance will now create the purchase order." : ""));
    }

    /** Approved: Finance can now create the purchase order. */
    public void readyForOrder(Requisition pr) {
        for (User finance : users.findByRole(Role.FINANCE)) {
            email.send(finance.getEmail(), "Ready for purchase order: " + pr.getPrNumber(),
                    "Hello " + finance.getName() + ",\n\n"
                    + pr.getPrNumber() + " - " + pr.getTitle() + " (Rs. " + pr.getTotalAmount()
                    + ") is fully approved. Please create the purchase order.");
        }
    }

    /** Order sent: tell the requester AND the supplier. */
    public void orderSent(PurchaseOrder po) {
        User requester = po.getRequisition().getRequester();
        email.send(requester.getEmail(), po.getPoNumber() + " sent to supplier",
                "Hello " + requester.getName() + ",\n\n"
                + "Purchase order " + po.getPoNumber() + " for " + po.getRequisition().getPrNumber()
                + " was sent to " + po.getSupplier().getName() + ".\n"
                + "Expected delivery: " + po.getExpectedDelivery());

        StringBuilder items = new StringBuilder();
        for (PurchaseOrderItem i : po.getItems()) {
            items.append("  - ").append(i.getItemName()).append(" x ").append(i.getQuantity())
                 .append(" @ Rs. ").append(i.getUnitPrice()).append("\n");
        }
        email.send(po.getSupplier().getEmail(), "Purchase order " + po.getPoNumber(),
                "Dear " + po.getSupplier().getName() + ",\n\n"
                + "Please find our purchase order " + po.getPoNumber() + ":\n" + items
                + "Total: Rs. " + po.getTotalAmount() + "\n"
                + "Expected delivery: " + po.getExpectedDelivery() + "\n\nThank you.");
    }

    /** Everything delivered. */
    public void orderCompleted(PurchaseOrder po) {
        User requester = po.getRequisition().getRequester();
        email.send(requester.getEmail(), po.getPoNumber() + " delivered",
                "Hello " + requester.getName() + ",\n\n"
                + "All items of purchase order " + po.getPoNumber() + " have been received.");
    }

    private boolean sameDepartment(User user, Requisition pr) {
        return user.getDepartment() != null && pr.getDepartment() != null
                && user.getDepartment().getId().equals(pr.getDepartment().getId());
    }
}
