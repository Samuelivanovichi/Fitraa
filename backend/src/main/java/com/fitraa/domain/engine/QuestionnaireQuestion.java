package com.fitraa.domain.engine;

import java.util.List;

public record QuestionnaireQuestion(
        String id,
        int order,
        String category,
        String prompt,
        List<QuestionnaireOption> options,
        boolean multiSelect,
        int maxSelections,
        String scientificBasis,
        String exclusiveOptionValue
) {
    public QuestionnaireQuestion {
        options = options == null ? List.of() : List.copyOf(options);
        if (maxSelections < 1) {
            maxSelections = multiSelect ? Math.max(1, options.size()) : 1;
        }
    }

    public QuestionnaireQuestion(
            String id,
            int order,
            String category,
            String prompt,
            List<QuestionnaireOption> options
    ) {
        this(id, order, category, prompt, options, false, 1, null, null);
    }
}
