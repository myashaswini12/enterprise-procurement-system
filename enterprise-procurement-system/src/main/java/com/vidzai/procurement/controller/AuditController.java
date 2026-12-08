package com.vidzai.procurement.controller;

import com.vidzai.procurement.model.AuditLog;
import com.vidzai.procurement.service.AuditService;
import org.springframework.web.bind.annotation.*;
import java.util.List;

/** GET /api/audit-logs -> latest 200 audit entries (Admin only, see SecurityConfig). */
@RestController
@RequestMapping("/api/audit-logs")
public class AuditController {

    private final AuditService service;

    public AuditController(AuditService service) { this.service = service; }

    @GetMapping
    public List<AuditLog> latest() { return service.latest(); }
}
