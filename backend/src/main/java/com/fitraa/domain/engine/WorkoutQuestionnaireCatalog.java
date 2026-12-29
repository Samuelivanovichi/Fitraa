package com.fitraa.domain.engine;

import com.fitraa.domain.model.AppLanguage;
import com.fitraa.domain.model.QuestionnaireMode;
import java.util.ArrayList;
import java.util.EnumMap;
import java.util.List;
import java.util.Map;

/**
 * Evidence-based dual-form intake catalog grounded in:
 *  - PAR-Q+ & ACSM Preparticipation Screening Guidelines
 *  - FITT-VP Exercise Prescription & NSCA Needs Analysis
 *  - Schoenfeld & Israetel Hypertrophy Volume Landmarks (MEV / MAV / MRV)
 *  - Zourdos RIR/RPE Autoregulation & Daily Undulating Periodization (DUP)
 *  - Functional Movement Screen (FMS) & Stuart McGill Spine Biomechanics
 *  - RAMP Warm-Up Protocol & Clinical Sports Physiotherapy
 *
 * Form 1 (SHORT): 8 orthogonal high-impact questions (~1 min), zero redundancy with Ficha Técnica.
 * Form 2 (LONG): 18 questions (8 core + 10 clinical/biomechanical/physiotherapy screens, ~2.5 min),
 *                with true multi-select support where users naturally present multiple needs.
 */
public final class WorkoutQuestionnaireCatalog {

    private static final Map<AppLanguage, List<QuestionnaireQuestion>> SHORT_BY_LANG;
    private static final Map<AppLanguage, List<QuestionnaireQuestion>> LONG_BY_LANG;

