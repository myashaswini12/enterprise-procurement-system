package com.vidzai.procurement.service;

import com.lowagie.text.Document;
import com.lowagie.text.Font;
import com.lowagie.text.FontFactory;
import com.lowagie.text.PageSize;
import com.lowagie.text.Paragraph;
import com.lowagie.text.Phrase;
import com.lowagie.text.pdf.PdfPCell;
import com.lowagie.text.pdf.PdfPTable;
import com.lowagie.text.pdf.PdfWriter;
import com.vidzai.procurement.dto.ReportTable;
import org.springframework.stereotype.Service;
import java.awt.Color;
import java.io.ByteArrayOutputStream;
import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;

/** Turns any ReportTable into a PDF with OpenPDF. */
@Service
public class PdfReportService {

    public byte[] build(ReportTable report) throws Exception {
        ByteArrayOutputStream out = new ByteArrayOutputStream();
        Document document = new Document(PageSize.A4.rotate());   // landscape
        PdfWriter.getInstance(document, out);
        document.open();

        Font title = FontFactory.getFont(FontFactory.HELVETICA_BOLD, 16);
        Font headFont = FontFactory.getFont(FontFactory.HELVETICA_BOLD, 8);
        Font cellFont = FontFactory.getFont(FontFactory.HELVETICA, 8);

        document.add(new Paragraph(report.getTitle() + " report", title));
        document.add(new Paragraph("Generated on "
                + LocalDateTime.now().format(DateTimeFormatter.ofPattern("dd MMM yyyy HH:mm"))));
        document.add(new Paragraph(report.getSummary()));
        document.add(new Paragraph(" "));

        PdfPTable table = new PdfPTable(report.getHeads().length);
        table.setWidthPercentage(100);
        for (String h : report.getHeads()) {
            PdfPCell cell = new PdfPCell(new Phrase(h, headFont));
            cell.setBackgroundColor(Color.LIGHT_GRAY);
            cell.setPadding(5);
            table.addCell(cell);
        }
        for (String[] row : report.getRows()) {
            for (String value : row) {
                PdfPCell cell = new PdfPCell(new Phrase(value, cellFont));
                cell.setPadding(4);
                table.addCell(cell);
            }
        }
        document.add(table);
        document.close();
        return out.toByteArray();
    }
}
