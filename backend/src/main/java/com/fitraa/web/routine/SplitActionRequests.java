package com.fitraa.web.routine;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotEmpty;
import jakarta.validation.constraints.Size;
import java.util.List;
import java.util.UUID;

public final class SplitActionRequests {

    private SplitActionRequests() {
    }

    public record UpsertDayRequest(
            @NotBlank(message = "Nome do dia é obrigatório.")
            @Size(max = 120, message = "Nome do dia deve ter no máximo 120 caracteres.")
            String name,

            boolean restDay,

            @Size(max = 1000, message = "notes deve ter no máximo 1000 caracteres.")
            String notes
    ) {
    }

    public record ReorderItemsRequest(
            @NotEmpty(message = "itemIds é obrigatório.")
            List<UUID> itemIds
    ) {
    }

    public record DuplicateSplitRequest(
            @Size(max = 120, message = "Nome da cópia deve ter no máximo 120 caracteres.")
            String name
    ) {
    }
}
