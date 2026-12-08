package com.vidzai.procurement.controller;

import com.vidzai.procurement.dto.CreatePoRequest;
import com.vidzai.procurement.dto.ReceiveRequest;
import com.vidzai.procurement.model.PurchaseOrder;
import com.vidzai.procurement.model.PurchaseOrderStatus;
import com.vidzai.procurement.model.Requisition;
import com.vidzai.procurement.service.PurchaseOrderService;
import jakarta.validation.Valid;
import org.springframework.http.HttpStatus;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.*;
import java.util.List;

/** REST endpoints for purchase orders (Module 3). */
@RestController
@RequestMapping("/api/purchase-orders")
public class PurchaseOrderController {

    private final PurchaseOrderService service;

    public PurchaseOrderController(PurchaseOrderService service) { this.service = service; }

    @GetMapping                                    // GET /api/purchase-orders?status=SENT
    public List<PurchaseOrder> list(@RequestParam(required = false) PurchaseOrderStatus status) {
        return service.list(status);
    }

    @GetMapping("/ready")                          // approved requisitions that have no PO yet
    public List<Requisition> ready() { return service.readyForOrder(); }

    @GetMapping("/{id}")
    public PurchaseOrder get(@PathVariable Long id) { return service.getById(id); }

    @PostMapping
    @ResponseStatus(HttpStatus.CREATED)
    public PurchaseOrder create(@Valid @RequestBody CreatePoRequest request, @AuthenticationPrincipal Long userId) {
        return service.create(request, userId);
    }

    @PostMapping("/{id}/send")
    public PurchaseOrder send(@PathVariable Long id, @AuthenticationPrincipal Long userId) {
        return service.send(id, userId);
    }

    @PostMapping("/{id}/receive")
    public PurchaseOrder receive(@PathVariable Long id, @Valid @RequestBody ReceiveRequest request,
                                 @AuthenticationPrincipal Long userId) {
        return service.receive(id, request, userId);
    }

    @PostMapping("/{id}/cancel")
    public PurchaseOrder cancel(@PathVariable Long id, @AuthenticationPrincipal Long userId) {
        return service.cancel(id, userId);
    }
}
