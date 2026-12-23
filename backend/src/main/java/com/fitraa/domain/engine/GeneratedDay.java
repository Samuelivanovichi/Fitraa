package com.fitraa.domain.engine;

import java.util.List;

public record GeneratedDay(
        int dayOfWeek,
        String name,
        boolean restDay,
        String notes,
        int estimatedMinutes,
        List<GeneratedItem> items
) {
    public GeneratedDay {
        items = items == null ? List.of() : List.copyOf(items);
    }
}