    static {
        EnumMap<AppLanguage, List<QuestionnaireQuestion>> shortMap = new EnumMap<>(AppLanguage.class);
        EnumMap<AppLanguage, List<QuestionnaireQuestion>> longMap = new EnumMap<>(AppLanguage.class);

        for (AppLanguage lang : AppLanguage.values()) {
            List<QuestionnaireQuestion> core = buildEssential8(lang);
            List<QuestionnaireQuestion> clinical = buildClinicalBiomechanical10(lang);
            List<QuestionnaireQuestion> full = new ArrayList<>(core.size() + clinical.size());
            full.addAll(core);
            full.addAll(clinical);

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

    // =========================================================================
    // FORMULÁRIO 1: ESSENCIAL CIENTÍFICO (8 perguntas ortogonais, zero redundância)
    // =========================================================================
    private static List<QuestionnaireQuestion> buildEssential8(AppLanguage lang) {
        return List.of(
                single("q_environment", 1,
                        tr(lang, "Local e Equipamentos", "Training Environment", "Entorno y Equipo"),
                        tr(lang,
                                "Onde você vai realizar esta rotina?",
                                "Where will you perform this workout plan?",
                                "¿Dónde vas a realizar esta rutina?"),
                        tr(lang, "NSCA Needs Analysis · usa sua ficha de Configurar Academia e Configurar Casa",
                                "NSCA Needs Analysis · uses your Gym & Home Equipment setup",
                                "NSCA Needs Analysis · usa tu configuración de Gimnasio y Casa"),
                        List.of(
                                opt("GYM",
                                        tr(lang, "Na minha academia", "At my commercial gym", "En mi gimnasio"),
                                        tr(lang, "Usa todo o catálogo e exclui automaticamente os aparelhos que você marcou como ausentes em Configurar Academia",
                                                "Uses the full gym catalog while automatically skipping machines you marked missing in Gym Setup",
                                                "Usa el catálogo completo excluyendo máquinas marcadas como ausentes")),
                                opt("HOME",
                                        tr(lang, "Em casa (com meus equipamentos)", "At home (using my home gear)", "En casa (con mi equipamiento)"),
                                        tr(lang, "Monta 100% baseado nos equipamentos que você marcou em Configurar Casa + peso corporal",
                                                "Built 100% from the equipment selected in Home Setup plus bodyweight movements",
                                                "100% basado en los equipos marcados en Configurar Casa + peso corporal")),
                                opt("HYBRID",
                                        tr(lang, "Híbrido (academia + dias em casa)", "Hybrid (gym + home days)", "Híbrido (gimnasio + días en casa)"),
                                        tr(lang, "Mantém os dias principais na academia e adapta o último dia da semana para treinar em casa",
                                                "Keeps primary compound days at the gym and adapts extra sessions for home gear",
                                                "Mantiene los días principales en gimnasio y adapta sesiones extra para casa"))
                        )),

                single("q_goal", 2,
                        tr(lang, "Objetivo Fisiológico", "Physiological Goal", "Objetivo Fisiológico"),
                        tr(lang,
                                "Qual é o objetivo principal deste ciclo de treino?",
                                "What is your primary physiological goal for this training block?",
                                "¿Cuál es el objetivo fisiológico principal de este ciclo?"),
                        tr(lang, "Princípio FITT-VP (ACSM) · define zona de repetições, descanso e volume",
                                "ACSM FITT-VP Principle · calibrates rep zones, rest, and set volume",
                                "Principio FITT-VP (ACSM) · define rango de repeticiones, descanso y volumen"),
                        List.of(
                                opt("HYPERTROPHY",
                                        tr(lang, "Hipertrofia (ganho de massa muscular)", "Hypertrophy (muscle growth)", "Hipertrofia (masa muscular)"),
                                        tr(lang, "Faixa 6–15 reps, alta tensão mecânica e volume semanal ideal para hipertrofia",
                                                "6–15 rep zone, high mechanical tension, and ideal weekly volume for growth",
                                                "Rango 6–15 reps, tensión mecánica y volumen semanal óptimo")),
                                opt("STRENGTH",
                                        tr(lang, "Força máxima e progressão de carga", "Maximal strength & heavy lifts", "Fuerza máxima y cargas"),
                                        tr(lang, "Compostos prioritários em 3–6 reps, descansos longos e foco neural",
                                                "Core compounds in 3–6 reps, full rest periods, and neural progression",
                                                "Compuestos en 3–6 reps, descansos completos y enfoque neural")),
                                opt("BODY_RECOMPOSITION",
                                        tr(lang, "Recomposição corporal (músculo + menos gordura)", "Body recomposition (build muscle & lean out)", "Recomposición corporal"),
                                        tr(lang, "Equilibra tensão mecânica para hipertrofia com ótima densidade metabólica",
                                                "Balances mechanical tension for growth with brisk metabolic density",
                                                "Equilibra hipertrofia con buena densidad de sesión")),
                                opt("FAT_LOSS",
                                        tr(lang, "Emagrecimento preservando massa magra", "Fat loss while preserving lean mass", "Pérdida de grasa preservando músculo"),
                                        tr(lang, "Mantém estímulo de força para reter músculo com pausas mais dinâmicas",
                                                "Preserves strength stimulus to protect muscle with brisker pacing",
                                                "Mantiene estímulo de fuerza con pausas más dinámicas")),
                                opt("ENDURANCE",
                                        tr(lang, "Condicionamento físico e resistência muscular", "Conditioning & muscular endurance", "Resistencia y acondicionamiento"),
                                        tr(lang, "Séries mais longas (15–20 reps), pausas curtas e maior fôlego",
                                                "Higher rep sets (15–20 reps), shorter rests, and work capacity",
                                                "Series largas (15–20 reps), pausas cortas y mayor resistencia")),
                                opt("ATHLETIC_PERFORMANCE",
                                        tr(lang, "Performance esportiva, explosão e agilidade", "Athletic performance, explosiveness & agility", "Rendimiento deportivo, explosión y agilidad"),
                                        tr(lang, "Combina força relativa, impulsão, velocidade, core e prevenção de lesões para seu esporte",
                                                "Combines relative strength, jump power, speed, core, and sport injury prevention",
                                                "Combina fuerza, salto, velocidad, core y prevención de lesiones deportivas")),
                                opt("GENERAL_HEALTH",
                                        tr(lang, "Saúde articular, postura e longevidade", "Joint health, posture & longevity", "Salud articular, postura y longevidad"),
                                        tr(lang, "Prioriza mobilidade, estabilidade, cadência controlada e baixo estresse articular",
                                                "Prioritizes mobility, stability, controlled tempo, and joint-friendly selection",
                                                "Prioriza movilidad, estabilidad y selección amigable con las articulaciones"))
                        )),

                single("q_days", 3,
                        tr(lang, "Frequência Semanal", "Weekly Frequency", "Frecuencia Semanal"),
                        tr(lang,
                                "Quantos dias por semana você consegue treinar com constância?",
                                "How many days per week can you consistently commit to training?",
                                "¿Cuántos días por semana puedes entrenar con constancia?"),
                        tr(lang, "Meta-análise Schoenfeld · aderência real supera frequência teórica",
                                "Schoenfeld Meta-Analysis · consistent adherence beats over-scheduling",
                                "Metaanálisis Schoenfeld · la adherencia real supera la teoría"),
                        List.of(
                                opt("2",
                                        tr(lang, "2 dias por semana", "2 days per week", "2 días por semana"),
                                        tr(lang, "Corpo inteiro eficiente — estimula cada músculo 2x por semana", "Efficient full-body — stimulates every muscle 2x/week", "Cuerpo completo eficiente 2x/semana")),
                                opt("3",
                                        tr(lang, "3 dias por semana", "3 days per week", "3 días por semana"),
                                        tr(lang, "Excelente relação estímulo-recuperação com 48h entre sessões", "Optimal stimulus-to-recovery ratio with 48h between sessions", "Gran equilibrio estímulo-recuperación")),
                                opt("4",
                                        tr(lang, "4 dias por semana", "4 days per week", "4 días por semana"),
                                        tr(lang, "Divisão versátil com 2x/semana por grupo e foco técnico", "Versatile 2x/week frequency per muscle with sharp focus", "División versátil 2x/semana por grupo")),
                                opt("5",
                                        tr(lang, "5 dias por semana", "5 days per week", "5 días por semana"),
                                        tr(lang, "Alto volume bem distribuído sem sessões excessivamente longas", "High weekly volume spread cleanly across focused sessions", "Alto volumen bien distribuido")),
                                opt("6",
                                        tr(lang, "6 dias por semana", "6 days per week", "6 días por semana"),
                                        tr(lang, "Máxima frequência e detalhamento para atletas bem recuperados", "High frequency and detail for well-recovered athletes", "Alta frecuencia para máximo detalle"))
                        )),

                single("q_session_time", 4,
                        tr(lang, "Tempo por Sessão", "Session Duration", "Duración por Sesión"),
                        tr(lang,
                                "Quanto tempo real você tem disponível por treino (já contando aquecimento)?",
                                "How much real time do you have per session (including warm-up)?",
                                "¿Cuánto tiempo real tienes disponible por sesión?"),
                        tr(lang, "Orçamento Temporal FITT-VP · calibra quantidade exata de exercícios e séries",
                                "FITT-VP Time Budget · calibrates exact exercise count and rest pacing",
                                "Presupuesto FITT-VP · calibra ejercicios y descansos sin pasarse"),
                        List.of(
                                opt("30",
                                        tr(lang, "30 minutos (treino expresso)", "30 minutes (express)", "30 minutos (exprés)"),
                                        tr(lang, "Seleção cirúrgica de compostos eficientes e pausas enxutas", "Surgical compound selection with streamlined pacing", "Compuestos esenciales y pausas ágiles")),
                                opt("45",
                                        tr(lang, "45 minutos", "45 minutes", "45 minutos"),
                                        tr(lang, "Equilíbrio entre grandes compostos e acessórios essenciais", "Balanced mix of primary compounds and key accessories", "Equilibrio entre básicos y accesorios")),
                                opt("60",
                                        tr(lang, "60 minutos (padrão ouro)", "60 minutes (gold standard)", "60 minutos (estándar)"),
                                        tr(lang, "Tempo ideal para aquecimento, compostos pesados e isoladores", "Ideal window for warm-up, main lifts, and targeted isolations", "Ventana ideal para calentamiento, básicos y aislados")),
                                opt("75",
                                        tr(lang, "75 minutos", "75 minutes", "75 minutos"),
                                        tr(lang, "Permite descansos completos e trabalho extra de pontos fracos", "Allows full rest intervals and dedicated weak-point volume", "Permite descansos completos y volumen extra")),
                                opt("90",
                                        tr(lang, "90 minutos", "90 minutes", "90 minutos"),
                                        tr(lang, "Sessão completa para alto volume, mobilidade e força máxima", "Full session for high volume, mobility, and heavy strength", "Sesión completa de alto volumen y fuerza"))
                        )),

                single("q_split_pref", 5,
                        tr(lang, "Divisão Semanal", "Weekly Split", "División Semanal"),
                        tr(lang,
                                "Qual estrutura de divisão semanal você prefere seguir?",
                                "Which weekly split structure do you prefer?",
                                "¿Qué estructura de división semanal prefieres?"),
                        tr(lang, "Organização semanal · sempre respeitando os dias que você escolheu",
                                "Weekly architecture · always honoring your chosen days/week",
                                "Estructura semanal · siempre respeta tus días elegidos"),
                        List.of(
                                opt("AUTO",
                                        tr(lang, "Automático (escolher a melhor divisão para mim)", "Automatic (pick the optimal split for me)", "Automático (elegir la mejor división)"),
                                        tr(lang, "Cruza seus dias, objetivo, foco muscular e lesões para montar a divisão mais eficiente",
                                                "Cross-references days, goal, priorities, and injuries for optimal split selection",
                                                "Cruza días, objetivo, prioridades y lesiones automáticamente")),
                                opt("FULL_BODY",
                                        tr(lang, "Corpo Inteiro (Full Body)", "Full Body", "Cuerpo Completo (Full Body)"),
                                        tr(lang, "Trabalha superiores e inferiores na mesma sessão com alta frequência", "Trains upper and lower body every session with high frequency", "Trabaja todo el cuerpo cada sesión")),
                                opt("UPPER_LOWER",
                                        tr(lang, "Superior e Inferior (Upper / Lower)", "Upper / Lower", "Torso / Pierna (Upper / Lower)"),
                                        tr(lang, "Alterna dias de membros superiores e dias de pernas/glúteos", "Alternates upper-body days and lower-body days", "Alterna días de torso y días de pierna")),
                                opt("PUSH_PULL_LEGS",
                                        tr(lang, "Empurrar, Puxar e Pernas (PPL)", "Push / Pull / Legs", "Empuje, Tirón y Piernas (PPL)"),
                                        tr(lang, "Agrupa sinergistas naturais reduzindo sobreposição de fadiga", "Groups natural movement synergies to minimize overlap", "Agrupa sinergistas reduciendo fatiga cruzada")),
                                opt("CLASSIC_ABC",
                                        tr(lang, "ABC / ABCD / ABCDE Clássico", "Classic ABC / ABCD / ABCDE", "ABC / ABCD / ABCDE Clásico"),
                                        tr(lang, "Dedica cada dia a 1 ou 2 grupos musculares com alto foco", "Dedicates each session to 1–2 targeted muscle groups", "Enfoca cada día en 1–2 grupos musculares")),
                                opt("SPECIALIZATION",
                                        tr(lang, "Especialização em Pontos Prioritários", "Priority Muscle Specialization", "Especialización Prioritaria"),
                                        tr(lang, "Direciona volume extra para os grupos musculares que você quer destacar", "Channels extra weekly sets to your priority areas", "Concentra volumen extra en tus prioridades"))
                        )),

                multi("q_focus_areas", 6, 2, "BALANCED",
                        tr(lang, "Prioridade Muscular", "Muscle Priorities", "Prioridades Musculares"),
                        tr(lang,
                                "Quais regiões você quer priorizar neste ciclo? (escolha até 2 ou Equilibrado)",
                                "Which muscle regions do you want to emphasize? (pick up to 2 or Balanced)",
                                "¿Qué zonas musculares quieres priorizar? (elige hasta 2 o Equilibrado)"),
                        tr(lang, "Alocação de Volume Semanal (Israetel) · prioriza sem negligenciar postura",
                                "Weekly Volume Allocation · boosts priority groups without imbalances",
                                "Asignación de volumen semanal sin desequilibrios"),
                        List.of(
                                opt("BALANCED",
                                        tr(lang, "Corpo equilibrado (proporção simétrica)", "Balanced full-body proportion", "Cuerpo equilibrado"),
                                        tr(lang, "Desenvolvimento harmônico de todos os grupos musculares", "Even development across upper body, lower body, and core", "Desarrollo armónico general")),
                                opt("CHEST_UPPER",
                                        tr(lang, "Peitoral (especialmente superior)", "Chest (upper-chest emphasis)", "Pecho (énfasis superior)"),
                                        tr(lang, "Mais ângulos inclinados e empurradas horizontais eficientes", "Extra incline angles and quality horizontal pressing", "Más ángulos inclinados y press")),
                                opt("BACK_POSTURE",
                                        tr(lang, "Costas (largura, espessura e postura)", "Back (width, thickness & posture)", "Espalda (amplitud y postura)"),
                                        tr(lang, "Reforça puxadas verticais, remadas apoiadas e parte posterior", "Boosts vertical pulls, rows, and postural upper back", "Refuerza jalones, remos y postura")),
                                opt("SHOULDERS_3D",
                                        tr(lang, "Ombros (deltoide lateral e posterior)", "Shoulders (side & rear delts)", "Hombros (lateral y posterior)"),
                                        tr(lang, "Elevações laterais em múltiplos ângulos e saúde escapular", "Multi-angle lateral raises and rear-delt balance", "Elevaciones laterales y deltoide posterior")),
                                opt("QUADS",
                                        tr(lang, "Quadríceps (frente da coxa)", "Quadriceps", "Cuádriceps"),
                                        tr(lang, "Ênfase em padrões dominantes de joelho seguros para sua biomecânica", "Focus on biomechanically safe knee-dominant volume", "Foco en patrones dominantes de rodilla")),
                                opt("GLUTES_POSTERIOR",
                                        tr(lang, "Glúteos e Posteriores de coxa", "Glutes & Hamstrings", "Glúteos e Isquiotibiales"),
                                        tr(lang, "Elevação pélvica, pontes, extensões de quadril, flexoras e abdutores", "Hip thrusts, bridges, hip hinges, leg curls, and abductors", "Empuje de cadera, puentes y curl femoral")),
                                opt("ARMS",
                                        tr(lang, "Braços (bíceps, tríceps e antebraços)", "Arms (biceps, triceps & forearms)", "Brazos (bíceps, tríceps y antebrazos)"),
                                        tr(lang, "Volume direto em posições alongadas e encurtadas", "Direct stretched and shortened arm volume", "Volumen directo variado de brazos")),
                                opt("CORE_ABS",
                                        tr(lang, "Abdômen e Estabilidade de Core", "Abs & Core Stability", "Abdomen y Core"),
                                        tr(lang, "Combina flexão abdominal e anti-extensão (pranchas/dead bug)", "Combines flexion and anti-extension core training", "Combina flexión y anti-extensión"))
                        )),

                single("q_effort_style", 7,
                        tr(lang, "Esforço e Método", "Effort & Set Method", "Esfuerzo y Método"),
                        tr(lang,
                                "Como você prefere conduzir a intensidade e o estilo das séries?",
                                "How do you prefer to regulate effort and set structure?",
                                "¿Cómo prefieres regular el esfuerzo y estilo de series?"),
                        tr(lang, "Autorregulação RIR / RPE (Zourdos) · controla proximidade da falha e fadiga",
                                "Zourdos RIR/RPE Autoregulation · controls failure proximity and CNS fatigue",
                                "Autorregulación RIR/RPE · controla fatiga y proximidad al fallo"),
                        List.of(
                                opt("CONSERVATIVE_TECHNIQUE",
                                        tr(lang, "Técnica impecável e controle (2–3 reps na reserva)", "Crisp technique & control (2–3 reps in reserve)", "Técnica impecable (2–3 reps de reserva)"),
                                        tr(lang, "Séries retas e cadência controlada — altíssima consistência e baixo desgaste",
                                                "Straight sets & controlled tempo — crisp form and low joint fatigue",
                                                "Series rectas y cadencia limpia con bajo desgaste")),
                                opt("PROGRESSIVE_HYPERTROPHY",
                                        tr(lang, "Progressão clássica desafiadora (1–2 reps na reserva)", "Classic progressive challenge (1–2 reps in reserve)", "Progresión clásica (1–2 reps de reserva)"),
                                        tr(lang, "Combina séries retas e pirâmides nos compostos para subir carga toda semana",
                                                "Blends straight sets and pyramids on compounds for weekly overload",
                                                "Combina series rectas y pirámides para subir carga")),
                                opt("TIME_EFFICIENT_DENSITY",
                                        tr(lang, "Alta densidade e ritmo ágil (Super-Set / Rest-Pause / Myo)", "High density & brisk pace (Super-Sets / Myo-Reps)", "Alta densidad (Super-Set / Myo-Reps)"),
                                        tr(lang, "Ótimo estímulo muscular em menos tempo usando agrupamentos seguros",
                                                "Strong stimulus in less time via antagonist supersets and rest-pause",
                                                "Gran estímulo en menos tiempo con agrupaciones seguras")),
                                opt("HIGH_INTENSITY_ADVANCED",
                                        tr(lang, "Intensidade avançada (Drop-Set, Cluster e Parciais)", "Advanced intensity (Drop-Sets, Clusters & Partials)", "Intensidad avanzada (Drop-Set / Cluster)"),
                                        tr(lang, "Aplica técnicas intensas apenas em exercícios estáveis e seguros (nível intermediário+)",
                                                "Applies advanced intensity methods strictly on safe, stable lifts",
                                                "Técnicas avanzadas aplicadas solo en ejercicios seguros"))
                        )),

                single("q_readiness_recovery", 8,
                        tr(lang, "Recuperação e Sono", "Recovery & Sleep", "Recuperación y Sueño"),
                        tr(lang,
                                "Como estão seu sono, estresse e nível de energia nesta fase?",
                                "How are your sleep, daily stress, and energy recovery right now?",
                                "¿Cómo están tu sueño, estrés y energía en esta etapa?"),
                        tr(lang, "Fisiologia da Recuperação (ACSM) · ajusta MRV, pausas e carga axial",
                                "Recovery Physiology · calibrates MRV ceiling, rest, and CNS load",
                                "Fisiología de recuperación · calibra volumen y descansos"),
                        List.of(
                                opt("OPTIMAL",
                                        tr(lang, "Ótima — durmo ≥ 7h e recupero rápido entre treinos", "Optimal — sleep ≥ 7h and bounce back fast", "Óptima — duermo ≥ 7h y me recupero rápido"),
                                        tr(lang, "Libera volume pleno e técnicas desafiadoras com segurança", "Unlocks full working volume and progressive intensity", "Libera volumen completo con seguridad")),
                                opt("MODERATE_BALANCED",
                                        tr(lang, "Normal — rotina equilibrada e recuperação regular", "Moderate — normal schedule and steady recovery", "Normal — rutina equilibrada"),
                                        tr(lang, "Volume clássico equilibrado com aquecimento específico", "Balanced classic volume with targeted warm-up", "Volumen equilibrado clásico")),
                                opt("FATIGUED_OR_STRESSED",
                                        tr(lang, "Baixa — sono curto (< 6,5h), cansaço ou estresse elevado", "Low — short sleep (< 6.5h), fatigue, or high stress", "Baja — poco sueño (< 6.5h) o estrés alto"),
                                        tr(lang, "Ativa proteção fisiológica: corta fadiga extrema, amplia pausas e prioriza movimentos estáveis",
                                                "Activates recovery guardrail: cuts junk volume, widens rest, prioritizes stable lifts",
                                                "Activa protección: menos fatiga extrema y descansos más amplios"))
                        )),

                multi("q_practiced_sports", 9, 3, "NONE",
                        tr(lang, "Esportes Praticados", "Sports You Play", "Deportes que Practicas"),
                        tr(lang,
                                "Você pratica algum esporte além da academia? (escolha até 3 ou Nenhum)",
                                "Do you practice any sport outside the gym? (pick up to 3 or None)",
                                "¿Practicas algún deporte además del gimnasio? (elige hasta 3 o Ninguno)"),
                        tr(lang, "Preparação Física Esportiva (NSCA / FIFA 11+) · adapta força, explosão, mobilidade e proteção articular ao seu esporte",
                                "Sports Strength & Conditioning · adapts strength, power, mobility, and injury prevention to your sport",
                                "Preparación Física Deportiva · adapta fuerza, potencia, movilidad y prevención de lesiones"),
                        List.of(
                                opt("NONE",
                                        tr(lang, "Nenhum — foco 100% na musculação", "None — 100% gym training", "Ninguno — 100% gimnasio"),
                                        tr(lang, "Treino direcionado integralmente ao seu objetivo físico na academia", "Plan focused purely on your gym goal", "Plan dedicado 100% a tu objetivo en gimnasio")),
                                opt("FUTEBOL",
                                        tr(lang, "Futebol de Campo", "Soccer / Football", "Fútbol"),
                                        tr(lang, "Potência de chute, arrancadas, proteção de posterior, LCA e adutores", "Sprint speed, kicking power, hamstring/ACL/groin resilience", "Velocidad, potencia de tiro y protección de isquios/LCA")),
                                opt("FUTSAL",
                                        tr(lang, "Futsal / Society", "Futsal / Indoor Soccer", "Fútbol Sala"),
                                        tr(lang, "Explosão curta em quadra dura, freadas rápidas, tornozelo e virilha", "Short bursts, hard-court braking, ankle & adductor stability", "Explosión corta, frenadas y estabilidad de tobillo")),
                                opt("VOLEI",
                                        tr(lang, "Vôlei / Vôlei de Praia", "Volleyball / Beach", "Voleibol"),
                                        tr(lang, "Salto vertical, aterrissagem segura, potência de ataque e manguito", "Vertical jump, landing absorption, spike power & rotator cuff", "Salto vertical, aterrizaje y protección de hombro")),
                                opt("BASQUETE",
                                        tr(lang, "Basquete", "Basketball", "Baloncesto"),
                                        tr(lang, "Impulsão repetida, defesa lateral, força de contato e tornozelo/joelho", "Repeated jumping, lateral defense, contact core & ankle care", "Salto repetido, defensa lateral y contacto físico")),
                                opt("CORRIDA",
                                        tr(lang, "Corrida de Rua / Atletismo", "Running / Track", "Running / Atletismo"),
                                        tr(lang, "Economia de corrida, sóleo/tibial, estabilidade de quadril e prevenção de canelite", "Running economy, soleus/tibialis, hip stability & shin-splint care", "Economía de carrera, sóleo y estabilidad unilateral")),
                                opt("LUTAS_JIU_JITSU",
                                        tr(lang, "Jiu-Jitsu / Artes Marciais (MMA, Boxe, Muay Thai, Judô)", "Jiu-Jitsu / Combat Sports", "Jiu-Jitsu / Artes Marciales"),
                                        tr(lang, "Pegada forte, puxadas explosivas, quadril/ponte, giro e mobilidade", "Grip strength, explosive pulling, hip power & mobility", "Agarre, tirones explosivos, cadera y movilidad")),
                                opt("NATACAO",
                                        tr(lang, "Natação", "Swimming", "Natación"),
                                        tr(lang, "Puxada dorsal potente, proteção do ombro de nadador e saída/virada", "Lat/triceps stroke power, swimmer shoulder care & push-off", "Tracción dorsal, cuidado de hombro y salidas")),
                                opt("CICLISMO",
                                        tr(lang, "Ciclismo / Mountain Bike", "Cycling / MTB", "Ciclismo / MTB"),
                                        tr(lang, "Potência na pedalada, resistência lombar e abertura de quadril/postura", "Pedaling torque, lumbar endurance & hip/posture opening", "Potencia de pedalada, lumbar y movilidad de cadera")),
                                opt("TENIS_BEACH_TENNIS",
                                        tr(lang, "Tênis / Beach Tennis / Padel", "Tennis / Beach Tennis / Padel", "Tenis / Pádel"),
                                        tr(lang, "Potência rotacional de saque/golpes, lateralidade e proteção de cotovelo/ombro", "Rotational stroke power, agility & elbow/shoulder protection", "Potencia rotacional, agilidad y cuidado de codo/hombro")),
                                opt("HANDEBOL",
                                        tr(lang, "Handebol", "Handball", "Balonmano"),
                                        tr(lang, "Salto unilateral, arremesso explosivo com ombro protegido e duelos", "Single-leg jump, throwing shoulder protection & contact duels", "Salto unilateral, lanzamiento y protección articular")),
                                opt("FUTEVOLEI_AREIA",
                                        tr(lang, "Futevôlei / Esportes de Areia", "Footvolley / Sand Sports", "Futvóley / Arena"),
                                        tr(lang, "Impulsão na areia fofa, mobilidade de quadril/posterior e tornozelos firmes", "Sand jumping power, deep hip/hamstring mobility & ankle control", "Impulso en arena, movilidad de cadera y tobillos")),
                                opt("SKATE_SURFE",
                                        tr(lang, "Skate / Surfe", "Skateboarding / Surfing", "Skate / Surf"),
                                        tr(lang, "Remada/pop-up explosivo, absorção de aterrissagem e equilíbrio unilateral", "Paddle/pop-up power, landing control & single-leg balance", "Remada, pop-up explosivo, aterrizaje y equilibrio"))
                        ))
        );
    }

    // =========================================================================
    // FORMULÁRIO 2 (+10): AVALIAÇÃO CLÍNICA, BIOMECÂNICA E FISIOTERAPÊUTICA
    // Zero repetição com as 8 perguntas essenciais!
    // =========================================================================
    private static List<QuestionnaireQuestion> buildClinicalBiomechanical10(AppLanguage lang) {
        return List.of(
                multi("q_parq_health", 10, 4, "NO_FLAGS",
                        tr(lang, "Triagem Clínica (PAR-Q+ / ACSM)", "Clinical Screening (PAR-Q+ / ACSM)", "Tamizaje Clínico (PAR-Q+ / ACSM)"),
                        tr(lang,
                                "Alguma das situações de saúde abaixo se aplica a você hoje?",
                                "Do any of the clinical readiness items below apply to you today?",
                                "¿Alguna de estas condiciones clínicas aplica a tu caso hoy?"),
                        tr(lang, "Protocolo Internacional PAR-Q+ & ACSM · triagem de segurança cardiovascular e ortopédica",
                                "PAR-Q+ & ACSM Preparticipation Protocol · cardiovascular and orthopedic safety triage",
                                "Protocolo PAR-Q+ & ACSM · seguridad cardiovascular y ortopédica"),
                        List.of(
                                opt("NO_FLAGS",
                                        tr(lang, "Nenhuma restrição clínica — liberado para treinar", "No clinical flags — cleared for full training", "Sin restricciones clínicas"),
                                        tr(lang, "Todas as faixas de intensidade adequadas ao seu nível estão liberadas", "All level-appropriate intensities unlocked", "Todas las intensidades habilitadas")),
                                opt("RECENT_SEDENTARY",
                                        tr(lang, "Fiquei mais de 3 meses sem treinar regularmente", "Inactive for > 3 months (returning)", "Más de 3 meses sin entrenar regularmente"),
                                        tr(lang, "Aplica readaptação anatômica gradual (ACSM) para proteger tendões e evitar dor extrema",
                                                "Applies gradual ACSM anatomical adaptation to protect tendons and prevent excessive soreness",
                                                "Aplica readaptación gradual para proteger tendones")),
                                opt("HYPERTENSION_CONTROLLED",
                                        tr(lang, "Pressão arterial elevada / hipertensão controlada", "Controlled high blood pressure", "Hipertensión controlada"),
                                        tr(lang, "Evita cargas supramáximas/manobra de Valsalva extrema; prioriza respiração fluida e pausas adequadas",
                                                "Avoids maximal Valsalva spikes; favors smooth breathing, moderate loads, and steady rest",
                                                "Evita maniobra de Valsalva extrema y prioriza respiración fluida")),
                                opt("CARDIO_SYMPTOMS_CAUTION",
                                        tr(lang, "Tontura, falta de ar fora do normal ou cansaço excessivo", "Unusual dizziness, shortness of breath, or fatigue", "Mareos o falta de aire inusual"),
                                        tr(lang, "Limita esforço a intensidade moderada segura (RPE ≤ 7) e recomenda avaliação médica prévia",
                                                "Caps effort at moderate safe intensity (RPE ≤ 7) and recommends physician clearance",
                                                "Limita intensidad a moderada segura (RPE ≤ 7) y sugiere revisión médica")),
                                opt("POST_INJURY_REHAB",
                                        tr(lang, "Retornando de lesão, dor crônica ou fisioterapia", "Returning from injury, chronic pain, or physiotherapy", "Volviendo de lesión o fisioterapia"),
                                        tr(lang, "Ativa bloco obrigatório de aquecimento terapêutico, cadência controlada e carga conservadora",
                                                "Activates mandatory physiotherapy warm-up, controlled tempo, and conservative starting loads",
                                                "Activa bloque terapéutico, cadencia controlada y carga conservadora"))
                        )),

                single("q_anthropometry_mechanics", 11,
                        tr(lang, "Biomecânica Corporal", "Body Mechanics & Levers", "Biomecánica Corporal"),
                        tr(lang,
                                "Qual descrição melhor representa como seu corpo se encaixa nos exercícios?",
                                "Which statement best describes how your body mechanics feel on major lifts?",
                                "¿Qué descripción refleja mejor cómo encaja tu cuerpo en los ejercicios?"),
                        tr(lang, "Antropometria & Braços de Momento (NSCA) · encaixa exercícios à sua estrutura óssea",
                                "Anthropometry & Moment Arms · matches lift mechanics to your limb proportions",
                                "Antropometría · adapta ejercicios a tus proporciones óseas"),
                        List.of(
                                opt("BALANCED_MECHANICS",
                                        tr(lang, "Encaixe equilibrado em barras, halteres e máquinas", "Balanced fit across barbells, dumbbells, and machines", "Buen encaje en barras, mancuernas y máquinas"),
                                        tr(lang, "Combina compostos livres consagrados com polias e máquinas", "Blends classic free weights with cables and machines", "Combina pesos libres con máquinas y poleas")),
                                opt("LONG_FEMURS_TORSO_LEAN",
                                        tr(lang, "Pernas longas — inclino muito o tronco no agachamento livre", "Long femurs — torso leans heavily during barbell squats", "Fémures largos — me inclino mucho en sentadilla libre"),
                                        tr(lang, "Prioriza Leg Press, Hack, Goblet e Búlgaro para máxima ativação de coxa sem sobrecarregar lombar",
                                                "Favors Leg Press, Hack, Goblet, and Split Squats for peak quad drive without low-back shear",
                                                "Prioriza Prensa, Hack, Goblet y Búlgara sin sobrecargar lumbar")),
                                opt("LONG_ARMS_PRESS_LIMIT",
                                        tr(lang, "Braços longos — ombros reclamam no supino/desenvolvimento com barra reta", "Long arms — shoulders feel pinched on straight-bar presses", "Brazos largos — los hombros molestan en barra recta"),
                                        tr(lang, "Prioriza halteres, pegada neutra e máquinas convergentes mais anatômicas",
                                                "Prioritizes dumbbells, neutral grips, and converging leverage machines",
                                                "Prioriza mancuernas, agarre neutro y máquinas convergentes")),
                                opt("PREFER_GUIDED_STABILITY",
                                        tr(lang, "Prefiro máxima estabilidade em máquinas articuladas e polias", "Strongly prefer guided stability on machines and cables", "Prefiero estabilidad en máquinas y poleas"),
                                        tr(lang, "Foco em alto estímulo muscular com baixa fadiga e proteção articular",
                                                "Maximizes muscular stimulus with low fatigue and strong joint safety",
                                                "Maximiza estímulo con baja fatiga y protección articular"))
                        )),

                multi("q_mobility_restrictions", 12, 5, "NONE",
                        tr(lang, "Triagem de Mobilidade (FMS)", "Functional Mobility Screen (FMS)", "Movilidad Funcional (FMS)"),
                        tr(lang,
                                "Onde você percebe rigidez ou limitação de amplitude hoje? (marque todas que sentir)",
                                "Where do you currently notice stiffness or limited range of motion? (select all)",
                                "¿Dónde percibes rigidez o falta de movilidad hoy? (marca todas)"),
                        tr(lang, "Functional Movement Screen (FMS) · define mobilidade específica no aquecimento",
                                "Functional Movement Screen (FMS) · prescribes targeted mobility drills",
                                "Functional Movement Screen · prescribe movilidad específica"),
                        List.of(
                                opt("NONE",
                                        tr(lang, "Nenhuma rigidez relevante — amplitude livre", "No noticeable stiffness — full comfortable ROM", "Sin rigidez relevante"),
                                        tr(lang, "Mantém aquecimento focado apenas na ativação muscular", "Keeps warm-up focused purely on muscle priming", "Calentamiento enfocado solo en activación")),
                                opt("ANKLE_DORSIFLEXION",
                                        tr(lang, "Tornozelos travados (calcanhar levanta ao agachar)", "Tight ankles (heels lift when squatting)", "Tobillos rígidos (talones se levantan)"),
                                        tr(lang, "Adiciona mobilidade de tornozelo/panturrilha e favorece bases estáveis", "Adds ankle/calf mobility drills and stable leg patterns", "Añade movilidad de tobillo y bases estables")),
                                opt("HIP_FLEXION_ROTATION",
                                        tr(lang, "Quadril preso ou sensação de pinçamento ao descer", "Tight hips or front hip pinch at bottom", "Cadera rígida o pinzamiento frontal"),
                                        tr(lang, "Inclui mobilidade de quadril/piriforme e amplitudes confortáveis", "Adds hip/piriformis mobility and comfortable squat depth", "Incluye movilidad de cadera y amplitud cómoda")),
                                opt("THORACIC_POSTURE",
                                        tr(lang, "Costas altas travadas / ombros enrolados (muito tempo sentado)", "Stiff upper back / rounded shoulders (desk posture)", "Espalda alta rígida (mucho tiempo sentado)"),
                                        tr(lang, "Adiciona extensão torácica, remadas amplas e deltoide posterior", "Adds thoracic extension, full-range rows, and rear delts", "Añade movilidad torácica y trabajo postural")),
                                opt("SHOULDER_OVERHEAD",
                                        tr(lang, "Ombros presos ao elevar os braços acima da cabeça", "Restricted overhead shoulder mobility", "Hombros limitados sobre la cabeza"),
                                        tr(lang, "Evita barra reta acima da cabeça; inclui ativação escapular e rotação externa", "Avoids overhead barbells; adds scapular and rotator-cuff prep", "Evita barra arriba; añade trabajo escapular")),
                                opt("HAMSTRING_POSTERIOR",
                                        tr(lang, "Posterior de coxa muito encurtado", "Very tight hamstrings", "Isquiotibiales muy acortados"),
                                        tr(lang, "Inclui alongamento dinâmico de posteriores e controle excêntrico gradual", "Adds dynamic hamstring prep and controlled eccentric hinge", "Añade movilidad posterior y control excéntrico"))
                        )),

                single("q_lumbar_axial_tolerance", 13,
                        tr(lang, "Tolerância da Coluna", "Spinal Axial Tolerance", "Tolerancia Axial Lumbar"),
                        tr(lang,
                                "Como sua coluna lombar responde a exercícios com peso sustentado em pé (agachamento, terra, remada livre)?",
                                "How does your lower back respond to standing spinal-loaded lifts (squats, deadlifts, bent rows)?",
                                "¿Cómo responde tu zona lumbar a cargas de pie (sentadilla, peso muerto, remo)?"),
                        tr(lang, "Biomecânica Lombar de Stuart McGill · gerencia compressão axial e fadiga espinhal",
                                "Stuart McGill Spine Biomechanics · manages spinal compression and shear",
                                "Biomecánica de McGill · gestiona carga axial lumbar"),
                        List.of(
                                opt("HIGH_AXIAL",
                                        tr(lang, "Confortável — lombar firme mesmo em cargas pesadas", "Strong & comfortable even under heavy free-weight loads", "Firme y cómoda incluso con cargas pesadas"),
                                        tr(lang, "Libera compostos axiais clássicos (agachamento, RDL, remada curvada)", "Unlocks classic axial compounds (squats, RDLs, barbell rows)", "Habilita compuestos axiales clásicos")),
                                opt("MODERATE_AXIAL",
                                        tr(lang, "Moderada — prefiro equilibrar livres com máquinas apoiadas", "Moderate — prefer blending free weights with supported stations", "Moderada — combinar libres con apoyo"),
                                        tr(lang, "Limita fadiga axial acumulada combinando livres e máquinas com encosto", "Caps cumulative spinal fatigue by mixing free and supported work", "Equilibra compuestos libres y máquinas con respaldo")),
                                opt("LOW_AXIAL",
                                        tr(lang, "Sensível / cansa rápido — prefiro encosto e apoio de peito", "Sensitive / fatigues fast — strongly prefer chest & back support", "Sensible — prefiero respaldo y apoyo de pecho"),
                                        tr(lang, "Substitui cargas pesadas na coluna por máquinas apoiadas, polias e Dead Bug/Prancha",
                                                "Replaces heavy spinal loads with supported machines, cables, and McGill core",
                                                "Reemplaza carga axial por máquinas apoyadas y core estabilizador"))
                        )),

                single("q_volume_mrv", 14,
                        tr(lang, "Capacidade de Volume", "Volume Tolerance", "Tolerancia al Volumen"),
                        tr(lang,
                                "Como seu corpo costuma reagir à quantidade de séries por treino (dor tardia e recuperação)?",
                                "How does your body typically respond to session set volume (soreness & recovery)?",
                                "¿Cómo responde tu cuerpo al volumen de series por sesión?"),
                        tr(lang, "Volume Landmarks (MEV / MAV / MRV) · calibra séries por exercício sem overtraining",
                                "Volume Landmarks (MEV / MAV / MRV) · prevents junk volume and overreaching",
                                "Puntos de Volumen MEV/MAV/MRV · evita sobreentrenamiento"),
                        List.of(
                                opt("LOW_MRV",
                                        tr(lang, "Fico muito dolorido facilmente — prefiro treinos enxutos e intensos", "Sore easily — thrive on lean, high-quality sets", "Me duele fácil — prefiero sesiones compactas"),
                                        tr(lang, "2 a 3 séries efetivas por exercício, altíssima qualidade e recuperação rápida",
                                                "2–3 crisp working sets per exercise with rapid recovery",
                                                "2–3 series efectivas con recuperación ágil")),
                                opt("MODERATE_MRV",
                                        tr(lang, "Recupero bem em 48–72h — volume clássico (3–4 séries)", "Recover well in 48–72h — classic 3–4 set volume", "Recuperación normal — 3–4 series"),
                                        tr(lang, "Faixa mais comprovada pela literatura (10–16 séries/semana por grupo)",
                                                "Evidence-backed sweet spot (10–16 weekly sets per muscle)",
                                                "Rango óptimo (10–16 series/semana por grupo)")),
                                opt("HIGH_MRV",
                                        tr(lang, "Recupero muito rápido e respondo melhor a volume alto", "Recover rapidly and respond best to higher volume", "Recuperación rápida — tolero alto volumen"),
                                        tr(lang, "Aproveita o tempo disponível com volume ampliado nos grupos prioritários",
                                                "Expands working sets within session budget on priority lifts",
                                                "Amplía series dentro del tiempo disponible"))
                        )),

                single("q_asymmetries_unilateral", 15,
                        tr(lang, "Equilíbrio e Assimetrias", "Balance & Asymmetries", "Equilibrio y Asimetrías"),
                        tr(lang,
                                "Você percebe diferença de força/controle entre lado esquerdo e direito ou prefere unilaterais?",
                                "Do you notice left-to-right strength imbalances or prefer single-limb work?",
                                "¿Notas diferencias entre lado izquierdo y derecho o prefieres trabajo unilateral?"),
                        tr(lang, "Fisioterapia Esportiva · corrige déficits bilaterais e melhora propriocepção",
                                "Sports Physiotherapy · resolves side-to-side deficits and boosts stability",
                                "Fisioterapia Deportiva · corrige asimetrías y mejora estabilidad"),
                        List.of(
                                opt("NOTICEABLE_ASYMMETRY",
                                        tr(lang, "Sim — tenho assimetria ou histórico unilateral (incluir todo treino)", "Yes — noticeable asymmetry or unilateral rehab need", "Sí — tengo asimetría o necesito equilibrio"),
                                        tr(lang, "Prioriza exercícios unilaterais (serrote, búlgaro, halteres, unilateral em polia)",
                                                "Prioritizes single-arm/single-leg exercises every session",
                                                "Prioriza ejercicios unilaterales en cada sesión")),
                                opt("BALANCED_MIX",
                                        tr(lang, "Equilibrado — misturar bilaterais e unilaterais", "Balanced blend of bilateral and unilateral work", "Mezcla equilibrada bilateral y unilateral"),
                                        tr(lang, "Compostos bilaterais para força + acessórios unilaterais para simetria",
                                                "Bilateral compounds for load + unilateral accessories for symmetry",
                                                "Básicos bilaterales + accesorios unilaterales")),
                                opt("BILATERAL_FOCUS",
                                        tr(lang, "Prefiro maioria bilateral para ser mais objetivo e rápido", "Prefer mostly bilateral for simplicity and speed", "Prefiero mayoría bilateral más directo"),
                                        tr(lang, "Reduz tempo de execução mantendo alta estabilidade", "Streamlines session time with bilateral stability", "Sesiones más directas y estables"))
                        )),

                single("q_warmup_protocol", 16,
                        tr(lang, "Aquecimento e Mobilidade", "Warm-Up & Mobility", "Calentamiento y Movilidad"),
                        tr(lang,
                                "Como você deseja estruturar o aquecimento no início das sessões?",
                                "How would you like warm-up and activation structured at session start?",
                                "¿Cómo deseas estructurar el calentamiento al inicio de cada sesión?"),
                        tr(lang, "Aquecimento progressivo e ativação articular",
                                "Progressive warm-up & joint activation",
                                "Calentamiento progresivo y activación articular"),
                        List.of(
                                opt("FULL_RAMP_REHAB",
                                        tr(lang, "Completo (2 exercícios de mobilidade e ativação articular)", "Full warm-up (2 mobility & activation drills)", "Completo (2 ejercicios de movilidad y activación)"),
                                        tr(lang, "Excelente para longevidade, prevenção de lesões e performance de carga",
                                                "Ideal for joint longevity, injury prevention, and lifting readiness",
                                                "Ideal para prevención de lesiones y rendimiento")),
                                opt("QUICK_ACTIVATION",
                                        tr(lang, "Ativação rápida específica (1 exercício preparatório)", "Quick targeted activation (1 prep drill)", "Activación rápida (1 ejercicio preparatorio)"),
                                        tr(lang, "Lubrifica as articulações do dia em ~3 minutos antes da carga principal",
                                                "Primes today's target joints in ~3 minutes before main sets",
                                                "Prepara articulaciones en ~3 minutos")),
                                opt("SELF_GUIDED",
                                        tr(lang, "Faço por conta própria (exceto se eu tiver lesões ativas)", "Self-guided (unless active injury rehab requires it)", "Lo hago por mi cuenta (salvo lesión activa)"),
                                        tr(lang, "Mantém a ficha enxuta nas séries principais; ativa fisioterapia automática se houver lesão",
                                                "Keeps the list focused on working sets; auto-enables rehab prep if an injury is active",
                                                "Lista enfocada en series principales; activa fisio automática si hay lesión"))
                        )),

                multi("q_weak_links", 17, 3, "NONE",
                        tr(lang, "Elos Fracos Estruturais", "Structural Weak Links", "Eslabones Débiles"),
                        tr(lang,
                                "Qual destes elos costuma limitar seu desempenho durante os treinos? (marque se houver)",
                                "Which of these structural weak links tend to limit your lifts? (select any)",
                                "¿Cuál de estos puntos suele limitar tu rendimiento? (marca si aplica)"),
                        tr(lang, "Cadeia Cinética & Estabilização · elimina gargalos que causam compensações",
                                "Kinetic Chain Analysis · fixes weak links that cause compensations",
                                "Cadena Cinética · corrige puntos débiles que generan compensaciones"),
                        List.of(
                                opt("NONE",
                                        tr(lang, "Nenhum elo limitante perceptível", "No noticeable weak link", "Ningún punto limitante"),
                                        tr(lang, "Seleção padrão sem ajustes corretivos extras", "Standard selection without extra corrective drills", "Selección estándar sin ajustes extra")),
                                opt("GRIP_FOREARMS",
                                        tr(lang, "Pegada / antebraço falha antes das costas", "Grip/forearms give out before my back", "El agarre falla antes que la espalda"),
                                        tr(lang, "Favorece máquinas/polias estáveis e orienta uso estratégico de straps",
                                                "Favors grip-friendly machines/cables and cues straps on heavy pulls",
                                                "Favorece máquinas/poleas y sugiere correas en tirones pesados")),
                                opt("CORE_BRACING",
                                        tr(lang, "Abdômen / tronco cansa cedo na estabilização", "Core/trunk bracing fatigues early", "El core se fatiga pronto al estabilizar"),
                                        tr(lang, "Integra exercícios de core anti-extensão (Dead Bug / Prancha / Pallof)",
                                                "Integrates anti-extension core drills (Dead Bug / Plank / Pallof)",
                                                "Integra core anti-extensión (Dead Bug / Plancha / Pallof)")),
                                opt("SCAPULAR_STABILITY",
                                        tr(lang, "Escápulas / ombros perdem estabilidade nas séries", "Scapulae/shoulders feel unstable under load", "Escápulas inestables bajo carga"),
                                        tr(lang, "Adiciona fortalecimento escapular, serrátil e rotação externa",
                                                "Adds scapular control, serratus, and external rotation work",
                                                "Añade control escapular, serrato y rotación externa")),
                                opt("GLUTE_MEDIUS_VALGUS",
                                        tr(lang, "Joelhos tendem a entrar para dentro ao agachar (valgo)", "Knees tend to cave inward when squatting (valgus)", "Las rodillas se meten hacia adentro (valgo)"),
                                        tr(lang, "Adiciona abdutores/glúteo médio obrigatório para alinhamento do joelho",
                                                "Adds mandatory hip abductor / glute medius work for knee tracking",
                                                "Añade glúteo medio obligatorio para alinear la rodilla"))
                        )),

                single("q_concurrent_activity", 18,
                        tr(lang, "Esportes e Cardio Externo", "Concurrent Sports & Cardio", "Deportes y Cardio Externo"),
                        tr(lang,
                                "Você pratica corrida, futebol, luta, ciclismo ou cardio intenso fora da musculação?",
                                "Do you practice running, sports, cycling, or intense cardio outside strength training?",
                                "¿Practicas carrera, fútbol, ciclismo o cardio fuera de las pesas?"),
                        tr(lang, "Efeito de Interferência (Wilson et al.) · harmoniza pernas e recuperação sistêmica",
                                "Concurrent Training Interference · balances leg volume with outside sport load",
                                "Entrenamiento Concurrente · equilibra piernas con deportes externos"),
                        List.of(
                                opt("MUSCULATION_ONLY",
                                        tr(lang, "Apenas musculação / caminhadas leves", "Strength training only / light walking", "Solo pesas / caminatas suaves"),
                                        tr(lang, "100% da capacidade de recuperação dedicada ao plano de força/hipertrofia",
                                                "100% of recovery budget dedicated to strength and hypertrophy",
                                                "100% de recuperación dedicada a fuerza/hipertrofia")),
                                opt("MODERATE_CARDIO_SPORTS",
                                        tr(lang, "Esporte ou cardio moderado 2–3x na semana", "Moderate cardio or sport 2–3x/week", "Deporte o cardio moderado 2–3x/sem"),
                                        tr(lang, "Mantém volume sustentável de pernas sem prejudicar rendimento esportivo",
                                                "Maintains sustainable leg volume without sabotaging sport performance",
                                                "Volumen sostenible de piernas compatible con deporte")),
                                opt("HIGH_CONCURRENT_SPORT",
                                        tr(lang, "Corrida, futebol, luta ou bike intensa 4+x na semana", "Intense running, soccer, combat, or cycling 4+x/week", "Deporte intenso 4+x por semana"),
                                        tr(lang, "Protege articulações inferiores, corta fadiga axial e prioriza prevenção de lesões",
                                                "Protects lower-body joints, cuts axial fatigue, and emphasizes injury resilience",
                                                "Protege piernas, reduce fatiga axial y previene lesiones")),
                                opt("WANT_METABOLIC_FINISHERS",
                                        tr(lang, "Não faço cardio fora — quero finalizadores metabólicos no treino", "No outside cardio — include metabolic conditioning finishers", "Quiero remates metabólicos en la sesión"),
                                        tr(lang, "Adiciona blocos seguros de condicionamento (EMOM/AMRAP) no final da sessão",
                                                "Adds safe timed conditioning finishers (EMOM/AMRAP) at session end",
                                                "Añade remates cronometrados (EMOM/AMRAP) seguros al final"))
                        )),

                single("q_sport_focus", 19,
                        tr(lang, "Foco Esportivo na Academia", "Athletic Focus in the Gym", "Enfoque Deportivo"),
                        tr(lang,
                                "Se você pratica esportes, qual deve ser o papel da musculação na sua rotina?",
                                "If you play sports, what role should strength training play for you?",
                                "Si practicas deportes, ¿qué papel debe tener el entrenamiento de fuerza?"),
                        tr(lang, "Periodização Esportiva (NSCA) · equilibra ganho físico com desempenho nas partidas e treinos",
                                "Sports Periodization · balances gym progression with on-field/court readiness",
                                "Periodización Deportiva · equilibra fuerza y rendimiento en cancha"),
                        List.of(
                                opt("NONE",
                                        tr(lang, "Não pratico esporte — foco padrão da ficha", "No outside sport — standard gym focus", "No practico deporte — enfoque estándar"),
                                        tr(lang, "Mantém o plano focado no objetivo principal da academia", "Keeps plan focused solely on your gym goal", "Mantiene el enfoque principal de gimnasio")),
                                opt("PERFORMANCE_EXPLOSION",
                                        tr(lang, "Evoluir performance (saltar mais, correr mais, explodir mais)", "Boost sport performance (jump higher, sprint faster, explode)", "Mejorar rendimiento (saltar, correr y explotar más)"),
                                        tr(lang, "Prioriza compostos de potência, força unilateral, core e mobilidade específica",
                                                "Prioritizes power compounds, unilateral drive, core, and sport mobility",
                                                "Prioriza potencia, fuerza unilateral, core y movilidad deportiva")),
                                opt("INJURY_PREVENTION",
                                        tr(lang, "Blindar o corpo contra lesões do esporte", "Bulletproof joints against sport injuries", "Prevenir lesiones deportivas"),
                                        tr(lang, "Reforça manguito, posteriores, adutores, tornozelo/tibial e mobilidade real",
                                                "Prioritizes rotator cuff, hamstrings, adductors, ankle/tibialis, and true mobility",
                                                "Refuerza manguito, isquios, aductores, tobillo y movilidad real")),
                                opt("COMPLEMENT_HYPERTROPHY",
                                        tr(lang, "Ganhar massa muscular sem atrapalhar meu esporte", "Build muscle without hurting sport readiness", "Ganar masa sin perjudicar mi deporte"),
                                        tr(lang, "Hipertrofia bem dosada com exercícios que também transferem para o esporte",
                                                "Balanced hypertrophy using movements with strong sport carryover",
                                                "Hipertrofia dosificada con transferencia deportiva")),
                                opt("IN_SEASON_MAINTENANCE",
                                        tr(lang, "Estou em época de jogos/campeonatos (evitar cansaço excessivo)", "In-season / competing (avoid heavy leg soreness)", "En temporada de partidos (evitar fatiga excesiva)"),
                                        tr(lang, "Mantém força e potência com menor desgaste de pernas e mais mobilidade",
                                                "Maintains strength and power while minimizing lower-body soreness",
                                                "Mantiene fuerza y potencia evitando fatiga excesiva de piernas"))
                        )),

                single("q_progression_model", 20,
                        tr(lang, "Periodização e Variedade", "Periodization & Variety", "Periodización y Variedad"),
                        tr(lang,
                                "Qual modelo de periodização e variedade de exercícios funciona melhor para você?",
                                "Which periodization style and exercise variety keeps you progressing best?",
                                "¿Qué modelo de periodización y variedad funciona mejor para ti?"),
                        tr(lang, "Ciência da Periodização (DUP vs Linear) · melhora aderência e quebra platôs",
                                "Periodization Science (DUP vs Double Progression) · drives consistent overload",
                                "Ciencia de la Periodización · impulsa la sobrecarga progresiva"),
                        List.of(
                                opt("DOUBLE_PROGRESSION",
                                        tr(lang, "Dupla Progressão clássica (exercícios consagrados e consistentes)", "Classic Double Progression (proven consistent staples)", "Doble Progresión clásica"),
                                        tr(lang, "Ideal para dominar técnica e bater recordes de carga toda semana",
                                                "Ideal for mastering technique and breaking weekly load PRs",
                                                "Ideal para dominar técnica y subir cargas cada semana")),
                                opt("UNDULATING_DUP",
                                        tr(lang, "Ondulatória (DUP — alterna dias mais pesados e dias mais metabólicos)", "Daily Undulating (DUP — mixes heavy & hypertrophy days)", "Ondulatoria (DUP — fuerza e hipertrofia)"),
                                        tr(lang, "Combina estímulos de força e hipertrofia na mesma semana, quebrando platôs",
                                                "Alternates strength and hypertrophy rep zones weekly to break plateaus",
                                                "Alterna rangos de fuerza e hipertrofia cada semana")),
                                opt("VARIED_ANGLES",
                                        tr(lang, "Alta variedade de ângulos (evita repetir exercícios na semana)", "High angle variety (no repeated exercises across the week)", "Alta variedad de ángulos sin repetir"),
                                        tr(lang, "Mantém o treino estimulante trabalhando cada músculo em diferentes curvas de resistência",
                                                "Keeps sessions fresh by hitting muscles across distinct resistance curves",
                                                "Mantiene sesiones dinámicas con distintos ángulos"))
                        ))
        );
    }

    private static QuestionnaireQuestion single(
            String id,
            int order,
            String category,
            String prompt,
            String scientificBasis,
            List<QuestionnaireOption> options
    ) {
        return new QuestionnaireQuestion(id, order, category, prompt, options, false, 1, scientificBasis, null);
    }

    private static QuestionnaireQuestion multi(
            String id,
            int order,
            int maxSelections,
            String exclusiveOptionValue,
            String category,
            String prompt,
            String scientificBasis,
            List<QuestionnaireOption> options
    ) {
        return new QuestionnaireQuestion(
                id,
                order,
                category,
                prompt,
                options,
                true,
                maxSelections,
                scientificBasis,
                exclusiveOptionValue
        );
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
