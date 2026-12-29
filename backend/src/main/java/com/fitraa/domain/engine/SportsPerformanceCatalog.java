package com.fitraa.domain.engine;

import com.fitraa.domain.model.AppLanguage;
import com.fitraa.domain.model.Exercise;
import java.util.ArrayList;
import java.util.Collection;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;

/**
 * Evidence-based Strength & Conditioning (S&C) catalog for the 12 most practiced sports in Brazil.
 *
 * Grounded in NSCA Needs Analysis, FIFA 11+, FIVB Volleyball Injury Prevention, World Athletics
 * Running Economy, IBJJF Grappling S&C, FINA Dryland Swimming, and ITF Racquet Biomechanics.
 *
 * Used across:
 *  - Ficha Técnica Esportiva (User practicedSports + sportFocus)
 *  - Questionnaire Form 1 & Form 2
 *  - LocalWorkoutEngine (exercise scoring, mobility/prehab selection, concurrent-fatigue guardrails)
 *  - AdaptiveRoutineIntelligenceEngine (sport-specific routine audits & alerts)
 *  - SupplementAdvisorEngine (backend-only athlete nutrition readiness)
 */
public final class SportsPerformanceCatalog {

    public static final String FOCUS_NONE = "NONE";
    public static final String FOCUS_COMPLEMENT_HYPERTROPHY = "COMPLEMENT_HYPERTROPHY";
    public static final String FOCUS_PERFORMANCE_EXPLOSION = "PERFORMANCE_EXPLOSION";
    public static final String FOCUS_INJURY_PREVENTION = "INJURY_PREVENTION";
    public static final String FOCUS_IN_SEASON_MAINTENANCE = "IN_SEASON_MAINTENANCE";

    public static final Set<String> VALID_SPORT_FOCUS = Set.of(
            FOCUS_NONE,
            FOCUS_COMPLEMENT_HYPERTROPHY,
            FOCUS_PERFORMANCE_EXPLOSION,
            FOCUS_INJURY_PREVENTION,
            FOCUS_IN_SEASON_MAINTENANCE
    );

    public record SportProfile(
            String code,
            String namePt,
            String nameEn,
            String category,
            String categoryLabelPt,
            String shortSummaryPt,
            List<String> physicalDemandsPt,
            List<String> priorityMuscleBuckets,
            List<String> protectiveMuscleBuckets,
            List<String> preferredExerciseKeywords,
            List<String> preferredMobilityExternalIds,
            List<String> preferredMobilityKeywords,
            boolean lowerBodyDominant,
            boolean overheadDominant,
            boolean rotationalDominant,
            boolean highLowerConcurrentFatigue,
            String coachingFocusPt,
            String manualBuilderTipPt
    ) {
    }

    public record SportProfileView(
            String code,
            String name,
            String category,
            String categoryLabel,
            String shortSummary,
            List<String> physicalDemands,
            List<String> protectiveFocus,
            String coachingFocus,
            String manualBuilderTip
    ) {
    }

