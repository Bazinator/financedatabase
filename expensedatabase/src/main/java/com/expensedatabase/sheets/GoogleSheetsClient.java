package com.expensedatabase.sheets;

import com.expensedatabase.config.AppProperties;
import com.google.api.client.googleapis.javanet.GoogleNetHttpTransport;
import com.google.api.client.json.gson.GsonFactory;
import com.google.api.services.sheets.v4.Sheets;
import com.google.api.services.sheets.v4.SheetsScopes;
import com.google.api.services.sheets.v4.model.BatchUpdateValuesRequest;
import com.google.api.services.sheets.v4.model.ValueRange;
import com.google.auth.http.HttpCredentialsAdapter;
import com.google.auth.oauth2.GoogleCredentials;
import java.io.ByteArrayInputStream;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.security.GeneralSecurityException;
import java.util.ArrayList;
import java.util.Base64;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import org.springframework.stereotype.Component;

@Component
public class GoogleSheetsClient implements SheetsClient {
    private final AppProperties properties;
    private volatile Sheets sheets;

    public GoogleSheetsClient(AppProperties properties) {
        this.properties = properties;
    }

    @Override
    public SheetSnapshot fetchExpenses() throws IOException {
        validateSpreadsheetId();
        String range = properties.getSheetName() + "!A1:G";
        List<List<Object>> values = sheets().spreadsheets().values()
                .get(properties.getSpreadsheetId(), range)
                .execute()
                .getValues();
        return new SheetSnapshot(values == null ? List.of() : values);
    }

    @Override
    public void writeExpenseIds(Map<Integer, UUID> expenseIdsBySourceRow) throws IOException {
        validateSpreadsheetId();
        List<ValueRange> updates = new ArrayList<>();
        updates.add(new ValueRange()
                .setRange(properties.getSheetName() + "!G1")
                .setValues(List.of(List.of("Expense ID"))));
        expenseIdsBySourceRow.forEach((sourceRow, expenseId) -> updates.add(new ValueRange()
                .setRange(properties.getSheetName() + "!G" + sourceRow)
                .setValues(List.of(List.of(expenseId.toString())))));
        sheets().spreadsheets().values()
                .batchUpdate(properties.getSpreadsheetId(), new BatchUpdateValuesRequest()
                        .setValueInputOption("RAW")
                        .setData(updates))
                .execute();
    }

    private Sheets sheets() throws IOException {
        if (sheets == null) {
            synchronized (this) {
                if (sheets == null) {
                    try {
                        sheets = new Sheets.Builder(
                                GoogleNetHttpTransport.newTrustedTransport(),
                                GsonFactory.getDefaultInstance(),
                                new HttpCredentialsAdapter(credentials()))
                                .setApplicationName("expense-reporting")
                                .build();
                    } catch (GeneralSecurityException ex) {
                        throw new IOException("Unable to initialize Google Sheets transport", ex);
                    }
                }
            }
        }
        return sheets;
    }

    private GoogleCredentials credentials() throws IOException {
        GoogleCredentials credentials;
        if (properties.getGoogleServiceAccountJsonBase64() != null
                && !properties.getGoogleServiceAccountJsonBase64().isBlank()) {
            byte[] decoded = Base64.getDecoder().decode(properties.getGoogleServiceAccountJsonBase64());
            credentials = GoogleCredentials.fromStream(new ByteArrayInputStream(decoded));
        } else {
            credentials = GoogleCredentials.getApplicationDefault();
        }
        return credentials.createScoped(List.of(SheetsScopes.SPREADSHEETS));
    }

    private void validateSpreadsheetId() {
        if (properties.getSpreadsheetId() == null || properties.getSpreadsheetId().isBlank()) {
            throw new IllegalStateException("GOOGLE_SPREADSHEET_ID is required for synchronization");
        }
    }
}
