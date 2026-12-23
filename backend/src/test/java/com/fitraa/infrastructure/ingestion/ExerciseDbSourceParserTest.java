package com.fitraa.infrastructure.ingestion;

import static org.assertj.core.api.Assertions.assertThat;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.fitraa.application.exercise.ingestion.ExerciseDbRecord;
import java.nio.file.Path;
import java.util.List;
import org.junit.jupiter.api.Test;

class ExerciseDbSourceParserTest {

    private final ExerciseDbSourceParser parser = new ExerciseDbSourceParser(new ObjectMapper());

    @Test
    void shouldParseModernExerciseDbEnvelopeFormat() throws Exception {
        String json = """
                {
                  "success": true,
                  "metadata": { "totalExercises": 1 },
                  "data": [
                    {
                      "exerciseId": "EIeI8Vf",
                      "name": "barbell bench press",
                      "gifUrl": "https://static.exercisedb.dev/media/EIeI8Vf.gif",
                      "targetMuscles": ["pectorals"],
                      "bodyParts": ["chest"],
                      "equipments": ["barbell"],
                      "secondaryMuscles": ["triceps", "deltoids"],
                      "instructions": ["Step:1 Lie on a bench.", "Step:2 Press the bar."]
                    }
                  ]
                }
                """;

        List<ExerciseDbRecord> records = parser.readFromJsonString(json);
        assertThat(records).hasSize(1);
        ExerciseDbRecord rec = records.get(0);
        assertThat(rec.externalId()).isEqualTo("EIeI8Vf");
        assertThat(rec.nameEn()).isEqualTo("barbell bench press");
        assertThat(rec.bodyPart()).isEqualTo("chest");
        assertThat(rec.targetMuscle()).isEqualTo("pectorals");
        assertThat(rec.equipment()).isEqualTo("barbell");
        assertThat(rec.secondaryMuscles()).containsExactly("triceps", "deltoids");
        assertThat(rec.sourceMediaUrl()).isEqualTo("https://static.exercisedb.dev/media/EIeI8Vf.gif");
    }

    @Test
    void shouldParseLegacyExerciseDbSingularFormat() throws Exception {
        String json = """
                [
                  {
                    "id": "0001",
                    "name": "3/4 sit-up",
                    "bodyPart": "waist",
                    "target": "abs",
                    "equipment": "body weight",
                    "secondaryMuscles": ["hip flexors"],
                    "instructions": ["Lie flat on your back."],
                    "imageUrl": "https://example.com/0001.gif"
                  }
                ]
                """;

        List<ExerciseDbRecord> records = parser.readFromJsonString(json);
        assertThat(records).hasSize(1);
        ExerciseDbRecord rec = records.get(0);
        assertThat(rec.externalId()).isEqualTo("0001");
        assertThat(rec.bodyPart()).isEqualTo("waist");
        assertThat(rec.targetMuscle()).isEqualTo("abs");
        assertThat(rec.equipment()).isEqualTo("body weight");
        assertThat(rec.sourceMediaUrl()).isEqualTo("https://example.com/0001.gif");
    }

    @Test
    void shouldParseBundledExerciseDbCatalogFile() throws Exception {
        Path catalogPath = Path.of("data/exercisedb-v1-catalog.json");
        List<ExerciseDbRecord> records = parser.readFromFile(catalogPath);

        assertThat(records).hasSize(1324);
        assertThat(records).allSatisfy(record -> {
            assertThat(record.externalId()).isNotBlank();
            assertThat(record.nameEn()).isNotBlank();
            assertThat(record.bodyPart()).isNotBlank();
            assertThat(record.targetMuscle()).isNotBlank();
            assertThat(record.equipment()).isNotBlank();
            assertThat(record.instructionsEn()).isNotEmpty();
        });
    }
}