    private static final List<SportProfile> ALL_SPORTS = List.of(
            new SportProfile(
                    "FUTEBOL",
                    "Futebol de Campo",
                    "Soccer / Football",
                    "CAMPO",
                    "Campo e Quadra",
                    "Arrancadas de 10–30m, potência de chute, cortes rápidos e blindagem de posterior e LCA",
                    List.of("Arrancada e sprint repetido", "Potência de chute", "Desaceleração e mudança de direção", "Proteção de LCA, posterior e virilha"),
                    List.of("hamstrings", "glutes", "quads", "calves", "abs"),
                    List.of("hamstrings", "adductors", "glutes", "calves"),
                    List.of("romanian deadlift", "nordic", "leg curl", "bulgarian", "split squat", "lunge", "hip thrust", "step-up", "copenhagen", "adduction", "abduction", "calf", "pallof", "plank", "jump squat", "sled"),
                    List.of("mob-copenhagen-adductor", "mob-hamstring-floss", "mob-hip-9090", "mob-ankle-wall", "mob-worlds-greatest"),
                    List.of("copenhagen", "hamstring", "hip", "adductor", "ankle", "glute bridge"),
                    true, false, true, true,
                    "Prioriza cadeia posterior (prevenção de estiramento), força unilateral de perna, adutores (FIFA 11+) e core antirrotacional sem travar as pernas antes dos jogos.",
                    "Para Futebol: inclua posteriores (stiff/flexora), unilateral (búlgaro/afundo), adutores (Copenhagen/adutora) e mobilidade de quadril."
            ),
            new SportProfile(
                    "FUTSAL",
                    "Futsal / Society",
                    "Futsal / Indoor Soccer",
                    "QUADRA",
                    "Campo e Quadra",
                    "Quadra dura, explosão curta em 5–15m, freadas bruscas, tornozelos firmes e adutores protegidos",
                    List.of("Explosão curta (5–15m)", "Freada excêntrica em quadra dura", "Troca de direção constante", "Estabilidade de tornozelo, joelho e virilha"),
                    List.of("quads", "hamstrings", "calves", "glutes", "abs"),
                    List.of("calves", "adductors", "hamstrings", "glutes"),
                    List.of("bulgarian", "split squat", "lunge", "lateral lunge", "copenhagen", "tibialis", "calf", "romanian deadlift", "leg curl", "hip thrust", "abduction", "plank", "pallof", "skater"),
                    List.of("mob-ankle-wall", "mob-ankle-tibialis", "mob-copenhagen-adductor", "mob-cossack-shift", "mob-hip-9090"),
                    List.of("ankle", "tibialis", "copenhagen", "cossack", "adductor", "calf"),
                    true, false, true, true,
                    "Reforça absorção de impacto em piso duro (tibial, sóleo e excêntrica de quadríceps), adutores contra pubalgia e estabilidade lateral de tornozelo.",
                    "Para Futsal: foque em estabilidade de tornozelo/tibial, adutores (Copenhagen), unilateral de perna e controle excêntrico."
            ),
            new SportProfile(
                    "VOLEI",
                    "Vôlei / Vôlei de Praia",
                    "Volleyball / Beach Volleyball",
                    "QUADRA",
                    "Campo e Quadra",
                    "Salto vertical explosivo, aterrissagem segura, potência de cortada/saque e saúde dos ombros",
                    List.of("Salto vertical (impulsão máxima)", "Absorção de aterrissagem (tendão patelar)", "Potência de ataque e saque", "Estabilidade de ombro e tornozelo"),
                    List.of("quads", "glutes", "calves", "delts", "lats", "abs"),
                    List.of("calves", "glutes", "delts", "upper back"),
                    List.of("squat", "front squat", "trap bar", "bulgarian", "jump squat", "box jump", "hip thrust", "calf", "tibialis", "external rotation", "face pull", "pullover", "lat pulldown", "medicine ball", "landmine", "pallof"),
                    List.of("mob-ankle-wall", "mob-ankle-tibialis", "mob-scapular-wall-slide", "mob-thoracic-open-book", "mob-shoulder-dislocates"),
                    List.of("ankle", "tibialis", "scapular", "external rotation", "thoracic", "shoulder"),
                    true, true, true, true,
                    "Combina força máxima + impulsão vertical (agachamento, búlgaro, panturrilha), proteção do tendão patelar na aterrissagem e manguito rotador/escápula para ataques fortes sem dor no ombro.",
                    "Para Vôlei: priorize exercícios que aumentam o salto (agachamento, búlgaro, panturrilha) + proteção de ombro/manguito + mobilidade de tornozelo."
            ),
            new SportProfile(
                    "BASQUETE",
                    "Basquete",
                    "Basketball",
                    "QUADRA",
                    "Campo e Quadra",
                    "Impulsão vertical repetida, defesa lateral, força de contato no garrafão e proteção de tornozelo/LCA",
                    List.of("Salto vertical repetido", "Agilidade lateral defensiva", "Força de contato e tronco firme", "Desaceleração e estabilidade de tornozelo"),
                    List.of("quads", "glutes", "calves", "upper back", "pectorals", "abs"),
                    List.of("calves", "glutes", "hamstrings", "abs"),
                    List.of("squat", "trap bar", "bulgarian", "split squat", "lunge", "jump squat", "hip thrust", "calf", "tibialis", "romanian deadlift", "bench press", "row", "pull-up", "pallof", "plank", "carry"),
                    List.of("mob-ankle-wall", "mob-ankle-tibialis", "mob-cossack-shift", "mob-deep-squat-pry", "mob-dead-bug-core"),
                    List.of("ankle", "tibialis", "cossack", "hip", "dead bug", "glute"),
                    true, true, false, true,
                    "Desenvolve impulsão vertical unilateral e bilateral, resistência de tornozelos/joelhos em quadra dura e força de core e superiores para aguentar contato físico.",
                    "Para Basquete: junte força de perna/salto (agachamento, búlgaro, panturrilha), proteção de tornozelo/tibial e core firme para contato."
            ),
            new SportProfile(
                    "CORRIDA",
                    "Corrida de Rua / Atletismo",
                    "Road Running / Track & Field",
                    "RESISTENCIA",
                    "Resistência e Outdoor",
                    "Economia de corrida, rigidez elástica de panturrilha/sóleo, estabilidade unilateral e prevenção de canelite",
                    List.of("Economia e eficiência de passada", "Rigidez elástica de tornozelo e panturrilha", "Estabilidade de quadril (anti-valgo)", "Prevenção de canelite, joelho de corredor e Aquiles"),
                    List.of("glutes", "hamstrings", "calves", "quads", "abs"),
                    List.of("calves", "glutes", "hamstrings", "abs"),
                    List.of("single leg", "bulgarian", "step-up", "split squat", "romanian deadlift", "hip thrust", "glute bridge", "calf", "seated calf", "tibialis", "abduction", "dead bug", "plank", "bird dog"),
                    List.of("mob-ankle-wall", "mob-ankle-tibialis", "mob-couch-hip-flexor", "mob-pigeon-glute", "mob-hamstring-floss"),
                    List.of("ankle", "tibialis", "hip flexor", "pigeon", "calf", "dead bug"),
                    true, false, false, true,
                    "Prescreve força pesada porém com volume controlado de pernas (para não pesar a passada), foco em sóleo/panturrilha, glúteo médio, unilaterais e tibial contra canelite.",
                    "Para Corrida: capriche em força unilateral (búlgaro, subida no banco, RDL unilateral), panturrilha sentada/em pé, glúteo médio e tibial."
            ),
            new SportProfile(
                    "LUTAS_JIU_JITSU",
                    "Jiu-Jitsu / Artes Marciais (MMA, Judô, Boxe, Muay Thai)",
                    "BJJ / Martial Arts & Combat Sports",
                    "COMBATE",
                    "Lutas e Combate",
                    "Pegada de ferro, puxada explosiva, potência de quadril/ponte, giro de tronco e mobilidade de quadril",
                    List.of("Força de pegada e antebraço", "Tração isométrica e explosiva", "Potência de quadril (ponte e quedas)", "Rotação de tronco e mobilidade de quadril/ombro"),
                    List.of("lats", "upper back", "forearms", "glutes", "abs", "delts"),
                    List.of("forearms", "upper back", "abs", "glutes"),
                    List.of("pull-up", "chin-up", "row", "deadlift", "hip thrust", "glute bridge", "farmer", "carry", "wrist", "hammer curl", "kettlebell swing", "turkish", "push-up", "dip", "pallof", "russian twist", "woodchop", "face pull"),
                    List.of("mob-hip-9090", "mob-frog-stretch", "mob-thoracic-open-book", "mob-wrist-prep", "mob-worlds-greatest"),
                    List.of("90/90", "frog", "hip", "thoracic", "wrist", "neck"),
                    false, false, true, false,
                    "Constrói força relativa de puxada e pegada, extensão explosiva de quadril para quedas e raspagens, potência rotacional de golpes e mobilidade ampla de quadril/coluna.",
                    "Para Lutas/Jiu-Jitsu: priorize barras/remadas, pegada/antebraço, elevação pélvica/terra, core rotacional e mobilidade de quadril (90/90 e Sapo)."
            ),
            new SportProfile(
                    "NATACAO",
                    "Natação",
                    "Swimming",
                    "RESISTENCIA",
                    "Resistência e Outdoor",
                    "Potência de puxada dorsal/tríceps, blindagem de 'ombro de nadador', core streamline e saída explosiva",
                    List.of("Puxada potente (dorsal e tríceps)", "Saúde escapular e manguito rotador", "Core rígido (posição streamline)", "Explosão de saída de bloco e virada"),
                    List.of("lats", "upper back", "triceps", "delts", "abs", "quads"),
                    List.of("delts", "upper back", "abs", "lats"),
                    List.of("lat pulldown", "pull-up", "straight arm pulldown", "pullover", "row", "face pull", "external rotation", "triceps", "pushdown", "plank", "dead bug", "hollow", "squat", "jump squat", "scapula"),
                    List.of("mob-shoulder-dislocates", "mob-scapular-wall-slide", "mob-thoracic-open-book", "mob-ankle-wall", "mob-dead-bug-core"),
                    List.of("shoulder", "scapular", "thoracic", "external rotation", "dead bug"),
                    false, true, true, false,
                    "Maximiza eficiência de braçada (dorsais, pullover, tríceps), previne impacto no ombro com manguito/serrátil/mobilidade torácica e fortalece a explosão de perna para saídas e viradas.",
                    "Para Natação: inclua puxadas/pullover, rotação externa de ombro, deslizamento escapular, core anti-extensão e força de perna para viradas."
            ),
            new SportProfile(
                    "CICLISMO",
                    "Ciclismo / Mountain Bike",
                    "Cycling / MTB",
                    "RESISTENCIA",
                    "Resistência e Outdoor",
                    "Potência sustentada de quadríceps/glúteos, resistência lombar e abertura de quadril e coluna torácica",
                    List.of("Potência sustentada na pedalada", "Resistência isométrica lombar e core", "Abertura de flexores de quadril e peito", "Força unilateral e equilíbrio (MTB)"),
                    List.of("quads", "glutes", "hamstrings", "upper back", "abs"),
                    List.of("abs", "upper back", "hamstrings", "glutes"),
                    List.of("squat", "leg press", "bulgarian", "split squat", "step-up", "romanian deadlift", "hip thrust", "row", "face pull", "plank", "bird dog", "dead bug", "calf"),
                    List.of("mob-couch-hip-flexor", "mob-thoracic-open-book", "mob-cat-cow", "mob-pigeon-glute", "mob-bird-dog"),
                    List.of("hip flexor", "thoracic", "cat cow", "pigeon", "bird dog"),
                    true, false, false, true,
                    "Aumenta o torque de pedalada (quadríceps + glúteos unilaterais) enquanto compensa horas curvado na bike com extensão torácica, abertura de psoas e core isométrico.",
                    "Para Ciclismo: foque em força unilateral de perna (búlgaro, leg press, step-up), remadas para postura e mobilidade de psoas/torácica."
            ),
            new SportProfile(
                    "TENIS_BEACH_TENNIS",
                    "Tênis / Beach Tennis / Padel",
                    "Tennis / Beach Tennis / Padel",
                    "RAQUETE",
                    "Esportes de Raquete",
                    "Potência rotacional de saque e golpes, agilidade lateral, proteção de cotovelo/punho e manguito rotador",
                    List.of("Potência rotacional (saque/forehand)", "Agilidade lateral e freadas rápidas", "Prevenção de cotovelo de tenista e ombro", "Estabilidade de tornozelo na quadra/areia"),
                    List.of("delts", "forearms", "abs", "glutes", "quads", "calves"),
                    List.of("forearms", "delts", "upper back", "calves"),
                    List.of("external rotation", "face pull", "woodchop", "pallof", "russian twist", "medicine ball", "lateral lunge", "split squat", "lunge", "wrist", "reverse curl", "calf", "tibialis", "row", "landmine"),
                    List.of("mob-thoracic-open-book", "mob-scapular-wall-slide", "mob-wrist-prep", "mob-cossack-shift", "mob-ankle-wall"),
                    List.of("thoracic", "wrist", "scapular", "external rotation", "cossack", "ankle"),
                    true, true, true, false,
                    "Combina potência rotacional de core e quadril, prevenção ativa de epicondilite (antebraço/punho) e ombro (manguito + deltoide posterior), além de agilidade lateral.",
                    "Para Tênis/Beach Tennis: inclua core rotacional (woodchop/pallof), manguito/ombro posterior, antebraço/punho e afundos laterais."
            ),
            new SportProfile(
                    "HANDEBOL",
                    "Handebol",
                    "Handball",
                    "QUADRA",
                    "Campo e Quadra",
                    "Salto unilateral em passada, arremesso explosivo com proteção de ombro, força de duelo e prevenção de LCA",
                    List.of("Salto unilateral em passada", "Velocidade de arremesso e proteção de ombro", "Força física de duelo e contato", "Cortes rápidos e proteção de joelho/LCA"),
                    List.of("quads", "glutes", "pectorals", "delts", "lats", "abs"),
                    List.of("delts", "hamstrings", "glutes", "upper back"),
                    List.of("bulgarian", "split squat", "step-up", "squat", "romanian deadlift", "leg curl", "bench press", "push-up", "external rotation", "face pull", "pullover", "row", "woodchop", "pallof", "medicine ball", "calf"),
                    List.of("mob-scapular-wall-slide", "mob-thoracic-open-book", "mob-ankle-wall", "mob-copenhagen-adductor", "mob-worlds-greatest"),
                    List.of("scapular", "thoracic", "external rotation", "ankle", "copenhagen"),
                    true, true, true, true,
                    "Integra impulsão unilateral, proteção robusta do ombro arremessador (manguito + escápula + torácica), força de tronco para contato e cadeia posterior protetora de LCA.",
                    "Para Handebol: una unilateral de perna (búlgaro/step-up), proteção de ombro/manguito, core rotacional e posteriores para proteger o joelho."
            ),
            new SportProfile(
                    "FUTEVOLEI_AREIA",
                    "Futevôlei / Esportes de Areia",
                    "Footvolley / Sand Sports",
                    "AREIA",
                    "Areia e Outdoor",
                    "Impulsão potente na areia fofa, mobilidade extrema de quadril/posterior para chutes altos e tornozelo estável",
                    List.of("Impulsão concêntrica em areia fofa", "Mobilidade ampla de quadril e posteriores", "Estabilidade de tornozelo em piso instável", "Core explosivo para ataque e defesa"),
                    List.of("calves", "glutes", "quads", "hamstrings", "abs"),
                    List.of("calves", "hamstrings", "adductors", "glutes"),
                    List.of("squat", "bulgarian", "split squat", "hip thrust", "romanian deadlift", "calf", "tibialis", "copenhagen", "jump squat", "hanging leg raise", "plank", "pallof"),
                    List.of("mob-hip-9090", "mob-hamstring-floss", "mob-frog-stretch", "mob-ankle-wall", "mob-ankle-tibialis"),
                    List.of("hip", "hamstring", "frog", "ankle", "tibialis", "copenhagen"),
                    true, false, true, true,
                    "Prepara panturrilhas, glúteos e quadríceps para o altíssimo gasto de impulsão na areia, somado à mobilidade profunda de quadril/posterior para ataques altos sem estiramento.",
                    "Para Futevôlei/Areia: invista em panturrilha/tibial, glúteo e quadríceps para salto na areia + mobilidade de quadril e posteriores."
            ),
            new SportProfile(
                    "SKATE_SURFE",
                    "Skate / Surfe",
                    "Skateboarding / Surfing",
                    "PRANCHA",
                    "Prancha e Equilíbrio",
                    "Resistência de remada e pop-up explosivo (surfe), absorção de impacto e equilíbrio unilateral (skate)",
                    List.of("Pop-up explosivo e resistência de remada", "Absorção de impacto em aterrissagens", "Equilíbrio proprioceptivo unilateral", "Mobilidade de tornozelo, quadril e torácica"),
                    List.of("lats", "upper back", "quads", "calves", "abs", "pectorals"),
                    List.of("calves", "delts", "abs", "glutes"),
                    List.of("push-up", "plyo push", "pull-up", "lat pulldown", "row", "bulgarian", "single leg", "squat", "bosu", "calf", "tibialis", "plank", "russian twist", "bird dog", "external rotation"),
                    List.of("mob-worlds-greatest", "mob-deep-squat-pry", "mob-ankle-wall", "mob-thoracic-open-book", "mob-shoulder-dislocates"),
                    List.of("ankle", "squat", "thoracic", "shoulder", "hip", "worlds greatest"),
                    true, true, true, false,
                    "Equilibra remada dorsal/ombros + flexão explosiva para pop-up com absorção de impacto de pernas/tornozelos e estabilidade proprioceptiva sobre a prancha.",
                    "Para Skate/Surfe: combine dorsais/flexão explosiva (remada e pop-up), força unilateral de perna, tornozelo/tibial e mobilidade torácica."
            )
    );

