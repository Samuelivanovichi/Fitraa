package com.fitraa.domain.engine;

import com.fitraa.domain.engine.InjuryGuardrailEngine.InjuryArea;
import com.fitraa.domain.model.AppLanguage;
import com.fitraa.domain.model.FitnessLevel;
import com.fitraa.domain.model.RecoveryCapacity;
import com.fitraa.domain.model.Sex;
import com.fitraa.domain.model.StressLevel;
import com.fitraa.domain.model.TrainingGoal;
import com.fitraa.domain.model.User;
import java.math.BigDecimal;
import java.math.RoundingMode;
import java.util.ArrayList;
import java.util.List;
import java.util.Set;

/**
 * Pure domain evidence-based sports supplementation advisor (ISSN / ACSM guidelines).
 *
 * <p>Calibrates daily protein targets, hydration targets, and supplement dosages to the
 * athlete's bodyweight, biological sex, age, training goal, frequency, sleep/stress recovery,
 * and recorded joint injuries. Pure deterministic domain logic with zero external API calls.
 */
public final class SupplementAdvisorEngine {

    private SupplementAdvisorEngine() {
    }

    public static SupplementPlanView advise(User user, AppLanguage lang) {
        AppLanguage resolvedLang = lang != null ? lang : AppLanguage.PT_BR;

        Sex sex = user != null ? user.getSex() : null;
        double weightKg = resolveWeightKg(user != null ? user.getWeightKg() : null, sex);
        int age = (user != null && user.getAge() != null) ? user.getAge() : 28;
        TrainingGoal goal = (user != null && user.getPrimaryGoal() != null)
                ? user.getPrimaryGoal()
                : TrainingGoal.HYPERTROPHY;
        FitnessLevel level = (user != null && user.getFitnessLevel() != null)
                ? user.getFitnessLevel()
                : FitnessLevel.INTERMEDIATE;
        int daysPerWeek = (user != null && user.getDaysPerWeekAvailable() != null)
                ? user.getDaysPerWeekAvailable()
                : 4;
        int sessionMinutes = (user != null && user.getSessionDurationMinutes() != null)
                ? user.getSessionDurationMinutes()
                : 60;
        double sleepHours = (user != null && user.getSleepHoursAvg() != null)
                ? user.getSleepHoursAvg().doubleValue()
                : 7.5;
        StressLevel stress = user != null ? user.getStressLevel() : null;
        RecoveryCapacity recovery = user != null ? user.getRecoveryCapacity() : null;
        Set<InjuryArea> injuries = InjuryGuardrailEngine.parseFlags(
                user != null ? user.getInjuriesLimitations() : List.of()
        );

        // 1. Daily Protein Target (ISSN 1.6-2.2 g/kg calibrated for goal, sex, and age 50+)
        double proteinPerKg = switch (goal) {
            case FAT_LOSS, BODY_RECOMPOSITION -> 2.1;
            case HYPERTROPHY, STRENGTH, ATHLETIC_PERFORMANCE -> 1.9;
            case ENDURANCE -> 1.65;
            case GENERAL_HEALTH -> 1.6;
        };
        if (sex == Sex.FEMALE) {
            proteinPerKg -= 0.1; // Slight lean-mass ratio adjustment while staying well inside optimal ISSN band
        }
        if (age >= 50) {
            proteinPerKg += 0.15; // Counteract age-related anabolic resistance
        }
        proteinPerKg = Math.max(1.5, Math.min(2.3, proteinPerKg));
        int dailyProteinGrams = (int) Math.round((weightKg * proteinPerKg) / 5.0) * 5;

        // 2. Daily Hydration Target (35-45 ml/kg based on training load)
        double mlPerKg = (daysPerWeek >= 5 || sessionMinutes >= 75) ? 42.0 : 37.0;
        double dailyWaterLiters = BigDecimal.valueOf((weightKg * mlPerKg) / 1000.0)
                .setScale(1, RoundingMode.HALF_UP)
                .doubleValue();

        List<SupplementItemView> items = new ArrayList<>();
        List<String> detectedSignals = new ArrayList<>();
        detectedSignals.add("goal:" + goal.name().toLowerCase());
        detectedSignals.add("level:" + level.name().toLowerCase());
        if (sex != null) {
            detectedSignals.add("sex:" + sex.name().toLowerCase());
        }
        detectedSignals.add("freq:" + daysPerWeek + "d_wk");
        detectedSignals.add("duration:" + sessionMinutes + "min");
        if (sleepHours < 6.5) {
            detectedSignals.add("sleep:short");
        }
        if (stress == StressLevel.HIGH) {
            detectedSignals.add("stress:high");
        }
        if (recovery == RecoveryCapacity.LOW) {
            detectedSignals.add("recovery:low");
        }
        if (age >= 40) {
            detectedSignals.add("age:40_plus");
        }
        for (InjuryArea area : injuries) {
            detectedSignals.add("injury:" + area.name().toLowerCase());
        }

        // A. Creatine Monohydrate (Tier A — 0.07 g/kg, practical 3g-5g daily)
        int creatineGrams = weightKg < 62.0 ? 3 : (weightKg > 92.0 ? 5 : (int) Math.max(3, Math.min(5, Math.round(weightKg * 0.07))));
        int creatineScore = (goal == TrainingGoal.STRENGTH || goal == TrainingGoal.HYPERTROPHY) ? 98 : 94;
        items.add(new SupplementItemView(
                "CREATINE",
                tr(resolvedLang, "Creatina Monohidratada", "Creatine Monohydrate", "Creatina Monohidrato"),
                tr(resolvedLang, "Essencial", "Essential", "Esencial"),
                "A",
                creatineGrams + "g / dia",
                tr(resolvedLang, "Todos os dias, qualquer horário", "Daily, any time", "Diaria, a cualquier hora"),
                sex == Sex.FEMALE
                        ? tr(resolvedLang,
                                "Aumenta força, recuperação entre séries e ajuda a preservar massa magra.",
                                "Boosts strength, inter-set recovery, and lean mass support.",
                                "Mejora fuerza, recuperación entre series y masa magra.")
                        : tr(resolvedLang,
                                "Mais força, volume de treino e recuperação muscular contínua.",
                                "Supports strength output, training volume, and recovery.",
                                "Más fuerza, volumen de entreno y recuperación muscular."),
                "creatine_monohydrate",
                List.of("creatina monohidratada 300g", "creatina 100% pura creapure", "creatina micronizada"),
                tr(resolvedLang, "Pó sem sabor (300g)", "Unflavored powder (300g)", "Polvo sin sabor (300g)"),
                creatineScore
        ));

        // B. Whey / Protein Powder (Practical bridge to hit daily protein target)
        int proteinScore = (goal == TrainingGoal.FAT_LOSS || goal == TrainingGoal.BODY_RECOMPOSITION || goal == TrainingGoal.HYPERTROPHY) ? 95 : 88;
        boolean preferIsolate = goal == TrainingGoal.FAT_LOSS || goal == TrainingGoal.BODY_RECOMPOSITION;
        items.add(new SupplementItemView(
                "WHEY_PROTEIN",
                tr(resolvedLang, "Whey Protein (ou Proteína Vegetal)", "Whey or Plant Protein", "Proteína Whey o Vegetal"),
                tr(resolvedLang, "Essencial", "Essential", "Esencial"),
                "A",
                tr(resolvedLang, "1 scoop (~25–30g) se faltar na dieta", "1 scoop (~25–30g) as needed", "1 scoop (~25–30g) según dieta"),
                tr(resolvedLang, "Pós-treino ou nos lanches", "Post-workout or snacks", "Post-entreno o meriendas"),
                tr(resolvedLang,
                        "Prático para bater sua meta de ~" + dailyProteinGrams + "g de proteína por dia.",
                        "Convenient way to reach your ~" + dailyProteinGrams + "g daily protein target.",
                        "Práctico para alcanzar tu meta de ~" + dailyProteinGrams + "g diarios."),
                preferIsolate ? "whey_protein_isolate" : "whey_protein_concentrate",
                preferIsolate
                        ? List.of("whey protein isolado 900g", "proteina isolada zero carbo", "proteina vegetal isolada")
                        : List.of("whey protein concentrado 900g", "whey protein 80%", "proteina vegetal 900g"),
                preferIsolate
                        ? tr(resolvedLang, "Isolado ou 3W (900g)", "Isolate powder (900g)", "Aislado en polvo (900g)")
                        : tr(resolvedLang, "Concentrado 80% ou Vegetal (900g)", "Concentrate or Plant (900g)", "Concentrado o Vegetal (900g)"),
                proteinScore
        ));

        // C. Caffeine (Weight-calibrated 3-5 mg/kg, automatically guarded for poor sleep / high stress)
        boolean sleepSensitive = sleepHours < 6.5 || stress == StressLevel.HIGH;
        if (sleepSensitive) {
            items.add(new SupplementItemView(
                    "CAFFEINE_LOW",
                    tr(resolvedLang, "Cafeína (dose leve)", "Caffeine (low dose)", "Cafeína (dosis baja)"),
                    tr(resolvedLang, "Opcional", "Optional", "Opcional"),
                    "A",
                    "80–120 mg",
                    tr(resolvedLang, "30–40 min antes · evitar após 14h", "30–40 min pre · none after 2pm", "30–40 min antes · no tras las 14h"),
                    tr(resolvedLang,
                            "Dose reduzida para não atrapalhar seu sono e sua recuperação.",
                            "Kept low to protect your sleep quality and recovery.",
                            "Dosis reducida para proteger tu sueño y recuperación."),
                    "pre_workout_low_stim",
                    List.of("cafeina 100mg capsulas", "pre treino baixa cafeina", "pre treino sem estimulante"),
                    tr(resolvedLang, "Cápsulas 100mg ou Pré-treino leve", "100mg capsules or low-stim", "Cápsulas 100mg"),
                    62
            ));
        } else {
            int lowMg = (int) Math.round((weightKg * 3.0) / 10.0) * 10;
            int highMg = Math.min(400, (int) Math.round((weightKg * 4.5) / 10.0) * 10);
            items.add(new SupplementItemView(
                    "CAFFEINE",
                    tr(resolvedLang, "Cafeína / Pré-treino", "Caffeine / Pre-workout", "Cafeína / Pre-entreno"),
                    tr(resolvedLang, "Performance", "Performance", "Rendimiento"),
                    "A",
                    lowMg + "–" + highMg + " mg",
                    tr(resolvedLang, "30–45 min antes · 6h antes de dormir", "30–45 min pre · 6h before bed", "30–45 min antes · 6h antes de dormir"),
                    tr(resolvedLang,
                            "Melhora foco, disposição e rendimento em sessões pesadas.",
                            "Improves focus, drive, and output in heavy sessions.",
                            "Mejora foco y rendimiento en sesiones exigentes."),
                    "pre_workout_caffeine",
                    List.of("cafeina 200mg capsulas", "pre treino com beta alanina e cafeina", "termogenico cafeina pura"),
                    tr(resolvedLang, "Cápsulas 200mg ou Pré-treino em pó", "200mg capsules or Pre-workout powder", "Cápsulas 200mg o Pre-entreno"),
                    84
            ));
        }

        // D. Electrolytes & Hydration (Sessions >= 60 min, 4+ days/wk, or fat-loss/endurance)
        if (sessionMinutes >= 60 || daysPerWeek >= 4 || goal == TrainingGoal.ENDURANCE || goal == TrainingGoal.FAT_LOSS) {
            items.add(new SupplementItemView(
                    "ELECTROLYTES",
                    tr(resolvedLang, "Eletrólitos (Sódio + Potássio)", "Electrolytes (Sodium + Potassium)", "Electrolitos"),
                    tr(resolvedLang, "Performance", "Performance", "Rendimiento"),
                    "A",
                    tr(resolvedLang, "500–800 mg sódio no treino", "500–800 mg sodium intra-workout", "500–800 mg sodio en entreno"),
                    tr(resolvedLang, "Durante o treino", "During training", "Durante el entreno"),
                    tr(resolvedLang,
                            "Mantém contração muscular, reduz câimbras e evita queda de rendimento.",
                            "Sustains muscle contraction, hydration, and session output.",
                            "Mantiene la hidratación y evita caída de rendimiento."),
                    "electrolytes",
                    List.of("repositor eletrolitico sodio potassio", "eletrólitos em pó intra treino", "isotônico sem açúcar"),
                    tr(resolvedLang, "Sachês ou pó sem açúcar", "Sugar-free electrolyte packets", "Sobres o polvo sin azúcar"),
                    goal == TrainingGoal.ENDURANCE ? 90 : 78
            ));
        }

        // E. Beta-Alanine (High-rep hypertrophy, endurance, or frequent training)
        if (goal == TrainingGoal.ENDURANCE
                || (goal == TrainingGoal.HYPERTROPHY && daysPerWeek >= 4 && level != FitnessLevel.BEGINNER)) {
            items.add(new SupplementItemView(
                    "BETA_ALANINE",
                    tr(resolvedLang, "Beta-Alanina", "Beta-Alanine", "Beta-Alanina"),
                    tr(resolvedLang, "Performance", "Performance", "Rendimiento"),
                    "A",
                    "3,2–4,8g / dia",
                    tr(resolvedLang, "Uso contínuo diário (dividir em 2 doses)", "Daily (split into 2 doses)", "Uso diario (en 2 tomas)"),
                    tr(resolvedLang,
                            "Retarda a fadiga muscular em séries mais longas (10–20 reps).",
                            "Buffers muscle fatigue during higher-rep sets (10–20 reps).",
                            "Retrasa la fatiga en series largas (10–20 reps)."),
                    "beta_alanine",
                    List.of("beta alanina pura 250g", "beta alanina em po sem sabor"),
                    tr(resolvedLang, "Pó puro sem sabor (250g)", "Unflavored pure powder (250g)", "Polvo puro sin sabor (250g)"),
                    80
            ));
        }

        // F. Intra-workout Carbs for long sessions (>= 75 min)
        if (sessionMinutes >= 75 || (goal == TrainingGoal.ENDURANCE && sessionMinutes >= 60)) {
            items.add(new SupplementItemView(
                    "INTRA_CARBS",
                    tr(resolvedLang, "Carboidrato Intra-treino", "Intra-workout Carbs", "Carbohidratos Intra-entreno"),
                    tr(resolvedLang, "Performance", "Performance", "Rendimiento"),
                    "A",
                    "20–30g",
                    tr(resolvedLang, "Diluído em água durante treinos longos", "Sipped during long sessions", "Durante entrenos largos"),
                    tr(resolvedLang,
                            "Mantém glicogênio e energia estáveis em treinos acima de 75 min.",
                            "Sustains energy output in sessions longer than 75 min.",
                            "Mantiene energía estable en sesiones de más de 75 min."),
                    "intra_workout_carbs",
                    List.of("palatinose 300g", "dextrose intra treino", "maltodextrina carboidrato"),
                    tr(resolvedLang, "Palatinose ou Maltodextrina em pó", "Cluster dextrin / Palatinose powder", "Palatinosa o Maltodextrina"),
                    79
            ));
        }

        // G. Joint / Tendon Support when injuries are recorded
        if (!injuries.isEmpty()) {
            items.add(new SupplementItemView(
                    "JOINT_COLLAGEN",
                    tr(resolvedLang, "Colágeno + Vitamina C", "Collagen + Vitamin C", "Colágeno + Vitamina C"),
                    tr(resolvedLang, "Articulações", "Joint Care", "Articulaciones"),
                    "B",
                    tr(resolvedLang, "10–15g colágeno + 50mg vit. C", "10–15g collagen + 50mg vit. C", "10–15g colágeno + 50mg vit. C"),
                    tr(resolvedLang, "45 min antes do treino ou mobilidade", "45 min before training/mobility", "45 min antes de entrenar"),
                    tr(resolvedLang,
                            "Apoio complementar à síntese de tendões e cartilagem nas áreas sensíveis da sua ficha.",
                            "Supports tendon and cartilage remodeling for sensitive joints.",
                            "Apoyo complementario para tendones y articulaciones sensibles."),
                    "joint_collagen",
                    List.of("colageno hidrolisado peptideos vitamina c", "colageno tipo 2 articulacoes uc-ii"),
                    tr(resolvedLang, "Peptídeos em pó + Vit. C (ou Tipo II)", "Hydrolyzed peptides + Vit C", "Péptidos en polvo + Vit. C"),
                    86
            ));
        }

        // H. Omega-3 (EPA/DHA) — joints, high volume, or age >= 35
        if (!injuries.isEmpty() || daysPerWeek >= 4 || age >= 35) {
            items.add(new SupplementItemView(
                    "OMEGA_3",
                    tr(resolvedLang, "Ômega-3 (EPA + DHA)", "Omega-3 (EPA + DHA)", "Omega-3 (EPA + DHA)"),
                    tr(resolvedLang, "Recuperação", "Recovery", "Recuperación"),
                    "B",
                    tr(resolvedLang, "2g/dia (mín. 1000mg EPA+DHA)", "2g/day (1000mg+ EPA+DHA)", "2g/día (1000mg+ EPA+DHA)"),
                    tr(resolvedLang, "Com almoço ou jantar", "With a main meal", "Con una comida principal"),
                    tr(resolvedLang,
                            "Auxilia na recuperação articular e no controle de inflamação pós-treino.",
                            "Supports joint health and post-training inflammation control.",
                            "Apoya la recuperación articular y muscular."),
                    "omega_3",
                    List.of("omega 3 ultra concentrado epa dha", "omega 3 selo ifos 120 capsulas"),
                    tr(resolvedLang, "Cápsulas softgel concentradas (IFOS)", "Concentrated EPA/DHA softgels", "Cápsulas concentradas EPA/DHA"),
                    !injuries.isEmpty() ? 85 : 74
            ));
        }

        // I. Magnesium Bisglycinate — sleep < 7h, high stress, or low recovery
        if (sleepHours < 7.0 || stress == StressLevel.HIGH || recovery == RecoveryCapacity.LOW) {
            items.add(new SupplementItemView(
                    "MAGNESIUM",
                    tr(resolvedLang, "Magnésio Bisglicinato", "Magnesium Glycinate", "Magnesio Bisglicinato"),
                    tr(resolvedLang, "Recuperação", "Recovery", "Recuperación"),
                    "B",
                    "250–350 mg",
                    tr(resolvedLang, "30–60 min antes de dormir", "30–60 min before bed", "30–60 min antes de dormir"),
                    tr(resolvedLang,
                            "Ajuda no relaxamento neuromuscular e na qualidade do sono.",
                            "Supports neuromuscular relaxation and deeper sleep.",
                            "Ayuda en el descanso neuromuscular y la calidad del sueño."),
                    "magnesium_bisglycinate",
                    List.of("magnesio bisglicinato quelato", "magnesio dimalato bisglicinato capsulas"),
                    tr(resolvedLang, "Cápsulas quelato (Bisglicinato)", "Chelated glycinate capsules", "Cápsulas bisglicinato"),
                    87
            ));
        }

        // J. Vitamin D3 (Foundation, especially relevant for women & adults 40+)
        if (sex == Sex.FEMALE || age >= 40 || recovery == RecoveryCapacity.LOW) {
            items.add(new SupplementItemView(
                    "VITAMIN_D3",
                    tr(resolvedLang, "Vitamina D3", "Vitamin D3", "Vitamina D3"),
                    tr(resolvedLang, "Base", "Foundation", "Base"),
                    "B",
                    tr(resolvedLang, "1000–2000 UI/dia (ajustar por exame)", "1000–2000 IU/day (check labs)", "1000–2000 UI/día (según análisis)"),
                    tr(resolvedLang, "Com refeição contendo gorduras boas", "With a meal containing healthy fats", "Con una comida con grasas saludables"),
                    tr(resolvedLang,
                            "Importante para força muscular, saúde óssea e imunidade.",
                            "Key for muscle function, bone density, and immunity.",
                            "Clave para salud ósea, inmunidad y función muscular."),
                    "vitamin_d3",
                    List.of("vitamina d3 2000ui capsulas oleosas", "vitamina d3 + k2 gotas"),
                    tr(resolvedLang, "Cápsulas oleosas 2000 UI", "2000 IU oil softgels", "Cápsulas blandas 2000 UI"),
                    76
            ));
        }

        // Rank recommendations by athlete relevance score descending
        items.sort((a, b) -> Integer.compare(b.relevanceScore(), a.relevanceScore()));

        String athleteProfileTag = resolveAthleteProfileTag(goal, daysPerWeek, sleepSensitive, !injuries.isEmpty());

        List<String> physiologyNotes = new ArrayList<>();
        if (sex == Sex.FEMALE) {
            physiologyNotes.add(tr(resolvedLang,
                    "Atenção a ferro, cálcio e vitamina D em exames de rotina, principalmente em fases de maior volume de treino.",
                    "Check iron, calcium, and vitamin D in routine labs, especially during higher-volume training blocks.",
                    "Controla hierro, calcio y vitamina D en análisis de rutina, sobre todo con alto volumen."));
        }
        if (age >= 50) {
            physiologyNotes.add(tr(resolvedLang,
                    "Distribua ~30–40g de proteína por refeição para otimizar a síntese muscular acima dos 50 anos.",
                    "Aim for ~30–40g protein per meal to optimize muscle protein synthesis over age 50.",
                    "Distribuye ~30–40g de proteína por comida para optimizar la síntesis muscular."));
        }
        if (!injuries.isEmpty()) {
            physiologyNotes.add(tr(resolvedLang,
                    "Suas lesões na ficha já reduzem automaticamente cargas de risco e priorizam exercícios seguros.",
                    "Your recorded injuries automatically filter high-risk movements and scale starting loads.",
                    "Tus lesiones registradas ya filtran ejercicios de riesgo y ajustan las cargas."));
        }

        String disclaimer = tr(resolvedLang,
                "Sugestões educativas baseadas no seu perfil e em diretrizes esportivas (ISSN). Não substituem avaliação com médico ou nutricionista.",
                "Educational guidance calibrated to your profile (ISSN guidelines). Consult a physician or dietitian before starting supplements.",
                "Orientación educativa basada en tu perfil (guías ISSN). Consulta a un médico o nutricionista antes de suplementarte.");

        return new SupplementPlanView(
                dailyProteinGrams,
                BigDecimal.valueOf(proteinPerKg).setScale(1, RoundingMode.HALF_UP).doubleValue(),
                dailyWaterLiters,
                athleteProfileTag,
                detectedSignals,
                items,
                physiologyNotes,
                disclaimer
        );
    }

