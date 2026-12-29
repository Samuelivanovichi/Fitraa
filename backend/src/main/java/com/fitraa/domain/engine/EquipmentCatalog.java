package com.fitraa.domain.engine;

import com.fitraa.domain.model.AppLanguage;
import com.fitraa.domain.model.Exercise;
import java.text.Normalizer;
import java.util.Collection;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Locale;
import java.util.Set;

/**
 * Authoritative catalog and biomechanical exercise-matching engine for:
 * 1) Conventional commercial gym machines/stations that the user marks as MISSING ("Configurar Academia")
 * 2) Home workout gear that the user marks as AVAILABLE ("Configurar Casa")
 *
 * Every code maps deterministically to real exercises in the 1,324-exercise catalog so the AI
 * never prescribes an unavailable gym machine and maximizes all equipment the user owns at home.
 */
public final class EquipmentCatalog {

    public record EquipmentItemView(
            String code,
            String category,
            String categoryLabel,
            String name,
            String description,
            String iconKey
    ) {
    }

    public record EquipmentCatalogView(
            List<EquipmentItemView> gymEquipment,
            List<EquipmentItemView> homeEquipment
    ) {
    }

    private EquipmentCatalog() {
    }

    public static EquipmentCatalogView getCatalog(AppLanguage lang) {
        AppLanguage l = lang != null ? lang : AppLanguage.PT_BR;
        return new EquipmentCatalogView(buildGymItems(l), buildHomeItems(l));
    }