    public record SportPhysiologyBrief(
            String sportCode,
            String energySystemsPt,
            String topMedicalInjuryRisksPt,
            String preWorkoutActiveMobilityPt,
            String postWorkoutFlexibilityPt,
            String strengthPowerPrescriptionPt
    ) {
    }

    private static final Map<String, SportPhysiologyBrief> PHYSIOLOGY_BY_CODE = Map.ofEntries(
            Map.entry("FUTEBOL", new SportPhysiologyBrief(
                    "FUTEBOL",
                    "Aeróbico intermitente (60%) + Glicolítico anaeróbico (25%) + ATP-CP em arrancadas e chutes (15%).",
                    "Estiramento de isquiotibiais (posteriores), lesão de LCA sem contato, entorse de tornozelo e pubalgia (adutores).",
                    "Pêndulo dinâmico de perna, mobilidade de quadril 90/90, dorsiflexão de tornozelo e Prancha Copenhagen (FIFA 11+).",
                    "Alongamento de posteriores, flexores de quadril (psoas) e adutores (Posição do Sapo) após jogos/treinos.",
                    "Força unilateral (búlgaro, afundo), excêntrica de posteriores (RDL/flexora) em 4–8 reps + potência sem excesso de fadiga antes de partidas."
            )),
            Map.entry("FUTSAL", new SportPhysiologyBrief(
                    "FUTSAL",
                    "ATP-CP de arrancada curta 5–15m (35%) + Glicolítico intenso (45%) + Aeróbico de recuperação (20%).",
                    "Pubalgia/adutores, tendinite patelar em quadra dura, canelite/tornozelo e estiramento de panturrilha.",
                    "Mobilidade de tornozelo na parede, elevação de tibial anterior, Agachamento Cossaco lateral e Copenhagen.",
                    "Posição do Sapo (virilha), alongamento de panturrilha/sóleo e piriforme (Posição do Pombo).",
                    "Força excêntrica para freadas rápidas, unilateral de perna (6–10 reps), tibial/sóleo e core antirrotacional."
            )),
            Map.entry("VOLEI", new SportPhysiologyBrief(
                    "VOLEI",
                    "ATP-CP explosivo de saltos e cortadas (85%) + Aeróbico de recuperação entre pontos (15%).",
                    "Tendinite patelar (joelho de saltador), entorse lateral de tornozelo e impacto do manguito rotador (ombro).",
                    "Dorsiflexão de tornozelo na parede, elevação de tibial, Wall Slide escapular, Open Book torácico e rotação externa de ombro.",
                    "Alongamento de flexores de quadril, peitoral/ombro anterior e panturrilha após os jogos.",
                    "Força máxima + impulsão (agachamento, búlgaro, panturrilha 4–6 reps com subida rápida) + HSR 3-1-2-0 para tendão patelar e manguito."
            )),
            Map.entry("BASQUETE", new SportPhysiologyBrief(
                    "BASQUETE",
                    "ATP-CP em saltos e arrancadas (50%) + Glicolítico de transições (35%) + Aeróbico (15%).",
                    "Entorse de tornozelo, lesão de LCA em desaceleração, tendinite patelar e sobrecarga lombar de contato.",
                    "Tornozelo na parede, tibial anterior, Agachamento Cossaco, Agachamento Profundo e Dead Bug.",
                    "Posição do Pombo (glúteo/quadril), psoas e posteriores após quadra.",
                    "Força de pernas e impulsão (4–8 reps), estabilidade lateral de quadril/tornozelo e força de tronco/empurrar para duelos físicos."
            )),
            Map.entry("CORRIDA", new SportPhysiologyBrief(
                    "CORRIDA",
                    "Aeróbico oxidativo predominante (80–90%) + Rigidez elástica neuromuscular do tendão de Aquiles (10–20%).",
                    "Canelite (síndrome do estresse tibial medial), joelho de corredor (PFPS/ITBS), tendinite de Aquiles e fascite plantar.",
                    "Dorsiflexão de tornozelo, elevação de tibial, pêndulo dinâmico de perna e ativação de glúteo médio.",
                    "Flexores de quadril (psoas), Posição do Pombo (piriforme) e panturrilha/sóleo após corridas longas.",
                    "Força pesada com baixo volume (2–3 séries de 5–8 reps) para melhorar economia de corrida sem hipertrofia pesada que atrapalhe a passada."
            )),
            Map.entry("LUTAS_JIU_JITSU", new SportPhysiologyBrief(
                    "LUTAS_JIU_JITSU",
                    "Glicolítico lático intenso (50%) + Aeróbico de sustentação de round (30%) + ATP-CP em quedas/explosões (20%).",
                    "Sobrecarga lombar e cervical, entorse de joelho (LCM/LCA), impacto/acromioclavicular de ombro e tendinite de cotovelo/punho.",
                    "Quadril 90/90, Abertura Torácica Open Book, preparação de punhos e Maior Alongamento do Mundo.",
                    "Posição do Sapo (guarda), Posição do Pombo, rotação torácica e antebraços pós-tatame.",
                    "Puxadas e pegada de alta força relativa (4–8 reps), extensão explosiva de quadril (ponte/terra), core rotacional e estabilidade escapular."
            )),
            Map.entry("NATACAO", new SportPhysiologyBrief(
                    "NATACAO",
                    "Aeróbico e glicolítico combinados conforme distância (50m–1500m) + ATP-CP em saídas e viradas.",
                    "Ombro de nadador (impacto subacromial/manguito), dor lombar por hiperextensão e joelho de peito.",
                    "Passada de ombro com elástico, Wall Slide escapular, Abertura Torácica Open Book e Dead Bug.",
                    "Abertura de peitoral, dorsais e mobilidade de flexão plantar de tornozelo pós-piscina.",
                    "Tração dorsal e tríceps (6–10 reps), manguito/deltoide posterior toda semana, core streamline e força de perna para saídas."
            )),
            Map.entry("CICLISMO", new SportPhysiologyBrief(
                    "CICLISMO",
                    "Aeróbico sustentado de alta potência (75–85%) + Glicolítico em subidas e sprints (15–25%).",
                    "Lombalgia e cervicalgia por postura flexionada, encurtamento severo de psoas/peitoral e dor anterior de joelho.",
                    "Gato e Camelo, Abertura Torácica Open Book, Bird-Dog e ativação de glúteos antes do treino.",
                    "Alongamento de psoas (Couch Stretch), peitoral e Posição do Pombo após pedais longos.",
                    "Força de quadríceps e glúteos unilaterais (5–8 reps) para subir potência de torque + remadas e core isométrico para postura."
            )),
            Map.entry("TENIS_BEACH_TENNIS", new SportPhysiologyBrief(
                    "TENIS_BEACH_TENNIS",
                    "ATP-CP explosivo de saque e trocas rápidas (70%) + Aeróbico entre pontos (30%).",
                    "Epicondilite lateral/medial (cotovelo de tenista), manguito rotador, lombalgia rotacional e tornozelo na areia/quadra.",
                    "Open Book torácico, Wall Slide escapular, preparação de punhos, Agachamento Cossaco e tornozelo.",
                    "Alongamento excêntrico suave de antebraços, ombro posterior e adutores após partidas.",
                    "Potência rotacional de core (woodchop/pallof), rotação externa de ombro, antebraço HSR (3-1-2-0) e força lateral de perna."
            )),
            Map.entry("HANDEBOL", new SportPhysiologyBrief(
                    "HANDEBOL",
                    "ATP-CP em saltos e arremessos (45%) + Glicolítico de contra-ataques (35%) + Aeróbico (20%).",
                    "Ombro de arremessador (manguito/labrum), lesão de LCA em aterrissagem unilateral e entorse de tornozelo.",
                    "Wall Slide escapular, Open Book torácico, rotação externa de ombro, tornozelo e Prancha Copenhagen.",
                    "Peitoral, rotadores internos de ombro, posteriores e adutores após quadra.",
                    "Força unilateral explosiva (búlgaro/step-up), proteção posterior de LCA (RDL/flexora), core rotacional e manguito."
            )),
            Map.entry("FUTEVOLEI_AREIA", new SportPhysiologyBrief(
                    "FUTEVOLEI_AREIA",
                    "ATP-CP concêntrico intenso na areia fofa (65%) + Glicolítico/Aeróbico de ralis (35%).",
                    "Sobrecarga de Aquiles/panturrilha, estiramento de posterior/adutor em chutes altos e fadiga lombar.",
                    "Quadril 90/90, pêndulo dinâmico de perna, mobilidade de tornozelo e elevação de tibial.",
                    "Posição do Sapo, posteriores de coxa e panturrilha/sóleo após areia.",
                    "Força concêntrica de glúteos, quadríceps e panturrilha (6–10 reps) + mobilidade ampla de quadril e core firme."
            )),
            Map.entry("SKATE_SURFE", new SportPhysiologyBrief(
                    "SKATE_SURFE",
                    "Surfe: resistência dorsal de remada (60%) + ATP-CP no pop-up e manobras (40%). Skate: ATP-CP e absorção de impacto.",
                    "Surfe: ombro/manguito e extensão lombar. Skate: entorse de tornozelo, joelho em aterrissagens e punhos.",
                    "Maior Alongamento do Mundo, Agachamento Profundo, Open Book torácico, passada de ombro e tornozelo.",
                    "Peitoral/ombros, flexores de quadril e panturrilha após sessão.",
                    "Remadas/puxadas + flexão explosiva (pop-up), força unilateral de perna, tibial/tornozelo e equilíbrio de core."
            ))
    );

