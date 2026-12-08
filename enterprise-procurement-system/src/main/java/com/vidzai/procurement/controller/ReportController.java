package com.vidzai.procurement.controller;

import com.vidzai.procurement.dto.ReportTable;
import com.vidzai.procurement.service.AuditService;
import com.vidzai.procurement.service.ExcelReportService;
import com.vidzai.procurement.service.PdfReportService;
import com.vidzai.procurement.service.ReportDataService;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

/**
 * Downloadable reports.  type = purchase-orders | requisitions | suppliers
 *   GET /api/reports/purchase-orders/excel
 *   GET /api/reports/suppliers/pdf
 */
@RestController
@RequestMapping("/api/reports")
public class ReportController {

    private final ReportDataService data;
    private final ExcelReportService excel;
    private final PdfReportService pdf;
    private final AuditService audit;

    public ReportController(ReportDataService data, ExcelReportService excel, PdfReportService pdf, AuditService audit) {
        this.data = data;
        this.excel = excel;
        this.pdf = pdf;
        this.audit = audit;
    }

    @GetMapping("/{type}/excel")
    public ResponseEntity<byte[]> excelReport(@PathVariable String type) throws Exception {
        ReportTable table = data.build(type);          // also rejects unknown report names
        audit.log("REPORT_DOWNLOADED", "Report", null, type + ".xlsx");
        return file(excel.build(table), type + ".xlsx",
                MediaType.parseMediaType("application/vnd.openxmlformats-officedocument.spreadsheetml.sheet"));
    }

    @GetMapping("/{type}/pdf")
    public ResponseEntity<byte[]> pdfReport(@PathVariable String type) throws Exception {
        ReportTable table = data.build(type);
        audit.log("REPORT_DOWNLOADED", "Report", null, type + ".pdf");
        return file(pdf.build(table), type + ".pdf", MediaType.APPLICATION_PDF);
    }

    private ResponseEntity<byte[]> file(byte[] bytes, String name, MediaType type) {
        return ResponseEntity.ok()
                .header(HttpHeaders.CONTENT_DISPOSITION, "attachment; filename=\"" + name + "\"")
                .contentType(type)
                .body(bytes);
    }
}
