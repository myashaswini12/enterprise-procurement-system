package com.vidzai.procurement.controller;

import com.vidzai.procurement.service.DashboardService;
import org.springframework.web.bind.annotation.*;
import java.util.Map;

/** GET /api/dashboard -> all numbers for the dashboard screen. */
@RestController
@RequestMapping("/api/dashboard")
public class DashboardController {

    private final DashboardService service;

    public DashboardController(DashboardService service) { this.service = service; }

    @GetMapping
    public Map<String, Object> summary() { return service.summary(); }
}