    // =========================================================================
    // 1. GYM EQUIPMENT CATALOG (36 Conventional Commercial Gym Stations)
    //    User marks what their gym DOES NOT HAVE.
    // =========================================================================
    private static List<EquipmentItemView> buildGymItems(AppLanguage l) {
        String legs = tr(l, "Pernas e Glúteos", "Legs & Glutes", "Piernas y Glúteos");
        String push = tr(l, "Peito e Ombros", "Chest & Shoulders", "Pecho y Hombros");
        String back = tr(l, "Costas", "Back", "Espalda");
        String arms = tr(l, "Braços e Abdômen", "Arms & Core", "Brazos y Abdomen");
        String free = tr(l, "Polias, Barras e Pesos Livres", "Cables, Barbells & Free Weights", "Poleas, Barras y Pesos Libres");
        String acc = tr(l, "Acessórios e Cardio", "Accessories & Cardio", "Accesorios y Cardio");

        return List.of(
                // --- Pernas e Glúteos ---
                item("leg_press", "LEGS", legs,
                        tr(l, "Leg Press (45° / Horizontal)", "Leg Press (45° / Horizontal)", "Prensa de Piernas"),
                        tr(l, "Plataforma inclinada ou horizontal para quadríceps e glúteos", "Sled or horizontal leg press machine", "Prensa inclinada u horizontal"),
                        "legs"),
                item("hack_squat", "LEGS", legs,
                        tr(l, "Hack Agachamento (Hack Machine)", "Hack Squat Machine", "Máquina Hack"),
                        tr(l, "Agachamento guiado inclinado com apoio nas costas", "Angled sled hack squat machine", "Sentadilla Hack guiada"),
                        "legs"),
                item("leg_extension", "LEGS", legs,
                        tr(l, "Cadeira Extensora", "Leg Extension Machine", "Extensión de Cuádriceps"),
                        tr(l, "Máquina sentada para isolamento de quadríceps", "Seated quadriceps extension machine", "Máquina sentada de cuádriceps"),
                        "legs"),
                item("lying_leg_curl", "LEGS", legs,
                        tr(l, "Mesa Flexora (Deitada)", "Lying Leg Curl Machine", "Curl Femoral Acostado"),
                        tr(l, "Flexão de joelhos deitado de bruços para posteriores", "Prone hamstring curl machine", "Máquina de isquiotibiais acostado"),
                        "legs"),
                item("seated_leg_curl", "LEGS", legs,
                        tr(l, "Cadeira Flexora (Sentada)", "Seated Leg Curl Machine", "Curl Femoral Sentado"),
                        tr(l, "Flexão de joelhos sentado com alto alongamento posterior", "Seated hamstring curl machine", "Máquina de isquiotibiais sentado"),
                        "legs"),
                item("hip_abductor", "LEGS", legs,
                        tr(l, "Cadeira Abdutora", "Hip Abduction Machine", "Máquina Abductora"),
                        tr(l, "Abertura de pernas sentado para glúteo médio", "Seated hip abduction machine for glute medius", "Abducción de cadera sentado"),
                        "legs"),
                item("hip_adductor", "LEGS", legs,
                        tr(l, "Cadeira Adutora", "Hip Adduction Machine", "Máquina Aductora"),
                        tr(l, "Fechamento de pernas sentado para parte interna da coxa", "Seated hip adduction machine for inner thighs", "Aducción de cadera sentado"),
                        "legs"),
                item("calf_machine", "LEGS", legs,
                        tr(l, "Máquina de Panturrilha (Sentada / Em pé)", "Calf Raise Machine (Seated / Standing)", "Máquina de Pantorrillas"),
                        tr(l, "Gêmeos sentado (sóleo) ou máquina de panturrilha em pé", "Dedicated seated or standing calf machine", "Pantorrilla sentado o de pie"),
                        "legs"),
                item("hip_thrust_machine", "LEGS", legs,
                        tr(l, "Máquina de Glúteo / Elevação Pélvica", "Hip Thrust / Glute Machine", "Máquina de Glúteo"),
                        tr(l, "Aparelho específico para extensão de quadril e glúteos", "Dedicated glute bridge or hip extension machine", "Máquina dedicada de glúteos"),
                        "legs"),

                // --- Peito e Ombros ---
                item("chest_press_machine", "PUSH", push,
                        tr(l, "Supino Máquina / Articulado", "Chest Press Machine", "Press de Pecho en Máquina"),
                        tr(l, "Supino reto, inclinado ou declinado articulado/guiado", "Seated or leverage chest press station", "Press de pecho guiado o articulado"),
                        "chest"),
                item("peck_deck", "PUSH", push,
                        tr(l, "Peck Deck / Voador", "Peck Deck / Fly Machine", "Peck Deck / Mariposa"),
                        tr(l, "Crucifixo máquina (também usado para crucifixo inverso)", "Seated chest fly and rear delt machine", "Máquina de aperturas y deltoide posterior"),
                        "chest"),
                item("shoulder_press_machine", "PUSH", push,
                        tr(l, "Desenvolvimento Máquina", "Shoulder Press Machine", "Press de Hombro en Máquina"),
                        tr(l, "Aparelho guiado ou articulado para ombros", "Seated leverage or selectorized shoulder press", "Máquina de press militar"),
                        "shoulders"),
                item("lateral_raise_machine", "PUSH", push,
                        tr(l, "Elevação Lateral Máquina", "Lateral Raise Machine", "Elevación Lateral Máquina"),
                        tr(l, "Aparelho específico para deltoide lateral", "Dedicated machine for side deltoids", "Máquina dedicada a hombro lateral"),
                        "shoulders"),
                item("bench_adjustable", "PUSH", push,
                        tr(l, "Bancos Reguláveis (Reto / Inclinado)", "Adjustable Benches (Flat / Incline)", "Bancos Regulables"),
                        tr(l, "Bancos livres para supino, crucifixo e remadas apoiadas", "Flat, incline and decline weight benches", "Bancos planos e inclinados"),
                        "bench"),
                item("dip_station", "PUSH", push,
                        tr(l, "Paralelas (Mergulho)", "Parallel Dip Station", "Barras Paralelas"),
                        tr(l, "Barras paralelas para mergulho de peitoral e tríceps", "Dip bars for chest and triceps dips", "Paralelas para fondos"),
                        "chest"),

                // --- Costas ---
                item("lat_pulldown", "BACK", back,
                        tr(l, "Puxada Alta (Pulley)", "Lat Pulldown Station", "Jalón al Pecho (Polea Alta)"),
                        tr(l, "Polia superior com apoio de joelhos para dorsais", "High pulley lat pulldown machine", "Estación de jalón dorsal"),
                        "back"),
                item("seated_cable_row", "BACK", back,
                        tr(l, "Remada Baixa (Polia)", "Seated Cable Row", "Remo Bajo en Polea"),
                        tr(l, "Polia baixa sentada com triângulo ou barra", "Low cable seated row station", "Estación de remo sentado en polea"),
                        "back"),
                item("leverage_row", "BACK", back,
                        tr(l, "Remada Articulada / Cavalinho (T-Bar)", "Leverage / T-Bar Row Machine", "Remo Articulado / Barra T"),
                        tr(l, "Remada máquina com apoio de peito ou cavalinho", "Chest-supported leverage or T-bar row machine", "Remo con apoyo de pecho o barra T"),
                        "back"),
                item("pullup_bar", "BACK", back,
                        tr(l, "Barra Fixa", "Pull-Up Bar", "Barra de Dominadas"),
                        tr(l, "Barra superior para barra fixa pronada ou supinada", "Overhead bar for pull-ups and chin-ups", "Barra fija para dominadas"),
                        "back"),
                item("graviton", "BACK", back,
                        tr(l, "Graviton (Barra/Paralela Assistida)", "Assisted Pull-Up / Dip (Graviton)", "Máquina Asistida (Graviton)"),
                        tr(l, "Aparelho com contrapeso para facilitar barra fixa e mergulho", "Counterweight assisted pull-up and dip machine", "Dominadas y fondos asistidos"),
                        "back"),
                item("back_extension_bench", "BACK", back,
                        tr(l, "Banco Romano / Hiperextensão", "Back Extension Bench", "Banco de Hiperextensiones"),
                        tr(l, "Banco 45° ou máquina para eretores da coluna e glúteos", "Roman chair or back extension machine", "Banco romano para lumbares y glúteos"),
                        "back"),

                // --- Braços e Abdômen ---
                item("preacher_bench", "ARMS", arms,
                        tr(l, "Banco Scott / Rosca Scott", "Preacher Curl Bench / Machine", "Banco Scott"),
                        tr(l, "Apoio inclinado de braços para bíceps isolado", "Preacher curl bench or machine", "Banco o máquina de curl predicador"),
                        "arms"),
                item("bicep_curl_machine", "ARMS", arms,
                        tr(l, "Máquina de Bíceps", "Bicep Curl Machine", "Máquina de Bíceps"),
                        tr(l, "Rosca articulada ou guiada em máquina", "Selectorized or plate-loaded bicep machine", "Máquina guiada de bíceps"),
                        "arms"),
                item("tricep_machine", "ARMS", arms,
                        tr(l, "Máquina de Tríceps", "Triceps Extension / Dip Machine", "Máquina de Tríceps"),
                        tr(l, "Extensão de tríceps ou mergulho sentado em máquina", "Dedicated seated triceps machine", "Máquina sentada de tríceps"),
                        "arms"),
                item("ab_machine", "ARMS", arms,
                        tr(l, "Máquina Abdominal", "Ab Crunch Machine", "Máquina Abdominal"),
                        tr(l, "Aparelho articulado para flexão abdominal com carga", "Seated weighted abdominal crunch machine", "Abdominal guiado con peso"),
                        "core"),

                // --- Polias, Barras e Pesos Livres ---
                item("cable_crossover", "FREE", free,
                        tr(l, "Cross Over / Polias Reguláveis", "Cable Crossover / Functional Trainer", "Cruce de Poleas"),
                        tr(l, "Colunas de polias ajustáveis para peito, braços, ombros e glúteo", "Dual adjustable cable crossover station", "Estación de poleas ajustables"),
                        "cable"),
                item("smith_machine", "FREE", free,
                        tr(l, "Smith (Barra Guiada)", "Smith Machine", "Máquina Smith"),
                        tr(l, "Barra presa a trilhos verticais para agachamento e supino", "Guided vertical track barbell machine", "Barra guiada multipower"),
                        "barbell"),
                item("power_rack", "FREE", free,
                        tr(l, "Gaiola / Suporte de Agachamento", "Squat Rack / Power Cage", "Jaula de Sentadilla"),
                        tr(l, "Suporte seguro para agachamento livre e desenvolvimento com barra", "Power rack or squat stands for free barbell", "Soporte de sentadilla libre"),
                        "barbell"),
                item("barbell", "FREE", free,
                        tr(l, "Barra Reta / Olímpica", "Barbell & Weight Plates", "Barra Olímpica y Discos"),
                        tr(l, "Barras livres para supino, terra, remada e agachamento", "Straight and Olympic barbells", "Barras rectas y olímpicas"),
                        "barbell"),
                item("ez_bar", "FREE", free,
                        tr(l, "Barra W (Barra EZ)", "EZ Curl Bar", "Barra Z"),
                        tr(l, "Barra angulada confortável para roscas e tríceps testa", "Angled EZ bar for arm exercises", "Barra curva para brazos"),
                        "barbell"),
                item("trap_bar", "FREE", free,
                        tr(l, "Barra Hexagonal (Trap Bar)", "Trap / Hex Bar", "Barra Hexagonal"),
                        tr(l, "Barra fechada para levantamento terra neutro e encolhimento", "Hexagonal bar for deadlifts and shrugs", "Barra hexagonal para peso muerto"),
                        "barbell"),
                item("dumbbells", "FREE", free,
                        tr(l, "Halteres", "Dumbbells", "Mancuernas"),
                        tr(l, "Jogo de halteres livres para exercícios uni e bilaterais", "Full rack of free dumbbells", "Juego completo de mancuernas"),
                        "dumbbell"),

                // --- Acessórios e Cardio ---
                item("kettlebell", "ACC", acc,
                        tr(l, "Kettlebells", "Kettlebells", "Pesas Rusas (Kettlebells)"),
                        tr(l, "Pesos com alça para swings, agachamentos e condicionamento", "Cast-iron kettlebells", "Pesas rusas"),
                        "kettlebell"),
                item("resistance_bands", "ACC", acc,
                        tr(l, "Elásticos / Superbands", "Resistance Bands", "Bandas Elásticas"),
                        tr(l, "Faixas elásticas para aquecimento, mobilidade e assistência", "Loop bands and mini-bands", "Bandas de resistencia"),
                        "band"),
                item("ab_wheel", "ACC", acc,
                        tr(l, "Roda Abdominal", "Ab Wheel Roller", "Rueda Abdominal"),
                        tr(l, "Roda para core anti-extensão", "Abdominal rollout wheel", "Rueda para core"),
                        "core"),
                item("cardio_machines", "ACC", acc,
                        tr(l, "Aparelhos de Cardio (Esteira / Bike / Escada)", "Cardio Machines (Treadmill / Bike / Stair)", "Máquinas de Cardio"),
                        tr(l, "Esteira, bicicleta ergométrica, elíptico e simulador de escada", "Treadmill, stationary bike, elliptical, stair climber", "Cinta, bicicleta, elíptica y escaladora"),
                        "cardio")
        );
    }

