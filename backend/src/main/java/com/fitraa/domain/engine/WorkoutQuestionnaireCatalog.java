package com.fitraa.domain.engine;

import com.fitraa.domain.model.AppLanguage;
import com.fitraa.domain.model.QuestionnaireMode;
import java.util.ArrayList;
import java.util.EnumMap;
import java.util.List;
import java.util.Map;

public final class WorkoutQuestionnaireCatalog {

    private static final Map<AppLanguage, List<QuestionnaireQuestion>> SHORT_BY_LANG;
    private static final Map<AppLanguage, List<QuestionnaireQuestion>> LONG_BY_LANG;

    static {
        EnumMap<AppLanguage, List<QuestionnaireQuestion>> shortMap = new EnumMap<>(AppLanguage.class);
        EnumMap<AppLanguage, List<QuestionnaireQuestion>> longMap = new EnumMap<>(AppLanguage.class);

        for (AppLanguage lang : AppLanguage.values()) {
            List<QuestionnaireQuestion> core = buildCore10(lang);
            List<QuestionnaireQuestion> deep = buildDeep20(lang);
            List<QuestionnaireQuestion> full = new ArrayList<>(30);
            full.addAll(core);
            full.addAll(deep);

            shortMap.put(lang, List.copyOf(core));
            longMap.put(lang, List.copyOf(full));
        }

        SHORT_BY_LANG = Map.copyOf(shortMap);
        LONG_BY_LANG = Map.copyOf(longMap);
    }

    private WorkoutQuestionnaireCatalog() {
    }

    public static List<QuestionnaireQuestion> getQuestions(QuestionnaireMode mode) {
        return getQuestions(mode, AppLanguage.PT_BR);
    }

    public static List<QuestionnaireQuestion> getQuestions(QuestionnaireMode mode, AppLanguage language) {
        QuestionnaireMode resolvedMode = mode != null ? mode : QuestionnaireMode.SHORT;
        AppLanguage resolvedLang = language != null ? language : AppLanguage.PT_BR;
        return resolvedMode == QuestionnaireMode.LONG
                ? LONG_BY_LANG.get(resolvedLang)
                : SHORT_BY_LANG.get(resolvedLang);
    }

