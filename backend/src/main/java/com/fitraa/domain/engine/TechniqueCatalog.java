package com.fitraa.domain.engine;

import com.fitraa.domain.model.AppLanguage;
import com.fitraa.domain.model.ExerciseTypeCategory;
import com.fitraa.domain.model.FitnessLevel;
import com.fitraa.domain.model.SetMode;
import com.fitraa.domain.model.TechniqueCategory;
import com.fitraa.domain.model.TimeEfficiency;
import com.fitraa.domain.model.TrainingTechnique;
import java.util.EnumMap;
import java.util.List;
import java.util.Map;
import java.util.Set;

public final class TechniqueCatalog {

    private static final Set<ExerciseTypeCategory> ALL_TYPES = Set.of(
            ExerciseTypeCategory.COMPOUND,
            ExerciseTypeCategory.ISOLATION,
            ExerciseTypeCategory.MACHINE
    );
    private static final Set<ExerciseTypeCategory> COMPOUND_AND_MACHINE = Set.of(
            ExerciseTypeCategory.COMPOUND,
            ExerciseTypeCategory.MACHINE
    );
    private static final Set<ExerciseTypeCategory> ISOLATION_AND_MACHINE = Set.of(
            ExerciseTypeCategory.ISOLATION,
            ExerciseTypeCategory.MACHINE
    );

    private static final Map<AppLanguage, List<SetTechniqueProfile>> ALL_BY_LANG;
    private static final Map<AppLanguage, Map<TrainingTechnique, SetTechniqueProfile>> CODE_BY_LANG;

    static {
        EnumMap<AppLanguage, List<SetTechniqueProfile>> allMap = new EnumMap<>(AppLanguage.class);
        EnumMap<AppLanguage, Map<TrainingTechnique, SetTechniqueProfile>> codeMap = new EnumMap<>(AppLanguage.class);

        for (AppLanguage lang : AppLanguage.values()) {
            List<SetTechniqueProfile> profiles = buildProfiles(lang);
            allMap.put(lang, profiles);
            EnumMap<TrainingTechnique, SetTechniqueProfile> inner = new EnumMap<>(TrainingTechnique.class);
            for (SetTechniqueProfile p : profiles) {
                inner.put(p.code(), p);
            }
            codeMap.put(lang, Map.copyOf(inner));
        }

        ALL_BY_LANG = Map.copyOf(allMap);
        CODE_BY_LANG = Map.copyOf(codeMap);
    }

    private TechniqueCatalog() {
    }

    public static List<SetTechniqueProfile> getAll() {
        return getAll(AppLanguage.PT_BR);
    }

    public static List<SetTechniqueProfile> getAll(AppLanguage language) {
        AppLanguage resolved = language != null ? language : AppLanguage.PT_BR;
        return ALL_BY_LANG.get(resolved);
    }

    public static SetTechniqueProfile get(TrainingTechnique technique) {
        return get(technique, AppLanguage.PT_BR);
    }

    public static SetTechniqueProfile get(TrainingTechnique technique, AppLanguage language) {
        AppLanguage resolved = language != null ? language : AppLanguage.PT_BR;
        SetTechniqueProfile profile = CODE_BY_LANG.get(resolved).get(technique);
        if (profile == null) {
            throw new IllegalArgumentException("Unknown TrainingTechnique: " + technique);
        }
        return profile;
    }