    // =========================================================================
    // 2. HOME EQUIPMENT CATALOG (22 Common Home Gear Items)
    //    User marks what they HAVE AT HOME. Bodyweight floor/wall is ALWAYS included.
    // =========================================================================
    private static List<EquipmentItemView> buildHomeItems(AppLanguage l) {
        String weights = tr(l, "Pesos Livres", "Free Weights", "Pesos Libres");
        String bands = tr(l, "Elásticos e Suspensão", "Bands & Suspension", "Bandas y Suspensión");
        String bars = tr(l, "Barras e Apoios", "Bars & Benches", "Barras y Soportes");
        String core = tr(l, "Core, Mobilidade e Cardio", "Core, Mobility & Cardio", "Core, Movilidad y Cardio");

        return List.of(
                // --- Pesos Livres ---
                item("home_dumbbells", "WEIGHTS", weights,
                        tr(l, "Halteres (Fixos ou Ajustáveis)", "Dumbbells (Fixed or Adjustable)", "Mancuernas"),
                        tr(l, "Par de halteres ou barras curtas com anilhas", "Pair of dumbbells for full-body training", "Par de mancuernas para todo el cuerpo"),
                        "dumbbell"),
                item("home_barbell", "WEIGHTS", weights,
                        tr(l, "Barra Reta + Anilhas", "Barbell & Plates", "Barra Recta + Discos"),
                        tr(l, "Barra longa com anilhas para compostos pesados em casa", "Straight or Olympic bar with plates", "Barra con discos para básicos"),
                        "barbell"),
                item("home_ez_bar", "WEIGHTS", weights,
                        tr(l, "Barra W (EZ)", "EZ Curl Bar", "Barra Z"),
                        tr(l, "Barra angulada para bíceps, tríceps e remadas", "Angled bar for comfortable arm work", "Barra curva para brazos"),
                        "barbell"),
                item("home_kettlebell", "WEIGHTS", weights,
                        tr(l, "Kettlebell", "Kettlebell", "Kettlebell"),
                        tr(l, "Excelente para agachamento goblet, swing, remada e ombros", "Versatile for goblet squats, swings and presses", "Ideal para sentadilla goblet y swings"),
                        "kettlebell"),
                item("home_plates_backpack", "WEIGHTS", weights,
                        tr(l, "Colete de Peso / Mochila / Anilhas", "Weighted Vest / Plates / Backpack", "Chaleco de Peso / Discos"),
                        tr(l, "Sobrecarga extra para flexões, barra fixa e agachamentos", "Extra load for weighted bodyweight drills", "Carga adicional para calistenia"),
                        "dumbbell"),
                item("home_ankle_weights", "WEIGHTS", weights,
                        tr(l, "Caneleiras de Peso", "Ankle Weights", "Tobilleras con Peso"),
                        tr(l, "Carga extra para glúteos, abdução, adução e abdômen", "Added resistance for glutes, hips and core", "Resistencia extra para glúteos y piernas"),
                        "legs"),

                // --- Elásticos e Suspensão ---
                item("home_resistance_bands", "BANDS", bands,
                        tr(l, "Elásticos / Superbands (Longos)", "Long Resistance Bands / Superbands", "Bandas Elásticas Largas"),
                        tr(l, "Ótimos para remadas, puxadas, empurradas e reabilitação", "Full-length loop bands for pulls, presses and rehab", "Bandas largas para tirones y rehabilitación"),
                        "band"),
                item("home_minibands", "BANDS", bands,
                        tr(l, "Mini Bands (Faixas Circulares)", "Mini Loop Bands", "Mini Bandas"),
                        tr(l, "Ideais para glúteo médio, abdução, manguito e joelhos", "Circular bands for glutes, hips and knee stability", "Ideales para glúteo medio y rodillas"),
                        "band"),
                item("home_tube_bands", "BANDS", bands,
                        tr(l, "Extensor Elástico com Pegadores", "Tube Bands with Handles / Door Anchor", "Bandas con Agarres"),
                        tr(l, "Simula polias de academia (puxada, tríceps, rosca, crucifixo)", "Simulates cable exercises using a door anchor", "Simula ejercicios de polea en casa"),
                        "band"),
                item("home_trx", "BANDS", bands,
                        tr(l, "Fita de Suspensão (TRX)", "Suspension Trainer (TRX)", "Entrenador en Suspensión (TRX)"),
                        tr(l, "Remadas suspensas, flexões instáveis, posterior e core", "Inverted rows, suspended push-ups and core work", "Remos suspendidos y trabajo de core"),
                        "cable"),

                // --- Barras e Apoios ---
                item("home_pullup_bar", "BARS", bars,
                        tr(l, "Barra Fixa (Porta ou Parede)", "Pull-Up Bar (Doorway / Wall)", "Barra de Dominadas"),
                        tr(l, "Barra fixa pronada/supinada e elevação de pernas pendurado", "Pull-ups, chin-ups and hanging leg raises", "Dominadas y abdomen colgado"),
                        "back"),
                item("home_bench", "BARS", bars,
                        tr(l, "Banco de Supino / Banco Regulável", "Flat or Adjustable Weight Bench", "Banco de Pesas"),
                        tr(l, "Permite supinos, remada apoiada, búlgaro e elevação pélvica", "Unlocks bench press, supported rows and split squats", "Para press, remos apoyados y búlgara"),
                        "bench"),
                item("home_dip_bars", "BARS", bars,
                        tr(l, "Paralelas / Parallettes / Apoio de Flexão", "Dip Bars / Parallettes", "Barras Paralelas"),
                        tr(l, "Mergulho, remada australiana, L-sit e flexões com mais amplitude", "Dips, inverted rows and deep push-ups", "Fondos, remos invertidos y flexiones profundas"),
                        "chest"),
                item("home_box_step", "BARS", bars,
                        tr(l, "Step / Caixa Firme / Banco", "Step / Plyo Box / Sturdy Bench", "Step / Cajón"),
                        tr(l, "Para step-up, búlgaro, panturrilha em degrau e tríceps banco", "For split squats, step-ups, calf raises and bench dips", "Para step-up, búlgara y pantorrilla"),
                        "legs"),
                item("home_squat_rack", "BARS", bars,
                        tr(l, "Suporte / Cavalete de Agachamento", "Squat Rack / Stands", "Soporte de Sentadilla"),
                        tr(l, "Permite agachamento livre e supino com barra em segurança", "Safe rack for heavy barbell squats and presses", "Soporte seguro para sentadilla con barra"),
                        "barbell"),

                // --- Core, Mobilidade e Cardio ---
                item("home_ab_wheel", "CORE", core,
                        tr(l, "Roda Abdominal", "Ab Wheel Roller", "Rueda Abdominal"),
                        tr(l, "Fortalecimento intenso de core anti-extensão", "High-tension anti-extension core training", "Core de alta tensión anti-extensión"),
                        "core"),
                item("home_swiss_ball", "CORE", core,
                        tr(l, "Bola Suíça (Bola de Pilates)", "Stability / Swiss Ball", "Pelota Suiza"),
                        tr(l, "Flexão de posterior na bola, core, alongamento e lombar", "Hamstring curls, core stability and spine mobility", "Estabilidad de core, posteriores y movilidad"),
                        "core"),
                item("home_medicine_ball", "CORE", core,
                        tr(l, "Medicine Ball / Bola com Peso", "Medicine Ball", "Balón Medicinal"),
                        tr(l, "Core rotacional, arremessos e sobrecarga funcional", "Rotational core and conditioning work", "Core rotacional y funcional"),
                        "core"),
                item("home_foam_roller", "CORE", core,
                        tr(l, "Rolo de Liberação (Foam Roller)", "Foam Roller", "Rodillo de Espuma"),
                        tr(l, "Mobilidade torácica, lombar, quadril e liberação miofascial", "Thoracic/hip mobility and myofascial release", "Movilidad torácica y liberación miofascial"),
                        "core"),
                item("home_jump_rope", "CORE", core,
                        tr(l, "Corda de Pular", "Jump Rope", "Cuerda para Saltar"),
                        tr(l, "Aquecimento cardiovascular e condicionamento metabólico", "Cardio warm-up and conditioning", "Calentamiento y cardio"),
                        "cardio"),
                item("home_bosu", "CORE", core,
                        tr(l, "Meia Bola BOSU / Disco de Equilíbrio", "BOSU Ball / Balance Disc", "BOSU / Disco de Equilibrio"),
                        tr(l, "Propriocepção de tornozelo/joelho e estabilidade", "Ankle/knee proprioception and balance", "Propiocepción de tobillo y rodilla"),
                        "core"),
                item("home_cardio_bike", "CORE", core,
                        tr(l, "Bicicleta Ergométrica / Esteira", "Stationary Bike / Treadmill", "Bicicleta / Cinta"),
                        tr(l, "Aquecimento articular de baixo impacto e aeróbico", "Low-impact cardio warm-up and endurance", "Calentamiento articular de bajo impacto"),
                        "cardio")
        );
    }

