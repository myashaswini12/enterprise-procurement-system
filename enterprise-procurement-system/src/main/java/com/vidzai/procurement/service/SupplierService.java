package com.vidzai.procurement.service;

import com.vidzai.procurement.exception.BadRequestException;
import com.vidzai.procurement.exception.ResourceNotFoundException;
import com.vidzai.procurement.model.*;
import com.vidzai.procurement.repository.SupplierRepository;
import com.vidzai.procurement.repository.UserRepository;
import org.springframework.stereotype.Service;
import java.time.LocalDateTime;
import java.util.List;

/** Business logic for supplier registration, validation and monitoring (Module 1). */
@Service
public class SupplierService {

    private final SupplierRepository suppliers;
    private final UserRepository users;
    private final AuditService audit;

    public SupplierService(SupplierRepository suppliers, UserRepository users, AuditService audit) {
        this.suppliers = suppliers;
        this.users = users;
        this.audit = audit;
    }

    /** Register a new supplier. Duplicate email / tax number are rejected. */
    public Supplier register(Supplier supplier) {
        if (suppliers.existsByEmail(supplier.getEmail()))
            throw new BadRequestException("A supplier with this email already exists");
        if (suppliers.existsByTaxNumber(supplier.getTaxNumber()))
            throw new BadRequestException("A supplier with this tax number already exists");

        supplier.setId(null);
        supplier.setStatus(SupplierStatus.PENDING);   // must be approved before use
        supplier.setRating(0.0);
        supplier.setCreatedAt(LocalDateTime.now());
        Supplier saved = suppliers.save(supplier);
        audit.log("SUPPLIER_REGISTERED", "Supplier", saved.getId(), saved.getName());
        return saved;
    }

    public List<Supplier> list(SupplierStatus status, String search) {
        if (search != null && !search.isBlank()) return suppliers.findByNameContainingIgnoreCase(search);
        if (status != null) return suppliers.findByStatus(status);
        return suppliers.findAll();
    }

    public Supplier getById(Long id) {
        return suppliers.findById(id)
                .orElseThrow(() -> new ResourceNotFoundException("Supplier " + id + " not found"));
    }

    /** Update profile details (not status / rating). */
    public Supplier update(Long id, Supplier changes) {
        Supplier s = getById(id);
        s.setName(changes.getName());
        s.setPhone(changes.getPhone());
        s.setAddress(changes.getAddress());
        audit.log("SUPPLIER_UPDATED", "Supplier", s.getId(), s.getName());
        return suppliers.save(s);
    }

    /** Approve or block a supplier. Only an ADMIN or MANAGER may do this. */
    public Supplier changeStatus(Long id, SupplierStatus status, Long userId) {
        User user = users.findById(userId)
                .orElseThrow(() -> new ResourceNotFoundException("User " + userId + " not found"));
        if (user.getRole() != Role.ADMIN && user.getRole() != Role.MANAGER)
            throw new BadRequestException("Only a Manager or Admin can approve or block suppliers");

        Supplier s = getById(id);
        s.setStatus(status);
        audit.log("SUPPLIER_" + status, "Supplier", s.getId(), s.getName());
        return suppliers.save(s);
    }

    /** Performance monitoring: store a rating from 0 to 5. */
    public Supplier rate(Long id, double rating) {
        if (rating < 0 || rating > 5) throw new BadRequestException("Rating must be between 0 and 5");
        Supplier s = getById(id);
        s.setRating(rating);
        audit.log("SUPPLIER_RATED", "Supplier", s.getId(), s.getName() + " rated " + rating);
        return suppliers.save(s);
    }
}
