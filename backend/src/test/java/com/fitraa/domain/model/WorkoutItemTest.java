package com.fitraa.domain.model;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import com.fitraa.domain.exception.BusinessRuleException;
import java.math.BigDecimal;
import java.time.Instant;
import java.util.UUID;
import org.junit.jupiter.api.Test;

class WorkoutItemTest {

    private static final UUID SPLIT_DAY_ID = UUID.randomUUID();
    private static final UUID EXERCISE_ID = UUID.randomUUID();
    private static final Instant NOW = Instant.parse("2026-01-15T10:00:00Z");

    @Test
    void shouldAcceptValidConfigurationsForAllSevenSetModes() {
        WorkoutItem standard = WorkoutItem.createNew(
                SPLIT_DAY_ID, EXERCISE_ID, 0, SetMode.STANDARD,
                4, "8-12", null, 90, null, null, new BigDecimal("80.00"), "Controle excêntrico", NOW
        );
        assertThat(standard.getSetMode()).isEqualTo(SetMode.STANDARD);
        assertThat(standard.getSetsCount()).isEqualTo(4);
        assertThat(standard.getTargetWeight()).isEqualByComparingTo("80.00");

        WorkoutItem cluster = WorkoutItem.createNew(
                SPLIT_DAY_ID, EXERCISE_ID, 1, SetMode.CLUSTER,
                3, "3x3", null, 180, 20, 3, new BigDecimal("100.00"), "Cluster pesado", NOW
        );
        assertThat(cluster.getSetMode()).isEqualTo(SetMode.CLUSTER);
        assertThat(cluster.getClustersPerSet()).isEqualTo(3);
        assertThat(cluster.getIntraRestSeconds()).isEqualTo(20);

        WorkoutItem restPause = WorkoutItem.createNew(
                SPLIT_DAY_ID, EXERCISE_ID, 2, SetMode.REST_PAUSE,
                3, "10+4+4", null, 120, 15, null, new BigDecimal("60.00"), "Falha técnica", NOW
        );
        assertThat(restPause.getSetMode()).isEqualTo(SetMode.REST_PAUSE);
        assertThat(restPause.getIntraRestSeconds()).isEqualTo(15);

        WorkoutItem dropset = WorkoutItem.createNew(
                SPLIT_DAY_ID, EXERCISE_ID, 3, SetMode.DROPSET,
                3, "10+10+10", null, 90, null, null, new BigDecimal("45.00"), "Reduzir 20% a cada drop", NOW
        );
        assertThat(dropset.getSetMode()).isEqualTo(SetMode.DROPSET);

        WorkoutItem emom = WorkoutItem.createNew(
                SPLIT_DAY_ID, EXERCISE_ID, 4, SetMode.EMOM,
                10, "5", 60, 0, null, null, new BigDecimal("50.00"), "A cada minuto", NOW
        );
        assertThat(emom.getSetMode()).isEqualTo(SetMode.EMOM);
        assertThat(emom.getWorkSeconds()).isEqualTo(60);

        WorkoutItem amrap = WorkoutItem.createNew(
                SPLIT_DAY_ID, EXERCISE_ID, 5, SetMode.AMRAP,
                2, "AMRAP", 120, 120, null, null, null, "Máximo de repetições limpas", NOW
        );
        assertThat(amrap.getSetMode()).isEqualTo(SetMode.AMRAP);
        assertThat(amrap.getWorkSeconds()).isEqualTo(120);

        WorkoutItem custom = WorkoutItem.createNew(
                SPLIT_DAY_ID, EXERCISE_ID, 6, SetMode.CUSTOM,
                5, "5-5-5", 45, 75, 10, 2, new BigDecimal("32.50"), "Protocolo customizado", NOW
        );
        assertThat(custom.getSetMode()).isEqualTo(SetMode.CUSTOM);
    }

    @Test
    void shouldRejectInvalidClusterConfigurations() {
        // Missing clustersPerSet
        assertThatThrownBy(() -> WorkoutItem.createNew(
                SPLIT_DAY_ID, EXERCISE_ID, 0, SetMode.CLUSTER,
                3, "3x3", null, 150, 20, null, null, null, NOW
        ))
                .isInstanceOf(BusinessRuleException.class)
                .hasMessageContaining("clustersPerSet");

        // clustersPerSet below minimum (1 < 2)
        assertThatThrownBy(() -> WorkoutItem.createNew(
                SPLIT_DAY_ID, EXERCISE_ID, 0, SetMode.CLUSTER,
                3, "3x3", null, 150, 20, 1, null, null, NOW
        ))
                .isInstanceOf(BusinessRuleException.class)
                .hasMessageContaining("clustersPerSet");

        // clustersPerSet above maximum (11 > 10)
        assertThatThrownBy(() -> WorkoutItem.createNew(
                SPLIT_DAY_ID, EXERCISE_ID, 0, SetMode.CLUSTER,
                3, "3x3", null, 150, 20, 11, null, null, NOW
        ))
                .isInstanceOf(BusinessRuleException.class)
                .hasMessageContaining("clustersPerSet");

        // Missing intraRestSeconds
        assertThatThrownBy(() -> WorkoutItem.createNew(
                SPLIT_DAY_ID, EXERCISE_ID, 0, SetMode.CLUSTER,
                3, "3x3", null, 150, null, 4, null, null, NOW
        ))
                .isInstanceOf(BusinessRuleException.class)
                .hasMessageContaining("intraRestSeconds");
    }