    // =========================================================================
    // 3. GYM EXCLUSION MATCHER (Returns false if exercise requires a MISSING gym machine)
    // =========================================================================
    public static boolean isAllowedInGym(Exercise ex, Collection<String> missingGymRaw) {
        if (ex == null || missingGymRaw == null || missingGymRaw.isEmpty()) {
            return true;
        }
        Set<String> missing = normalizeSet(missingGymRaw);
        if (missing.isEmpty()) {
            return true;
        }

        String eq = normalize(ex.getEquipment());
        String name = normalize(ex.getNameEn());

        // --- Direct equipment families ---
        if (missing.contains("smith_machine") && eq.equals("smith machine")) {
            return false;
        }
        if (missing.contains("ez_bar") && eq.equals("ez barbell")) {
            return false;
        }
        if (missing.contains("trap_bar") && (eq.equals("trap bar") || name.contains("trap bar"))) {
            return false;
        }
        if (missing.contains("dumbbells") && eq.equals("dumbbell")) {
            return false;
        }
        if (missing.contains("kettlebell") && eq.equals("kettlebell")) {
            return false;
        }
        if (missing.contains("resistance_bands") && (eq.equals("band") || eq.equals("resistance band"))) {
            return false;
        }
        if (missing.contains("ab_wheel") && (eq.equals("wheel roller") || name.contains("wheel roller") || name.contains("ab roller"))) {
            return false;
        }
        if (missing.contains("barbell") && (eq.equals("barbell") || eq.equals("olympic barbell"))) {
            return false;
        }
        if (missing.contains("cardio_machines")
                && (eq.equals("stationary bike") || eq.equals("elliptical machine") || eq.equals("stepmill machine")
                || eq.equals("skierg machine") || eq.equals("upper body ergometer") || name.contains("treadmill") || name.contains("cycle cross"))) {
            return false;
        }

        // --- Legs & Glutes machines ---
        if (missing.contains("leg_press") && name.contains("leg press")) {
            return false;
        }
        if (missing.contains("hack_squat") && name.contains("hack")) {
            return false;
        }
        if (missing.contains("leg_extension") && name.contains("leg extension")) {
            return false;
        }
        if (missing.contains("lying_leg_curl") && (name.contains("lying leg curl") || name.contains("lying two-one leg curl") || name.contains("kneeling leg curl"))) {
            return false;
        }
        if (missing.contains("seated_leg_curl") && name.contains("seated leg curl")) {
            return false;
        }
        if (missing.contains("hip_abductor") && eq.equals("leverage machine") && name.contains("abduction")) {
            return false;
        }
        if (missing.contains("hip_adductor") && eq.equals("leverage machine") && name.contains("adduction")) {
            return false;
        }
        if (missing.contains("calf_machine")
                && ((eq.equals("leverage machine") || eq.equals("sled machine")) && name.contains("calf"))) {
            return false;
        }
        if (missing.contains("hip_thrust_machine")
                && eq.equals("leverage machine") && (name.contains("hip extension") || name.contains("reverse hyperextension"))) {
            return false;
        }

        // --- Chest & Shoulders machines ---
        if (missing.contains("chest_press_machine")
                && eq.equals("leverage machine") && (name.contains("chest press") || name.contains("pullover"))) {
            return false;
        }
        if (missing.contains("peck_deck")
                && eq.equals("leverage machine") && (name.contains("seated fly") || name.contains("reverse fly"))) {
            return false;
        }
        if (missing.contains("shoulder_press_machine")
                && eq.equals("leverage machine") && (name.contains("shoulder press") || name.contains("military press"))) {
            return false;
        }
        if (missing.contains("lateral_raise_machine")
                && eq.equals("leverage machine") && name.contains("lateral raise")) {
            return false;
        }
        if (missing.contains("bench_adjustable")
                && (name.contains("incline bench") || name.contains("decline bench") || name.contains("incline fly") || name.contains("incline curl"))) {
            return false;
        }
        if (missing.contains("dip_station")
                && (name.contains("dip") && !name.contains("assisted") && !name.contains("bench dip") && !name.contains("seated dip"))) {
            return false;
        }

        // --- Back machines & racks ---
        if (missing.contains("lat_pulldown")
                && (name.contains("pulldown") || name.contains("pull down"))) {
            return false;
        }
        if (missing.contains("seated_cable_row")
                && eq.equals("cable") && name.contains("seated") && name.contains("row")) {
            return false;
        }
        if (missing.contains("leverage_row")
                && eq.equals("leverage machine") && (name.contains("row") || name.contains("t bar") || name.contains("t-bar"))) {
            return false;
        }
        if (missing.contains("pullup_bar")
                && (name.contains("pull-up") || name.contains("pull up") || name.contains("chin-up")
                || name.contains("chin up") || name.contains("hanging"))) {
            return false;
        }
        if (missing.contains("graviton")
                && (name.contains("assisted pull") || name.contains("assisted chin")
                || name.contains("assisted chest dip") || name.contains("assisted triceps dip")
                || name.contains("assisted wide-grip") || name.contains("assisted parallel"))) {
            return false;
        }
        if (missing.contains("back_extension_bench")
                && (name.contains("hyperextension") || (eq.equals("leverage machine") && name.contains("back extension")))) {
            return false;
        }

        // --- Arms & Abs machines ---
        if (missing.contains("preacher_bench") && name.contains("preacher")) {
            return false;
        }
        if (missing.contains("bicep_curl_machine")
                && eq.equals("leverage machine") && name.contains("curl")) {
            return false;
        }
        if (missing.contains("tricep_machine")
                && eq.equals("leverage machine") && (name.contains("triceps") || name.contains("seated dip") || name.contains("overhand triceps"))) {
            return false;
        }
        if (missing.contains("ab_machine")
                && eq.equals("leverage machine") && (name.contains("crunch") || name.contains("twist"))) {
            return false;
        }

        // --- Cable Crossover & Power Rack ---
        if (missing.contains("cable_crossover") && eq.equals("cable")) {
            // If lat_pulldown or seated_cable_row IS available, still allow those specific cable exercises
            boolean isDedicatedPulldown = name.contains("pulldown") && !missing.contains("lat_pulldown");
            boolean isDedicatedSeatedRow = name.contains("seated") && name.contains("row") && !missing.contains("seated_cable_row");
            if (!isDedicatedPulldown && !isDedicatedSeatedRow) {
                return false;
            }
        }
        if (missing.contains("power_rack")
                && (eq.equals("barbell") || eq.equals("olympic barbell"))
                && (name.contains("back squat") || name.contains("full squat") || name.equals("barbell squat")
                || name.contains("front squat") || name.contains("good morning"))) {
            return false;
        }

        return true;
    }