    // -------------------------------------------------------------------------
    // SHORT (10 High-Impact, Plain-Language Questions That Directly Shape the Plan)
    // -------------------------------------------------------------------------
    private static List<QuestionnaireQuestion> buildCore10(AppLanguage lang) {
        return List.of(
                q("q_goal", 1,
                        tr(lang, "Objetivo", "Goal", "Objetivo"),
                        tr(lang,
                                "Qual é o seu objetivo principal com este plano agora?",
                                "What is your primary goal for this training plan right now?",
                                "¿Cuál es tu objetivo principal con este plan ahora?"),
                        List.of(
                                opt("HYPERTROPHY",
                                        tr(lang, "Hipertrofia (ganho de massa muscular)", "Hypertrophy (build muscle mass)", "Hipertrofia (ganar masa muscular)"),
                                        tr(lang, "Volume bem distribuído e faixa ideal para crescimento muscular", "Balanced volume and rep ranges tailored for muscle growth", "Volumen bien distribuido y rango ideal para ganar músculo")),
                                opt("STRENGTH",
                                        tr(lang, "Força máxima e progressão de carga", "Maximal strength & heavier lifts", "Fuerza máxima y progresión de cargas"),
                                        tr(lang, "Foco em exercícios básicos, menos repetições e descansos completos", "Focus on core compound lifts, lower reps, and full rest", "Enfoque en ejercicios básicos, menos repeticiones y descansos completos")),
                                opt("FAT_LOSS",
                                        tr(lang, "Emagrecimento e definição muscular", "Fat loss & muscle definition", "Pérdida de grasa y definición"),
                                        tr(lang, "Treino mais dinâmico preservando massa magra com gasto calórico alto", "Brisk pace preserving lean muscle with higher calorie burn", "Ritmo ágil preservando masa magra con mayor gasto calórico")),
                                opt("ENDURANCE",
                                        tr(lang, "Condicionamento físico e resistência", "Conditioning & muscular endurance", "Acondicionamiento y resistencia"),
                                        tr(lang, "Séries mais longas, pausas curtas e fôlego contínuo", "Longer sets, shorter rests, and steady work capacity", "Series más largas, pausas cortas y resistencia continua")),
                                opt("BODY_RECOMPOSITION",
                                        tr(lang, "Recomposição corporal (ganhar músculo e reduzir gordura)", "Body recomposition (build muscle & lose fat)", "Recomposición corporal (ganar músculo y perder grasa)"),
                                        tr(lang, "Equilíbrio entre tensão mecânica forte e densidade de treino", "Balance of strong strength stimulus and solid training density", "Equilibrio entre fuerza muscular y buena densidad de sesión"))
                        )),

                q("q_days", 2,
                        tr(lang, "Frequência Semanal", "Weekly Frequency", "Frecuencia Semanal"),
                        tr(lang,
                                "Quantos dias por semana você quer treinar neste plano?",
                                "How many days per week do you want to train on this plan?",
                                "¿Cuántos días por semana quieres entrenar en este plan?"),
                        List.of(
                                opt("2",
                                        tr(lang, "2 dias por semana", "2 days per week", "2 días por semana"),
                                        tr(lang, "Sessões de corpo inteiro eficientes para rotinas corridas", "Efficient full-body sessions for busy schedules", "Sesiones de cuerpo completo ideales para agendas apretadas")),
                                opt("3",
                                        tr(lang, "3 dias por semana", "3 days per week", "3 días por semana"),
                                        tr(lang, "Ótima frequência com amplo espaço para recuperação", "Great weekly balance with plenty of recovery days", "Gran equilibrio semanal con amplio margen de recuperación")),
                                opt("4",
                                        tr(lang, "4 dias por semana", "4 days per week", "4 días por semana"),
                                        tr(lang, "Permite trabalhar cada grupo muscular com foco e qualidade", "Lets you train every muscle group with focus and quality", "Permite entrenar cada grupo muscular con foco y calidad")),
                                opt("5",
                                        tr(lang, "5 dias por semana", "5 days per week", "5 días por semana"),
                                        tr(lang, "Alto volume semanal com sessões focadas por região", "Higher weekly volume with dedicated regional sessions", "Mayor volumen semanal con sesiones enfocadas por zona")),
                                opt("6",
                                        tr(lang, "6 dias por semana", "6 days per week", "6 días por semana"),
                                        tr(lang, "Frequência elevada para máximo estímulo e detalhamento", "High frequency for maximum stimulus and muscle detail", "Alta frecuencia para máximo estímulo y detalle muscular"))
                        )),

                q("q_split_pref", 3,
                        tr(lang, "Estrutura de Treino", "Workout Split", "Estructura de Entreno"),
                        tr(lang,
                                "Qual divisão semanal de treino você prefere?",
                                "Which weekly workout split structure do you prefer?",
                                "¿Qué división semanal de entrenamiento prefieres?"),
                        List.of(
                                opt("AUTO",
                                        tr(lang, "Automático (escolher a melhor divisão para mim)", "Automatic (pick the best split for my profile)", "Automático (elegir la mejor división para mí)"),
                                        tr(lang, "Define a divisão ideal cruzando dias, objetivo, foco e recuperação", "Selects the ideal split from your days, goal, focus, and recovery", "Elige la división ideal cruzando días, objetivo, foco y recuperación")),
                                opt("FULL_BODY",
                                        tr(lang, "Corpo Inteiro (Full Body)", "Full Body", "Cuerpo Completo (Full Body)"),
                                        tr(lang, "Trabalha membros superiores e inferiores em cada sessão", "Trains upper and lower body together every session", "Trabaja tren superior e inferior en cada sesión")),
                                opt("UPPER_LOWER",
                                        tr(lang, "Superior e Inferior (Upper/Lower)", "Upper / Lower", "Superior e Inferior (Torso/Pierna)"),
                                        tr(lang, "Alterna dias de membros superiores e dias de pernas", "Alternates upper-body days and lower-body days", "Alterna días de tren superior y días de piernas")),
                                opt("PUSH_PULL_LEGS",
                                        tr(lang, "Empurrar, Puxar e Pernas (PPL)", "Push / Pull / Legs", "Empuje, Tirón y Piernas (PPL)"),
                                        tr(lang, "Divide por padrão de movimento com sinergia natural", "Groups muscles by natural pushing, pulling, and leg patterns", "Agrupa por patrones naturales de empuje, tirón y piernas")),
                                opt("CLASSIC_ABC",
                                        tr(lang, "ABC, ABCD ou ABCDE Clássico", "Classic ABC / ABCD / ABCDE", "ABC, ABCD o ABCDE Clásico"),
                                        tr(lang, "Treinos focados em 1 a 2 grupos musculares por dia", "Focused sessions targeting 1 to 2 muscle groups per day", "Sesiones enfocadas en 1 o 2 grupos musculares al día")),
                                opt("SPECIALIZATION",
                                        tr(lang, "Especialização e Foco Estético", "Specialization & Aesthetic Focus", "Especialización y Foco Estético"),
                                        tr(lang, "Concentra volume extra na região que você quer destacar", "Channels extra weekly volume to your priority area", "Concentra volumen extra en la zona que quieres destacar"))
                        )),

                q("q_equipment", 4,
                        tr(lang, "Equipamentos", "Equipment", "Equipamiento"),
                        tr(lang,
                                "Onde e com quais equipamentos você vai treinar?",
                                "Where and with what equipment will you train?",
                                "¿Dónde y con qué equipamiento vas a entrenar?"),
                        List.of(
                                opt("FULL_GYM",
                                        tr(lang, "Academia completa (máquinas, polias, barras e halteres)", "Full commercial gym (machines, cables, barbells & dumbbells)", "Gimnasio completo (máquinas, poleas, barras y mancuernas)"),
                                        tr(lang, "Libera todo o catálogo com os melhores exercícios de academia", "Unlocks the complete catalog with top gym equipment", "Desbloquea todo el catálogo con los mejores ejercicios")),
                                opt("HOME_DUMBBELLS",
                                        tr(lang, "Em casa com halteres e banco", "At home with dumbbells & bench", "En casa con mancuernas y banco"),
                                        tr(lang, "Usa apenas halteres, peso corporal e acessórios simples", "Uses only dumbbells, bodyweight, and simple home gear", "Usa solo mancuernas, peso corporal y accesorios básicos")),
                                opt("HOME_BARBELL",
                                        tr(lang, "Em casa com barra, anilhas e halteres", "Home gym with barbell, plates & dumbbells", "En casa con barra, discos y mancuernas"),
                                        tr(lang, "Prioriza compostos livres com barra, halteres e peso corporal", "Prioritizes free-weight barbell, dumbbell, and bodyweight lifts", "Prioriza compuestos libres con barra, mancuernas y peso corporal")),
                                opt("CALISTHENICS",
                                        tr(lang, "Peso corporal e calistenia", "Bodyweight & calisthenics", "Peso corporal y calistenia"),
                                        tr(lang, "Flexões, barras fixas, agachamentos e core sem máquinas", "Push-ups, pull-ups, squats, and core with minimal gear", "Flexiones, dominadas, sentadillas y core sin máquinas")),
                                opt("MINIMAL_BANDS",
                                        tr(lang, "Elásticos e acessórios leves", "Resistance bands & light accessories", "Bandas elásticas y accesorios ligeros"),
                                        tr(lang, "Treino prático com faixas elásticas e peso do corpo", "Practical workouts using resistance bands and bodyweight", "Entrenos prácticos con bandas elásticas y peso corporal"))
                        )),

                q("q_focus", 5,
                        tr(lang, "Destaque Muscular", "Muscle Focus", "Enfoque Muscular"),
                        tr(lang,
                                "Qual região do corpo você quer dar mais destaque neste ciclo?",
                                "Which body area would you like to emphasize most in this cycle?",
                                "¿Qué zona del cuerpo quieres destacar más en este ciclo?"),
                        List.of(
                                opt("BALANCED",
                                        tr(lang, "Corpo equilibrado (proporção geral)", "Balanced full body", "Cuerpo equilibrado"),
                                        tr(lang, "Desenvolvimento simétrico entre superiores, pernas e core", "Symmetrical development across upper body, legs, and core", "Desarrollo simétrico entre tren superior, piernas y core")),
                                opt("CHEST_SHOULDERS",
                                        tr(lang, "Peitoral e ombros", "Chest & shoulders", "Pecho y hombros"),
                                        tr(lang, "Volume adicional para peitoral superior, deltoides e empurradas", "Extra volume for upper chest, shoulders, and pressing", "Volumen extra para pecho superior, hombros y empujes")),
                                opt("BACK_POSTURE",
                                        tr(lang, "Costas, largura e postura", "Back width & posture", "Espalda y postura"),
                                        tr(lang, "Mais puxadas, remadas e fortalecimento da parte posterior", "More pulls, rows, and upper-back posture work", "Más tirones, remos y fortalecimiento postural")),
                                opt("LEGS_GLUTES",
                                        tr(lang, "Pernas e glúteos", "Legs & glutes", "Piernas y glúteos"),
                                        tr(lang, "Prioridade total para quadríceps, posteriores, glúteos e panturrilhas", "Top priority on quads, hamstrings, glutes, and calves", "Prioridad total para cuádriceps, posteriores, glúteos y pantorrillas")),
                                opt("ARMS",
                                        tr(lang, "Braços (bíceps, tríceps e antebraços)", "Arms (biceps, triceps & forearms)", "Brazos (bíceps, tríceps y antebrazos)"),
                                        tr(lang, "Ênfase direta em volume e ângulos variados de braços", "Direct extra emphasis on arm volume and varied angles", "Énfasis directo en volumen y ángulos variados de brazos")),
                                opt("CORE_ABS",
                                        tr(lang, "Abdômen, cintura e estabilidade", "Abs & core stability", "Abdomen y estabilidad de core"),
                                        tr(lang, "Trabalho frequente de abdômen e estabilização em várias sessões", "Frequent core work integrated across multiple sessions", "Trabajo frecuente de abdomen y estabilidad en varias sesiones"))
                        )),

                q("q_warmup", 6,
                        tr(lang, "Aquecimento", "Warm-Up", "Calentamiento"),
                        tr(lang,
                                "Deseja incluir aquecimento guiado no início dos treinos?",
                                "Would you like guided warm-up drills included at the start of workouts?",
                                "¿Deseas incluir calentamiento guiado al inicio de cada entrenamiento?"),
                        List.of(
                                opt("NONE",
                                        tr(lang, "Não — ir direto às séries principais", "No — jump straight into main working sets", "No — ir directo a las series principales"),
                                        tr(lang, "Você faz seu próprio aquecimento fora da lista de exercícios", "You handle your own warm-up outside the exercise list", "Haces tu propio calentamiento fuera de la lista")),
                                opt("QUICK_SPECIFIC",
                                        tr(lang, "Aquecimento rápido específico (1 exercício preparatório)", "Quick specific warm-up (1 prep exercise)", "Calentamiento rápido específico (1 ejercicio preparatorio)"),
                                        tr(lang, "Adiciona 1 exercício leve de ativação antes da carga principal", "Prepends 1 light activation drill before main working sets", "Añade 1 ejercicio ligero de activación antes de las series")),
                                opt("FULL_RAMP_MOBILITY",
                                        tr(lang, "Aquecimento completo + mobilidade articular", "Full progressive warm-up + joint mobility", "Calentamiento completo + movilidad articular"),
                                        tr(lang, "Adiciona 2 exercícios reais de mobilidade e ativação específicos do dia", "Prepends 2 real mobility and activation drills matched to the day", "Añade 2 ejercicios reales de movilidad y activación del día"))
                        )),

                q("q_mobility", 7,
                        tr(lang, "Mobilidade", "Mobility", "Movilidad"),
                        tr(lang,
                                "Onde você sente mais rigidez ou falta de mobilidade hoje?",
                                "Where do you currently notice stiffness or tight mobility?",
                                "¿Dónde sientes mayor rigidez o falta de movilidad hoy?"),
                        List.of(
                                opt("NONE",
                                        tr(lang, "Nenhuma rigidez relevante", "No noticeable stiffness", "Ninguna rigidez relevante"),
                                        tr(lang, "Amplitude livre e confortável na maioria dos movimentos", "Comfortable full range of motion on most exercises", "Amplitud cómoda y libre en la mayoría de ejercicios")),
                                opt("SHOULDERS_SCAPULA",
                                        tr(lang, "Ombros e escápulas presos", "Tight shoulders & upper back", "Hombros y escápulas rígidos"),
                                        tr(lang, "Inclui mobilidade escapular e evita ângulos desconfortáveis acima da cabeça", "Adds shoulder prep drills and avoids harsh overhead angles", "Incluye movilidad escapular y evita ángulos molestos arriba")),
                                opt("HIPS_LOWER_BACK",
                                        tr(lang, "Quadril e coluna lombar rígidos", "Tight hips & lower back", "Cadera y zona lumbar rígidas"),
                                        tr(lang, "Prioriza mobilidade de quadril e exercícios com ótimo apoio de coluna", "Prioritizes hip mobility and spine-friendly exercise choices", "Prioriza movilidad de cadera y ejercicios con apoyo lumbar")),
                                opt("KNEES",
                                        tr(lang, "Rigidez ao dobrar os joelhos", "Stiffness bending the knees", "Rigidez al flexionar las rodillas"),
                                        tr(lang, "Ajusta seleção de pernas para trajetória suave e controlada", "Adjusts leg exercise choices for smooth, joint-friendly tracking", "Ajusta ejercicios de pierna para trayectorias suaves")),
                                opt("ANKLES",
                                        tr(lang, "Tornozelos travados ao agachar", "Tight ankles when squatting", "Tobillos rígidos al hacer sentadillas"),
                                        tr(lang, "Favorece Leg Press, Hack, Goblet e mobilidade de tornozelo", "Favors Leg Press, Hack Squat, Goblet, and ankle prep", "Favorece prensa, Hack, copa y movilidad de tobillo")),
                                opt("FULL_BODY_MOBILITY",
                                        tr(lang, "Corpo todo — quero melhorar mobilidade geral", "Whole body — want overall mobility improvement", "Todo el cuerpo — quiero mejorar la movilidad general"),
                                        tr(lang, "Integra exercícios de mobilidade e amplitude controlada em todas as sessões", "Integrates mobility drills and controlled full range every session", "Integra movilidad y amplitud controlada en todas las sesiones"))
                        )),

                q("q_joint_care", 8,
                        tr(lang, "Cuidado Articular", "Joint Care", "Cuidado Articular"),
                        tr(lang,
                                "Tem algum desconforto ou sensibilidade articular que precisamos proteger?",
                                "Do you have any sensitive joints we should protect when picking exercises?",
                                "¿Tienes alguna molestia o sensibilidad articular que debamos proteger?"),
                        List.of(
                                opt("NONE",
                                        tr(lang, "Nenhum desconforto articular", "No joint discomfort", "Ninguna molestia articular"),
                                        tr(lang, "Todas as famílias de exercícios seguras estão liberadas", "All safe exercise families remain available", "Todas las familias de ejercicios seguras disponibles")),
                                opt("SHOULDERS",
                                        tr(lang, "Ombros sensíveis", "Sensitive shoulders", "Hombros sensibles"),
                                        tr(lang, "Evita mergulhos profundos, remada alta fechada e barra atrás da nuca", "Avoids deep dips, upright rows, and harsh overhead barbell presses", "Evita fondos profundos, remo al mentón y press tras nuca")),
                                opt("KNEES",
                                        tr(lang, "Joelhos sensíveis", "Sensitive knees", "Rodillas sensibles"),
                                        tr(lang, "Evita saltos, impactos e prioriza movimentos estáveis e controlados", "Avoids jumps and high impact; prioritizes stable controlled leg work", "Evita saltos e impacto; prioriza piernas estables y controladas")),
                                opt("LOWER_BACK",
                                        tr(lang, "Lombar e coluna sensíveis", "Sensitive lower back", "Espalda baja sensible"),
                                        tr(lang, "Substitui cargas pesadas na coluna por máquinas com encosto e polias", "Replaces heavy spinal loading with supported machines and cables", "Reemplaza cargas axiales pesadas por máquinas con respaldo y poleas")),
                                opt("WRISTS_ELBOWS",
                                        tr(lang, "Punhos ou cotovelos sensíveis", "Sensitive wrists or elbows", "Muñecas o codos sensibles"),
                                        tr(lang, "Evita barra reta em roscas e tríceps testa; prioriza halteres e corda", "Avoids straight-bar curls and skull crushers; favors dumbbells and rope", "Evita barra recta en curls y francés; prioriza mancuernas y cuerda"))
                        )),

                q("q_intensity_style", 9,
                        tr(lang, "Estilo de Séries", "Set Style", "Estilo de Series"),
                        tr(lang,
                                "Qual estilo de séries e técnicas de treino combina mais com você?",
                                "Which set style and training techniques do you enjoy most?",
                                "¿Qué estilo de series y técnicas de entrenamiento prefieres?"),
                        List.of(
                                opt("TRADITIONAL",
                                        tr(lang, "Tradicional e estável (séries retas e cadência limpa)", "Traditional & steady (straight sets & clean tempo)", "Tradicional y estable (series rectas y cadencia limpia)"),
                                        tr(lang, "Simples, direto e excelente para evoluir carga semana após semana", "Simple, reliable, and great for steady weekly load progression", "Simple, directo y excelente para progresar carga cada semana")),
                                opt("PYRAMIDS_PROGRESSION",
                                        tr(lang, "Pirâmides e progressão de carga", "Pyramids & progressive load waves", "Pirámides y progresión de carga"),
                                        tr(lang, "Aplica pirâmides crescentes, decrescentes e ondas de força nos compostos", "Applies ascending/descending pyramids and wave loading on main lifts", "Aplica pirámides ascendentes, inversas y ondas de carga")),
                                opt("HIGH_DENSITY",
                                        tr(lang, "Alta densidade (Super-Set, Rest-Pause e Myo-Reps)", "High density (Super-Sets, Rest-Pause & Myo-Reps)", "Alta densidad (Súper-Series, Rest-Pause y Myo-Reps)"),
                                        tr(lang, "Treino mais dinâmico com ótimo estímulo em menos tempo", "Fast-paced sessions delivering strong stimulus in less time", "Sesiones dinámicas con gran estímulo en menos tiempo")),
                                opt("ADVANCED_INTENSITY",
                                        tr(lang, "Técnicas avançadas (Drop-Set, Cluster, Parciais e FST-7)", "Advanced intensity (Drop-Sets, Clusters, Partials & FST-7)", "Técnicas avanzadas (Drop-Set, Cluster, Parciales y FST-7)"),
                                        tr(lang, "Combina técnicas avançadas em exercícios seguros para máximo estímulo", "Combines advanced techniques on safe exercises for maximal stimulus", "Combina técnicas avanzadas en ejercicios seguros para máximo estímulo"))
                        )),

                q("q_recovery", 10,
                        tr(lang, "Energia e Recuperação", "Energy & Recovery", "Energía y Recuperación"),
                        tr(lang,
                                "Como estão sua energia, sono e recuperação nesta fase?",
                                "How are your energy, sleep, and recovery feeling right now?",
                                "¿Cómo están tu energía, sueño y recuperación en esta etapa?"),
                        List.of(
                                opt("HIGH",
                                        tr(lang, "Alta — durmo bem e recupero rápido entre os treinos", "High — sleep well and bounce back fast between workouts", "Alta — duermo bien y me recupero rápido entre entrenos"),
                                        tr(lang, "Permite volume cheio e técnicas intensas com segurança", "Supports fuller training volume and intense methods safely", "Permite volumen completo y técnicas intensas con seguridad")),
                                opt("MODERATE",
                                        tr(lang, "Moderada — rotina equilibrada e recuperação normal", "Moderate — balanced routine and normal recovery", "Moderada — rutina equilibrada y recuperación normal"),
                                        tr(lang, "Calibração clássica equilibrando estímulo e descanso", "Balanced classic calibration between stimulus and rest", "Calibración clásica equilibrando estímulo y descanso")),
                                opt("LOW",
                                        tr(lang, "Baixa — sono curto, cansaço ou rotina muito estressante", "Low — short sleep, fatigue, or high daily stress", "Baja — poco sueño, cansancio o mucho estrés diario"),
                                        tr(lang, "Ativa proteção fisiológica: menos fadiga extrema e descansos maiores", "Activates recovery protection: cuts extreme fatigue and widens rest", "Activa protección fisiológica: menos fatiga extrema y descansos más amplios"))
                        ))
        );
    }

