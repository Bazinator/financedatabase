package com.expensedatabase.sheets;

import java.io.IOException;
import java.util.Map;
import java.util.UUID;

public interface SheetsClient {
    SheetSnapshot fetchExpenses() throws IOException;

    void writeExpenseIds(Map<Integer, UUID> expenseIdsBySourceRow) throws IOException;
}
