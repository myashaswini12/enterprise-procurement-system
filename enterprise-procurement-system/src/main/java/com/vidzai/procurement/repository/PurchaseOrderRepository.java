package com.vidzai.procurement.repository;

import com.vidzai.procurement.model.PurchaseOrder;
import com.vidzai.procurement.model.PurchaseOrderStatus;
import org.springframework.data.jpa.repository.JpaRepository;
import java.util.List;

public interface PurchaseOrderRepository extends JpaRepository<PurchaseOrder, Long> {
    boolean existsByRequisitionId(Long requisitionId);
    List<PurchaseOrder> findByStatusOrderByIdDesc(PurchaseOrderStatus status);
    List<PurchaseOrder> findAllByOrderByIdDesc();
}
