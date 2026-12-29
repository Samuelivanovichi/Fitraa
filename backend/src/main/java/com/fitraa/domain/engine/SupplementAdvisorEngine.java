package com.fitraa.domain.engine;

import com.fitraa.domain.engine.InjuryGuardrailEngine.InjuryArea;
import com.fitraa.domain.engine.SportsMedicineKnowledgeEngine.MedicalTrainingProfile;
import com.fitraa.domain.engine.SportsPerformanceCatalog.SportProfile;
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
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Set;

/**
 * Pure domain evidence-based sports supplementation intelligence engine (ISSN / ACSM / ANVISA-aligned).
 *
 * <p>Studies the athlete holistically across:
 * <ul>
 *   <li>Biometrics & metabolic profile (weight, height, BMI, body fat %, age, sex);</li>
 *   <li>Real workout performance telemetry (weekly sets, volume, session duration, average RPE,
 *       early muscular failure rate, average rep zone, adherence, strength plateaus);</li>
 *   <li>Training goal (fat loss/cutting, weight gain/bulking, hypertrophy, maximal strength,
 *       endurance, body recomposition, general health);</li>
 *   <li>Sleep, stress, recovery capacity, and recorded joint/tendon injuries.</li>
 * </ul>
 *
 * <p>Produces both an athlete-calibrated supplement plan and a structured
 * {@link StoreReadinessProfile} (buyer archetype, ranked partner store categories, performance
 * triggers, and strict contraindication guards) ready for future store/partnership integration.
 */
public final class SupplementAdvisorEngine {

    private SupplementAdvisorEngine() {
    }

    public static SupplementPlanView advise(User user, AppLanguage lang) {
        return advise(user, WorkoutPerformanceSignals.empty(), lang);
    }