    private static List<SetTechniqueProfile> buildProfiles(AppLanguage l) {
        return List.of(
                // 1. BASE_PROGRESSION (6)
                new SetTechniqueProfile(
                        TrainingTechnique.STRAIGHT_SETS,
                        tr(l, "Séries Retas (Straight Sets)", "Straight Sets", "Series Rectas (Straight Sets)"),
                        TechniqueCategory.BASE_PROGRESSION,
                        tr(l,
                                "Execute todas as séries com a mesma carga e faixa-alvo de repetições, respeitando o descanso completo entre séries.",
                                "Perform all working sets with the same load and target rep range, taking full planned rest between sets.",
                                "Ejecuta todas las series con la misma carga y rango de repeticiones, respetando el descanso completo entre series."),
                        tr(l,
                                "Construir base sólida de força, técnica consistente e progressão de carga previsível com fadiga controlada.",
                                "Build a strong strength base, clean motor patterns, and predictable progressive overload with controlled fatigue.",
                                "Construir una base sólida de fuerza, técnica consistente y progresión de carga predecible con fatiga controlada."),
                        FitnessLevel.BEGINNER, 2, TimeEfficiency.MEDIUM, ALL_TYPES, SetMode.STANDARD,
                        3, "8-12", 90, null, null, null, "2-0-1-0"
                ),
                new SetTechniqueProfile(
                        TrainingTechnique.ASCENDING_PYRAMID,
                        tr(l, "Pirâmide Crescente", "Ascending Pyramid", "Pirámide Ascendente"),
                        TechniqueCategory.BASE_PROGRESSION,
                        tr(l,
                                "Aumente a carga progressivamente a cada série enquanto reduz as repetições (ex.: 12, 10, 8, 6).",
                                "Progressively increase load each set while decreasing target repetitions (e.g., 12, 10, 8, 6).",
                                "Aumenta la carga progresivamente en cada serie mientras reduces las repeticiones (ej.: 12, 10, 8, 6)."),
                        tr(l,
                                "Potenciar aquecimento específico e adaptação neural até cargas elevadas com segurança articular.",
                                "Enhance specific joint warm-up and neural ramp-up toward heavy top loads safely.",
                                "Potenciar el calentamiento específico y la adaptación neural hasta cargas elevadas con seguridad articular."),
                        FitnessLevel.INTERMEDIATE, 3, TimeEfficiency.MEDIUM, ALL_TYPES, SetMode.STANDARD,
                        4, "12-10-8-6", 120, null, null, null, "2-0-1-0"
                ),
                new SetTechniqueProfile(
                        TrainingTechnique.REVERSE_PYRAMID,
                        tr(l, "Pirâmide Decrescente (RPT)", "Reverse Pyramid (RPT)", "Pirámide Inversa (RPT)"),
                        TechniqueCategory.BASE_PROGRESSION,
                        tr(l,
                                "Após aquecimento específico, realize a série mais pesada primeiro e reduza 10% a carga nas séries seguintes adicionando repetições.",
                                "After specific warm-up, perform your heaviest top set first, then reduce load ~10% on subsequent back-off sets while adding reps.",
                                "Tras el calentamiento específico, realiza la serie más pesada primero y reduce un 10% la carga en las siguientes sumando repeticiones."),
                        tr(l,
                                "Maximizar recrutamento de unidades motoras de alto limiar no início do exercício sem fadiga prévia.",
                                "Maximize high-threshold motor-unit recruitment while completely fresh on the opening working set.",
                                "Maximizar el reclutamiento de unidades motoras de alto umbral al inicio del ejercicio sin fatiga previa."),
                        FitnessLevel.INTERMEDIATE, 3, TimeEfficiency.MEDIUM, COMPOUND_AND_MACHINE, SetMode.STANDARD,
                        3, "6-8-10", 150, null, null, null, "2-0-1-0"
                ),
                new SetTechniqueProfile(
                        TrainingTechnique.WAVE_LOADING,
                        tr(l, "Ondas de Carga (Wave Loading)", "Wave Loading", "Ondas de Carga (Wave Loading)"),
                        TechniqueCategory.BASE_PROGRESSION,
                        tr(l,
                                "Alterne ondas de repetições decrescentes (ex.: 6-4-2, depois 6-4-2 com carga maior) explorando potenciação pós-ativação.",
                                "Alternate descending rep waves (e.g., 6-4-2, then 6-4-2 heavier) harnessing post-activation potentiation.",
                                "Alterna ondas de repeticiones decrecientes (ej.: 6-4-2 y luego 6-4-2 más pesado) aprovechando la potenciación post-activación."),
                        tr(l,
                                "Elevar força máxima e recrutamento neuromuscular em levantamentos compostos principais.",
                                "Boost maximal strength and neuromuscular efficiency on primary compound lifts.",
                                "Elevar la fuerza máxima y el reclutamiento neuromuscular en levantamientos compuestos principales."),
                        FitnessLevel.ADVANCED, 4, TimeEfficiency.LOW, COMPOUND_AND_MACHINE, SetMode.STANDARD,
                        6, "6-4-2 / 6-4-2", 180, null, null, null, "2-0-X-0"
                ),
                new SetTechniqueProfile(
                        TrainingTechnique.GVT,
                        tr(l, "German Volume Training (10x10)", "German Volume Training (10x10)", "Entrenamiento de Volumen Alemán (10x10)"),
                        TechniqueCategory.BASE_PROGRESSION,
                        tr(l,
                                "Realize 10 séries de 10 repetições com cerca de 60% de 1RM e descansos rígidos de 60 a 90 segundos.",
                                "Perform 10 sets of 10 repetitions at ~60% 1RM with strict 60–90 second rest intervals.",
                                "Realiza 10 series de 10 repeticiones al ~60% de 1RM con descansos estrictos de 60 a 90 segundos."),
                        tr(l,
                                "Gerar alto volume acumulado em um único padrão motor para quebra de platô hipertrófico em atletas experientes.",
                                "Accumulate extreme local volume on one primary pattern to break hypertrophy plateaus in advanced lifters.",
                                "Acumular alto volumen en un solo patrón motor para romper estancamientos hipertróficos en avanzados."),
                        FitnessLevel.ADVANCED, 5, TimeEfficiency.LOW, COMPOUND_AND_MACHINE, SetMode.STANDARD,
                        10, "10", 75, null, null, null, "4-0-2-0"
                ),
                new SetTechniqueProfile(
                        TrainingTechnique.FST_7,
                        tr(l, "FST-7 (7 Séries Finais)", "FST-7 (7 Final Sets)", "FST-7 (7 Series Finales)"),
                        TechniqueCategory.BASE_PROGRESSION,
                        tr(l,
                                "Execute 7 séries de 8-12 repetições no exercício finalizador do músculo com descansos curtos de 30-45 segundos.",
                                "Perform 7 sets of 8–12 repetitions on the finishing isolation exercise with brief 30–45 second rests.",
                                "Ejecuta 7 series de 8-12 repeticiones en el ejercicio finalizador del músculo con descansos breves de 30-45 segundos."),
                        tr(l,
                                "Maximizar estresse metabólico, hiperemia muscular e volume concentrado em músculos isolados.",
                                "Maximize metabolic stress, cellular swelling, and concentrated finishing volume on targeted muscles.",
                                "Maximizar el estrés metabólico, congestión muscular y volumen concentrado en músculos aislados."),
                        FitnessLevel.ADVANCED, 4, TimeEfficiency.MEDIUM, ISOLATION_AND_MACHINE, SetMode.STANDARD,
                        7, "10-12", 40, null, null, null, "2-0-1-1"
                ),

                // 2. DENSITY_INTRA_SET (6)
                new SetTechniqueProfile(
                        TrainingTechnique.CLUSTER_SET,
                        tr(l, "Cluster Set", "Cluster Set", "Cluster Set"),
                        TechniqueCategory.DENSITY_INTRA_SET,
                        tr(l,
                                "Divida cada série em blocos curtos (ex.: 3x3 ou 4x2) com 15-25s de micropausa intrassérie antes do descanso principal.",
                                "Split each working set into mini-blocks (e.g., 3x3 or 4x2) with 15–25s intra-set micro-rests before full rest.",
                                "Divide cada serie en minibloques (ej.: 3x3 o 4x2) con 15-25s de micropausa intraserie antes del descanso principal."),
                        tr(l,
                                "Acumular volume de alta qualidade sob carga elevada mantendo velocidade da barra e controle técnico.",
                                "Accumulate high-quality volume under heavy loads while maintaining bar velocity and crisp technique.",
                                "Acumular volumen de alta calidad bajo cargas elevadas manteniendo la velocidad de barra y la técnica limpia."),
                        FitnessLevel.INTERMEDIATE, 3, TimeEfficiency.MEDIUM, COMPOUND_AND_MACHINE, SetMode.CLUSTER,
                        3, "3x3", 150, 20, 3, null, "2-0-X-0"
                ),
                new SetTechniqueProfile(
                        TrainingTechnique.REST_PAUSE,
                        tr(l, "Rest-Pause", "Rest-Pause", "Rest-Pause"),
                        TechniqueCategory.DENSITY_INTRA_SET,
                        tr(l,
                                "Vá próximo à falha técnica na série inicial, descanse 15-20s e execute dois miniblocos adicionais com a mesma carga.",
                                "Take the initial set close to technical failure, rest 15–20s, and complete two additional mini-bouts with the same weight.",
                                "Llega cerca del fallo técnico en la serie inicial, descansa 15-20s y completa dos minibloques adicionales con la misma carga."),
                        tr(l,
                                "Multiplicar repetições efetivas com altíssima eficiência de tempo em exercícios seguros de máquina ou isolamento.",
                                "Multiply stimulating reps with superior time efficiency on safe machine and isolation movements.",
                                "Multiplicar repeticiones efectivas con altísima eficiencia temporal en máquinas y ejercicios de aislamiento."),
                        FitnessLevel.INTERMEDIATE, 4, TimeEfficiency.HIGH, ISOLATION_AND_MACHINE, SetMode.REST_PAUSE,
                        3, "10+4+4", 90, 15, null, null, "2-0-1-0"
                ),
                new SetTechniqueProfile(
                        TrainingTechnique.MYO_REPS,
                        tr(l, "Myo-Reps", "Myo-Reps", "Myo-Reps"),
                        TechniqueCategory.DENSITY_INTRA_SET,
                        tr(l,
                                "Faça uma série de ativação (12-15 reps), pause 10-15s e realize minisséries de 3-5 reps mantendo a carga até queda de desempenho.",
                                "Perform an activation set (12–15 reps), pause 10–15s, and perform 3–5 rep mini-sets with the same load until performance drops.",
                                "Haz una serie de activación (12-15 reps), pausa 10-15s y realiza miniseries de 3-5 reps con la misma carga hasta caer el rendimiento."),
                        tr(l,
                                "Atingir alto número de repetições estimulantes em poucos minutos com fadiga sistêmica reduzida.",
                                "Pack maximum stimulating hypertrophy reps into minimal minutes with low systemic fatigue.",
                                "Lograr gran cantidad de repeticiones estimulantes en pocos minutos con baja fatiga sistémica."),
                        FitnessLevel.INTERMEDIATE, 4, TimeEfficiency.HIGH, ISOLATION_AND_MACHINE, SetMode.REST_PAUSE,
                        2, "12-15 + 4x4", 90, 12, null, null, "2-0-1-0"
                ),
                new SetTechniqueProfile(
                        TrainingTechnique.EMOM,
                        tr(l, "EMOM (A Cada Minuto)", "EMOM (Every Minute on the Minute)", "EMOM (Cada Minuto)"),
                        TechniqueCategory.DENSITY_INTRA_SET,
                        tr(l,
                                "Inicie um bloco fixo de repetições no começo de cada minuto; o tempo restante do minuto serve como descanso.",
                                "Start a fixed rep block at the top of every minute; the remainder of the minute serves as your rest interval.",
                                "Inicia un bloque fijo de repeticiones al comienzo de cada minuto; el tiempo restante del minuto funciona como descanso."),
                        tr(l,
                                "Aumentar densidade de trabalho, condicionamento muscular e disciplina de ritmo sob fadiga.",
                                "Elevate work density, muscular conditioning, and pacing discipline under controlled fatigue.",
                                "Aumentar la densidad de trabajo, el acondicionamiento muscular y la disciplina de ritmo bajo fatiga."),
                        FitnessLevel.INTERMEDIATE, 3, TimeEfficiency.HIGH, ALL_TYPES, SetMode.EMOM,
                        8, "5", 0, null, null, 60, "1-0-1-0"
                ),
                new SetTechniqueProfile(
                        TrainingTechnique.AMRAP,
                        tr(l, "AMRAP (Máximo de Reps no Tempo)", "AMRAP (As Many Reps As Possible)", "AMRAP (Máximo de Reps en Tiempo)"),
                        TechniqueCategory.DENSITY_INTRA_SET,
                        tr(l,
                                "Execute o máximo de repetições tecnicamente limpas dentro de uma janela de tempo fixa ou na última série do bloco.",
                                "Complete as many technically clean repetitions as possible within a fixed time cap or on the final set.",
                                "Ejecuta el máximo de repeticiones técnicamente limpias dentro de un tiempo fijo o en la última serie del bloque."),
                        tr(l,
                                "Avaliar capacidade de trabalho, progressão autorregulada e resistência muscular local.",
                                "Measure work capacity, autoregulated progression, and local muscular endurance.",
                                "Evaluar capacidad de trabajo, progresión autorregulada y resistencia muscular local."),
                        FitnessLevel.INTERMEDIATE, 4, TimeEfficiency.HIGH, ISOLATION_AND_MACHINE, SetMode.AMRAP,
                        2, "AMRAP", 90, null, null, 90, "2-0-1-0"
                ),
                new SetTechniqueProfile(
                        TrainingTechnique.EDT,
                        tr(l, "EDT (Densidade Escalável)", "EDT (Escalating Density Training)", "EDT (Densidad Escalable)"),
                        TechniqueCategory.DENSITY_INTRA_SET,
                        tr(l,
                                "Alterne dois exercícios antagonistas dentro de um bloco cronometrado (10-15 min) buscando superar o total de repetições a cada semana.",
                                "Alternate two antagonist exercises inside a timed 10–15 min block aiming to beat your total rep count weekly.",
                                "Alterna dos ejercicios antagonistas dentro de un bloque cronometrado (10-15 min) buscando superar el total semanal de repeticiones."),
                        tr(l,
                                "Progredir densidade total de trabalho combinando hipertrofia e condicionamento metabólico.",
                                "Drive total work density progression blending hypertrophy and metabolic conditioning.",
                                "Progresar en densidad total de trabajo combinando hipertrofia y acondicionamiento metabólico."),
                        FitnessLevel.INTERMEDIATE, 4, TimeEfficiency.HIGH, ISOLATION_AND_MACHINE, SetMode.AMRAP,
                        1, "EDT 10min", 120, null, null, 600, "2-0-1-0"
                ),

                // 3. SET_EXTENSION (5)
                new SetTechniqueProfile(
                        TrainingTechnique.DROP_SET,
                        tr(l, "Drop Set", "Drop Set", "Drop Set"),
                        TechniqueCategory.SET_EXTENSION,
                        tr(l,
                                "Ao atingir falha técnica na série principal, reduza a carga em 20-30% imediatamente e continue sem descanso.",
                                "Upon reaching technical failure on the main set, immediately strip 20–30% load and continue with zero rest.",
                                "Al llegar al fallo técnico en la serie principal, reduce la carga un 20-30% de inmediato y continúa sin descanso."),
                        tr(l,
                                "Prolongar o tempo sob tensão e o estresse metabólico em máquinas, cabos e halteres leves com rapidez.",
                                "Extend time under tension and metabolic stress rapidly on machines, cables, and light dumbbells.",
                                "Prolongar el tiempo bajo tensión y el estrés metabólico en máquinas, poleas y mancuernas ligeras con rapidez."),
                        FitnessLevel.INTERMEDIATE, 4, TimeEfficiency.HIGH, ISOLATION_AND_MACHINE, SetMode.DROPSET,
                        3, "10+10", 75, null, null, null, "2-0-1-0"
                ),
                new SetTechniqueProfile(
                        TrainingTechnique.STRIP_SET,
                        tr(l, "Strip Set (Multi-Drop)", "Strip Set (Multi-Drop)", "Strip Set (Multi-Drop)"),
                        TechniqueCategory.SET_EXTENSION,
                        tr(l,
                                "Realize 3 a 4 reduções consecutivas de carga (15-20% cada) na mesma série até exaustão metabólica controlada.",
                                "Execute 3 to 4 consecutive 15–20% load reductions inside one extended set to controlled metabolic exhaustion.",
                                "Realiza 3 a 4 reducciones consecutivas de carga (15-20% cada una) en la misma serie hasta fatiga metabólica controlada."),
                        tr(l,
                                "Promover estresse metabólico extremo em isoladores e máquinas para quebra de estagnação em avançados.",
                                "Deliver intense metabolic overload on safe machines and isolations for advanced plateau breaking.",
                                "Generar estrés metabólico intenso en aislados y máquinas para romper estancamientos en avanzados."),
                        FitnessLevel.ADVANCED, 5, TimeEfficiency.HIGH, ISOLATION_AND_MACHINE, SetMode.DROPSET,
                        2, "8+8+8+8", 120, null, null, null, "2-0-1-0"
                ),
                new SetTechniqueProfile(
                        TrainingTechnique.MECHANICAL_DROP_SET,
                        tr(l, "Drop Set Mecânico", "Mechanical Drop Set", "Drop Set Mecánico"),
                        TechniqueCategory.SET_EXTENSION,
                        tr(l,
                                "Mantendo a mesma carga, altere a alavanca ou ângulo do exercício para uma variação mecanicamente mais favorável após a falha.",
                                "Keeping the same load, shift leverage or body angle to a mechanically easier variation immediately after failure.",
                                "Manteniendo la misma carga, cambia la palanca o ángulo del ejercicio hacia una variante más favorable tras el fallo."),
                        tr(l,
                                "Estender a série sem trocar pesos, ideal para halteres, peso corporal e polias.",
                                "Extend working sets without changing weights, ideal for dumbbells, bodyweight, and cables.",
                                "Extender la serie sin cambiar pesos, ideal para mancuernas, peso corporal y poleas."),
                        FitnessLevel.INTERMEDIATE, 4, TimeEfficiency.HIGH, ISOLATION_AND_MACHINE, SetMode.DROPSET,
                        3, "8+8", 90, null, null, null, "2-0-1-0"
                ),
                new SetTechniqueProfile(
                        TrainingTechnique.LENGTHENED_PARTIALS,
                        tr(l, "Parciais na Fase Alongada", "Lengthened Partials", "Parciales en Fase Estirada"),
                        TechniqueCategory.SET_EXTENSION,
                        tr(l,
                                "Após completar as repetições completas até próxima da falha, execute 4-6 repetições parciais na metade mais alongada do movimento.",
                                "After finishing full-range reps near failure, perform 4–6 controlled partial reps in the most stretched half of the range.",
                                "Tras completar las repeticiones completas cerca del fallo, ejecuta 4-6 parciales controladas en la mitad más estirada del recorrido."),
                        tr(l,
                                "Explorar a hipertrofia mediada por alongamento sob tensão mecânica com alta segurança em máquinas e isoladores.",
                                "Harness stretch-mediated hypertrophy under high mechanical tension safely on machines and isolations.",
                                "Aprovechar la hipertrofia mediada por estiramiento bajo alta tensión mecánica con seguridad en máquinas y aislados."),
                        FitnessLevel.INTERMEDIATE, 3, TimeEfficiency.HIGH, ISOLATION_AND_MACHINE, SetMode.STANDARD,
                        3, tr(l, "10 + 5 parciais", "10 + 5 partials", "10 + 5 parciales"), 90, null, null, null, "3-1-1-0"
                ),
                new SetTechniqueProfile(
                        TrainingTechnique.METHOD_21,
                        tr(l, "Método 21", "21s Method", "Método 21"),
                        TechniqueCategory.SET_EXTENSION,
                        tr(l,
                                "Execute 7 repetições na metade inferior, 7 na metade superior e 7 completas na mesma série contínua.",
                                "Perform 7 bottom-half reps, 7 top-half reps, and 7 full-range reps back-to-back in one continuous set.",
                                "Ejecuta 7 repeticiones en la mitad inferior, 7 en la superior y 7 completas en la misma serie continua."),
                        tr(l,
                                "Gerar intenso acúmulo metabólico e resistência local em exercícios uniarticulares como roscas e elevações.",
                                "Drive intense local metabolic buildup and endurance on single-joint exercises like curls and raises.",
                                "Generar intensa acumulación metabólica y resistencia local en ejercicios monoarticulares como curls y elevaciones."),
                        FitnessLevel.INTERMEDIATE, 4, TimeEfficiency.MEDIUM, ISOLATION_AND_MACHINE, SetMode.STANDARD,
                        3, "7+7+7", 75, null, null, null, "2-0-1-0"
                ),

                // 4. EXERCISE_GROUPING (6)
                new SetTechniqueProfile(
                        TrainingTechnique.BI_SET,
                        tr(l, "Bi-Set (Agonista)", "Agonist Bi-Set", "Bi-Serie (Agonista)"),
                        TechniqueCategory.EXERCISE_GROUPING,
                        tr(l,
                                "Execute dois exercícios consecutivos para o mesmo grupo muscular sem descanso entre eles, pausando apenas ao fim do par.",
                                "Perform two consecutive exercises for the same muscle group with no rest between them, resting after the pair.",
                                "Ejecuta dos ejercicios consecutivos para el mismo grupo muscular sin pausa entre ellos, descansando al terminar el par."),
                        tr(l,
                                "Concentrar fadiga local e volume em um grupo muscular alvo economizando tempo de sessão.",
                                "Concentrate local volume and fatigue on a target muscle while saving session time.",
                                "Concentrar volumen y fatiga local en un grupo muscular objetivo ahorrando tiempo de sesión."),
                        FitnessLevel.INTERMEDIATE, 4, TimeEfficiency.HIGH, ISOLATION_AND_MACHINE, SetMode.STANDARD,
                        3, "10-12", 75, null, null, null, "2-0-1-0"
                ),
                new SetTechniqueProfile(
                        TrainingTechnique.SUPER_SET,
                        tr(l, "Super-Set (Antagonista)", "Antagonist Super-Set", "Súper-Serie (Antagonista)"),
                        TechniqueCategory.EXERCISE_GROUPING,
                        tr(l,
                                "Alterne dois exercícios de grupos musculares opostos ou não concorrentes (ex.: bíceps/tríceps ou peito/costas) com transição curta.",
                                "Alternate two exercises targeting opposing or non-competing muscles (e.g., biceps/triceps or chest/back) with brief transition.",
                                "Alterna dos ejercicios de grupos musculares opuestos o no competidores (ej.: bíceps/tríceps o pecho/espalda) con transición corta."),
                        tr(l,
                                "Reduzir drasticamente a duração do treino preservando desempenho e qualidade mecânica de ambos os músculos.",
                                "Cut workout duration dramatically while preserving full force output and mechanical quality on both muscles.",
                                "Reducir drásticamente la duración de la sesión preservando rendimiento y calidad mecánica en ambos músculos."),
                        FitnessLevel.INTERMEDIATE, 3, TimeEfficiency.HIGH, ISOLATION_AND_MACHINE, SetMode.STANDARD,
                        3, "10-12", 60, null, null, null, "2-0-1-0"
                ),
                new SetTechniqueProfile(
                        TrainingTechnique.TRI_SET,
                        tr(l, "Tri-Set", "Tri-Set", "Tri-Serie"),
                        TechniqueCategory.EXERCISE_GROUPING,
                        tr(l,
                                "Encadeie três exercícios consecutivos para a mesma região ou cadeia muscular com descanso apenas ao concluir o trio.",
                                "Chain three consecutive exercises for the same region or muscle chain, resting only after finishing all three.",
                                "Encadena tres ejercicios consecutivos para la misma región o cadena muscular descansando solo al completar el trío."),
                        tr(l,
                                "Aumentar densidade metabólica e estimular múltiplos ângulos musculares em blocos compactos.",
                                "Elevate metabolic density and hit multiple fiber angles inside compact training blocks.",
                                "Aumentar la densidad metabólica y estimular múltiples ángulos musculares en bloques compactos."),
                        FitnessLevel.ADVANCED, 4, TimeEfficiency.HIGH, ISOLATION_AND_MACHINE, SetMode.STANDARD,
                        3, "10-12", 90, null, null, null, "2-0-1-0"
                ),
                new SetTechniqueProfile(
                        TrainingTechnique.GIANT_SET,
                        tr(l, "Giant Set (Série Gigante)", "Giant Set", "Serie Gigante (Giant Set)"),
                        TechniqueCategory.EXERCISE_GROUPING,
                        tr(l,
                                "Combine quatro ou mais exercícios em sequência contínua antes de realizar um intervalo de recuperação mais amplo.",
                                "Link four or more exercises in continuous sequence before taking a longer recovery interval.",
                                "Combina cuatro o más ejercicios en secuencia continua antes de tomar un intervalo de recuperación más amplio."),
                        tr(l,
                                "Maximizar gasto energético, resistência muscular e densidade extrema em sessões de condicionamento ou choque.",
                                "Maximize energy expenditure, muscular endurance, and extreme density in conditioning or shock blocks.",
                                "Maximizar gasto energético, resistencia muscular y densidad extrema en bloques metabólicos o de choque."),
                        FitnessLevel.ADVANCED, 5, TimeEfficiency.HIGH, ISOLATION_AND_MACHINE, SetMode.STANDARD,
                        3, "10-15", 120, null, null, null, "2-0-1-0"
                ),
                new SetTechniqueProfile(
                        TrainingTechnique.PRE_EXHAUSTION,
                        tr(l, "Pré-Exaustão", "Pre-Exhaustion", "Pre-Agotamiento"),
                        TechniqueCategory.EXERCISE_GROUPING,
                        tr(l,
                                "Realize um exercício isolador para o músculo-alvo imediatamente antes de um composto que envolva o mesmo músculo.",
                                "Perform an isolation movement for the target muscle immediately before a compound lift using that muscle.",
                                "Realiza un ejercicio aislado para el músculo objetivo justo antes de un compuesto que involucre el mismo músculo."),
                        tr(l,
                                "Aumentar percepção e recrutamento do músculo-alvo quando sinergistas costumam falhar primeiro.",
                                "Enhance target-muscle perception and recruitment when synergists tend to fail prematurely.",
                                "Mejorar la percepción y el reclutamiento del músculo objetivo cuando los sinergistas suelen fallar antes."),
                        FitnessLevel.INTERMEDIATE, 4, TimeEfficiency.MEDIUM, ISOLATION_AND_MACHINE, SetMode.STANDARD,
                        3, "12 + 8-10", 90, null, null, null, "2-0-1-1"
                ),
                new SetTechniqueProfile(
                        TrainingTechnique.POST_EXHAUSTION,
                        tr(l, "Pós-Exaustão", "Post-Exhaustion", "Post-Agotamiento"),
                        TechniqueCategory.EXERCISE_GROUPING,
                        tr(l,
                                "Execute o movimento composto pesado primeiro e finalize imediatamente com um exercício isolador para o mesmo grupo muscular.",
                                "Perform the heavy compound lift first, then immediately follow with an isolation exercise for the same muscle.",
                                "Ejecuta primero el movimiento compuesto pesado y remata de inmediato con un aislado para el mismo grupo muscular."),
                        tr(l,
                                "Preservar alta sobrecarga mecânica no composto e drenar completamente as fibras-alvo no isolador.",
                                "Preserve heavy mechanical overload on the compound while thoroughly fatiguing target fibers on the isolation.",
                                "Preservar alta sobrecarga mecánica en el compuesto y agotar por completo las fibras objetivo en el aislado."),
                        FitnessLevel.INTERMEDIATE, 4, TimeEfficiency.MEDIUM, ISOLATION_AND_MACHINE, SetMode.STANDARD,
                        3, "8 + 12-15", 90, null, null, null, "2-0-1-0"
                ),

                // 5. TEMPO_ISOMETRY (5)
                new SetTechniqueProfile(
                        TrainingTechnique.TEMPO_TRAINING,
                        tr(l, "Treino de Cadência (Tempo Training)", "Tempo Training", "Entrenamiento de Cadencia (Tempo)"),
                        TechniqueCategory.TEMPO_ISOMETRY,
                        tr(l,
                                "Controle rigorosamente cada fase da repetição (ex.: 3s excêntrica, 1s pausa, 1s concêntrica, 0s topo).",
                                "Strictly regulate every repetition phase (e.g., 3s eccentric, 1s pause, 1s concentric, 0s top).",
                                "Controla rigurosamente cada fase de la repetición (ej.: 3s excéntrica, 1s pausa, 1s concéntrica, 0s arriba)."),
                        tr(l,
                                "Aumentar tempo sob tensão, eliminar impulso balístico e proteger articulações com cargas moderadas.",
                                "Increase time under tension, eliminate momentum, and protect joints using moderate loads.",
                                "Aumentar el tiempo bajo tensión, eliminar impulso balístico y proteger articulaciones con cargas moderadas."),
                        FitnessLevel.BEGINNER, 2, TimeEfficiency.MEDIUM, ALL_TYPES, SetMode.STANDARD,
                        3, "8-10", 90, null, null, null, "3-1-1-0"
                ),
                new SetTechniqueProfile(
                        TrainingTechnique.PAUSED_REPS,
                        tr(l, "Repetições Pausadas (Paused Reps)", "Paused Reps", "Repeticiones Pausadas (Paused Reps)"),
                        TechniqueCategory.TEMPO_ISOMETRY,
                        tr(l,
                                "Faça uma pausa isométrica completa de 2 segundos no ponto de maior alongamento/dificuldade antes de iniciar a subida.",
                                "Hold a dead-stop 2-second isometric pause at the hardest stretched bottom position before driving up.",
                                "Haz una pausa isométrica completa de 2 segundos en el punto más estirado y difícil antes de iniciar la subida."),
                        tr(l,
                                "Eliminar reflexo de estiramento, fortalecer pontos de estagnação e aprimorar estabilidade técnica.",
                                "Eliminate stretch-reflex bounce, strengthen sticking points, and sharpen positional stability.",
                                "Eliminar el reflejo de estiramiento, fortalecer puntos débiles y perfeccionar la estabilidad técnica."),
                        FitnessLevel.INTERMEDIATE, 3, TimeEfficiency.MEDIUM, ALL_TYPES, SetMode.STANDARD,
                        3, "6-8", 120, null, null, null, "2-2-1-0"
                ),
                new SetTechniqueProfile(
                        TrainingTechnique.ECCENTRICS,
                        tr(l, "Excêntricas Acentuadas", "Accentuated Eccentrics", "Excéntricas Acentuadas"),
                        TechniqueCategory.TEMPO_ISOMETRY,
                        tr(l,
                                "Realize a fase de descida (excêntrica) em 4 a 5 segundos lentos e controlados, subindo de forma firme e assistida se necessário.",
                                "Lower the load over a slow, controlled 4–5 second eccentric phase and drive up firmly (assisted if needed).",
                                "Realiza la bajada (excéntrica) en 4 a 5 segundos lentos y controlados, subiendo con firmeza o asistencia si hace falta."),
                        tr(l,
                                "Maximizar tensão mecânica excêntrica e estímulo hipertrófico; exige boa recuperação pelo alto dano muscular.",
                                "Maximize eccentric mechanical tension and hypertrophy stimulus; demands strong recovery due to muscle damage.",
                                "Maximizar tensión mecánica excéntrica y estímulo hipertrófico; requiere buena recuperación por el daño muscular."),
                        FitnessLevel.ADVANCED, 5, TimeEfficiency.LOW, ALL_TYPES, SetMode.STANDARD,
                        3, "6-8", 150, null, null, null, "5-0-1-0"
                ),
                new SetTechniqueProfile(
                        TrainingTechnique.PEAK_CONTRACTION,
                        tr(l, "Contração de Pico (Isometria no Topo)", "Peak Contraction (Top Squeeze)", "Contracción Pico (Isometría Arriba)"),
                        TechniqueCategory.TEMPO_ISOMETRY,
                        tr(l,
                                "Sustente uma contração voluntária máxima de 1 a 2 segundos no ponto de maior encurtamento de cada repetição.",
                                "Hold a maximal 1–2 second voluntary squeeze at the fully shortened peak of every repetition.",
                                "Sostén una contracción voluntaria máxima de 1 a 2 segundos en el punto de mayor acortamiento de cada repetición."),
                        tr(l,
                                "Aprimorar conexão mente-músculo e recrutamento de fibras em exercícios de cabos e máquinas isoladoras.",
                                "Sharpen mind-muscle connection and fiber recruitment on cable and isolation machine exercises.",
                                "Mejorar la conexión mente-músculo y el reclutamiento de fibras en poleas y máquinas de aislamiento."),
                        FitnessLevel.BEGINNER, 2, TimeEfficiency.MEDIUM, ISOLATION_AND_MACHINE, SetMode.STANDARD,
                        3, "10-12", 75, null, null, null, "2-0-1-2"
                ),
                new SetTechniqueProfile(
                        TrainingTechnique.BFR,
                        tr(l, "Restrição de Fluxo Sanguíneo (BFR / Kaatsu)", "Blood Flow Restriction (BFR / Kaatsu)", "Restricción de Flujo Sanguíneo (BFR)"),
                        TechniqueCategory.TEMPO_ISOMETRY,
                        tr(l,
                                "Com manguito apropriado e carga leve (20-30% 1RM), execute protocolo 30-15-15-15 com pausas de 30 segundos.",
                                "Using dedicated occlusion cuffs and light loads (20–30% 1RM), perform a 30-15-15-15 protocol with 30s rests.",
                                "Con bandas oclusivas adecuadas y carga ligera (20-30% 1RM), ejecuta el protocolo 30-15-15-15 con pausas de 30 segundos."),
                        tr(l,
                                "Estimular hipertrofia com baixíssima carga mecânica articular em isoladores de membros (uso consciente e supervisionado).",
                                "Stimulate hypertrophy with minimal joint load on limb isolations (supervised, knowledgeable use only).",
                                "Estimular hipertrofia con carga articular mínima en aislados de extremidades (uso consciente y supervisado)."),
                        FitnessLevel.ADVANCED, 3, TimeEfficiency.HIGH, ISOLATION_AND_MACHINE, SetMode.STANDARD,
                        4, "30-15-15-15", 30, null, null, null, "2-0-1-0"
                )
        );
    }

    private static String tr(AppLanguage lang, String pt, String en, String es) {
        return switch (lang) {
            case PT_BR -> pt;
            case EN -> en;
            case ES -> es;
        };
    }
}