    public static SportPhysiologyBrief getPhysiologyBrief(String rawCode) {
        SportProfile found = findByCode(rawCode);
        return found != null ? PHYSIOLOGY_BY_CODE.get(found.code()) : null;
    }

    private static final Map<String, SportProfile> BY_CODE;

    static {
        Map<String, SportProfile> map = new LinkedHashMap<>();
        for (SportProfile sp : ALL_SPORTS) {
            map.put(sp.code(), sp);
        }
        BY_CODE = Map.copyOf(map);
    }

    private SportsPerformanceCatalog() {
    }

    public static List<SportProfile> getAll() {
        return ALL_SPORTS;
    }

    public static SportProfile findByCode(String rawCode) {
        if (rawCode == null || rawCode.isBlank()) {
            return null;
        }
        String key = rawCode.trim().toUpperCase(Locale.ROOT)
                .replace('-', '_')
                .replace(' ', '_');
        return BY_CODE.get(key);
    }

    public static List<SportProfile> parseSports(Collection<String> rawCodes) {
        if (rawCodes == null || rawCodes.isEmpty()) {
            return List.of();
        }
        Set<SportProfile> resolved = new LinkedHashSet<>();
        for (String raw : rawCodes) {
            if (raw == null || raw.isBlank()) continue;
            for (String token : raw.split("[,;|]")) {
                SportProfile found = findByCode(token);
                if (found != null) {
                    resolved.add(found);
                }
            }
        }
        return List.copyOf(resolved);
    }

