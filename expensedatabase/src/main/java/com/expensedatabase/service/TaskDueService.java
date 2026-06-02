package com.expensedatabase.service;

import com.expensedatabase.config.AppProperties;
import java.time.DayOfWeek;
import java.time.Instant;
import java.time.ZonedDateTime;
import org.springframework.stereotype.Service;

@Service
public class TaskDueService {
    private final AppProperties properties;
    private final ExpenseSyncService syncService;

    public TaskDueService(AppProperties properties, ExpenseSyncService syncService) {
        this.properties = properties;
        this.syncService = syncService;
    }

    public boolean nightlySyncDue() {
        ZonedDateTime now = now();
        if (now.getHour() < 2) {
            return false;
        }
        Instant lastSync = syncService.lastSuccessfulSync();
        return lastSync == null || lastSync.atZone(properties.zoneId()).toLocalDate().isBefore(now.toLocalDate());
    }

    public boolean weeklyReportDue() {
        ZonedDateTime now = now();
        return now.getDayOfWeek() == DayOfWeek.SUNDAY && now.getHour() >= 18;
    }

    public ZonedDateTime now() {
        return ZonedDateTime.now(properties.zoneId());
    }
}