    // -------------------------------------------------------------------------
    // DEEP +20 Plain-Language, Scientifically Valid, Non-Mutually-Exclusive Questions
    // -------------------------------------------------------------------------
    private static List<QuestionnaireQuestion> buildDeep20(AppLanguage lang) {
        return List.of(
                q("q_squat_comfort", 11,
                        tr(lang, "Mecânica do Agachamento", "Squat Comfort", "Comodidad en Sentadilla"),
                        tr(lang,
                                "Como você se sente ao agachar com peso (profundidade e inclinação do tronco)?",
                                "How does your body feel when squatting with weight (depth and torso angle)?",
                                "¿Cómo se siente tu cuerpo al hacer sentadillas con peso (profundidad e inclinación)?"),
                        List.of(
                                opt("UPRIGHT_DEEP",
                                        tr(lang, "Agacho fundo mantendo o tronco bem reto e estável", "Squat deep with an upright, stable torso", "Bajo profundo manteniendo el torso recto y estable"),
                                        tr(lang, "Ótimo encaixe para agachamento livre com barra e frontal", "Great fit for free-weight barbell and front squats", "Gran encaje para sentadillas libres con barra y frontales")),
                                opt("MODERATE_LEAN",
                                        tr(lang, "Confortável com leve inclinação natural do tronco", "Comfortable with a natural slight forward lean", "Cómodo con una ligera inclinación natural del torso"),
                                        tr(lang, "Combina bem pesos livres, máquinas guiadas e unilaterais", "Blends free weights, guided machines, and unilateral work well", "Combina bien pesos libres, máquinas guiadas y unilaterales")),
                                opt("HIGH_LEAN_OR_STIFF",
                                        tr(lang, "Inclino muito para frente ou sinto desconforto na lombar", "Lean forward heavily or feel lower-back tightness", "Me inclino mucho adelante o siento tensión lumbar"),
                                        tr(lang, "Prioriza Leg Press, agachamento Hack, Goblet e búlgaro", "Prioritizes Leg Press, Hack Squat, Goblet, and split squats", "Prioriza prensa de piernas, Hack, copa y sentadilla búlgara"))
                        )),

                q("q_press_comfort", 12,
                        tr(lang, "Mecânica de Empurrar", "Pressing Comfort", "Comodidad al Empujar"),
                        tr(lang,
                                "Como você se sente no supino e no desenvolvimento de ombros?",
                                "How do bench pressing and shoulder pressing feel for your arms and shoulders?",
                                "¿Cómo se sienten el press de banca y el press de hombros para ti?"),
                        List.of(
                                opt("FULL_BARBELL_COMFORT",
                                        tr(lang, "Muito confortável com barra reta em amplitude completa", "Very comfortable with barbells through full range", "Muy cómodo con barra recta en recorrido completo"),
                                        tr(lang, "Mantém supino e desenvolvimento com barra como base forte", "Keeps barbell bench and overhead press as core staples", "Mantiene press con barra como base principal")),
                                opt("PREFER_DUMBBELLS_MACHINES",
                                        tr(lang, "Sinto bem melhor com halteres ou máquinas convergentes", "Feels much smoother with dumbbells or guided machines", "Se siente mucho mejor con mancuernas o máquinas guiadas"),
                                        tr(lang, "Prioriza supino com halteres, máquinas articuladas e polias", "Prioritizes dumbbell presses, leverage machines, and cables", "Prioriza press con mancuernas, máquinas articuladas y poleas")),
                                opt("SHOULDER_SENSITIVE",
                                        tr(lang, "Os ombros reclamam em amplitude muito aberta ou acima da cabeça", "Shoulders feel pinchy on wide presses or overhead lifts", "Los hombros molestan en aperturas amplias o sobre la cabeza"),
                                        tr(lang, "Usa pegada neutra, banco inclinado moderado e máquinas seguras", "Uses neutral grip, moderate incline, and joint-friendly machines", "Usa agarre neutro, inclinación moderada y máquinas seguras"))
                        )),

                q("q_mobility_shoulders", 13,
                        tr(lang, "Mobilidade de Ombros", "Shoulder Mobility", "Movilidad de Hombros"),
                        tr(lang,
                                "Ao elevar os dois braços totalmente acima da cabeça, como seus ombros respondem?",
                                "When raising both arms straight overhead, how do your shoulders respond?",
                                "Al elevar ambos brazos completamente sobre la cabeza, ¿cómo responden tus hombros?"),
                        List.of(
                                opt("GOOD",
                                        tr(lang, "Amplitude completa, fácil e sem arquear a lombar", "Full easy range without arching the lower back", "Amplitud completa sin arquear la espalda baja"),
                                        tr(lang, "Todos os movimentos verticais de ombro liberados", "All vertical pressing and pulling moves unlocked", "Todos los movimientos verticales de hombro habilitados")),
                                opt("MODERATE_TIGHT",
                                        tr(lang, "Um pouco presos no começo, mas soltam após aquecer", "Slightly stiff at first, then loosen up after warming up", "Un poco rígidos al inicio, pero sueltan al calentar"),
                                        tr(lang, "Adiciona ativação escapular e face pull no plano", "Adds scapular activation and face pulls to the plan", "Añade activación escapular y face pull al plan")),
                                opt("RESTRICTED",
                                        tr(lang, "Bem travados — evito barra reta acima da cabeça", "Quite tight — prefer avoiding straight barbell overhead", "Bastante rígidos — prefiero evitar barra recta arriba"),
                                        tr(lang, "Substitui desenvolvimento com barra por halteres e mobilidade", "Swaps barbell overhead press for dumbbells and shoulder mobility", "Sustituye barra arriba por mancuernas y movilidad"))
                        )),

                q("q_mobility_spine", 14,
                        tr(lang, "Coluna e Lombar", "Spine & Back Mobility", "Columna y Zona Lumbar"),
                        tr(lang,
                                "Como está a mobilidade da sua coluna torácica e o conforto da região lombar?",
                                "How are your upper-back mobility and lower-back comfort during workouts?",
                                "¿Cómo están tu movilidad torácica y la comodidad lumbar al entrenar?"),
                        List.of(
                                opt("GOOD",
                                        tr(lang, "Coluna solta e lombar confortável mesmo com cargas firmes", "Mobile spine and comfortable lower back under solid loads", "Columna suelta y zona lumbar cómoda con cargas firmes"),
                                        tr(lang, "Permite remadas livres, terra e agachamentos clássicos", "Allows free-weight rows, deadlifts, and classic squats", "Permite remos libres, peso muerto y sentadillas clásicas")),
                                opt("THORACIC_STIFF",
                                        tr(lang, "Parte alta das costas um pouco rígida (muito tempo sentado)", "Upper back feels stiff from sitting at a desk", "Espalda alta algo rígida por pasar mucho tiempo sentado"),
                                        tr(lang, "Inclui exercícios posturais, puxadas amplas e mobilidade torácica", "Adds posture drills, full-range pulls, and upper-back prep", "Añade trabajo postural, tirones amplios y movilidad torácica")),
                                opt("LUMBAR_SENSITIVE",
                                        tr(lang, "Lombar cansa rápido — prefiro exercícios com encosto e apoio", "Lower back tires fast — strongly prefer chest/back support", "La lumbar se fatiga rápido — prefiero ejercicios con apoyo"),
                                        tr(lang, "Reduz carga axial direta priorizando bancos, polias e máquinas", "Reduces spinal loading in favor of benches, cables, and machines", "Reduce la carga axial priorizando bancos, poleas y máquinas"))
                        )),

                q("q_mobility_hips", 15,
                        tr(lang, "Mobilidade de Quadril", "Hip Mobility", "Movilidad de Cadera"),
                        tr(lang,
                                "Como seu quadril se comporta ao agachar fundo ou fazer passadas/avanços?",
                                "How do your hips feel when squatting deep or stepping into lunges?",
                                "¿Cómo se siente tu cadera al bajar profundo o hacer zancadas?"),
                        List.of(
                                opt("GOOD",
                                        tr(lang, "Solto e estável em toda a amplitude", "Loose and stable across the entire range", "Suelta y estable en toda la amplitud"),
                                        tr(lang, "Libera avanços amplos, búlgaro e agachamentos profundos", "Unlocks full lunges, Bulgarian split squats, and deep squats", "Permite zancadas amplias, búlgara y sentadillas profundas")),
                                opt("MODERATE_TIGHT",
                                        tr(lang, "Um pouco preso nas primeiras séries", "Slightly tight during the opening sets", "Algo rígida en las primeras series"),
                                        tr(lang, "Inclui preparação de quadril antes dos exercícios de perna", "Includes hip prep before main lower-body lifts", "Incluye preparación de cadera antes de los ejercicios de pierna")),
                                opt("RESTRICTED",
                                        tr(lang, "Bastante limitado ou sensação de pinçamento frontal", "Noticeably restricted or pinching at the front of the hip", "Bastante limitada o sensación de pinzamiento frontal"),
                                        tr(lang, "Prioriza amplitude confortável, ponte de glúteo e máquinas guiadas", "Prioritizes comfortable depth, glute bridges, and guided machines", "Prioriza amplitud cómoda, puente de glúteo y máquinas guiadas"))
                        )),

                q("q_mobility_knees", 16,
                        tr(lang, "Estabilidade de Joelhos", "Knee Stability", "Estabilidad de Rodillas"),
                        tr(lang,
                                "Como seus joelhos se sentem em agachamentos, extensões e avanços?",
                                "How do your knees feel during squats, leg extensions, and lunges?",
                                "¿Cómo se sienten tus rodillas en sentadillas, extensiones y zancadas?"),
                        List.of(
                                opt("STABLE",
                                        tr(lang, "Firmes e totalmente confortáveis", "Rock solid and completely comfortable", "Firmes y totalmente cómodas"),
                                        tr(lang, "Todas as variações de quadríceps liberadas", "All quadriceps variations unlocked", "Todas las variantes de cuádriceps habilitadas")),
                                opt("MILD_DISCOMFORT",
                                        tr(lang, "Leve incômodo se descer rápido ou sem aquecer", "Mild discomfort if moving fast or without warming up", "Molestia leve al bajar rápido o sin calentar"),
                                        tr(lang, "Usa cadência controlada e aquecimento prévio de pernas", "Uses controlled tempo and dedicated lower-body warm-up", "Usa cadencia controlada y calentamiento previo de piernas")),
                                opt("SENSITIVE",
                                        tr(lang, "Sensíveis — preciso evitar impacto e sobrecarga brusca", "Sensitive — need to avoid impact and abrupt knee load", "Sensibles — necesito evitar impacto y sobrecarga brusca"),
                                        tr(lang, "Prioriza cadeia posterior, Leg Press estável e controle suave", "Prioritizes posterior chain, stable Leg Press, and smooth tempo", "Prioriza cadena posterior, prensa estable y control suave"))
                        )),

                q("q_mobility_ankles", 17,
                        tr(lang, "Mobilidade de Tornozelos", "Ankle Mobility", "Movilidad de Tobillos"),
                        tr(lang,
                                "Ao agachar sem apoiar nada nos pés, seus calcanhares ficam firmes no chão?",
                                "When squatting barefoot or in flat shoes, do your heels stay flat on the floor?",
                                "Al hacer sentadillas con calzado plano, ¿tus talones se quedan firmes en el suelo?"),
                        List.of(
                                opt("GOOD",
                                        tr(lang, "Sim — pés inteiros firmes no chão até embaixo", "Yes — whole foot stays flat all the way down", "Sí — todo el pie queda firme hasta abajo"),
                                        tr(lang, "Permite agachamentos livres profundos naturalmente", "Supports deep free-weight squats naturally", "Permite sentadillas libres profundas con naturalidad")),
                                opt("HEELS_LIFT",
                                        tr(lang, "Os calcanhares tendem a levantar ou travam cedo", "My heels tend to lift or stop early", "Los talones tienden a levantarse o se frenan pronto"),
                                        tr(lang, "Favorece Leg Press, Hack, Goblet e mobilidade de tornozelo", "Favors Leg Press, Hack Squat, Goblet, and ankle mobility", "Favorece prensa, Hack, copa y movilidad de tobillo"))
                        )),

                q("q_warmup_sets", 18,
                        tr(lang, "Séries de Aproximação", "Warm-Up Sets", "Series de Aproximación"),
                        tr(lang,
                                "Antes do primeiro exercício pesado do dia, como você prefere ajustar a carga?",
                                "Before your first heavy exercise of the day, how do you prefer to ramp weight?",
                                "Antes del primer ejercicio pesado del día, ¿cómo prefieres subir el peso?"),
                        List.of(
                                opt("NONE",
                                        tr(lang, "Vou direto ao peso de trabalho", "Go straight to working weight", "Voy directo al peso de trabajo"),
                                        tr(lang, "Mantém séries diretas sem pirâmide de aquecimento", "Keeps straight working sets without ramping", "Mantiene series directas sin pirámide previa")),
                                opt("ONE_FEELER",
                                        tr(lang, "1 série leve rápida para sentir o movimento", "1 light feeler set to groove the pattern", "1 serie ligera rápida para sentir el movimiento"),
                                        tr(lang, "Equilíbrio entre preparação articular e agilidade", "Balances joint prep with brisk session flow", "Equilibrio entre preparación articular y agilidad")),
                                opt("PROGRESSIVE_RAMP",
                                        tr(lang, "Progressão gradual aumentando o peso a cada série", "Gradual ramp increasing weight across sets", "Progresión gradual subiendo el peso en cada serie"),
                                        tr(lang, "Favorece pirâmide crescente para máxima segurança articular", "Favors ascending pyramids for optimal joint readiness", "Favorece pirámide ascendente para máxima seguridad articular"))
                        )),

                q("q_training_quality", 19,
                        tr(lang, "Foco de Execução", "Execution Focus", "Enfoque de Ejecución"),
                        tr(lang,
                                "O que faz você sentir que teve um treino realmente excelente?",
                                "What makes a workout feel truly rewarding and effective to you?",
                                "¿Qué te hace sentir que tuviste un entrenamiento realmente excelente?"),
                        List.of(
                                opt("CONTROL_TEMPO",
                                        tr(lang, "Execução super controlada e técnica impecável", "Ultra-controlled reps and crisp technique", "Ejecución muy controlada y técnica impecable"),
                                        tr(lang, "Aplica cadência controlada e repetições pausadas", "Applies controlled tempo and paused repetitions", "Aplica cadencia controlada y repeticiones pausadas")),
                                opt("MAX_LOAD",
                                        tr(lang, "Bater recordes de carga e ficar cada vez mais forte", "Hitting strength milestones and lifting heavier", "Superar récords de peso y ganar fuerza"),
                                        tr(lang, "Prioriza compostos principais, faixas de força e descansos cheios", "Prioritizes core compounds, strength rep ranges, and full rests", "Prioriza compuestos principales, rangos de fuerza y descansos completos")),
                                opt("MIND_MUSCLE",
                                        tr(lang, "Sentir o músculo alongar e contrair ao máximo", "Deep muscle stretch and strong squeeze every rep", "Sentir el músculo estirarse y contraerse al máximo"),
                                        tr(lang, "Prioriza polias, máquinas estáveis, contração de pico e parciais", "Prioritizes cables, stable machines, peak squeeze, and partials", "Prioriza poleas, máquinas estables, contracción pico y parciales")),
                                opt("FAST_PACE",
                                        tr(lang, "Ritmo acelerado, suor e sensação de alta energia", "Brisk pace, sweat, and high-energy flow", "Ritmo ágil, sudor y sensación de alta energía"),
                                        tr(lang, "Reduz descansos e integra superséries e finalizadores", "Shortens rests and integrates supersets and finishers", "Acorta descansos e integra superseries y remates"))
                        )),

                q("q_exercise_variety", 20,
                        tr(lang, "Preferência de Aparelhos", "Equipment Preference", "Preferencia de Aparatos"),
                        tr(lang,
                                "Qual combinação de exercícios você mais gosta no dia a dia?",
                                "Which style of exercise selection do you enjoy most day to day?",
                                "¿Qué estilo de selección de ejercicios disfrutas más día a día?"),
                        List.of(
                                opt("CLASSIC_STAPLES",
                                        tr(lang, "Clássicos consagrados e consistentes toda semana", "Proven classic staples kept consistent every week", "Clásicos probados y consistentes cada semana"),
                                        tr(lang, "Prioriza exercícios tradicionais de fácil progressão", "Prioritizes timeless lifts that are easy to progress", "Prioriza ejercicios tradicionales fáciles de progresar")),
                                opt("GUIDED_MACHINES",
                                        tr(lang, "Mais máquinas articuladas e polias guiadas", "More guided machines and cable stations", "Más máquinas guiadas y estaciones de polea"),
                                        tr(lang, "Máxima estabilidade articular e isolamento seguro", "Maximum joint stability and safe isolation", "Máxima estabilidad articular y aislamiento seguro")),
                                opt("FREE_DUMBBELLS",
                                        tr(lang, "Mais halteres e pesos livres", "More free weights and dumbbells", "Más mancuernas y pesos libres"),
                                        tr(lang, "Liberdade natural de trajetória e maior coordenação", "Natural movement freedom and stronger coordination", "Libertad natural de movimiento y mayor coordinación")),
                                opt("HIGH_VARIETY",
                                        tr(lang, "Maior variedade de ângulos entre os dias da semana", "Wider variety of angles across the week", "Mayor variedad de ángulos a lo largo de la semana"),
                                        tr(lang, "Evita repetir o mesmo exercício em sessões diferentes", "Avoids repeating identical exercises across different days", "Evita repetir el mismo ejercicio en sesiones distintas"))
                        )),

                q("q_weak_point_upper", 21,
                        tr(lang, "Ponto Fraco Superior", "Upper-Body Priority", "Prioridad Tren Superior"),
                        tr(lang,
                                "Nos membros superiores, qual detalhe você mais gostaria de desenvolver?",
                                "In your upper body, which specific area would you most like to bring up?",
                                "En el tren superior, ¿qué detalle específico te gustaría desarrollar más?"),
                        List.of(
                                opt("BALANCED",
                                        tr(lang, "Equilibrado — sem ponto fraco específico", "Balanced — no single lagging area", "Equilibrado — sin punto débil específico"),
                                        tr(lang, "Distribuição uniforme entre peito, costas, ombros e braços", "Even spread across chest, back, shoulders, and arms", "Reparto uniforme entre pecho, espalda, hombros y brazos")),
                                opt("UPPER_CHEST",
                                        tr(lang, "Peitoral superior", "Upper chest", "Pecho superior"),
                                        tr(lang, "Prioriza supinos e crucifixos inclinados", "Prioritizes incline presses and incline flyes", "Prioriza press y aperturas inclinadas")),
                                opt("BACK_WIDTH",
                                        tr(lang, "Largura das costas (dorsais)", "Back width (lats)", "Amplitud de espalda (dorsales)"),
                                        tr(lang, "Reforça puxadas verticais e barra fixa", "Emphasizes vertical pulldowns and pull-ups", "Refuerza jalones verticales y dominadas")),
                                opt("SIDE_DELTS",
                                        tr(lang, "Ombros laterais (aspecto mais largo)", "Side delts (broader shoulders)", "Hombro lateral (aspecto más ancho)"),
                                        tr(lang, "Reforça elevações laterais com halteres e polia", "Emphasizes dumbbell and cable lateral raises", "Refuerza elevaciones laterales con mancuernas y polea")),
                                opt("ARMS",
                                        tr(lang, "Bíceps e tríceps", "Biceps & triceps", "Bíceps y tríceps"),
                                        tr(lang, "Prioriza exercícios de maior amplitude para braços", "Prioritizes full-stretch arm exercises", "Prioriza ejercicios de máxima amplitud para brazos"))
                        )),

                q("q_weak_point_lower", 22,
                        tr(lang, "Ponto Fraco Inferior", "Lower-Body Priority", "Prioridad Tren Inferior"),
                        tr(lang,
                                "Nos membros inferiores, qual região merece atenção especial?",
                                "In your lower body, which region deserves extra attention?",
                                "En el tren inferior, ¿qué región merece atención especial?"),
                        List.of(
                                opt("BALANCED",
                                        tr(lang, "Equilibrado — pernas proporcionais", "Balanced — proportional legs", "Equilibrado — piernas proporcionales"),
                                        tr(lang, "Balanço entre frente da coxa, posterior, glúteos e panturrilha", "Balanced quads, hamstrings, glutes, and calves", "Balance entre cuádriceps, posteriores, glúteos y pantorrillas")),
                                opt("QUADS",
                                        tr(lang, "Frente da coxa (quadríceps)", "Front of thighs (quads)", "Parte frontal del muslo (cuádriceps)"),
                                        tr(lang, "Reforça agachamentos, Leg Press e cadeira extensora", "Emphasizes squats, Leg Press, and leg extensions", "Refuerza sentadillas, prensa y extensión de cuádriceps")),
                                opt("HAMSTRINGS",
                                        tr(lang, "Posterior de coxa", "Hamstrings", "Isquiotibiales"),
                                        tr(lang, "Reforça stiff, mesa flexora e cadeira flexora", "Emphasizes Romanian deadlifts and leg curls", "Refuerza peso muerto rumano y curl femoral")),
                                opt("GLUTES",
                                        tr(lang, "Glúteos", "Glutes", "Glúteos"),
                                        tr(lang, "Reforça elevação pélvica, búlgaro e coice na polia", "Emphasizes hip thrusts, split squats, and kickbacks", "Refuerza empuje de cadera, búlgara y patada en polea")),
                                opt("CALVES",
                                        tr(lang, "Panturrilhas", "Calves", "Pantorrillas"),
                                        tr(lang, "Garante estímulo frequente de panturrilha em pé e sentado", "Ensures frequent standing and seated calf work", "Asegura trabajo frecuente de pantorrilla de pie y sentado"))
                        )),

                q("q_cardio_conditioning", 23,
                        tr(lang, "Condicionamento", "Conditioning", "Acondicionamiento"),
                        tr(lang,
                                "Deseja incluir finalizadores metabólicos ou de condicionamento no treino?",
                                "Would you like metabolic or conditioning finishers included in your sessions?",
                                "¿Deseas incluir remates metabólicos o de acondicionamiento en tus sesiones?"),
                        List.of(
                                opt("NO",
                                        tr(lang, "Não — foco 100% em musculação tradicional", "No — keep 100% focus on resistance training", "No — enfoque 100% en entrenamiento de fuerza"),
                                        tr(lang, "Mantém toda a energia dedicada à força e hipertrofia", "Keeps all energy focused on strength and hypertrophy", "Mantiene toda la energía en fuerza e hipertrofia")),
                                opt("LIGHT_FINISHER",
                                        tr(lang, "Sim — um finalizador leve no último exercício", "Yes — a light energetic finisher at the end", "Sí — un remate ligero en el último ejercicio"),
                                        tr(lang, "Adiciona uma técnica finalizadora segura no encerramento", "Adds a safe finishing technique on the final accessory", "Añade una técnica finalizadora segura al cierre")),
                                opt("METABOLIC_EMOM_AMRAP",
                                        tr(lang, "Sim — blocos dinâmicos (EMOM / AMRAP) para fôlego e queima", "Yes — energetic EMOM / AMRAP blocks for stamina & burn", "Sí — bloques dinámicos (EMOM / AMRAP) para resistencia y quema"),
                                        tr(lang, "Inclui finalizadores cronometrados em exercícios seguros", "Includes timed conditioning finishers on safe movements", "Incluye remates cronometrados en ejercicios seguros"))
                        )),

                q("q_session_pace", 24,
                        tr(lang, "Ritmo de Descanso", "Rest Pace", "Ritmo de Descanso"),
                        tr(lang,
                                "Como você prefere gerenciar os intervalos de descanso entre as séries?",
                                "How do you prefer to pace your rest intervals between sets?",
                                "¿Cómo prefieres gestionar los descansos entre series?"),
                        List.of(
                                opt("FULL_REST",
                                        tr(lang, "Descansos completos para levantar mais carga", "Full rest periods to lift heavier weights", "Descansos completos para mover más peso"),
                                        tr(lang, "Pausas mais generosas nos exercícios principais", "More generous rest intervals on main lifts", "Pausas más generosas en los ejercicios principales")),
                                opt("BALANCED_REST",
                                        tr(lang, "Equilibrado — nem muito longo nem apressado", "Balanced — neither rushed nor too long", "Equilibrado — ni apurado ni demasiado largo"),
                                        tr(lang, "Intervalos clássicos calibrados pelo tipo de exercício", "Classic intervals calibrated to each exercise role", "Intervalos clásicos calibrados por tipo de ejercicio")),
                                opt("SHORT_DYNAMIC",
                                        tr(lang, "Descansos curtos e treino bem dinâmico", "Shorter rests and an energetic workout pace", "Descansos cortos y entrenamiento dinámico"),
                                        tr(lang, "Mantém frequência cardíaca elevada e sessão ágil", "Keeps heart rate up and finishes sessions briskly", "Mantiene el ritmo alto y termina ágilmente"))
                        )),

                q("q_volume_tolerance", 25,
                        tr(lang, "Volume por Sessão", "Session Volume", "Volumen por Sesión"),
                        tr(lang,
                                "Quantas séries por sessão seu corpo tolera bem sem ficar esgotado?",
                                "How much working volume per session does your body handle comfortably?",
                                "¿Cuánto volumen por sesión tolera bien tu cuerpo sin agotarse?"),
                        List.of(
                                opt("LOW_VOLUME",
                                        tr(lang, "Treinos enxutos — poucas séries muito bem feitas", "Lean workouts — fewer, high-quality sets", "Entrenos compactos — menos series muy bien hechas"),
                                        tr(lang, "Prioriza 2 a 3 séries bem executadas e recuperação rápida", "Prioritizes 2 to 3 crisp sets and fast recovery", "Prioriza 2 a 3 series limpias y recuperación rápida")),
                                opt("MODERATE_VOLUME",
                                        tr(lang, "Volume moderado — 3 a 4 séries por exercício", "Moderate volume — 3 to 4 sets per exercise", "Volumen moderado — 3 a 4 series por ejercicio"),
                                        tr(lang, "Faixa mais versátil para resultados consistentes", "Most versatile range for consistent progress", "Rango más versátil para resultados consistentes")),
                                opt("HIGH_VOLUME",
                                        tr(lang, "Volume alto — gosto de treinar bastante quando tenho tempo", "Higher volume — enjoy doing extra sets when time allows", "Volumen alto — disfruto hacer más series cuando hay tiempo"),
                                        tr(lang, "Aproveita o tempo da sessão com séries extras nos principais", "Uses session time for extra working sets on main lifts", "Aprovecha el tiempo con series extra en los principales"))
                        )),

                q("q_unilateral_pref", 26,
                        tr(lang, "Exercícios Unilaterais", "Single-Side Work", "Trabajo Unilateral"),
                        tr(lang,
                                "Você gosta de exercícios unilaterais (um braço ou uma perna de cada vez)?",
                                "Do you enjoy single-arm and single-leg exercises to balance both sides?",
                                "¿Te gustan los ejercicios unilaterales (un brazo o una pierna a la vez)?"),
                        List.of(
                                opt("YES_EVERY_DAY",
                                        tr(lang, "Sim — quero corrigir assimetrias em praticamente todo treino", "Yes — include single-side balance work almost every workout", "Sí — incluir equilibrio unilateral en casi cada sesión"),
                                        tr(lang, "Prioriza remada serrote, búlgaro, avanços e halteres", "Prioritizes one-arm rows, split squats, lunges, and dumbbells", "Prioriza remo unilateral, búlgara, zancadas y mancuernas")),
                                opt("SOME_UNILATERAL",
                                        tr(lang, "Moderado — 1 ou 2 exercícios unilaterais já bastam", "Moderate — 1 or 2 single-side moves is plenty", "Moderado — 1 o 2 ejercicios unilaterales bastan"),
                                        tr(lang, "Mistura boa entre movimentos bilaterais e unilaterais", "Nice blend of two-sided and single-sided exercises", "Buena mezcla entre bilaterales y unilaterales")),
                                opt("MOSTLY_BILATERAL",
                                        tr(lang, "Prefiro treinar os dois lados juntos para ser mais rápido", "Prefer training both sides together to save time", "Prefiero entrenar ambos lados juntos para ahorrar tiempo"),
                                        tr(lang, "Sessões mais objetivas e fáceis de encaixar no relógio", "More streamlined sessions that fit tight schedules", "Sesiones más directas y fáciles de ajustar al tiempo"))
                        )),

                q("q_core_priority", 27,
                        tr(lang, "Abdômen e Core", "Abs & Core", "Abdomen y Core"),
                        tr(lang,
                                "Com que frequência você quer exercícios diretos de abdômen e core?",
                                "How often do you want direct ab and core exercises in your plan?",
                                "¿Con qué frecuencia quieres ejercicios directos de abdomen y core?"),
                        List.of(
                                opt("MINIMAL",
                                        tr(lang, "Mínimo — apenas nos dias de perna ou corpo inteiro", "Minimal — only on leg or full-body days", "Mínimo — solo en días de pierna o cuerpo completo"),
                                        tr(lang, "Reserva mais tempo para os grandes grupos musculares", "Saves more time for major muscle groups", "Reserva más tiempo para grupos musculares grandes")),
                                opt("MODERATE",
                                        tr(lang, "Moderado — 2 a 3 vezes por semana", "Moderate — 2 to 3 times per week", "Moderado — 2 a 3 veces por semana"),
                                        tr(lang, "Frequência equilibrada entre pranchas e abdominais", "Balanced frequency mixing planks and crunches", "Frecuencia equilibrada entre planchas y abdominales")),
                                opt("HIGH_DIRECT_CORE",
                                        tr(lang, "Alta — quero trabalhar abdômen quase todo treino", "High — want direct core work in most sessions", "Alta — quiero trabajar abdomen casi en cada sesión"),
                                        tr(lang, "Inclui core focado com foco em estabilidade e definição", "Adds dedicated core work for stability and definition", "Incluye trabajo dedicado de core para estabilidad y definición"))
                        )),

                q("q_grip_forearms", 28,
                        tr(lang, "Pegada e Antebraço", "Grip & Forearms", "Agarre y Antebrazos"),
                        tr(lang,
                                "Sua mão ou antebraço costuma cansar antes das costas em remadas e puxadas?",
                                "Do your hands or forearms tire out before your back during rows and pulls?",
                                "¿Tus manos o antebrazos se cansan antes que tu espalda en remos y jalones?"),
                        List.of(
                                opt("NO_ISSUE",
                                        tr(lang, "Não — minha pegada aguenta tranquilo", "No — my grip holds up comfortably", "No — mi agarre aguanta sin problemas"),
                                        tr(lang, "Todas as variações livres de puxada e remada liberadas", "All free-weight pull and row variations unlocked", "Todas las variantes libres de tirón y remo habilitadas")),
                                opt("SOMETIMES",
                                        tr(lang, "Às vezes nas últimas séries mais pesadas", "Sometimes on the heaviest final sets", "A veces en las últimas series más pesadas"),
                                        tr(lang, "Alterna pegadas e usa dicas práticas de apoio quando necessário", "Varies grips and adds practical grip cues when helpful", "Alterna agarres y añade consejos prácticos cuando ayuda")),
                                opt("YES_LIMITS_PULLS",
                                        tr(lang, "Sim — a pegada falha bem antes das costas", "Yes — my grip gives out well before my back", "Sí — el agarre falla mucho antes que la espalda"),
                                        tr(lang, "Favorece máquinas guiadas, polias e sugere uso de straps nas pesadas", "Favors guided machines/cables and cues straps on heavy pulls", "Favorece máquinas y poleas y sugiere correas en tirones pesados"))
                        )),

                q("q_failure_proximity", 29,
                        tr(lang, "Proximidade do Limite", "Effort Proximity", "Proximidad al Límite"),
                        tr(lang,
                                "Quão perto do seu limite máximo você prefere chegar ao final das séries?",
                                "How close to your maximum effort do you prefer to finish working sets?",
                                "¿Qué tan cerca de tu límite máximo prefieres terminar las series?"),
                        List.of(
                                opt("LEAVE_2_3",
                                        tr(lang, "Confortável — parar sobrando 2 a 3 repetições limpas", "Comfortable — stop with 2 to 3 clean reps in reserve", "Cómodo — parar guardando 2 a 3 repeticiones limpias"),
                                        tr(lang, "Excelente para manter postura perfeita e baixa fadiga", "Great for crisp posture and low fatigue", "Excelente para mantener postura perfecta y baja fatiga")),
                                opt("LEAVE_1",
                                        tr(lang, "Desafiador — parar a cerca de 1 repetição do limite", "Challenging — stop about 1 rep shy of your limit", "Desafiante — parar a cerca de 1 repetición del límite"),
                                        tr(lang, "Equilíbrio comprovado entre ganho muscular e constância", "Proven sweet spot between muscle growth and consistency", "Equilibrio probado entre crecimiento muscular y constancia")),
                                opt("NEAR_FAILURE_SAFE",
                                        tr(lang, "Bem intenso — chegar ao limite em máquinas e isoladores seguros", "Very intense — push to the limit on safe machines & isolations", "Muy intenso — llegar al límite en máquinas y aislados seguros"),
                                        tr(lang, "Libera estímulo máximo nos exercícios guiados e estáveis", "Unlocks maximum effort on stable, guided movements", "Desbloquea estímulo máximo en ejercicios guiados y estables"))
                        )),

                q("q_schedule_consistency", 30,
                        tr(lang, "Rotina Semanal", "Weekly Routine", "Rutina Semanal"),
                        tr(lang,
                                "Sua rotina semanal de treinos é fixa nos mesmos dias ou varia bastante?",
                                "Are your weekly workout days fixed or do they change often?",
                                "¿Tus días de entrenamiento son fijos o varían bastante cada semana?"),
                        List.of(
                                opt("FIXED_DAYS",
                                        tr(lang, "Fixa — consigo manter os mesmos dias toda semana", "Fixed — I can keep the same days every week", "Fija — puedo mantener los mismos días cada semana"),
                                        tr(lang, "Ideal para divisões estruturadas e evolução previsível", "Ideal for structured splits and predictable progression", "Ideal para divisiones estructuradas y progreso predecible")),
                                opt("FLEXIBLE_ROTATING",
                                        tr(lang, "Variável — às vezes preciso reorganizar os dias", "Flexible — I sometimes shift days around", "Variable — a veces necesito reorganizar los días"),
                                        tr(lang, "Prioriza sessões equilibradas que funcionam bem mesmo se trocar o dia", "Prioritizes balanced sessions that stay effective if days shift", "Prioriza sesiones equilibradas que funcionan aunque cambies el día"))
                        ))
        );
    }

    private static QuestionnaireQuestion q(
            String id,
            int order,
            String category,
            String prompt,
            List<QuestionnaireOption> options
    ) {
        return new QuestionnaireQuestion(id, order, category, prompt, options);
    }

    private static QuestionnaireOption opt(String value, String label, String hint) {
        return new QuestionnaireOption(value, label, hint);
    }

    private static String tr(AppLanguage lang, String pt, String en, String es) {
        return switch (lang) {
            case PT_BR -> pt;
            case EN -> en;
            case ES -> es;
        };
    }
}