    public static String normalizeSportFocus(String rawFocus) {
        if (rawFocus == null || rawFocus.isBlank()) {
            return FOCUS_NONE;
        }
        String upper = rawFocus.trim().toUpperCase(Locale.ROOT);
        return VALID_SPORT_FOCUS.contains(upper) ? upper : FOCUS_NONE;
    }

    public static List<SportProfileView> getAllViews(AppLanguage language) {
        AppLanguage lang = language != null ? language : AppLanguage.PT_BR;
        List<SportProfileView> views = new ArrayList<>(ALL_SPORTS.size());
        for (SportProfile sp : ALL_SPORTS) {
            views.add(new SportProfileView(
                    sp.code(),
                    lang == AppLanguage.EN ? sp.nameEn() : sp.namePt(),
                    sp.category(),
                    sp.categoryLabelPt(),
                    sp.shortSummaryPt(),
                    sp.physicalDemandsPt(),
                    sp.protectiveMuscleBuckets(),
                    sp.coachingFocusPt(),
                    sp.manualBuilderTipPt()
            ));
        }
        return views;
    }

    /**
     * Scores how well a main-session exercise transfers to the athlete's practiced sports + sport focus.
     */
    public static int scoreExerciseForSports(
            Exercise exercise,
            List<SportProfile> sports,
            String sportFocus
    ) {
        if (exercise == null || sports == null || sports.isEmpty()) {
            return 0;
        }
        String focus = normalizeSportFocus(sportFocus);
        String nameEn = safeLower(exercise.getNameEn());
        String namePt = safeLower(exercise.getNamePt());
        String target = safeLower(exercise.getTargetMuscle());
        String combined = nameEn + " " + namePt;

        int score = 0;
        double focusMultiplier = switch (focus) {
            case FOCUS_PERFORMANCE_EXPLOSION -> 1.35;
            case FOCUS_INJURY_PREVENTION -> 1.25;
            case FOCUS_IN_SEASON_MAINTENANCE -> 1.15;
            default -> 1.0;
        };

        for (SportProfile sp : sports) {
            int sportHit = 0;
            for (String kw : sp.preferredExerciseKeywords()) {
                if (combined.contains(kw)) {
                    sportHit += 10;
                    break;
                }
            }
            if (sp.protectiveMuscleBuckets().contains(target)) {
                sportHit += FOCUS_INJURY_PREVENTION.equals(focus) ? 10 : 5;
            }
            if (sp.priorityMuscleBuckets().contains(target)) {
                sportHit += 4;
            }
            // Extra transfer bonus for explosive/plyometric lifts when performance focus is active
            if (FOCUS_PERFORMANCE_EXPLOSION.equals(focus)) {
                boolean explosiveOrPower = nameEn.contains("jump") || nameEn.contains("clean")
                        || nameEn.contains("snatch") || nameEn.contains("swing")
                        || nameEn.contains("medicine ball") || nameEn.contains("plyo")
                        || nameEn.contains("trap bar") || nameEn.contains("bulgarian")
                        || nameEn.contains("hip thrust");
                if (explosiveOrPower) {
                    sportHit += 12;
                }
            }
            score += (int) Math.round(sportHit * focusMultiplier);
        }

        return Math.min(34, score);
    }

