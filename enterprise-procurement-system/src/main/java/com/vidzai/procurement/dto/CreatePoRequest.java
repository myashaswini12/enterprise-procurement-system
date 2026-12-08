package com.vidzai.procurement.dto;

import jakarta.validation.constraints.NotNull;
import java.time.LocalDate;

/** JSON body of POST /api/purchase-orders */
public class CreatePoRequest {
    @NotNull(message = "Requisition is required")
    private Long requisitionId;
    private Long supplierId;            // optional if the requisition already has a supplier
    private LocalDate expectedDelivery; // optional, default = 14 days from today

    public Long getRequisitionId() { return requisitionId; }
    public void setRequisitionId(Long requisitionId) { this.requisitionId = requisitionId; }
    public Long getSupplierId() { return supplierId; }
    public void setSupplierId(Long supplierId) { this.supplierId = supplierId; }
    public LocalDate getExpectedDelivery() { return expectedDelivery; }
    public void setExpectedDelivery(LocalDate expectedDelivery) { this.expectedDelivery = expectedDelivery; }
}
