package com.fitraa.domain.engine;

import java.util.List;

public record QuestionnaireQuestion(
        String id,
        int order,
        String category,
        String prompt,
        List<QuestionnaireOption> options
) {
    public QuestionnaireQuestion {
        options = options == null ? List.of() : List.copyOf(options);
    }
}