    public static SupplementPlanView advise(
            User user,
            WorkoutPerformanceSignals rawPerformance,
            AppLanguage lang
    ) {
        AppLanguage resolvedLang = lang != null ? lang : AppLanguage.PT_BR;
        WorkoutPerformanceSignals perf = rawPerformance != null
                ? rawPerformance
                : WorkoutPerformanceSignals.empty();

        Sex sex = user != null ? user.getSex() : null;
        double weightKg = resolveWeightKg(user != null ? user.getWeightKg() : null, sex);
        Double heightCm = (user != null && user.getHeightCm() != null && user.getHeightCm().doubleValue() >= 120.0)
                ? user.getHeightCm().doubleValue()
                : null;
        Double bmi = heightCm != null
                ? BigDecimal.valueOf(weightKg / Math.pow(heightCm / 100.0, 2.0))
                        .setScale(1, RoundingMode.HALF_UP)
                        .doubleValue()
                : null;
        Double bodyFatPct = (user != null && user.getBodyFatPercentage() != null)
                ? user.getBodyFatPercentage().doubleValue()
                : null;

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
        int plannedSessionMin = (user != null && user.getSessionDurationMinutes() != null)
                ? user.getSessionDurationMinutes()
                : 60;
        int effectiveSessionMin = perf.avgSessionDurationMinutes() > 0
                ? Math.max(plannedSessionMin, perf.avgSessionDurationMinutes())
                : plannedSessionMin;

        double sleepHours = (user != null && user.getSleepHoursAvg() != null)
                ? user.getSleepHoursAvg().doubleValue()
                : 7.5;
        StressLevel stress = user != null ? user.getStressLevel() : null;
        RecoveryCapacity recovery = user != null ? user.getRecoveryCapacity() : null;
        Set<InjuryArea> injuries = InjuryGuardrailEngine.parseFlags(
                user != null ? user.getInjuriesLimitations() : List.of()
        );
        MedicalTrainingProfile med = SportsMedicineKnowledgeEngine.evaluateForUser(user);
        boolean medicalStimulantBlocked = med.hypertensionGuard() || med.cardiorespiratoryCaution();
        List<SportProfile> practicedSports = SportsPerformanceCatalog.parseSports(
                user != null ? user.getPracticedSports() : List.of()
        );
        boolean highSweatSport = practicedSports.stream().anyMatch(sp ->
                "CORRIDA".equals(sp.code()) || "FUTEBOL".equals(sp.code()) || "FUTSAL".equals(sp.code())
                        || "CICLISMO".equals(sp.code()) || "FUTEVOLEI_AREIA".equals(sp.code())
                        || "TENIS_BEACH_TENNIS".equals(sp.code()) || "VOLEI".equals(sp.code())
                        || "BASQUETE".equals(sp.code()) || "HANDEBOL".equals(sp.code()));
        boolean combatOrExplosiveSport = practicedSports.stream().anyMatch(sp ->
                "LUTAS_JIU_JITSU".equals(sp.code()) || "VOLEI".equals(sp.code())
                        || "BASQUETE".equals(sp.code()) || "HANDEBOL".equals(sp.code())
                        || "FUTEBOL".equals(sp.code()) || "FUTSAL".equals(sp.code()));

        // Derived metabolic & performance classifications
        boolean hardgainerWeightGain = (bmi != null && bmi < 20.2)
                && (goal == TrainingGoal.HYPERTROPHY || goal == TrainingGoal.STRENGTH || goal == TrainingGoal.ATHLETIC_PERFORMANCE);
        boolean leanBulker = hardgainerWeightGain
                || (bodyFatPct != null && ((sex == Sex.FEMALE && bodyFatPct < 19.0) || (sex != Sex.FEMALE && bodyFatPct < 11.5))
                && (goal == TrainingGoal.HYPERTROPHY || goal == TrainingGoal.STRENGTH));
        boolean cuttingFocus = goal == TrainingGoal.FAT_LOSS
                || (goal == TrainingGoal.BODY_RECOMPOSITION && bmi != null && bmi >= 26.5);
        boolean highFatigue = perf.highFatigueRisk()
                || perf.avgRpe() >= 8.8
                || perf.earlyFailureRate() >= 0.25
                || perf.avgWeeklySets() >= 85;
        boolean sleepSensitive = sleepHours < 6.5 || stress == StressLevel.HIGH || highFatigue;
        boolean highVolumeTrain = daysPerWeek >= 5 || perf.avgWeeklySets() >= 65 || perf.completedWorkouts30d() >= 18;
        boolean longSessions = effectiveSessionMin >= 75;
        boolean strengthZone = goal == TrainingGoal.STRENGTH || (perf.avgRepsPerSet() > 0 && perf.avgRepsPerSet() <= 6.5);
        boolean metabolicRepZone = goal == TrainingGoal.ENDURANCE || perf.avgRepsPerSet() >= 12.0;
        boolean cartilageJointInjury = injuries.contains(InjuryArea.KNEES)
                || injuries.contains(InjuryArea.HIPS)
                || injuries.contains(InjuryArea.ANKLES_FEET)
                || injuries.contains(InjuryArea.SHOULDERS);

        // 1. Daily Protein Target (ISSN 1.6-2.2 g/kg calibrated for goal, sex, age 50+, and high real fatigue/volume)
        double proteinPerKg = switch (goal) {
            case FAT_LOSS, BODY_RECOMPOSITION -> 2.1;
            case HYPERTROPHY, STRENGTH, ATHLETIC_PERFORMANCE -> 1.9;
            case ENDURANCE -> 1.65;
            case GENERAL_HEALTH -> 1.6;
        };
        if (sex == Sex.FEMALE) {
            proteinPerKg -= 0.1;
        }
        if (age >= 50) {
            proteinPerKg += 0.15;
        }
        if (highFatigue || perf.avgWeeklySets() >= 75) {
            proteinPerKg += 0.1;
        }
        proteinPerKg = Math.max(1.5, Math.min(2.3, proteinPerKg));
        int dailyProteinGrams = (int) Math.round((weightKg * proteinPerKg) / 5.0) * 5;

        // 2. Daily Hydration Target (35-45 ml/kg based on training load, sports, & real session duration)
        double mlPerKg = (daysPerWeek >= 5 || longSessions || goal == TrainingGoal.ENDURANCE || highSweatSport) ? 43.0 : 37.0;
        double dailyWaterLiters = BigDecimal.valueOf((weightKg * mlPerKg) / 1000.0)
                .setScale(1, RoundingMode.HALF_UP)
                .doubleValue();

        List<SupplementItemView> items = new ArrayList<>();
        List<String> detectedSignals = new ArrayList<>();
        List<String> performanceInsights = new ArrayList<>();
        List<String> avoidedGuards = new ArrayList<>();

        detectedSignals.add("goal:" + goal.name().toLowerCase());
        detectedSignals.add("level:" + level.name().toLowerCase());
        if (sex != null) detectedSignals.add("sex:" + sex.name().toLowerCase());
        if (bmi != null) detectedSignals.add("bmi:" + bmi);
        detectedSignals.add("freq:" + daysPerWeek + "d_wk");
        for (SportProfile sp : practicedSports) {
            detectedSignals.add("sport:" + sp.code().toLowerCase());
        }
        if (combatOrExplosiveSport) {
            detectedSignals.add("demand:explosive_sport_power");
        }
        if (highSweatSport) {
            detectedSignals.add("demand:high_sweat_electrolytes");
        }
        detectedSignals.add("duration:" + effectiveSessionMin + "min");
        if (sleepHours < 6.5) detectedSignals.add("sleep:short");
        if (stress == StressLevel.HIGH) detectedSignals.add("stress:high");
        if (recovery == RecoveryCapacity.LOW) detectedSignals.add("recovery:low");
        if (age >= 40) detectedSignals.add("age:40_plus");
        if (leanBulker) detectedSignals.add("metabolic:hardgainer_bulk");
        if (cuttingFocus) detectedSignals.add("metabolic:cutting_deficit");
        if (perf.completedWorkouts30d() > 0) detectedSignals.add("telemetry:workouts30d_" + perf.completedWorkouts30d());
        if (perf.avgWeeklySets() >= 65) detectedSignals.add("telemetry:high_weekly_sets");
        if (perf.strengthPlateauDetected()) detectedSignals.add("telemetry:strength_plateau");
        if (highFatigue) detectedSignals.add("telemetry:high_fatigue");
        if (perf.earlyFailureRate() >= 0.25) detectedSignals.add("telemetry:early_failure");
        if (strengthZone && perf.avgRepsPerSet() > 0) detectedSignals.add("telemetry:strength_rep_zone");
        if (metabolicRepZone && perf.avgRepsPerSet() > 0) detectedSignals.add("telemetry:metabolic_rep_zone");
        for (InjuryArea area : injuries) {
            detectedSignals.add("injury:" + area.name().toLowerCase());
        }

        // Performance study insights (for future personalized store copy)
        if (perf.completedWorkouts30d() >= 12) {
            performanceInsights.add(tr(resolvedLang,
                    "Consistência alta: " + perf.completedWorkouts30d() + " treinos concluídos nos últimos 30 dias.",
                    "High consistency: " + perf.completedWorkouts30d() + " workouts completed in the last 30 days.",
                    "Alta constancia: " + perf.completedWorkouts30d() + " entrenos en los últimos 30 días."));
        }
        if (perf.strengthPlateauDetected()) {
            performanceInsights.add(tr(resolvedLang,
                    "Platô de progressão de carga detectado: foco em creatina contínua, aporte proteico e suporte ergogênico.",
                    "Strength progression plateau detected: prioritize daily creatine, protein intake, and ergogenic support.",
                    "Meseta de fuerza detectada: priorizar creatina diaria, proteína y soporte ergogénico."));
        }
        if (highFatigue) {
            performanceInsights.add(tr(resolvedLang,
                    "Fadiga acumulada elevada nos treinos recentes (RPE alto ou falha precoce): priorizar recuperação e reduzir estimulantes.",
                    "Elevated training fatigue detected (high RPE or early failure): prioritize recovery and cap stimulants.",
                    "Fatiga acumulada alta en entrenos recientes: priorizar recuperación y limitar estimulantes."));
        }
        if (leanBulker) {
            performanceInsights.add(tr(resolvedLang,
                    "Perfil metabólico propenso a dificuldade para ganhar peso (IMC baixo): densidade calórica prática favorece ganho de massa.",
                    "Low-BMI hardgainer profile: practical calorie density supports steady lean mass gain.",
                    "Perfil metabólico con dificultad para subir de peso: mayor densidad calórica favorece masa muscular."));
        }
        if (cuttingFocus) {
            performanceInsights.add(tr(resolvedLang,
                    "Objetivo de emagrecimento/definição: priorizar proteína de alta pureza, saciedade e preservação de força.",
                    "Fat-loss/cutting goal: prioritize lean protein purity, satiety, and strength retention.",
                    "Objetivo de pérdida de grasa: priorizar proteína aislada, saciedad y preservación de fuerza."));
        }

        // Safety & store contraindication guardrails
        if (cuttingFocus || (bmi != null && bmi >= 26.0)) {
            avoidedGuards.add("AVOID_MASS_GAINER: Evitar hipercalóricos devido à meta de definição/emagrecimento ou IMC atual.");
        }
        if (sleepSensitive) {
            avoidedGuards.add("CAP_HIGH_STIMULANTS: Evitar pré-treinos e termogênicos com alta cafeína (>150mg) devido a sono curto, estresse ou fadiga acumulada.");
        }
        if (medicalStimulantBlocked) {
            avoidedGuards.add("HYPERTENSION_CARDIO_STIMULANT_BLOCK: Bloquear pré-treinos estimulantes, termogênicos e altas doses de cafeína por cautela cardiovascular/pressórica.");
        }
        if (age < 18) {
            avoidedGuards.add("UNDERAGE_GUARD: Restringir recomendação comercial de estimulantes e termogênicos para menores de 18 anos.");
        }

        // A. Creatine Monohydrate (Tier A — 0.07 g/kg, practical 3g-5g daily)
        int creatineGrams = weightKg < 62.0 ? 3 : (weightKg > 92.0 ? 5 : (int) Math.max(3, Math.min(5, Math.round(weightKg * 0.07))));
        int creatineScore = (strengthZone || perf.strengthPlateauDetected() || combatOrExplosiveSport) ? 99
                : (goal == TrainingGoal.HYPERTROPHY || cuttingFocus) ? 97 : 94;
        String creatineBenefit = perf.strengthPlateauDetected()
                ? tr(resolvedLang,
                        "Essencial para destravar platô de força, elevar ressíntese de ATP e recuperar mais rápido entre séries.",
                        "Essential to break through strength plateaus, boost ATP resynthesis, and recover between sets.",
                        "Esencial para superar mesetas de fuerza y recuperar entre series.")
                : cuttingFocus
                        ? tr(resolvedLang,
                                "Ajuda a preservar força e massa magra enquanto você está em déficit calórico.",
                                "Helps preserve strength and lean mass during a calorie deficit.",
                                "Ayuda a preservar fuerza y masa magra en déficit calórico.")
                        : sex == Sex.FEMALE
                                ? tr(resolvedLang,
                                        "Aumenta força, recuperação entre séries e ajuda a preservar massa magra.",
                                        "Boosts strength, inter-set recovery, and lean mass support.",
                                        "Mejora fuerza, recuperación entre series y masa magra.")
                                : tr(resolvedLang,
                                        "Mais força, volume de treino e recuperação muscular contínua.",
                                        "Supports strength output, training volume, and recovery.",
                                        "Más fuerza, volumen de entreno y recuperación muscular.");
        items.add(new SupplementItemView(
                "CREATINE",
                tr(resolvedLang, "Creatina Monohidratada", "Creatine Monohydrate", "Creatina Monohidrato"),
                tr(resolvedLang, "Essencial", "Essential", "Esencial"),
                "A",
                creatineGrams + "g / dia",
                tr(resolvedLang, "Todos os dias, qualquer horário", "Daily, any time", "Diaria, a cualquier hora"),
                creatineBenefit,
                "creatine_monohydrate",
                List.of("creatina monohidratada 300g", "creatina 100% pura creapure", "creatina micronizada"),
                tr(resolvedLang, "Pó sem sabor (300g)", "Unflavored powder (300g)", "Polvo sin sabor (300g)"),
                creatineScore
        ));

        // B. Whey / Protein Powder (Isolate for cutting/recomp, Concentrate/3W for hypertrophy/bulking)
        int proteinScore = (cuttingFocus || goal == TrainingGoal.HYPERTROPHY || highFatigue) ? 96 : 89;
        boolean preferIsolate = cuttingFocus || goal == TrainingGoal.BODY_RECOMPOSITION;
        items.add(new SupplementItemView(
                "WHEY_PROTEIN",
                preferIsolate
                        ? tr(resolvedLang, "Whey Protein Isolado (ou Vegetal)", "Whey Isolate or Plant Protein", "Proteína Isolada o Vegetal")
                        : tr(resolvedLang, "Whey Protein (ou Proteína Vegetal)", "Whey or Plant Protein", "Proteína Whey o Vegetal"),
                tr(resolvedLang, "Essencial", "Essential", "Esencial"),
                "A",
                tr(resolvedLang, "1 scoop (~25–30g) se faltar na dieta", "1 scoop (~25–30g) as needed", "1 scoop (~25–30g) según dieta"),
                tr(resolvedLang, "Pós-treino ou nos lanches", "Post-workout or snacks", "Post-entreno o meriendas"),
                preferIsolate
                        ? tr(resolvedLang,
                                "Alta proteína com mínimo de calorias/carboidratos para bater ~" + dailyProteinGrams + "g/dia com saciedade.",
                                "High protein with minimal calories to hit ~" + dailyProteinGrams + "g/day while cutting.",
                                "Alta proteína con mínimas calorías para lograr ~" + dailyProteinGrams + "g/día.")
                        : tr(resolvedLang,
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

        // B2. Clean Mass Gainer / Hipercalórico (ONLY for underweight/ectomorph/hardgainer profiles!)
        if (leanBulker && !cuttingFocus) {
            int gainerScore = hardgainerWeightGain ? 92 : 83;
            items.add(new SupplementItemView(
                    "MASS_GAINER",
                    tr(resolvedLang, "Hipercalórico Limpo (Carbo + Proteína)", "Clean Mass Gainer", "Ganador de Masa Limpio"),
                    tr(resolvedLang, "Ganho de Massa", "Mass Gain", "Ganancia de Masa"),
                    "A",
                    tr(resolvedLang, "1 dose (~350–500 kcal) entre refeições", "1 serving (~350–500 kcal) between meals", "1 dosis (~350–500 kcal) entre comidas"),
                    tr(resolvedLang, "Pós-treino ou lanche calórico", "Post-workout or snack", "Post-entreno o merienda"),
                    tr(resolvedLang,
                            "Facilita atingir superávit calórico limpo para ganhar peso e massa muscular sem desconforto gástrico.",
                            "Makes hitting a clean calorie surplus easier to gain lean mass steadily.",
                            "Facilita lograr un superávit calórico limpio para ganar masa muscular."),
                    "mass_gainer",
                    List.of("hipercalorico massa muscular 3kg", "hipercalorico com whey e aveia", "mass gainer limpo"),
                    tr(resolvedLang, "Pó complexo (Aveia + Whey + Palatinose)", "Complex carb + Whey blend (3kg)", "Mezcla de carbohidratos y whey"),
                    gainerScore
            ));
        }

        // B3. Soluble Fiber / Psyllium (For Fat Loss / Cutting satiety support)
        if (cuttingFocus) {
            items.add(new SupplementItemView(
                    "SOLUBLE_FIBER",
                    tr(resolvedLang, "Fibras Solúveis / Psyllium", "Soluble Fiber / Psyllium", "Fibra Soluble / Psyllium"),
                    tr(resolvedLang, "Definição", "Cutting", "Definición"),
                    "B",
                    "5–10g / dia",
                    tr(resolvedLang, "Antes das principais refeições com água", "Before main meals with water", "Antes de comidas principales con agua"),
                    tr(resolvedLang,
                            "Aumenta a saciedade em fases de emagrecimento e melhora o controle glicêmico e intestinal.",
                            "Increases satiety during fat-loss phases and supports glycemic control.",
                            "Aumenta la saciedad en déficit calórico y mejora el control glucémico."),
                    "satiety_fiber",
                    List.of("psyllium em po 250g", "fibra soluvel saciedade", "psyllium capsulas"),
                    tr(resolvedLang, "Pó puro sem sabor ou cápsulas", "Unflavored powder or capsules", "Polvo puro o cápsulas"),
                    82
            ));
        }

        // C. Pre-workout / Caffeine (Weight-calibrated, strictly guarded for hypertension/cardio, poor sleep, high stress, fatigue, or <18)
        if (medicalStimulantBlocked) {
            items.add(new SupplementItemView(
                    "PRE_WORKOUT_STIM_FREE",
                    tr(resolvedLang, "Pré-treino Sem Cafeína (Foco Hidratação e Pump)", "Stim-Free Pre-workout (Caffeine-Free)", "Pre-entreno Sin Cafeína"),
                    tr(resolvedLang, "Performance Segura", "Safe Performance", "Rendimiento Seguro"),
                    "B",
                    "6g Citrulina Malato (0 mg cafeína)",
                    tr(resolvedLang, "30–45 min antes do treino", "30–45 min pre-workout", "30–45 min antes"),
                    tr(resolvedLang,
                            "Opção sem estimulantes para melhorar o fluxo muscular sem elevar pressão arterial ou frequência cardíaca em repouso.",
                            "Caffeine-free option to support blood flow without elevating blood pressure or heart rate.",
                            "Opción sin estimulantes que apoya el rendimiento sin elevar la presión arterial."),
                    "pre_workout_stim_free",
                    List.of("pre treino sem cafeina stim free", "citrulina malato 200g"),
                    tr(resolvedLang, "Pó 100% sem estimulantes (200–300g)", "100% stim-free powder (200–300g)", "Polvo sin estimulantes"),
                    80
            ));
        } else if (sleepSensitive || age < 18) {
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
            if (highVolumeTrain || perf.strengthPlateauDetected() || goal == TrainingGoal.HYPERTROPHY) {
                items.add(new SupplementItemView(
                        "PRE_WORKOUT_STIM_FREE",
                        tr(resolvedLang, "Pré-treino Sem Cafeína (Citrulina + Pump)", "Stim-Free Pre-workout (Citrulline)", "Pre-entreno Sin Cafeína"),
                        tr(resolvedLang, "Performance", "Performance", "Rendimiento"),
                        "B",
                        "6g Citrulina Malato",
                        tr(resolvedLang, "30–45 min antes do treino (ideal à noite)", "30–45 min pre-workout (night-safe)", "30–45 min antes (apto noche)"),
                        tr(resolvedLang,
                                "Melhora fluxo sanguíneo e resistência nas séries sem prejudicar o sono ou elevar o estresse.",
                                "Supports blood flow and training volume without disrupting sleep or elevating stress.",
                                "Mejora flujo sanguíneo y rendimiento sin afectar el sueño."),
                        "pre_workout_stim_free",
                        List.of("pre treino sem cafeina stim free", "citrulina malato 200g", "pre treino noturno pump"),
                        tr(resolvedLang, "Pó sem estimulantes (200–300g)", "Stim-free powder (200–300g)", "Polvo sin estimulantes"),
                        84
                ));
            }
        } else {
            int lowMg = (int) Math.round((weightKg * 3.0) / 10.0) * 10;
            int highMg = Math.min(400, (int) Math.round((weightKg * 4.5) / 10.0) * 10);
            int caffScore = (perf.strengthPlateauDetected() || strengthZone || cuttingFocus) ? 89 : 84;
            items.add(new SupplementItemView(
                    "CAFFEINE",
                    cuttingFocus
                            ? tr(resolvedLang, "Cafeína / Termogênico Limpo", "Caffeine / Clean Thermogenic", "Cafeína / Termogénico")
                            : tr(resolvedLang, "Cafeína / Pré-treino", "Caffeine / Pre-workout", "Cafeína / Pre-entreno"),
                    tr(resolvedLang, "Performance", "Performance", "Rendimiento"),
                    "A",
                    lowMg + "–" + highMg + " mg",
                    tr(resolvedLang, "30–45 min antes · 6h antes de dormir", "30–45 min pre · 6h before bed", "30–45 min antes · 6h antes de dormir"),
                    cuttingFocus
                            ? tr(resolvedLang,
                                    "Sustenta foco, energia e gasto calórico durante treinos em déficit sem perder intensidade.",
                                    "Sustains focus, drive, and workout output during calorie-deficit training.",
                                    "Mantiene energía e intensidad durante déficit calórico.")
                            : tr(resolvedLang,
                                    "Melhora foco, disposição e rendimento em sessões pesadas.",
                                    "Improves focus, drive, and output in heavy sessions.",
                                    "Mejora foco y rendimiento en sesiones exigentes."),
                    cuttingFocus ? "thermogenic_caffeine" : "pre_workout_caffeine",
                    cuttingFocus
                            ? List.of("cafeina 200mg capsulas", "termogenico cafeina cha verde", "pre treino termogenico")
                            : List.of("cafeina 200mg capsulas", "pre treino com beta alanina e cafeina", "pre treino completo"),
                    tr(resolvedLang, "Cápsulas 200mg ou Pré-treino em pó", "200mg capsules or Pre-workout powder", "Cápsulas 200mg o Pre-entreno"),
                    caffScore
            ));
        }

        // C2. Citrulline Malate (High-volume hypertrophy, strength plateau, or advanced training)
        if ((highVolumeTrain || perf.strengthPlateauDetected() || strengthZone) && !sleepSensitive) {
            items.add(new SupplementItemView(
                    "CITRULLINE_MALATE",
                    tr(resolvedLang, "Citrulina Malato", "Citrulline Malate", "Citrulina Malato"),
                    tr(resolvedLang, "Performance", "Performance", "Rendimiento"),
                    "B",
                    "6–8g",
                    tr(resolvedLang, "30–45 min antes do treino", "30–45 min pre-workout", "30–45 min antes de entrenar"),
                    tr(resolvedLang,
                            "Favorece vasodilatação, aporte de nutrientes e ajuda a extrair repetições extras em séries pesadas.",
                            "Supports nitric oxide flow and helps squeeze out extra reps under heavy volume.",
                            "Favorece la vasodilatación y ayuda a rendir mejor en alto volumen."),
                    "citrulline_malate",
                    List.of("citrulina malato pura 200g", "l-citrulina pre treino"),
                    tr(resolvedLang, "Pó puro sem sabor (200g)", "Pure unflavored powder (200g)", "Polvo puro (200g)"),
                    perf.strengthPlateauDetected() ? 86 : 79
            ));
        }

        // D. Electrolytes & Hydration (Sessions >= 60 min, 4+ days/wk, fat-loss, endurance, or high-sweat sports)
        if (effectiveSessionMin >= 60 || daysPerWeek >= 4 || goal == TrainingGoal.ENDURANCE || cuttingFocus || highSweatSport) {
            int elecScore = (goal == TrainingGoal.ENDURANCE || highSweatSport) ? 94 : (longSessions || cuttingFocus ? 84 : 78);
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
                    List.of("repositor eletrolitico sodio potassio", "eletrolitos em po intra treino", "isotonico sem acucar"),
                    tr(resolvedLang, "Sachês ou pó sem açúcar", "Sugar-free electrolyte packets", "Sobres o polvo sin azúcar"),
                    elecScore
            ));
        }

        // E. Beta-Alanine (High-rep hypertrophy, metabolic zone, endurance, or frequent training)
        if (goal == TrainingGoal.ENDURANCE
                || metabolicRepZone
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
                    goal == TrainingGoal.ENDURANCE ? 87 : 81
            ));
        }

