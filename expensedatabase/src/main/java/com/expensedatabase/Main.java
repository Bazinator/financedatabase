package com.expensedatabase;

import java.io.IOException;
import java.util.List;

public class Main {
    public static void main(String[] args) {
        ExcelService excelService = new ExcelService();
        try {
            List<Expenses> expenses = excelService.loadExpenses();
            expenses.forEach(System.out::println);
        } catch (IOException e) {
            System.err.println("Failed to read expense workbook: " + ExcelService.DEFAULT_FILE_PATH);
            System.err.println("Cause: " + e.getMessage());
        } catch (IllegalArgumentException e) {
            System.err.println("Failed to load expenses from workbook: " + ExcelService.DEFAULT_FILE_PATH);
            System.err.println("Validation error: " + e.getMessage());
            System.err.println("Fix the spreadsheet row above and rerun the application.");
        }
    }
}
