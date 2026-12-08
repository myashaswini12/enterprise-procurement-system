package com.vidzai.procurement.repository;

import com.vidzai.procurement.model.*;
import org.springframework.data.jpa.repository.JpaRepository;
import java.util.*;

/** Spring Data writes the SQL for us: save(), findById(), findAll(), delete() are built in. */
public interface SupplierRepository extends JpaRepository<Supplier, Long> {
    boolean existsByEmail(String email);
    boolean existsByTaxNumber(String taxNumber);
    List<Supplier> findByStatus(SupplierStatus status);
    List<Supplier> findByNameContainingIgnoreCase(String name);
}