        // E2. Beetroot / Dietary Nitrate (Endurance & Athletic Performance)
        if (goal == TrainingGoal.ENDURANCE || goal == TrainingGoal.ATHLETIC_PERFORMANCE) {
            items.add(new SupplementItemView(
                    "BEETROOT_NITRATE",
                    tr(resolvedLang, "Beterraba em Pó / Nitrato", "Beetroot / Dietary Nitrate", "Remolacha / Nitrato"),
                    tr(resolvedLang, "Resistência", "Endurance", "Resistencia"),
                    "A",
                    "400–500 mg nitrato",
                    tr(resolvedLang, "2h antes de treinos longos ou provas", "2h before long sessions", "2h antes de sesiones largas"),
                    tr(resolvedLang,
                            "Melhora a eficiência mitocondrial e a resistência aeróbica em treinos intensos.",
                            "Improves oxygen efficiency and aerobic stamina in demanding sessions.",
                            "Mejora la eficiencia de oxígeno y resistencia aeróbica."),
                    "endurance_nitrate",
                    List.of("beterraba em po concentrada nitrato", "pre treino endurance nitrato"),
                    tr(resolvedLang, "Pó concentrado ou shot", "Concentrated powder or shot", "Polvo concentrado o shot"),
                    84
            ));
        }