    // =========================================================================
    // 4. HOME EQUIPMENT MATCHER (Returns true ONLY if exercise can be done with user's home gear)
    // =========================================================================
    public static boolean isAllowedAtHome(Exercise ex, Collection<String> homeGearRaw) {
        if (ex == null) {
            return false;
        }
        Set<String> gear = normalizeSet(homeGearRaw);
        String eq = normalize(ex.getEquipment());
        String name = normalize(ex.getNameEn());

        // Never allow commercial gym machines at home (except bike/treadmill if user owns one)
        if (eq.equals("leverage machine") || eq.equals("sled machine") || eq.equals("smith machine")
                || eq.equals("hammer") || eq.equals("tire") || eq.equals("skierg machine")
                || eq.equals("stepmill machine") || eq.equals("upper body ergometer")) {
            return false;
        }
        if (eq.equals("stationary bike") || eq.equals("elliptical machine")) {
            return gear.contains("home_cardio_bike");
        }

        // Pure floor/wall bodyweight is ALWAYS allowed at home!
        if (HomeCalisthenicsEngine.isZeroEquipmentHomeExercise(ex)) {
            return true;
        }

        // Pure bodyweight mobility/stretching drills without commercial machines (including all curated mob-* drills)
        String extId = ex.getExternalId() != null ? ex.getExternalId().trim().toLowerCase(Locale.ROOT) : "";
        if (eq.equals("body weight") && (extId.startsWith("mob-") || name.contains("mobility")
                || name.contains("stretch") || name.contains("ankle circles")
                || name.contains("wrist circles") || name.contains("pelvic tilt") || name.contains("dead bug")
                || name.contains("scapula push") || name.contains("side hip abduction") || name.contains("side lying hip adduction")
                || name.contains("side plank"))) {
            if (!name.contains("bar") && !name.contains("hanging") && !name.contains("chair") && !name.contains("bench")) {
                return true;
            }
        }

        // Bodyweight exercises requiring specific home bars/benches/TRX
        if (eq.equals("body weight")) {
            if (name.contains("pull-up") || name.contains("pull up") || name.contains("chin-up")
                    || name.contains("chin up") || name.contains("hanging")) {
                return gear.contains("home_pullup_bar");
            }
            if (name.contains("dip") || name.contains("parallel")) {
                if (name.contains("bench dip")) {
                    return gear.contains("home_bench") || gear.contains("home_box_step");
                }
                return gear.contains("home_dip_bars");
            }
            if (name.contains("inverted row") || name.contains("suspend")) {
                return gear.contains("home_trx") || gear.contains("home_dip_bars") || gear.contains("home_pullup_bar");
            }
            if (name.contains("bench") || name.contains("elevated") || name.contains("step-up") || name.contains("step up") || name.contains("box")) {
                return gear.contains("home_bench") || gear.contains("home_box_step");
            }
            if (name.contains("rope")) {
                return gear.contains("home_jump_rope");
            }
            return false;
        }

        // Dumbbells
        if (eq.equals("dumbbell")) {
            if (!gear.contains("home_dumbbells")) {
                return false;
            }
            if ((name.contains("incline") || name.contains("decline") || name.contains("bench press") || name.contains("preacher"))
                    && !name.contains("floor") && !gear.contains("home_bench")) {
                return false;
            }
            return true;
        }

        // Barbell / Olympic Barbell
        if (eq.equals("barbell") || eq.equals("olympic barbell")) {
            if (!gear.contains("home_barbell")) {
                return false;
            }
            if (name.contains("bench press") && !name.contains("floor") && !gear.contains("home_bench")) {
                return false;
            }
            if ((name.contains("full squat") || name.contains("back squat") || name.equals("barbell squat"))
                    && !gear.contains("home_squat_rack")) {
                return false;
            }
            return true;
        }

        // EZ Bar
        if (eq.equals("ez barbell")) {
            return gear.contains("home_ez_bar");
        }

        // Kettlebell
        if (eq.equals("kettlebell")) {
            return gear.contains("home_kettlebell");
        }

        // Resistance bands / Mini bands / Tube bands
        if (eq.equals("band") || eq.equals("resistance band")) {
            if (name.contains("abduction") || name.contains("hip") || name.contains("glute") || name.contains("clamshell")) {
                return gear.contains("home_minibands") || gear.contains("home_resistance_bands") || gear.contains("home_tube_bands");
            }
            return gear.contains("home_resistance_bands") || gear.contains("home_tube_bands");
        }

        // Tube bands with door anchor can also emulate select single-pulley cable exercises (not heavy dual-tower machines)
        if (eq.equals("cable")) {
            if (!gear.contains("home_tube_bands")) {
                return false;
            }
            // Only realistic single-anchor exercises for tube bands
            return name.contains("curl") || name.contains("pushdown") || name.contains("triceps")
                    || name.contains("lateral raise") || name.contains("front raise") || name.contains("external rotation")
                    || name.contains("internal rotation") || name.contains("rear delt") || name.contains("kickback")
                    || name.contains("standing fly") || name.contains("crunch");
        }

        // Weighted bodyweight
        if (eq.equals("weighted")) {
            if (name.contains("pull-up") || name.contains("chin-up") || name.contains("hanging")) {
                return gear.contains("home_pullup_bar") && gear.contains("home_plates_backpack");
            }
            if (name.contains("dip")) {
                return gear.contains("home_dip_bars") && gear.contains("home_plates_backpack");
            }
            return gear.contains("home_plates_backpack") || gear.contains("home_ankle_weights");
        }

        // Ab wheel
        if (eq.equals("wheel roller")) {
            return gear.contains("home_ab_wheel");
        }

        // Stability / Swiss ball
        if (eq.equals("stability ball")) {
            return gear.contains("home_swiss_ball");
        }

        // Medicine ball
        if (eq.equals("medicine ball")) {
            return gear.contains("home_medicine_ball");
        }

        // Foam roller
        if (eq.equals("roller")) {
            return gear.contains("home_foam_roller");
        }

        // BOSU ball
        if (eq.equals("bosu ball")) {
            return gear.contains("home_bosu");
        }

        // Rope (jump rope / stretching strap)
        if (eq.equals("rope")) {
            return gear.contains("home_jump_rope") || gear.contains("home_resistance_bands");
        }

        return false;
    }