    /**
     * Scores how well a mobility/warm-up exercise prepares an athlete for their practiced sports.
     */
    public static int scoreMobilityForSports(
            Exercise exercise,
            List<SportProfile> sports,
            boolean dayLower,
            boolean dayUpper
    ) {
        if (exercise == null || sports == null || sports.isEmpty()) {
            return 0;
        }
        String extId = safeLower(exercise.getExternalId());
        String nameEn = safeLower(exercise.getNameEn());
        String bodyPart = safeLower(exercise.getBodyPart());
        boolean isLowerEx = bodyPart.contains("leg") || nameEn.contains("ankle") || nameEn.contains("hip")
                || nameEn.contains("calf") || nameEn.contains("tibial") || nameEn.contains("copenhagen")
                || nameEn.contains("cossack") || nameEn.contains("hamstring");
        boolean isUpperEx = bodyPart.contains("shoulder") || bodyPart.contains("back") || bodyPart.contains("arm")
                || nameEn.contains("shoulder") || nameEn.contains("scapular") || nameEn.contains("thoracic")
                || nameEn.contains("wrist");

        int best = 0;
        for (SportProfile sp : sports) {
            int s = 0;
            if (sp.preferredMobilityExternalIds().contains(extId)) {
                s += 32;
            }
            for (String kw : sp.preferredMobilityKeywords()) {
                if (nameEn.contains(kw)) {
                    s += 12;
                    break;
                }
            }
            if (dayLower && isLowerEx) s += 10;
            if (dayUpper && isUpperEx) s += 10;
            if (s > best) best = s;
        }
        return best;
    }

    public static boolean requiresLowerConcurrentFatigueGuard(List<SportProfile> sports, String sportFocus) {
        if (sports == null || sports.isEmpty()) return false;
        String focus = normalizeSportFocus(sportFocus);
        if (FOCUS_IN_SEASON_MAINTENANCE.equals(focus)) return true;
        return sports.stream().anyMatch(SportProfile::highLowerConcurrentFatigue);
    }

    public static String joinSportNames(List<SportProfile> sports, AppLanguage lang) {
        if (sports == null || sports.isEmpty()) return "";
        List<String> names = sports.stream()
                .map(sp -> lang == AppLanguage.EN ? sp.nameEn() : sp.namePt())
                .toList();
        return String.join(", ", names);
    }

    private static String safeLower(String s) {
        return s == null ? "" : s.trim().toLowerCase(Locale.ROOT);
    }
}