        // F. Intra-workout Carbs for long sessions (>= 75 min) or endurance/hardgainer high volume
        if (longSessions || (goal == TrainingGoal.ENDURANCE && effectiveSessionMin >= 60) || (leanBulker && highVolumeTrain)) {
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
                    goal == TrainingGoal.ENDURANCE ? 89 : 80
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
                    List.of("colageno hidrolisado peptideos vitamina c", "colageno peptideos articulacoes"),
                    tr(resolvedLang, "Peptídeos em pó + Vit. C", "Hydrolyzed peptides + Vit C", "Péptidos en polvo + Vit. C"),
                    90
            ));
            if (cartilageJointInjury) {
                items.add(new SupplementItemView(
                        "COLLAGEN_TYPE_II",
                        tr(resolvedLang, "Colágeno Tipo II (UC-II)", "Undenatured Type-II Collagen (UC-II)", "Colágeno Tipo II (UC-II)"),
                        tr(resolvedLang, "Articulações", "Joint Care", "Articulaciones"),
                        "B",
                        "40 mg / dia",
                        tr(resolvedLang, "1 cápsula diária em jejum ou noite", "1 capsule daily", "1 cápsula diaria"),
                        tr(resolvedLang,
                                "Direcionado para conforto articular em joelho, quadril, tornozelo ou ombro sob carga.",
                                "Targeted cartilage comfort for knee, hip, ankle, or shoulder loads.",
                                "Enfocado en confort articular de rodilla, cadera, tobillo u hombro."),
                        "joint_uc2",
                        List.of("colageno tipo 2 uc-ii 40mg", "colageno tipo ii articulacoes 60 capsulas"),
                        tr(resolvedLang, "Cápsulas 40 mg (UC-II)", "40 mg capsules (UC-II)", "Cápsulas 40 mg"),
                        87
                ));
            }
        }

        // H. Omega-3 (EPA/DHA) — joints, high volume, high fatigue, or age >= 35
        if (!injuries.isEmpty() || daysPerWeek >= 4 || age >= 35 || highFatigue) {
            int omegaScore = !injuries.isEmpty() ? 89 : (highFatigue ? 84 : 75);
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
                    omegaScore
            ));
        }

        // I. Magnesium Bisglycinate — sleep < 7h, high stress, low recovery, or high real fatigue
        if (sleepHours < 7.0 || stress == StressLevel.HIGH || recovery == RecoveryCapacity.LOW || highFatigue) {
            int magScore = (sleepHours < 6.5 || highFatigue) ? 92 : 87;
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
                    magScore
            ));
        }

        // J. Vitamin D3 (Foundation, women, adults 40+, injuries, or low recovery)
        if (sex == Sex.FEMALE || age >= 40 || recovery == RecoveryCapacity.LOW || !injuries.isEmpty()) {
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
                    77
            ));
        }

        // Rank recommendations by athlete relevance score descending
        items.sort((a, b) -> Integer.compare(b.relevanceScore(), a.relevanceScore()));

        String athleteProfileTag = resolveAthleteProfileTag(goal, daysPerWeek, sleepSensitive, !injuries.isEmpty());
        String buyerArchetype = resolveBuyerArchetype(
                goal, leanBulker, cuttingFocus, highFatigue, !injuries.isEmpty(), perf.strengthPlateauDetected(), highVolumeTrain
        );

        Set<String> storeCategories = new LinkedHashSet<>();
        for (SupplementItemView item : items) {
            storeCategories.add(item.productCategory());
        }

        String studySummary = buildStudySummary(
                resolvedLang, goal, leanBulker, cuttingFocus, highFatigue, !injuries.isEmpty(),
                perf.strengthPlateauDetected(), dailyProteinGrams, items
        );

        StoreReadinessProfile storeProfile = new StoreReadinessProfile(
                buyerArchetype,
                studySummary,
                List.copyOf(storeCategories),
                List.copyOf(avoidedGuards),
                List.copyOf(performanceInsights),
                bmi,
                perf.completedWorkouts30d(),
                perf.avgWeeklySets(),
                perf.avgRpe()
        );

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
                "Sugestões educativas baseadas no seu perfil, desempenho nos treinos e diretrizes esportivas (ISSN). Não substituem avaliação com médico ou nutricionista.",
                "Educational guidance calibrated to your profile and training performance (ISSN guidelines). Consult a physician or dietitian before starting supplements.",
                "Orientación educativa basada en tu perfil y rendimiento (guías ISSN). Consulta a un médico o nutricionista antes de suplementarte.");

        return new SupplementPlanView(
                dailyProteinGrams,
                BigDecimal.valueOf(proteinPerKg).setScale(1, RoundingMode.HALF_UP).doubleValue(),
                dailyWaterLiters,
                athleteProfileTag,
                detectedSignals,
                items,
                physiologyNotes,
                disclaimer,
                storeProfile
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

    private static String resolveBuyerArchetype(
            TrainingGoal goal,
            boolean leanBulker,
            boolean cuttingFocus,
            boolean highFatigue,
            boolean hasInjuries,
            boolean strengthPlateau,
            boolean highVolumeTrain
    ) {
        if (hasInjuries) return "JOINT_REHAB_ATHLETE";
        if (leanBulker) return "HARDGAINER_WEIGHT_GAIN";
        if (cuttingFocus) return "CUTTING_FAT_LOSS";
        if (highFatigue) return "HIGH_FATIGUE_RECOVERY";
        if (strengthPlateau) return "STRENGTH_PLATEAU_BREAKER";
        if (goal == TrainingGoal.ENDURANCE) return "ENDURANCE_PERFORMANCE";
        if (highVolumeTrain) return "HYPERTROPHY_HIGH_VOLUME";
        if (goal == TrainingGoal.STRENGTH) return "STRENGTH_BUILDER";
        return "BALANCED_ESSENTIALS";
    }

    private static String buildStudySummary(
            AppLanguage lang,
            TrainingGoal goal,
            boolean leanBulker,
            boolean cuttingFocus,
            boolean highFatigue,
            boolean hasInjuries,
            boolean strengthPlateau,
            int dailyProteinGrams,
            List<SupplementItemView> items
    ) {
        String topNames = items.stream()
                .limit(3)
                .map(SupplementItemView::name)
                .reduce((a, b) -> a + ", " + b)
                .orElse("Creatina, Proteína");
        if (lang == AppLanguage.EN) {
            return "Profile analyzed (" + goal.name().toLowerCase() + "): daily protein target ~" + dailyProteinGrams
                    + "g. Top matched categories: " + topNames + ".";
        }
        StringBuilder sb = new StringBuilder();
        sb.append("Perfil estudado (meta: ").append(goalLabelPt(goal)).append(", proteína alvo ~")
                .append(dailyProteinGrams).append("g/dia");
        if (leanBulker) sb.append(", perfil ganho de peso/superávit");
        if (cuttingFocus) sb.append(", foco em definição e saciedade");
        if (hasInjuries) sb.append(", proteção articular ativa");
        if (highFatigue) sb.append(", foco em recuperação e controle de estimulantes");
        if (strengthPlateau) sb.append(", suporte contra platô de carga");
        sb.append("). Principais indicações de afinidade: ").append(topNames).append(".");
        return sb.toString();
    }

    private static String goalLabelPt(TrainingGoal goal) {
        return switch (goal) {
            case FAT_LOSS -> "emagrecimento";
            case BODY_RECOMPOSITION -> "recomposição corporal";
            case HYPERTROPHY -> "hipertrofia";
            case STRENGTH -> "força máxima";
            case ENDURANCE -> "resistência";
            case ATHLETIC_PERFORMANCE -> "performance atlética";
            case GENERAL_HEALTH -> "saúde e condicionamento";
        };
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

    /**
     * Real training performance telemetry aggregated from recent TrainingLogs and WorkoutSetLogs.
     */
    public record WorkoutPerformanceSignals(
            int completedWorkouts30d,
            int plannedWorkouts30d,
            double adherenceRate,
            int avgWeeklySets,
            double avgWeeklyVolumeKg,
            int avgSessionDurationMinutes,
            double avgRpe,
            double earlyFailureRate,
            double avgRepsPerSet,
            boolean strengthPlateauDetected,
            boolean highFatigueRisk
    ) {
        public static WorkoutPerformanceSignals empty() {
            return new WorkoutPerformanceSignals(0, 0, 0.0, 0, 0.0, 0, 0.0, 0.0, 0.0, false, false);
        }
    }

    /**
     * Backend-only structured profile prepared for future Fitraa Store / partner recommendations.
     */
    public record StoreReadinessProfile(
            String buyerArchetype,
            String studySummary,
            List<String> priorityStoreCategories,
            List<String> avoidedOrGuardedCategories,
            List<String> performanceInsights,
            Double bmi,
            int completedWorkouts30d,
            int avgWeeklySets,
            double avgRpe
    ) {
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
            String disclaimer,
            StoreReadinessProfile storeProfile
    ) {
    }
}
