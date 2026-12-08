package com.vidzai.procurement.service;

import com.vidzai.procurement.dto.ReportTable;
import com.vidzai.procurement.exception.BadRequestException;
import com.vidzai.procurement.model.*;
import com.vidzai.procurement.repository.*;
import org.springframework.stereotype.Service;
import java.math.BigDecimal;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;

/** Collects the data of each report. Three reports: purchase-orders, requisitions, suppliers. */
@Service
public class ReportDataService {

    private final PurchaseOrderRepository orders;
    private final RequisitionRepository requisitions;
    private final SupplierRepository suppliers;

    public ReportDataService(PurchaseOrderRepository orders, RequisitionRepository requisitions,
                             SupplierRepository suppliers) {
        this.orders = orders;
        this.requisitions = requisitions;
        this.suppliers = suppliers;
    }

    public ReportTable build(String type) {
        return switch (type) {
            case "purchase-orders" -> purchaseOrders();
            case "requisitions" -> requisitionList();
            case "suppliers" -> supplierList();
            default -> throw new BadRequestException("Unknown report: " + type);
        };
    }

    // ---------------------------------------------------------------- purchase orders
    private ReportTable purchaseOrders() {
        List<PurchaseOrder> list = orders.findAllByOrderByIdDesc();
        List<String[]> rows = new ArrayList<>();
        BigDecimal spend = BigDecimal.ZERO;

        for (PurchaseOrder po : list) {
            Requisition pr = po.getRequisition();
            rows.add(new String[]{po.getPoNumber(), pr.getPrNumber(), po.getSupplier().getName(),
                    name(pr.getDepartment() == null ? null : pr.getDepartment().getName()),
                    name(pr.getCategory() == null ? null : pr.getCategory().getName()),
                    po.getStatus().name(), String.valueOf(po.getProgressPercent()),
                    String.valueOf(po.getExpectedDelivery()), po.getTotalAmount().toPlainString()});
            if (po.getStatus() != PurchaseOrderStatus.CANCELLED) spend = spend.add(po.getTotalAmount());
        }
        return new ReportTable("Purchase orders",
                new String[]{"PO number", "Requisition", "Supplier", "Department", "Category",
                        "Status", "Progress %", "Delivery", "Total (INR)"},
                rows, "Orders: " + list.size() + "   |   Total spend (without cancelled): Rs. " + spend);
    }

    // ---------------------------------------------------------------- requisitions
    private ReportTable requisitionList() {
        List<Requisition> list = new ArrayList<>(requisitions.findAll());
        list.sort(Comparator.comparing(Requisition::getId).reversed());

        List<String[]> rows = new ArrayList<>();
        for (Requisition pr : list) {
            rows.add(new String[]{pr.getPrNumber(), pr.getTitle(), pr.getRequester().getName(),
                    name(pr.getDepartment() == null ? null : pr.getDepartment().getName()),
                    name(pr.getCategory() == null ? null : pr.getCategory().getName()),
                    pr.getSupplier() == null ? "-" : pr.getSupplier().getName(),
                    pr.getStatus().name(),
                    pr.getSteps().isEmpty() ? "-" : pr.getCurrentLevel() + " / " + pr.getSteps().size(),
                    pr.getTotalAmount().toPlainString()});
        }
        return new ReportTable("Requisitions",
                new String[]{"PR number", "Title", "Requested by", "Department", "Category",
                        "Supplier", "Status", "Level", "Total (INR)"},
                rows, "Requisitions: " + list.size()
                        + "   |   Approved: " + count(list, RequisitionStatus.APPROVED)
                        + "   |   Pending: " + count(list, RequisitionStatus.PENDING_APPROVAL)
                        + "   |   Rejected: " + count(list, RequisitionStatus.REJECTED));
    }

    // ---------------------------------------------------------------- suppliers
    private ReportTable supplierList() {
        List<PurchaseOrder> allOrders = orders.findAll();
        List<Supplier> list = suppliers.findAll();
        List<String[]> rows = new ArrayList<>();

        for (Supplier s : list) {
            int orderCount = 0, completed = 0;
            BigDecimal spend = BigDecimal.ZERO;
            for (PurchaseOrder po : allOrders) {
                if (!po.getSupplier().getId().equals(s.getId()) || po.getStatus() == PurchaseOrderStatus.CANCELLED) continue;
                orderCount++;
                spend = spend.add(po.getTotalAmount());
                if (po.getStatus() == PurchaseOrderStatus.COMPLETED) completed++;
            }
            rows.add(new String[]{s.getName(), s.getEmail(), s.getTaxNumber(), s.getStatus().name(),
                    String.valueOf(s.getRating()), String.valueOf(orderCount), String.valueOf(completed),
                    spend.toPlainString()});
        }
        long approved = list.stream().filter(s -> s.getStatus() == SupplierStatus.APPROVED).count();
        return new ReportTable("Suppliers",
                new String[]{"Supplier", "Email", "Tax no.", "Status", "Rating", "Orders", "Completed orders", "Spend (INR)"},
                rows, "Suppliers: " + list.size() + "   |   Approved: " + approved);
    }

    private long count(List<Requisition> list, RequisitionStatus status) {
        return list.stream().filter(p -> p.getStatus() == status).count();
    }

    private String name(String value) { return value == null ? "-" : value; }
}
