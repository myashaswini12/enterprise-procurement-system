package com.vidzai.procurement.service;

import com.vidzai.procurement.model.*;
import com.vidzai.procurement.repository.*;
import org.springframework.stereotype.Service;
import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.YearMonth;
import java.util.*;
import java.util.function.Function;

/** Calculates every number shown on the dashboard (Module 4: analytics). */
@Service
public class DashboardService {

    private final RequisitionRepository requisitions;
    private final PurchaseOrderRepository orders;
    private final SupplierRepository suppliers;

    public DashboardService(RequisitionRepository requisitions, PurchaseOrderRepository orders,
                            SupplierRepository suppliers) {
        this.requisitions = requisitions;
        this.orders = orders;
        this.suppliers = suppliers;
    }

    public Map<String, Object> summary() {
        List<Requisition> allPrs = requisitions.findAll();
        List<PurchaseOrder> allPos = orders.findAll();

        // cancelled orders do not count as spend
        List<PurchaseOrder> active = new ArrayList<>();
        for (PurchaseOrder po : allPos) {
            if (po.getStatus() != PurchaseOrderStatus.CANCELLED) active.add(po);
        }

        BigDecimal totalSpend = BigDecimal.ZERO;
        for (PurchaseOrder po : active) totalSpend = totalSpend.add(po.getTotalAmount());
        BigDecimal average = active.isEmpty() ? BigDecimal.ZERO
                : totalSpend.divide(BigDecimal.valueOf(active.size()), 2, RoundingMode.HALF_UP);

        Map<String, BigDecimal> byDepartment = spendBy(active, po ->
                po.getRequisition().getDepartment() != null ? po.getRequisition().getDepartment().getName() : "Unknown");
        Map<String, BigDecimal> byCategory = spendBy(active, po ->
                po.getRequisition().getCategory() != null ? po.getRequisition().getCategory().getName() : "Unknown");
        Map<String, BigDecimal> byMonth = spendBy(active, po -> YearMonth.from(po.getCreatedAt()).toString());

        List<Map<String, Object>> supplierPerformance = supplierPerformance(allPos);

        Map<String, Object> result = new LinkedHashMap<>();
        result.put("requisitionCounts", countRequisitions(allPrs));
        result.put("orderCounts", countOrders(allPos));
        result.put("totalSpend", totalSpend);
        result.put("averageOrderValue", average);
        result.put("spendByDepartment", byDepartment);
        result.put("spendByCategory", byCategory);
        result.put("spendByMonth", byMonth);
        result.put("supplierPerformance", supplierPerformance);
        result.put("insights", insights(allPrs, active, totalSpend, supplierPerformance));
        return result;
    }

    // ---- small helpers, each does one simple thing ----

    private Map<String, Long> countRequisitions(List<Requisition> list) {
        Map<String, Long> counts = new LinkedHashMap<>();
        for (RequisitionStatus s : RequisitionStatus.values()) {
            long n = list.stream().filter(p -> p.getStatus() == s).count();
            counts.put(s.name(), n);
        }
        return counts;
    }

    private Map<String, Long> countOrders(List<PurchaseOrder> list) {
        Map<String, Long> counts = new LinkedHashMap<>();
        for (PurchaseOrderStatus s : PurchaseOrderStatus.values()) {
            long n = list.stream().filter(p -> p.getStatus() == s).count();
            counts.put(s.name(), n);
        }
        return counts;
    }

    /** Adds up PO totals grouped by a key (department, category or month). TreeMap keeps keys sorted. */
    private Map<String, BigDecimal> spendBy(List<PurchaseOrder> list, Function<PurchaseOrder, String> keyOf) {
        Map<String, BigDecimal> result = new TreeMap<>();
        for (PurchaseOrder po : list) result.merge(keyOf.apply(po), po.getTotalAmount(), BigDecimal::add);
        return result;
    }

    private List<Map<String, Object>> supplierPerformance(List<PurchaseOrder> allPos) {
        List<Map<String, Object>> rows = new ArrayList<>();
        for (Supplier s : suppliers.findByStatus(SupplierStatus.APPROVED)) {
            int orderCount = 0, completed = 0;
            BigDecimal spend = BigDecimal.ZERO;
            for (PurchaseOrder po : allPos) {
                if (!po.getSupplier().getId().equals(s.getId()) || po.getStatus() == PurchaseOrderStatus.CANCELLED) continue;
                orderCount++;
                spend = spend.add(po.getTotalAmount());
                if (po.getStatus() == PurchaseOrderStatus.COMPLETED) completed++;
            }
            Map<String, Object> row = new LinkedHashMap<>();
            row.put("supplier", s.getName());
            row.put("rating", s.getRating());
            row.put("orders", orderCount);
            row.put("completed", completed);
            row.put("spend", spend);
            rows.add(row);
        }
        return rows;
    }

    /** Simple rules that point out cost-saving or risk opportunities. */
    private List<String> insights(List<Requisition> allPrs, List<PurchaseOrder> active, BigDecimal totalSpend,
                                  List<Map<String, Object>> supplierRows) {
        List<String> tips = new ArrayList<>();

        // 1. too much money with one supplier
        if (totalSpend.signum() > 0) {
            for (Map<String, Object> row : supplierRows) {
                BigDecimal spend = (BigDecimal) row.get("spend");
                int share = spend.multiply(BigDecimal.valueOf(100)).divide(totalSpend, 0, RoundingMode.HALF_UP).intValue();
                if (share >= 60 && active.size() >= 2)
                    tips.add(row.get("supplier") + " receives " + share + "% of all spend. Consider a second supplier to reduce risk and negotiate better prices.");
            }
        }
        // 2. many rejections
        long rejected = allPrs.stream().filter(p -> p.getStatus() == RequisitionStatus.REJECTED).count();
        if (allPrs.size() >= 3 && rejected * 100 / allPrs.size() >= 30)
            tips.add("Over 30% of requisitions are rejected. Share the budget rules with requesters to save approval time.");
        // 3. approved but not ordered
        long waiting = allPrs.stream().filter(p -> p.getStatus() == RequisitionStatus.APPROVED).count() - active.size();
        if (waiting > 0)
            tips.add(waiting + " approved requisition(s) are still waiting for a purchase order.");
        // 4. low-rated suppliers that are still used
        for (Map<String, Object> row : supplierRows) {
            double rating = (Double) row.get("rating");
            if ((int) row.get("orders") > 0 && rating > 0 && rating < 3)
                tips.add(row.get("supplier") + " has a low rating (" + rating + "). Review this supplier.");
        }
        if (tips.isEmpty()) tips.add("No issues found. Spending looks balanced.");
        return tips;
    }
}
