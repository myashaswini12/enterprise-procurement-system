package com.vidzai.procurement.service;

import com.vidzai.procurement.dto.ReportTable;
import org.apache.poi.ss.usermodel.*;
import org.apache.poi.xssf.usermodel.XSSFWorkbook;
import org.springframework.stereotype.Service;
import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.util.List;

/** Turns any ReportTable into an Excel (.xlsx) file with Apache POI. */
@Service
public class ExcelReportService {

    public byte[] build(ReportTable table) throws IOException {
        try (XSSFWorkbook workbook = new XSSFWorkbook(); ByteArrayOutputStream out = new ByteArrayOutputStream()) {
            // bold style for the heading row
            CellStyle bold = workbook.createCellStyle();
            Font font = workbook.createFont();
            font.setBold(true);
            bold.setFont(font);

            Sheet sheet = workbook.createSheet(table.getTitle());
            String[] heads = table.getHeads();

            Row header = sheet.createRow(0);
            for (int i = 0; i < heads.length; i++) {
                Cell cell = header.createCell(i);
                cell.setCellValue(heads[i]);
                cell.setCellStyle(bold);
            }

            int rowNo = 1;
            List<String[]> rows = table.getRows();
            for (String[] values : rows) {
                Row row = sheet.createRow(rowNo++);
                for (int c = 0; c < values.length; c++) {
                    Cell cell = row.createCell(c);
                    if (isNumberColumn(heads[c])) cell.setCellValue(Double.parseDouble(values[c]));   // real numbers, so Excel can add them up
                    else cell.setCellValue(values[c]);
                }
            }

            Row summary = sheet.createRow(rowNo + 1);
            Cell cell = summary.createCell(0);
            cell.setCellValue(table.getSummary());
            cell.setCellStyle(bold);

            for (int i = 0; i < heads.length; i++) sheet.autoSizeColumn(i);
            workbook.write(out);
            return out.toByteArray();
        }
    }

    private boolean isNumberColumn(String head) {
        return head.contains("INR") || head.equals("Progress %") || head.equals("Rating")
                || head.equals("Orders") || head.equals("Completed orders");
    }
}
