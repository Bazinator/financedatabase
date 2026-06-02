package com.expensedatabase.config;

import java.time.ZoneId;
import org.springframework.boot.context.properties.ConfigurationProperties;

@ConfigurationProperties(prefix = "app")
public class AppProperties {
    private String timeZone = "America/Vancouver";
    private String bearerToken = "";
    private String spreadsheetId = "";
    private String sheetName = "Sheet6";
    private String googleServiceAccountJsonBase64 = "";
    private String reportRecipient = "";
    private String reportFrom = "";

    public ZoneId zoneId() {
        return ZoneId.of(timeZone);
    }

    public String getTimeZone() {
        return timeZone;
    }

    public void setTimeZone(String timeZone) {
        this.timeZone = timeZone;
    }

    public String getBearerToken() {
        return bearerToken;
    }

    public void setBearerToken(String bearerToken) {
        this.bearerToken = bearerToken;
    }

    public String getSpreadsheetId() {
        return spreadsheetId;
    }

    public void setSpreadsheetId(String spreadsheetId) {
        this.spreadsheetId = spreadsheetId;
    }

    public String getSheetName() {
        return sheetName;
    }

    public void setSheetName(String sheetName) {
        this.sheetName = sheetName;
    }

    public String getGoogleServiceAccountJsonBase64() {
        return googleServiceAccountJsonBase64;
    }

    public void setGoogleServiceAccountJsonBase64(String value) {
        this.googleServiceAccountJsonBase64 = value;
    }

    public String getReportRecipient() {
        return reportRecipient;
    }

    public void setReportRecipient(String reportRecipient) {
        this.reportRecipient = reportRecipient;
    }

    public String getReportFrom() {
        return reportFrom;
    }

    public void setReportFrom(String reportFrom) {
        this.reportFrom = reportFrom;
    }
}
