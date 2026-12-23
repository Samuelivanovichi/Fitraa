package com.fitraa.domain.engine;

import com.fitraa.domain.model.AppLanguage;
import com.fitraa.domain.model.SplitType;
import java.util.EnumMap;
import java.util.List;
import java.util.Map;

public final class SplitCatalog {

    private static final Map<AppLanguage, List<SplitProfile>> ALL_BY_LANG;
    private static final Map<AppLanguage, Map<SplitType, SplitProfile>> CODE_BY_LANG;

    static {
        EnumMap<AppLanguage, List<SplitProfile>> allMap = new EnumMap<>(AppLanguage.class);
        EnumMap<AppLanguage, Map<SplitType, SplitProfile>> codeMap = new EnumMap<>(AppLanguage.class);

        for (AppLanguage lang : AppLanguage.values()) {
            List<SplitProfile> profiles = buildProfiles(lang);
            allMap.put(lang, profiles);
            EnumMap<SplitType, SplitProfile> inner = new EnumMap<>(SplitType.class);
            for (SplitProfile p : profiles) {
                inner.put(p.code(), p);
            }
            codeMap.put(lang, Map.copyOf(inner));
        }

        ALL_BY_LANG = Map.copyOf(allMap);
        CODE_BY_LANG = Map.copyOf(codeMap);
    }

    private SplitCatalog() {
    }

    public static List<SplitProfile> getAll() {
        return getAll(AppLanguage.PT_BR);
    }

    public static List<SplitProfile> getAll(AppLanguage language) {
        AppLanguage resolved = language != null ? language : AppLanguage.PT_BR;
        return ALL_BY_LANG.get(resolved);
    }

    public static SplitProfile get(SplitType splitType) {
        return get(splitType, AppLanguage.PT_BR);
    }

    public static SplitProfile get(SplitType splitType, AppLanguage language) {
        AppLanguage resolved = language != null ? language : AppLanguage.PT_BR;
        Map<SplitType, SplitProfile> map = CODE_BY_LANG.get(resolved);
        if (splitType == SplitType.THREE_DAYS) {
            return map.get(SplitType.ABC);
        }
        if (splitType == SplitType.FIVE_DAYS) {
            return map.get(SplitType.PPLUL);
        }
        SplitProfile profile = map.get(splitType);
        if (profile == null) {
            throw new IllegalArgumentException("Unknown SplitType: " + splitType);
        }
        return profile;
    }

