package com.hireconnect.analytics.dto;

import lombok.Data;
import org.springframework.format.annotation.DateTimeFormat;

import java.time.LocalDate;
import java.time.LocalDateTime;

@Data
public class AnalyticsFilterRequest {

    @DateTimeFormat(iso = DateTimeFormat.ISO.DATE)
    private LocalDate from;

    @DateTimeFormat(iso = DateTimeFormat.ISO.DATE)
    private LocalDate to;

    public void validate() {
        if (from != null && to != null && from.isAfter(to)) {
            throw new IllegalArgumentException("from must be on or before to");
        }
    }

    public boolean includes(LocalDateTime value) {
        if (value == null) {
            return false;
        }

        LocalDateTime fromDateTime = from == null ? null : from.atStartOfDay();
        LocalDateTime toDateTime = to == null ? null : to.atTime(23, 59, 59, 999_999_999);

        if (fromDateTime != null && value.isBefore(fromDateTime)) {
            return false;
        }

        return toDateTime == null || !value.isAfter(toDateTime);
    }
}
