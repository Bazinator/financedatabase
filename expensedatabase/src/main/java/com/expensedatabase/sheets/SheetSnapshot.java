package com.expensedatabase.sheets;

import java.util.List;

public record SheetSnapshot(List<List<Object>> values) {
}
