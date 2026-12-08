package com.vidzai.procurement.controller;

import com.vidzai.procurement.model.Supplier;
import com.vidzai.procurement.model.SupplierStatus;
import com.vidzai.procurement.service.SupplierService;
import jakarta.validation.Valid;
import org.springframework.http.HttpStatus;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.*;
import java.util.List;

/** REST endpoints for suppliers. Controllers stay thin: they just call the service. */
@RestController
@RequestMapping("/api/suppliers")
public class SupplierController {

    private final SupplierService service;

    public SupplierController(SupplierService service) { this.service = service; }

    @GetMapping                       // GET /api/suppliers?status=APPROVED&search=tech
    public List<Supplier> list(@RequestParam(required = false) SupplierStatus status,
                               @RequestParam(required = false) String search) {
        return service.list(status, search);
    }

    @GetMapping("/{id}")
    public Supplier get(@PathVariable Long id) { return service.getById(id); }

    @PostMapping                      // register
    @ResponseStatus(HttpStatus.CREATED)
    public Supplier register(@Valid @RequestBody Supplier supplier) { return service.register(supplier); }

    @PutMapping("/{id}")              // edit profile
    public Supplier update(@PathVariable Long id, @Valid @RequestBody Supplier supplier) {
        return service.update(id, supplier);
    }

    // @AuthenticationPrincipal = id of the logged-in user, taken from the JWT token
    @PutMapping("/{id}/status")       // PUT /api/suppliers/3/status?value=APPROVED
    public Supplier changeStatus(@PathVariable Long id, @RequestParam SupplierStatus value,
                                 @AuthenticationPrincipal Long userId) {
        return service.changeStatus(id, value, userId);
    }

    @PutMapping("/{id}/rating")       // PUT /api/suppliers/3/rating?value=4.5
    public Supplier rate(@PathVariable Long id, @RequestParam double value) {
        return service.rate(id, value);
    }
}