    /**
     * Awards a small priority bonus at home when an exercise actually uses the equipment
     * the user invested in (e.g., dumbbells, bands, pull-up bar, kettlebell, bench),
     * while keeping great bodyweight staples competitive.
     */
    public static int homeEquipmentUtilizationBonus(Exercise ex, Collection<String> homeGearRaw) {
        if (ex == null || homeGearRaw == null || homeGearRaw.isEmpty()) {
            return 0;
        }
        String eq = normalize(ex.getEquipment());
        String name = normalize(ex.getNameEn());
        Set<String> gear = normalizeSet(homeGearRaw);

        if (eq.equals("dumbbell") && gear.contains("home_dumbbells")) return 38;
        if ((eq.equals("barbell") || eq.equals("olympic barbell")) && gear.contains("home_barbell")) return 40;
        if (eq.equals("ez barbell") && gear.contains("home_ez_bar")) return 30;
        if (eq.equals("kettlebell") && gear.contains("home_kettlebell")) return 34;
        if ((eq.equals("band") || eq.equals("resistance band"))
                && (gear.contains("home_resistance_bands") || gear.contains("home_minibands") || gear.contains("home_tube_bands"))) {
            return 32;
        }
        if (eq.equals("body weight") && gear.contains("home_pullup_bar")
                && (name.contains("pull-up") || name.contains("chin-up"))) {
            return 45;
        }
        if (eq.equals("body weight") && gear.contains("home_dip_bars") && name.contains("dip")) {
            return 35;
        }
        if (eq.equals("wheel roller") && gear.contains("home_ab_wheel")) return 30;
        return 0;
    }

