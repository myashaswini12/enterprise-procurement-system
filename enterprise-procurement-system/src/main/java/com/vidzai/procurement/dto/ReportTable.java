package com.vidzai.procurement.dto;

import java.util.List;

/** A report as plain data: a title, column headings, rows of text and a summary line. Excel and PDF both print this. */
public class ReportTable {
    private final String title;
    private final String[] heads;
    private final List<String[]> rows;
    private final String summary;

    public ReportTable(String title, String[] heads, List<String[]> rows, String summary) {
        this.title = title;
        this.heads = heads;
        this.rows = rows;
        this.summary = summary;
    }

    public String getTitle() { return title; }
    public String[] getHeads() { return heads; }
    public List<String[]> getRows() { return rows; }
    public String getSummary() { return summary; }
}