    @Test
    void shouldRejectInvalidRestPauseConfigurations() {
        // Missing intraRestSeconds
        assertThatThrownBy(() -> WorkoutItem.createNew(
                SPLIT_DAY_ID, EXERCISE_ID, 0, SetMode.REST_PAUSE,
                3, "10+4+4", null, 120, null, null, null, null, NOW
        ))
                .isInstanceOf(BusinessRuleException.class)
                .hasMessageContaining("intraRestSeconds");

        // intraRestSeconds out of bounds (< 5s)
        assertThatThrownBy(() -> WorkoutItem.createNew(
                SPLIT_DAY_ID, EXERCISE_ID, 0, SetMode.REST_PAUSE,
                3, "10+4+4", null, 120, 4, null, null, null, NOW
        ))
                .isInstanceOf(BusinessRuleException.class)
                .hasMessageContaining("intraRestSeconds");

        // intraRestSeconds out of bounds (> 300s)
        assertThatThrownBy(() -> WorkoutItem.createNew(
                SPLIT_DAY_ID, EXERCISE_ID, 0, SetMode.REST_PAUSE,
                3, "10+4+4", null, 120, 301, null, null, null, NOW
        ))
                .isInstanceOf(BusinessRuleException.class)
                .hasMessageContaining("intraRestSeconds");
    }

    @Test
    void shouldRejectInvalidEmomAndAmrapConfigurations() {
        // EMOM missing workSeconds
        assertThatThrownBy(() -> WorkoutItem.createNew(
                SPLIT_DAY_ID, EXERCISE_ID, 0, SetMode.EMOM,
                10, "5", null, 0, null, null, null, null, NOW
        ))
                .isInstanceOf(BusinessRuleException.class)
                .hasMessageContaining("EMOM")
                .hasMessageContaining("workSeconds");

        // AMRAP missing workSeconds
        assertThatThrownBy(() -> WorkoutItem.createNew(
                SPLIT_DAY_ID, EXERCISE_ID, 0, SetMode.AMRAP,
                2, "AMRAP", null, 60, null, null, null, null, NOW
        ))
                .isInstanceOf(BusinessRuleException.class)
                .hasMessageContaining("AMRAP")
                .hasMessageContaining("workSeconds");

        // workSeconds out of bounds (< 5s or > 3600s)
        assertThatThrownBy(() -> WorkoutItem.createNew(
                SPLIT_DAY_ID, EXERCISE_ID, 0, SetMode.EMOM,
                10, "5", 4, 0, null, null, null, null, NOW
        ))
                .isInstanceOf(BusinessRuleException.class)
                .hasMessageContaining("workSeconds");

        assertThatThrownBy(() -> WorkoutItem.createNew(
                SPLIT_DAY_ID, EXERCISE_ID, 0, SetMode.AMRAP,
                1, "AMRAP", 3601, 0, null, null, null, null, NOW
        ))
                .isInstanceOf(BusinessRuleException.class)
                .hasMessageContaining("workSeconds");
    }

    @Test
    void shouldEnforceSetModeAndFieldInvariantsOnUpdate() {
        WorkoutItem item = WorkoutItem.createNew(
                SPLIT_DAY_ID, EXERCISE_ID, 0, SetMode.STANDARD,
                3, "10", null, 90, null, null, new BigDecimal("50.00"), null, NOW
        );

        Instant later = NOW.plusSeconds(60);

        // Updating to CLUSTER without clustersPerSet fails and preserves previous state
        assertThatThrownBy(() -> item.updateConfiguration(
                EXERCISE_ID, SetMode.CLUSTER, 4, "4x3", null, 150, 20, null, new BigDecimal("70.00"), null, later
        )).isInstanceOf(BusinessRuleException.class);
        assertThat(item.getSetMode()).isEqualTo(SetMode.STANDARD);
        assertThat(item.getSetsCount()).isEqualTo(3);

        // Updating to valid EMOM succeeds
        item.updateConfiguration(
                EXERCISE_ID, SetMode.EMOM, 8, "6", 60, 0, null, null, new BigDecimal("60.00"), "EMOM 8min", later
        );
        assertThat(item.getSetMode()).isEqualTo(SetMode.EMOM);
        assertThat(item.getWorkSeconds()).isEqualTo(60);
        assertThat(item.getUpdatedAt()).isEqualTo(later);

        // Negative weight / blank reps / invalid setsCount / negative orderIndex
        assertThatThrownBy(() -> WorkoutItem.createNew(
                SPLIT_DAY_ID, EXERCISE_ID, 0, SetMode.STANDARD,
                3, "10", null, 90, null, null, new BigDecimal("-1.00"), null, NOW
        )).isInstanceOf(BusinessRuleException.class);

        assertThatThrownBy(() -> WorkoutItem.createNew(
                SPLIT_DAY_ID, EXERCISE_ID, 0, SetMode.STANDARD,
                3, "   ", null, 90, null, null, null, null, NOW
        )).isInstanceOf(BusinessRuleException.class);

        assertThatThrownBy(() -> WorkoutItem.createNew(
                SPLIT_DAY_ID, EXERCISE_ID, 0, SetMode.STANDARD,
                0, "10", null, 90, null, null, null, null, NOW
        )).isInstanceOf(BusinessRuleException.class);

        assertThatThrownBy(() -> item.updateOrderIndex(-1, later))
                .isInstanceOf(BusinessRuleException.class);
    }
}