    public static String describeHomeGearSummary(Collection<String> homeGearRaw, AppLanguage lang) {
        Set<String> gear = normalizeSet(homeGearRaw);
        if (gear.isEmpty()) {
            return tr(lang, "apenas peso do próprio corpo", "bodyweight only", "solo peso corporal");
        }
        List<EquipmentItemView> all = buildHomeItems(lang);
        List<String> names = all.stream()
                .filter(i -> gear.contains(i.code()))
                .map(EquipmentItemView::name)
                .limit(5)
                .toList();
        if (names.isEmpty()) {
            return tr(lang, "peso corporal e acessórios", "bodyweight and accessories", "peso corporal y accesorios");
        }
        String joined = String.join(", ", names);
        if (gear.size() > 5) {
            joined += " +" + (gear.size() - 5);
        }
        return joined;
    }

    public static Set<String> normalizeSet(Collection<String> raw) {
        Set<String> out = new LinkedHashSet<>();
        if (raw == null) return out;
        for (String item : raw) {
            if (item != null && !item.isBlank()) {
                out.add(normalize(item));
            }
        }
        return out;
    }

    private static EquipmentItemView item(
            String code,
            String category,
            String categoryLabel,
            String name,
            String description,
            String iconKey
    ) {
        return new EquipmentItemView(code, category, categoryLabel, name, description, iconKey);
    }

    private static String normalize(String raw) {
        if (raw == null) return "";
        String decomposed = Normalizer.normalize(raw.trim(), Normalizer.Form.NFD);
        return decomposed.replaceAll("\\p{M}+", "").toLowerCase(Locale.ROOT);
    }

    private static String tr(AppLanguage lang, String pt, String en, String es) {
        if (lang == AppLanguage.EN) return en;
        if (lang == AppLanguage.ES) return es;
        return pt;
    }
}