    private static String resolveAthleteProfileTag(
            TrainingGoal goal,
            int daysPerWeek,
            boolean sleepSensitive,
            boolean hasInjuries
    ) {
        if (hasInjuries) {
            return goal.name() + "_JOINT_CARE";
        }
        if (sleepSensitive) {
            return goal.name() + "_RECOVERY_FOCUS";
        }
        if (daysPerWeek >= 5) {
            return goal.name() + "_HIGH_VOLUME";
        }
        return goal.name() + "_BALANCED";
    }

    private static double resolveWeightKg(BigDecimal weightKg, Sex sex) {
        if (weightKg != null && weightKg.doubleValue() >= 30.0 && weightKg.doubleValue() <= 250.0) {
            return weightKg.doubleValue();
        }
        return sex == Sex.FEMALE ? 60.0 : 75.0;
    }

    private static String tr(AppLanguage lang, String pt, String en, String es) {
        if (lang == AppLanguage.EN) {
            return en;
        }
        if (lang == AppLanguage.ES) {
            return es;
        }
        return pt;
    }

    public record SupplementItemView(
            String code,
            String name,
            String priority,
            String evidenceGrade,
            String dosage,
            String timing,
            String benefit,
            String productCategory,
            List<String> searchKeywords,
            String recommendedFormat,
            int relevanceScore
    ) {
    }

    public record SupplementPlanView(
            int dailyProteinGrams,
            double proteinGramsPerKg,
            double dailyWaterLiters,
            String athleteProfileTag,
            List<String> detectedSignals,
            List<SupplementItemView> items,
            List<String> physiologyNotes,
            String disclaimer
    ) {
    }
}