    private static List<SplitProfile> buildProfiles(AppLanguage l) {
        return List.of(
                new SplitProfile(
                        SplitType.FULL_BODY,
                        tr(l, "Full Body (Corpo Inteiro)", "Full Body", "Cuerpo Completo (Full Body)"),
                        tr(l, "2 a 3x por semana", "2–3x per week", "2 a 3 veces por semana"),
                        tr(l,
                                "Seg / Qua / Sex (ou 2x: Seg / Qui) estimulando todos os grandes grupos em cada sessão",
                                "Mon / Wed / Fri (or 2x: Mon / Thu) training all major muscle groups each session",
                                "Lun / Mié / Vie (o 2x: Lun / Jue) estimulando todos los grandes grupos en cada sesión"),
                        tr(l,
                                "Iniciantes, pessoas com agenda corrida, 50+, foco em aprendizagem motora e frequência 2-3x por músculo",
                                "Beginners, busy schedules, 50+, motor-pattern mastery, and 2–3x weekly muscle frequency",
                                "Principiantes, agendas ajustadas, 50+, aprendizaje motor y frecuencia 2-3x por músculo"),
                        tr(l,
                                "Altíssima eficiência semanal e ótima recuperação sistêmica; evite excesso de volume em um único dia.",
                                "Top weekly efficiency and systemic recovery; keep single-session volume clean and focused.",
                                "Altísima eficiencia semanal y gran recuperación sistémica; evita exceso de volumen en un solo día."),
                        1, 3
                ),
                new SplitProfile(
                        SplitType.AB,
                        tr(l, "AB Clássico", "Classic AB Split", "AB Clásico"),
                        tr(l, "2 a 4x por semana", "2–4x per week", "2 a 4 veces por semana"),
                        tr(l,
                                "Treino A e Treino B alternados (ex.: A-B-off-A-B ou A-off-B-off-A)",
                                "Alternating Workout A and Workout B (e.g., A-B-off-A-B or A-off-B-off-A)",
                                "Entrenamiento A y B alternados (ej.: A-B-descanso-A-B o A-descanso-B)"),
                        tr(l,
                                "Iniciantes em transição e intermediários que buscam simplicidade com 2x de estímulo semanal",
                                "Advancing beginners and intermediates seeking simplicity with 2x weekly frequency",
                                "Principiantes en transición e intermedios que buscan simplicidad con frecuencia 2x semanal"),
                        tr(l,
                                "Fácil de seguir e adaptar a imprevistos; excelente equilíbrio entre volume por sessão e frequência.",
                                "Easy to adhere to and reschedule; balanced per-session volume and frequency.",
                                "Fácil de seguir y adaptar a imprevistos; excelente equilibrio entre volumen por sesión y frecuencia."),
                        2, 4
                ),
                new SplitProfile(
                        SplitType.UPPER_LOWER,
                        tr(l, "Upper / Lower (Superiores e Inferiores)", "Upper / Lower", "Torso / Pierna (Upper / Lower)"),
                        tr(l, "4x por semana", "4x per week", "4 veces por semana"),
                        tr(l,
                                "Seg: Upper A | Ter: Lower A | Qui: Upper B | Sex: Lower B",
                                "Mon: Upper A | Tue: Lower A | Thu: Upper B | Fri: Lower B",
                                "Lun: Superior A | Mar: Inferior A | Jue: Superior B | Vie: Inferior B"),
                        tr(l,
                                "Intermediários, avançados e quem dispõe de 4 dias semanais ou sessões compactas",
                                "Intermediates, advanced lifters, 4-day schedules, or compact time-capped sessions",
                                "Intermedios, avanzados y quienes entrenan 4 días semanales o sesiones compactas"),
                        tr(l,
                                "Um dos modelos mais respaldados pela ciência para hipertrofia e força (frequência 2x por grupo com boa recuperação).",
                                "One of the most evidence-backed splits for hypertrophy and strength (2x weekly frequency with solid recovery).",
                                "Uno de los modelos más respaldados por la ciencia para hipertrofia y fuerza (frecuencia 2x con óptima recuperación)."),
                        3, 4
                ),
                new SplitProfile(
                        SplitType.ABC,
                        tr(l, "ABC Tradicional", "Traditional 3-Way (ABC)", "ABC Tradicional"),
                        tr(l, "3 ou 6x por semana", "3 or 6x per week", "3 o 6 veces por semana"),
                        tr(l,
                                "A: Peito e Tríceps | B: Costas e Bíceps | C: Pernas e Ombros",
                                "A: Chest & Triceps | B: Back & Biceps | C: Legs & Shoulders",
                                "A: Pecho y Tríceps | B: Espalda y Bíceps | C: Piernas y Hombros"),
                        tr(l,
                                "Praticantes que gostam de agrupar sinergistas em 3 treinos distintos",
                                "Lifters who enjoy pairing synergistic muscles across 3 distinct workouts",
                                "Personas que prefieren agrupar músculos sinergistas en 3 sesiones diferenciadas"),
                        tr(l,
                                "Intuitivo e popular nas academias; em 3x entrega frequência 1x e em 6x entrega frequência 2x semanal.",
                                "Intuitive classic gym layout; delivers 1x frequency at 3 days and 2x frequency at 6 days.",
                                "Intuitivo y clásico; a 3 días ofrece frecuencia 1x y a 6 días alcanza frecuencia 2x semanal."),
                        3, 6
                ),
                new SplitProfile(
                        SplitType.PUSH_PULL_LEGS,
                        tr(l, "Push / Pull / Legs (PPL)", "Push / Pull / Legs (PPL)", "Empuje / Tirón / Piernas (PPL)"),
                        tr(l, "3 ou 6x por semana", "3 or 6x per week", "3 o 6 veces por semana"),
                        tr(l,
                                "Push (Empurrar) | Pull (Puxar) | Legs (Pernas) — 1x ou 2x na semana",
                                "Push (Chest/Shoulders/Triceps) | Pull (Back/Biceps) | Legs — 1x or 2x weekly",
                                "Empuje (Pecho/Hombros/Tríceps) | Tirón (Espalda/Bíceps) | Piernas — 1x o 2x semanal"),
                        tr(l,
                                "Intermediários e avançados com foco em hipertrofia e organização por padrões de movimento",
                                "Intermediates and advanced lifters focused on hypertrophy organized by movement plane",
                                "Intermedios y avanzados enfocados en hipertrofia organizados por patrones de movimiento"),
                        tr(l,
                                "Zero sobreposição entre empurrar e puxar; em 6x permite alto volume semanal com excelente distribuição.",
                                "Zero overlap between pushing and pulling; at 6x supports high weekly volume with clean recovery.",
                                "Cero solapamiento entre empuje y tirón; en 6 días permite alto volumen semanal bien distribuido."),
                        3, 6
                ),
                new SplitProfile(
                        SplitType.ABCD,
                        tr(l, "ABCD (4 Dias Segmentado)", "4-Day Segmented (ABCD)", "ABCD (4 Días Segmentado)"),
                        tr(l, "4x por semana", "4x per week", "4 veces por semana"),
                        tr(l,
                                "A: Peito/Tríceps | B: Costas/Bíceps | C: Pernas | D: Ombros/Core",
                                "A: Chest/Triceps | B: Back/Biceps | C: Legs | D: Shoulders/Core",
                                "A: Pecho/Tríceps | B: Espalda/Bíceps | C: Piernas | D: Hombros/Core"),
                        tr(l,
                                "Intermediários que preferem maior foco por grupo em cada sessão",
                                "Intermediates who prefer deeper per-session focus on dedicated muscle pairings",
                                "Intermedios que prefieren mayor enfoque por grupo muscular en cada sesión"),
                        tr(l,
                                "Permite explorar múltiplos ângulos por sessão; exige intensidade consistente já que a frequência direta é 1x.",
                                "Allows multiple angles per muscle each workout; requires crisp effort since direct frequency is 1x.",
                                "Permite trabajar múltiples ángulos por sesión; exige intensidad constante al ser frecuencia directa 1x."),
                        4, 4
                ),
                new SplitProfile(
                        SplitType.ABCDE,
                        tr(l, "ABCDE (5 Dias Clássico / Bro Split)", "5-Day Classic Body-Part Split (ABCDE)", "ABCDE (5 Días Clásico / Bro Split)"),
                        tr(l, "5x por semana", "5x per week", "5 veces por semana"),
                        tr(l,
                                "A: Peito | B: Costas | C: Pernas | D: Ombros | E: Braços e Core",
                                "A: Chest | B: Back | C: Legs | D: Shoulders | E: Arms & Core",
                                "A: Pecho | B: Espalda | C: Piernas | D: Hombros | E: Brazos y Core"),
                        tr(l,
                                "Avançados com foco estético que preferem sessões dedicadas por grupo muscular",
                                "Advanced aesthetic lifters who thrive on dedicated single-muscle sessions",
                                "Avanzados con enfoque estético que prefieren sesiones dedicadas por grupo muscular"),
                        tr(l,
                                "Alto foco mental e volume concentrado por sessão; cuide para não acumular volume lixo no fim do treino.",
                                "High mental focus and concentrated single-day volume; avoid junk volume late in the workout.",
                                "Alto enfoque mental y volumen concentrado; evita acumular volumen basura al final de la sesión."),
                        5, 5
                ),
                new SplitProfile(
                        SplitType.PPLUL,
                        tr(l, "PPL + Upper / Lower (Híbrido 5 Dias)", "PPL + Upper / Lower (5-Day Hybrid)", "PPL + Torso / Pierna (Híbrido 5 Días)"),
                        tr(l, "5x por semana", "5x per week", "5 veces por semana"),
                        tr(l,
                                "Seg: Push | Ter: Pull | Qua: Legs | Sex: Upper | Sáb: Lower",
                                "Mon: Push | Tue: Pull | Wed: Legs | Fri: Upper | Sat: Lower",
                                "Lun: Empuje | Mar: Tirón | Mié: Piernas | Vie: Superior | Sáb: Inferior"),
                        tr(l,
                                "Intermediários e avançados que treinam 5x e querem frequência 2x em todos os músculos",
                                "Intermediates and advanced lifters training 5 days who want 2x weekly frequency everywhere",
                                "Intermedios y avanzados que entrenan 5 días buscando frecuencia 2x en todos los músculos"),
                        tr(l,
                                "Combina a organização do PPL com a eficiência do Upper/Lower, atingindo frequência 2x sem exigir 6 dias.",
                                "Merges PPL specialization with Upper/Lower efficiency, achieving 2x frequency without needing 6 days.",
                                "Combina la organización del PPL con la eficiencia de Torso/Pierna logrando frecuencia 2x en 5 días."),
                        5, 5
                ),
                new SplitProfile(
                        SplitType.ARNOLD_SPLIT,
                        tr(l, "Arnold Split (Antagonistas)", "Arnold Split (Antagonist Pairings)", "Arnold Split (Antagonistas)"),
                        tr(l, "6x por semana (ou 3x)", "6x per week (or 3x)", "6 veces por semana (o 3x)"),
                        tr(l,
                                "Peito & Costas | Ombros & Braços | Pernas & Core (repetido 2x)",
                                "Chest & Back | Shoulders & Arms | Legs & Core (repeated 2x)",
                                "Pecho y Espalda | Hombros y Brazos | Piernas y Core (repetido 2x)"),
                        tr(l,
                                "Avançados focados em hipertrofia de membros superiores, braços e alta densidade com super-sets",
                                "Advanced lifters prioritizing arms, upper-body density, and antagonist super-sets",
                                "Avanzados enfocados en hipertrofia de tren superior, brazos y alta densidad con súper-series"),
                        tr(l,
                                "Excelente sinergia para super-sets antagonistas (peito/costas e bíceps/tríceps); exige boa recuperação.",
                                "Outstanding synergy for antagonist super-sets (chest/back and biceps/triceps); demands solid recovery.",
                                "Gran sinergia para súper-series antagonistas (pecho/espalda y bíceps/tríceps); requiere buena recuperación."),
                        3, 6
                ),
                new SplitProfile(
                        SplitType.TORSO_LIMBS,
                        tr(l, "Torso / Limbs (Tronco e Membros)", "Torso / Limbs", "Torso / Extremidades (Torso / Limbs)"),
                        tr(l, "4x por semana", "4x per week", "4 veces por semana"),
                        tr(l,
                                "Torso A (Peito/Costas/Ombros) | Limbs A (Pernas/Braços) | Torso B | Limbs B",
                                "Torso A (Chest/Back/Delts) | Limbs A (Legs/Arms) | Torso B | Limbs B",
                                "Torso A (Pecho/Espalda/Hombros) | Extremidades A (Piernas/Brazos) | Torso B | Extremidades B"),
                        tr(l,
                                "Intermediários e avançados que desejam priorizar braços e pernas sem fadiga prévia de empurrar/puxar",
                                "Intermediates and advanced lifters prioritizing arms and legs without pre-fatigued pressing/pulling",
                                "Intermedios y avanzados que buscan priorizar brazos y piernas sin fatiga previa de torso"),
                        tr(l,
                                "Garante braços descansados nos dias de Limbs e sessões de tronco focadas em grandes compostos.",
                                "Keeps arms fresh on Limbs days while focusing Torso days on heavy multi-joint lifts.",
                                "Garantiza brazos frescos en los días de extremidades y sesiones de torso centradas en grandes compuestos."),
                        4, 4
                ),
                new SplitProfile(
                        SplitType.ANTERIOR_POSTERIOR,
                        tr(l, "Anterior / Posterior (Cadeias)", "Anterior / Posterior Split", "Anterior / Posterior (Cadenas)"),
                        tr(l, "4x por semana", "4x per week", "4 veces por semana"),
                        tr(l,
                                "Anterior (Quadríceps, Peito, Ombros, Tríceps) | Posterior (Posteriores, Glúteos, Costas, Bíceps)",
                                "Anterior (Quads, Chest, Delts, Triceps) | Posterior (Hamstrings, Glutes, Back, Biceps)",
                                "Anterior (Cuádriceps, Pecho, Hombros, Tríceps) | Posterior (Isquios, Glúteos, Espalda, Bíceps)"),
                        tr(l,
                                "Praticantes que querem equilibrar cadeia anterior e posterior sem sobrecarregar lombar em dias seguidos",
                                "Lifters balancing anterior and posterior chains while spreading lower-body joint stress across the week",
                                "Quienes desean equilibrar cadena anterior y posterior evitando sobrecargar la zona lumbar"),
                        tr(l,
                                "Divide o estresse articular de membros inferiores ao longo da semana com frequência 2x para todo o corpo.",
                                "Splits knee-dominant and hip-hinge fatigue across days with clean 2x full-body frequency.",
                                "Divide el estrés articular del tren inferior durante la semana con frecuencia 2x para todo el cuerpo."),
                        4, 4
                ),
                new SplitProfile(
                        SplitType.HLM,
                        tr(l, "HLM (Heavy / Light / Medium)", "HLM (Heavy / Light / Medium)", "HLM (Pesado / Ligero / Moderado)"),
                        tr(l, "3x por semana", "3x per week", "3 veces por semana"),
                        tr(l,
                                "Seg: Heavy (Pesado) | Qua: Light (Leve/Técnico) | Sex: Medium (Moderado)",
                                "Mon: Heavy (Strength) | Wed: Light (Technical/Recovery) | Fri: Medium (Volume)",
                                "Lun: Pesado (Fuerza) | Mié: Ligero (Técnico/Recuperación) | Vie: Moderado (Volumen)"),
                        tr(l,
                                "Foco em força, atletas 40+, recuperação controlada e periodização ondulatória semanal",
                                "Strength-focused lifters, 40+ athletes, managed CNS fatigue, and weekly undulating periodization",
                                "Enfoque en fuerza, atletas 40+, fatiga del SNC controlada y periodización ondulante semanal"),
                        tr(l,
                                "Evita estagnação e fadiga do SNC ao modular intensidade e volume entre as 3 sessões semanais.",
                                "Prevents strength plateaus and CNS burnout by undulating intensity across the 3 weekly sessions.",
                                "Evita estancamientos y fatiga del SNC modulando intensidad y volumen entre las 3 sesiones."),
                        3, 3
                ),
                new SplitProfile(
                        SplitType.SPECIALIZATION,
                        tr(l, "Especialização (Foco em Grupo Prioritário)", "Specialization (Lagging-Muscle Focus)", "Especialización (Grupo Prioritario)"),
                        tr(l, "4 a 5x por semana", "4–5x per week", "4 a 5 veces por semana"),
                        tr(l,
                                "2-3 sessões priorizando grupos-alvo escolhidos + sessões de manutenção para o restante do corpo",
                                "2–3 sessions prioritizing chosen lagging muscles + lean maintenance days for the rest of the body",
                                "2-3 sesiones priorizando grupos elegidos + sesiones de mantenimiento para el resto del cuerpo"),
                        tr(l,
                                "Intermediários e avançados buscando corrigir pontos fracos ou acelerar um grupo muscular específico",
                                "Intermediates and advanced lifters targeting weak points or accelerating a chosen muscle group",
                                "Intermedios y avanzados que buscan corregir puntos débiles o acelerar un grupo muscular específico"),
                        tr(l,
                                "Redireciona o orçamento de volume e recuperação para os músculos prioritários sem perder massa nos demais.",
                                "Redirects weekly volume and recovery budget to priority muscles while holding mass everywhere else.",
                                "Redirige el presupuesto de volumen y recuperación a los músculos prioritarios sin perder masa en el resto."),
                        4, 5
                ),
                new SplitProfile(
                        SplitType.CUSTOM,
                        tr(l, "Personalizado (Custom)", "Custom Split", "Personalizado (Custom)"),
                        tr(l, "1 a 7x por semana", "1–7x per week", "1 a 7 veces por semana"),
                        tr(l,
                                "Distribuição livre configurada conforme agenda, esporte paralelo ou necessidade específica",
                                "Flexible weekly layout tailored to your schedule, concurrent sports, or individual needs",
                                "Distribución libre adaptada a tu agenda, deporte paralelo o necesidad específica"),
                        tr(l,
                                "Qualquer nível com rotina particular ou acompanhamento individualizado",
                                "Any level with a custom schedule or individualized programming",
                                "Cualquier nivel con rutina particular o planificación individualizada"),
                        tr(l,
                                "Máxima flexibilidade para estruturar dias de treino, acessórios e recuperação ativa sob medida.",
                                "Maximum flexibility to structure training days, accessories, and active recovery to order.",
                                "Máxima flexibilidad para estructurar días de entrenamiento, accesorios y recuperación activa."),
                        1, 7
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
