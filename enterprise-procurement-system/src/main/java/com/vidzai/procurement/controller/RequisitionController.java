package com.vidzai.procurement.controller;

import com.vidzai.procurement.dto.RequisitionRequest;
import com.vidzai.procurement.model.Requisition;
import com.vidzai.procurement.service.RequisitionService;
import jakarta.validation.Valid;
import org.springframework.http.HttpStatus;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.*;
import java.util.List;

/** REST endpoints for purchase requisitions and their approval workflow. */
@RestController
@RequestMapping("/api/requisitions")
public class RequisitionController {

    private final RequisitionService service;

    public RequisitionController(RequisitionService service) { this.service = service; }

    @PostMapping                                   // create a DRAFT (requester = logged-in user)
    @ResponseStatus(HttpStatus.CREATED)
    public Requisition create(@Valid @RequestBody RequisitionRequest request,
                              @AuthenticationPrincipal Long userId) {
        request.setRequesterId(userId);
        return service.create(request);
    }

    @GetMapping("/{id}")
    public Requisition get(@PathVariable Long id) { return service.getById(id); }

    @GetMapping("/mine")                           // my requisitions
    public List<Requisition> mine(@AuthenticationPrincipal Long userId) { return service.listByRequester(userId); }

    @GetMapping("/pending")                        // my approval inbox
    public List<Requisition> pending(@AuthenticationPrincipal Long userId) { return service.pendingFor(userId); }

    @PostMapping("/{id}/submit")
    public Requisition submit(@PathVariable Long id, @AuthenticationPrincipal Long userId) {
        return service.submit(id, userId);
    }

    @PostMapping("/{id}/approve")
    public Requisition approve(@PathVariable Long id, @AuthenticationPrincipal Long userId,
                               @RequestParam(required = false) String comments) {
        return service.approve(id, userId, comments);
    }

    @PostMapping("/{id}/reject")
    public Requisition reject(@PathVariable Long id, @AuthenticationPrincipal Long userId,
                              @RequestParam(required = false) String comments) {
        return service.reject(id, userId, comments);
    }
}
