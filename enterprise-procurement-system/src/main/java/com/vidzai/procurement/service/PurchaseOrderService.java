package com.vidzai.procurement.service;

import com.vidzai.procurement.dto.CreatePoRequest;
import com.vidzai.procurement.dto.ReceiveRequest;
import com.vidzai.procurement.exception.BadRequestException;
import com.vidzai.procurement.exception.ResourceNotFoundException;
import com.vidzai.procurement.model.*;
import com.vidzai.procurement.repository.*;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;

/**
 * Purchase order lifecycle (Module 3).
 *
 *  approved requisition --create()--> CREATED --send()--> SENT --receive()--> PARTIALLY_RECEIVED
 *                                                                        \--> COMPLETED
 *  cancel() is allowed only while nothing has been received.
 */
@Service
public class PurchaseOrderService {

    private final PurchaseOrderRepository orders;
    private final RequisitionRepository requisitions;
    private final SupplierRepository suppliers;
    private final UserRepository users;
    private final AuditService audit;
    private final NotificationService notifications;

    public PurchaseOrderService(PurchaseOrderRepository orders, RequisitionRepository requisitions,
                                SupplierRepository suppliers, UserRepository users, AuditService audit, NotificationService notifications) {
        this.orders = orders;
        this.requisitions = requisitions;
        this.suppliers = suppliers;
        this.users = users;
        this.audit = audit;
        this.notifications = notifications;
    }

    // ------------------------------------------------------------- create
    @Transactional
    public PurchaseOrder create(CreatePoRequest req, Long userId) {
        User user = requireOfficer(userId);

        Requisition pr = requisitions.findById(req.getRequisitionId())
                .orElseThrow(() -> new ResourceNotFoundException("Requisition not found"));
        if (pr.getStatus() != RequisitionStatus.APPROVED)
            throw new BadRequestException("Only an APPROVED requisition can become a purchase order");
        if (orders.existsByRequisitionId(pr.getId()))
            throw new BadRequestException("A purchase order already exists for " + pr.getPrNumber());

        // supplier: the one chosen now, otherwise the one already on the requisition
        Supplier supplier = pr.getSupplier();
        if (req.getSupplierId() != null) {
            supplier = suppliers.findById(req.getSupplierId())
                    .orElseThrow(() -> new ResourceNotFoundException("Supplier not found"));
        }
        if (supplier == null) throw new BadRequestException("Choose a supplier for this purchase order");
        if (supplier.getStatus() != SupplierStatus.APPROVED)
            throw new BadRequestException("Supplier is not approved");

        PurchaseOrder po = new PurchaseOrder();
        po.setRequisition(pr);
        po.setSupplier(supplier);
        po.setCreatedBy(user);
        po.setTotalAmount(pr.getTotalAmount());
        po.setCreatedAt(LocalDateTime.now());
        po.setExpectedDelivery(req.getExpectedDelivery() != null
                ? req.getExpectedDelivery() : LocalDate.now().plusDays(14));

        // copy every requisition item into the order
        for (RequisitionItem line : pr.getItems()) {
            PurchaseOrderItem item = new PurchaseOrderItem();
            item.setItemName(line.getItemName());
            item.setQuantity(line.getQuantity());
            item.setUnitPrice(line.getUnitPrice());
            item.setPurchaseOrder(po);
            po.getItems().add(item);
        }

        po = orders.save(po);
        po.setPoNumber(String.format("PO-%05d", po.getId()));
        audit.log("PO_CREATED", "PurchaseOrder", po.getId(), po.getPoNumber() + " from " + pr.getPrNumber());
        return po;
    }

    // --------------------------------------------------------------- send
    @Transactional
    public PurchaseOrder send(Long id, Long userId) {
        requireOfficer(userId);
        PurchaseOrder po = getById(id);
        if (po.getStatus() != PurchaseOrderStatus.CREATED)
            throw new BadRequestException("Only a CREATED order can be sent to the supplier");
        po.setStatus(PurchaseOrderStatus.SENT);
        audit.log("PO_SENT", "PurchaseOrder", po.getId(), po.getPoNumber());
        notifications.orderSent(po);   // email the requester and the supplier
        return po;
    }

    // ------------------------------------------------------------ receive
    @Transactional
    public PurchaseOrder receive(Long id, ReceiveRequest req, Long userId) {
        requireOfficer(userId);
        PurchaseOrder po = getById(id);

        if (po.getStatus() != PurchaseOrderStatus.SENT && po.getStatus() != PurchaseOrderStatus.PARTIALLY_RECEIVED)
            throw new BadRequestException("Goods can only be received for a SENT order");

        PurchaseOrderItem item = po.getItems().stream()
                .filter(i -> i.getId().equals(req.getItemId()))
                .findFirst()
                .orElseThrow(() -> new ResourceNotFoundException("Item not found on this order"));

        if (req.getQuantity() > item.getPendingQuantity())
            throw new BadRequestException("Only " + item.getPendingQuantity() + " of " + item.getItemName() + " still pending");

        item.setReceivedQuantity(item.getReceivedQuantity() + req.getQuantity());

        // if every item is fully received the order is COMPLETED, otherwise PARTIALLY_RECEIVED
        boolean allDone = po.getItems().stream().allMatch(i -> i.getPendingQuantity() == 0);
        po.setStatus(allDone ? PurchaseOrderStatus.COMPLETED : PurchaseOrderStatus.PARTIALLY_RECEIVED);

        audit.log("PO_RECEIVED", "PurchaseOrder", po.getId(),
                po.getPoNumber() + ": " + req.getQuantity() + " x " + item.getItemName());
        if (po.getStatus() == PurchaseOrderStatus.COMPLETED) notifications.orderCompleted(po);
        return po;
    }

    // ------------------------------------------------------------- cancel
    @Transactional
    public PurchaseOrder cancel(Long id, Long userId) {
        requireOfficer(userId);
        PurchaseOrder po = getById(id);
        if (po.getStatus() != PurchaseOrderStatus.CREATED && po.getStatus() != PurchaseOrderStatus.SENT)
            throw new BadRequestException("Only an order with nothing received can be cancelled");
        po.setStatus(PurchaseOrderStatus.CANCELLED);
        audit.log("PO_CANCELLED", "PurchaseOrder", po.getId(), po.getPoNumber());
        return po;
    }

    // ------------------------------------------------------------ queries
    public PurchaseOrder getById(Long id) {
        return orders.findById(id)
                .orElseThrow(() -> new ResourceNotFoundException("Purchase order " + id + " not found"));
    }

    public List<PurchaseOrder> list(PurchaseOrderStatus status) {
        return status == null ? orders.findAllByOrderByIdDesc() : orders.findByStatusOrderByIdDesc(status);
    }

    /** Approved requisitions that do not have a purchase order yet. */
    public List<Requisition> readyForOrder() {
        List<Requisition> ready = new ArrayList<>();
        for (Requisition pr : requisitions.findByStatus(RequisitionStatus.APPROVED)) {
            if (!orders.existsByRequisitionId(pr.getId())) ready.add(pr);
        }
        return ready;
    }

    private User requireOfficer(Long userId) {
        User user = users.findById(userId)
                .orElseThrow(() -> new ResourceNotFoundException("User " + userId + " not found"));
        if (user.getRole() != Role.FINANCE && user.getRole() != Role.ADMIN)
            throw new BadRequestException("Only Finance or Admin can manage purchase orders");
        return user;
    }
}
