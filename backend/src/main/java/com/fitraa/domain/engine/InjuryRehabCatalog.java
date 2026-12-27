package com.fitraa.domain.engine;

import com.fitraa.domain.engine.InjuryGuardrailEngine.InjuryArea;
import com.fitraa.domain.model.AppLanguage;
import com.fitraa.domain.model.Exercise;
import java.util.ArrayList;
import java.util.Collection;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Locale;
import java.util.Set;

/**
 * Evidence-based clinical physiotherapy & exercise-science injury catalog.
 *
 * Maps 13 common musculoskeletal conditions directly to:
 *  - Biomechanical pathomechanics & clinical rationale
 *  - Contraindicated movement families
 *  - Protective supporting muscle groups to strengthen
 *  - Catalog-verified mobility/warm-up drills (matched to actual ExerciseDB entries)
 *  - Catalog-verified therapeutic strengthening exercises
 *  - Tempo, load scaling, and Silbernagel pain-monitoring guidance
 */
public final class InjuryRehabCatalog {

    public record InjuryProtocolView(
            String code,
            String area,
            String region,
            String regionLabel,
            String name,
            String shortDescription,
            String clinicalMechanism,
            String avoidSummary,
            String rehabFocusSummary,
            List<String> protectiveMuscles,
            String prescribedTempo,
            String painRule,
            boolean lowerBodyRelevant,
            boolean upperBodyRelevant
    ) {
    }

    public record RehabDrillRule(
            InjuryArea area,
            List<String> warmupExactOrSubstrings,
            List<String> strengthExactOrSubstrings,
            String tempo,
            String repsTarget,
            String rehabCuePt,
            String rehabCueEn,
            String rehabCueEs,
            boolean lowerDay,
            boolean upperDay
    ) {
    }

    private InjuryRehabCatalog() {
    }

    public static List<InjuryProtocolView> getAll(AppLanguage lang) {
        AppLanguage l = lang != null ? lang : AppLanguage.PT_BR;
        String ankleReg = tr(l, "Tornozelo e Pé", "Ankle & Foot", "Tobillo y Pie");
        String kneeReg = tr(l, "Joelhos", "Knees", "Rodillas");
        String lumbarReg = tr(l, "Coluna Lombar", "Lower Back", "Zona Lumbar");
        String shoulderReg = tr(l, "Ombros", "Shoulders", "Hombros");
        String armReg = tr(l, "Cotovelos e Punhos", "Elbows & Wrists", "Codos y Muñecas");
        String hipReg = tr(l, "Quadril", "Hips", "Cadera");
        String neckReg = tr(l, "Cervical e Tronco", "Neck & Chest", "Cervical y Pecho");

        String standardPain = tr(l,
                "Regra clínica da dor (0–10): desconforto leve até 3/10 é tolerável se desaparecer em até 24h sem piorar na sessão seguinte.",
                "Clinical pain-monitoring rule (0–10): mild discomfort up to 3/10 is acceptable if it settles within 24h without worsening.",
                "Regla clínica del dolor (0–10): molestia leve hasta 3/10 es aceptable si cede en 24h sin empeorar.");

        return List.of(
                new InjuryProtocolView(
                        "tornozelo_entorse",
                        InjuryArea.ANKLES_FEET.name(),
                        "ANKLE", ankleReg,
                        tr(l, "Entorse / Instabilidade de Tornozelo", "Ankle Sprain / Chronic Instability", "Esguince / Inestabilidad de Tobillo"),
                        tr(l, "Torções recorrentes, fraqueza lateral ou rigidez para dobrar o tornozelo", "Recurring rolls, peroneal weakness or stiff dorsiflexion", "Torceduras frecuentes o rigidez de tobillo"),
                        tr(l, "A instabilidade crônica de tornozelo nasce de déficit proprioceptivo, restrição de dorsiflexão e fraqueza de fibulares, sóleo e glúteo médio.",
                                "Chronic ankle instability stems from proprioceptive deficits, limited dorsiflexion, and weak peroneals, soleus, and glute medius.",
                                "La inestabilidad crónica surge por déficit propioceptivo, dorsiflexión limitada y debilidad de peroneos, sóleo y glúteo medio."),
                        tr(l, "Saltos, pliometria, burpees, corda, corridas explosivas e passadas instáveis pesadas.",
                                "Jumps, plyometrics, burpees, jump rope, sprints and unstable heavy lunges.",
                                "Saltos, pliometría, burpees, cuerda y zancadas inestables pesadas."),
                        tr(l, "Inclui mobilidade de tornozelo e panturrilha no aquecimento, fortalecimento controlado de sóleo/panturrilha (3-1-2-0), estabilização de quadril (glúteo médio) e pernas sem impacto.",
                                "Adds ankle & calf mobility warm-up, controlled soleus/calf loading (3-1-2-0), hip/glute-medius stability and zero-impact leg training.",
                                "Incluye movilidad de tobillo en calentamiento, sóleo controlado (3-1-2-0), glúteo medio y pierna sin impacto."),
                        List.of(
                                tr(l, "Mobilidade de tornozelo (dorsiflexão)", "Ankle dorsiflexion mobility", "Movilidad de tobillo"),
                                tr(l, "Sóleo e panturrilha controlada", "Soleus & controlled calves", "Sóleo y pantorrilla"),
                                tr(l, "Glúteo médio e estabilidade de quadril", "Glute medius & hip stability", "Glúteo medio y cadera"),
                                tr(l, "Posteriores e quadríceps sem impacto", "Zero-impact hamstrings & quads", "Piernas sin impacto")
                        ),
                        "3-1-2-0", standardPain, true, false
                ),
                new InjuryProtocolView(
                        "tornozelo_aquiles_fascite",
                        InjuryArea.ANKLES_FEET.name(),
                        "ANKLE", ankleReg,
                        tr(l, "Tendinite de Aquiles / Fascite Plantar / Canelite", "Achilles Tendinopathy / Plantar Fasciitis / Shin Splints", "Tendinitis de Aquiles / Fascitis Plantar"),
                        tr(l, "Dor no calcanhar, tendão de Aquiles rígido ao acordar ou dor na canela", "Heel pain, stiff Achilles tendon or medial tibial stress", "Dolor de talón, tendón de Aquiles o periostitis"),
                        tr(l, "Tendões e fáscia plantar se remodelam com Carga Lenta Pesada (HSR) e excêntrica controlada (protocolo Alfredson/Rathleff), não com impacto repetitivo.",
                                "Tendons and plantar fascia remodel via Heavy Slow Resistance (HSR) and controlled eccentrics rather than repetitive impact.",
                                "El tendón de Aquiles y la fascia plantar se remodelan con carga lenta controlada (HSR) sin impacto."),
                        tr(l, "Impactos, saltos, corrida intensa, panturrilha explosiva com quique e sobrecarga brusca em pé.",
                                "High impact, jumps, explosive bouncing calf raises and abrupt standing overload.",
                                "Impactos, saltos, pantorrilla explosiva con rebote."),
                        tr(l, "Aquecimento de alongamento suave de panturrilha/tibial posterior, panturrilha sentada em cadência lenta (3-2-2-0) para síntese de colágeno e fortalecimento de glúteo/posterior para absorver impacto.",
                                "Gentle calf/posterior tibialis warm-up, slow-tempo seated calf HSR (3-2-2-0) for collagen remodeling, plus glute/hamstring shock-absorption work.",
                                "Calentamiento suave de pantorrilla/tibial, sóleo lento (3-2-2-0) y glúteo/posterior para absorber impacto."),
                        List.of(
                                tr(l, "Sóleo / Aquiles (cadência lenta HSR)", "Soleus / Achilles (slow HSR)", "Sóleo / Aquiles (HSR)"),
                                tr(l, "Tibial posterior e mobilidade plantar", "Posterior tibialis & foot mobility", "Tibial posterior y pie"),
                                tr(l, "Glúteos e posteriores (absorção de carga)", "Glutes & hamstrings (load absorption)", "Glúteos e isquiotibiales")
                        ),
                        "3-2-2-0", standardPain, true, false
                ),
                new InjuryProtocolView(
                        "joelho_condromalacia",
                        InjuryArea.KNEES.name(),
                        "KNEE", kneeReg,
                        tr(l, "Condromalácia Patelar / Dor Anterior no Joelho", "Patellofemoral Pain (PFPS / Chondromalacia)", "Condromalacia Rotuliana / Dolor Patelofemoral"),
                        tr(l, "Dor ao redor da patela ao agachar, subir escadas ou ficar muito tempo sentado", "Anterior kneecap pain squatting, climbing stairs or sitting", "Dolor frontal de rodilla al bajar o subir escaleras"),
                        tr(l, "A sobrecarga patelofemoral aumenta drasticamente quando há fraqueza de glúteo médio (valgo dinâmico), posterior e panturrilha. Fortalecer quadril + cadeia posterior reduz a pressão na patela.",
                                "Patellofemoral stress rises sharply when glute medius, hamstrings and calves are weak. Strengthening hip abductors and posterior chain unloads the kneecap.",
                                "La presión rotuliana aumenta cuando faltan glúteo medio, isquiotibiales y pantorrillas. Fortalecer cadera y cadena posterior alivia la rodilla."),
                        tr(l, "Agachamento profundo com barra, sissy squat, saltos, pliometria, pistol e avanços sem controle.",
                                "Deep barbell squats, sissy squats, jumps, plyometrics, pistols and uncontrolled deep lunges.",
                                "Sentadilla profunda con barra, saltos, pliometría y zancadas bruscas."),
                        tr(l, "Monta treinos focados nos grupos que protegem o joelho: Glúteo médio e máximo (abdutora, elevação pélvica, ponte), Posteriores (flexora/RDL), Panturrilha e Leg Press em amplitude confortável e cadência controlada.",
                                "Builds lower-body sessions around knee-protecting muscles: Glute medius & maximus (abduction, bridges), Hamstrings (leg curl/RDL), Calves, and controlled comfortable-ROM Leg Press.",
                                "Prioriza músculos protectores de rodilla: glúteo medio y mayor, isquiotibiales, pantorrillas y prensa controlada."),
                        List.of(
                                tr(l, "Glúteo médio (controle do valgo)", "Glute medius (valgus control)", "Glúteo medio"),
                                tr(l, "Glúteo máximo (estabilidade do fêmur)", "Glute maximus (femur stability)", "Glúteo mayor"),
                                tr(l, "Posteriores de coxa (estabilização articular)", "Hamstrings (joint stabilization)", "Isquiotibiales"),
                                tr(l, "Panturrilhas (dissipação de impacto)", "Calves (impact dissipation)", "Pantorrillas")
                        ),
                        "3-1-1-0", standardPain, true, false
                ),
                new InjuryProtocolView(
                        "joelho_ligamento_menisco",
                        InjuryArea.KNEES.name(),
                        "KNEE", kneeReg,
                        tr(l, "Joelho: Pós-LCA / Menisco / Tendinite Patelar", "Knee: ACL / Meniscus / Patellar Tendinopathy", "Rodilla: LCA / Menisco / Tendinitis Rotuliana"),
                        tr(l, "Histórico ligamentar, lesão meniscal ou dor no tendão abaixo da patela", "Ligament/meniscus history or patellar tendon overload", "Lesión de ligamentos, menisco o tendón rotuliano"),
                        tr(l, "Os isquiotibiais atuam como antagonistas diretos protegendo o LCA contra translação anterior da tíbia, enquanto glúteos e cadeia fechada controlada reconstroem estabilidade sem cisalhamento.",
                                "Hamstrings act as direct ACL agonists limiting anterior tibial translation, while glutes and controlled closed-chain loading rebuild stability safely.",
                                "Los isquiotibiales protegen el LCA mientras glúteos y cadena cerrada controlada reconstruyen estabilidad."),
                        tr(l, "Impacto, pivoteamento, saltos, flexão profunda sob carga (>90°), agachamento livre/hack profundo e extensora explosiva.",
                                "Impact, pivoting, jumps, deep loaded knee flexion (>90°), deep barbell/hack squats and explosive extensions.",
                                "Impacto, giros, saltos, flexión profunda cargada y extensión explosiva."),
                        tr(l, "Aquecimento de mobilidade de quadril e ativação de glúteos, prioridade máxima em posteriores de coxa, glúteos, panturrilha e cadeia fechada controlada (Leg Press 0–70° com cadência 3-2-1-0).",
                                "Hip mobility & glute activation warm-up, high priority on hamstrings, glutes, calves, and controlled closed-chain Leg Press (0–70°, 3-2-1-0 tempo).",
                                "Calentamiento de cadera/glúteo, prioridad en isquiotibiales, glúteos, pantorrilla y prensa controlada."),
                        List.of(
                                tr(l, "Posteriores de coxa (proteção direta do LCA)", "Hamstrings (direct ACL protection)", "Isquiotibiales (protección LCA)"),
                                tr(l, "Glúteos e abdutores do quadril", "Glutes & hip abductors", "Glúteos y abductores"),
                                tr(l, "Panturrilha e controle motor", "Calves & neuromuscular control", "Pantorrillas y control motor")
                        ),
                        "3-2-1-0", standardPain, true, false
                ),
                new InjuryProtocolView(
                        "lombar_hernia",
                        InjuryArea.LOWER_BACK.name(),
                        "LUMBAR", lumbarReg,
                        tr(l, "Hérnia de Disco / Protusão / Ciático (L4–S1)", "Lumbar Disc Herniation / Sciatica (L4–S1)", "Hernia Discal Lumbar / Ciática"),
                        tr(l, "Pinçamento lombar, irradiação ciática ou intolerância à compressão axial", "Disc protrusion, sciatic symptoms or axial load intolerance", "Protrusión discal o irritación ciática"),
                        tr(l, "Baseado em biomecânica de Stuart McGill: reduzir flexão lombar sob carga e compressão axial enquanto fortalece core anti-extensão/anti-rotação (Big 3) e glúteos descomprime os discos.",
                                "Grounded in Stuart McGill spine biomechanics: eliminating loaded spinal flexion/compression while building anti-extension/anti-rotation core endurance and glutes protects the discs.",
                                "Basado en biomecánica de McGill: evitar compresión axial y flexión cargada mientras fortaleces core estabilizador y glúteos."),
                        tr(l, "Terra convencional, stiff pesado, agachamento livre/Smith com barra nas costas, remada curvada livre, bom-dia, sit-up e swings.",
                                "Conventional deadlifts, heavy stiff-leg, barbell/Smith back squats, bent-over barbell rows, good mornings, sit-ups and swings.",
                                "Peso muerto, sentadilla libre/Smith, remo inclinado con barra, sit-ups y swings."),
                        tr(l, "Injeta protocolo de estabilização lombar (Dead Bug, Prancha Lateral, Pallof Press, Ponte de Glúteo), mobilidade de piriforme/quadril e troca cargas axiais por máquinas com apoio de peito e encosto.",
                                "Injects lumbar stabilization (Dead Bug, Side Plank, Pallof Press, Glute Bridge), hip/piriformis mobility and swaps axial loads for chest- and back-supported machines.",
                                "Inyecta estabilización lumbar (Dead Bug, Plancha Lateral, Pallof), movilidad de cadera y máquinas con apoyo."),
                        List.of(
                                tr(l, "Core profundo anti-extensão (Dead Bug / Prancha)", "Deep anti-extension core (Dead Bug / Plank)", "Core profundo anti-extensión"),
                                tr(l, "Glúteos (reduz sobrecarga lombar)", "Glutes (unloads lumbar spine)", "Glúteos (descarga lumbar)"),
                                tr(l, "Mobilidade de quadril e piriforme", "Hip & piriformis mobility", "Movilidad de cadera y piriforme")
                        ),
                        "3-1-1-0", standardPain, true, true
                ),
                new InjuryProtocolView(
                        "lombar_lombalgia",
                        InjuryArea.LOWER_BACK.name(),
                        "LUMBAR", lumbarReg,
                        tr(l, "Lombalgia / Dor ou Fadiga Lombar", "Low Back Pain / Lumbar Fatigue", "Lumbalgia / Fatiga Lumbar"),
                        tr(l, "Cansaço rápido na base das costas ao agachar, remar ou ficar muito tempo sentado", "Lower back tightness during rows, squats or long sitting", "Tensión lumbar en remos, sentadillas o al sentarse"),
                        tr(l, "A lombalgia mecânica melhora com ativação de transverso abdominal, fortalecimento de glúteos e mobilidade de quadril/torácica, distribuindo o trabalho fora dos paravertebrais fatigados.",
                                "Mechanical low back pain responds best to transverse abdominis activation, glute strength and hip/thoracic mobility, offloading fatigued paraspinals.",
                                "La lumbalgia mejora con activación abdominal profunda, glúteos fuertes y movilidad de cadera/torácica."),
                        tr(l, "Cargas axiais máximas, remadas curvadas sem apoio e hiperextensões bruscas.",
                                "Maximal axial loads, unsupported heavy barbell rows and jerky hyperextensions.",
                                "Cargas axiales máximas y remos sin apoyo."),
                        tr(l, "Inclui ativação de core e ponte de glúteo no aquecimento, prioriza remadas apoiadas, puxadas, Leg Press e cadeira flexora com cadência controlada.",
                                "Adds core activation & glute bridge warm-up, favors supported rows, pulldowns, Leg Press and seated leg curls.",
                                "Añade activación de core/glúteo y prioriza máquinas con respaldo."),
                        List.of(
                                tr(l, "Core estabilizador e transverso", "Core & transverse abdominis", "Core estabilizador"),
                                tr(l, "Glúteos e posteriores com baixo torque lombar", "Low-shear glutes & hamstrings", "Glúteos sin estrés lumbar"),
                                tr(l, "Mobilidade torácica e de quadril", "Thoracic & hip mobility", "Movilidad torácica y cadera")
                        ),
                        "2-1-1-0", standardPain, true, true
                ),
                new InjuryProtocolView(
                        "ombro_manguito_impacto",
                        InjuryArea.SHOULDERS.name(),
                        "SHOULDER", shoulderReg,
                        tr(l, "Ombro: Manguito Rotador / Impacto / Bursite", "Shoulder: Rotator Cuff / Impingement / Bursitis", "Hombro: Manguito Rotador / Pinzamiento / Bursitis"),
                        tr(l, "Fisgada ao elevar o braço, no supino aberto ou desenvolvimento acima da cabeça", "Pinch overhead, in wide bench press or lateral raises", "Pinzamiento al elevar el brazo o en press amplio"),
                        tr(l, "O impacto subacromial ocorre por discinese escapular e desequilíbrio entre rotadores internos tensos e manguito externo/serrátil/deltoide posterior fracos.",
                                "Subacromial impingement is driven by scapular dyskinesis and imbalance between tight internal rotators and weak external rotators, serratus and rear delts.",
                                "El pinzamiento subacromial surge por discinesia escapular y debilidad de rotadores externos y serrato."),
                        tr(l, "Barra atrás da nuca, remada alta fechada, mergulho profundo nas paralelas, crucifixo aberto pesado e desenvolvimento militar com barra.",
                                "Behind-the-neck lifts, upright rows, deep dips, heavy wide dumbbell flyes and barbell overhead presses.",
                                "Press tras nuca, remo al mentón, fondos profundos y press militar con barra."),
                        tr(l, "Injeta aquecimento de rotação externa do manguito e serrátil (scapula push-up), reforça deltoide posterior e puxadas horizontais (mais puxar do que empurrar) e usa empurradas em pegada neutra a ~45°.",
                                "Injects rotator-cuff external rotation & serratus warm-up, boosts rear delts and pulling volume above pushing, and selects neutral-grip ~45° pressing.",
                                "Inyecta rotación externa y serrato, prioriza deltoide posterior/tirones y press neutro a ~45°."),
                        List.of(
                                tr(l, "Manguito rotador (rotação externa)", "Rotator cuff (external rotation)", "Manguito rotador (rotación externa)"),
                                tr(l, "Serrátil anterior e controle escapular", "Serratus anterior & scapular control", "Serrato anterior y escápulas"),
                                tr(l, "Deltoide posterior e romboides", "Rear delts & rhomboids", "Deltoide posterior y romboides")
                        ),
                        "3-1-1-0", standardPain, false, true
                ),
                new InjuryProtocolView(
                        "ombro_instabilidade_labrum",
                        InjuryArea.SHOULDERS.name(),
                        "SHOULDER", shoulderReg,
                        tr(l, "Ombro: Instabilidade / Luxação / Labrum (SLAP)", "Shoulder: Instability / Dislocation / Labrum (SLAP)", "Hombro: Inestabilidad / Luxación / Labrum"),
                        tr(l, "Sensação de ombro saindo do lugar ou histórico de luxação / lesão labral", "Apprehension in overhead/wide angles or prior dislocation", "Inestabilidad o historial de luxación/labrum"),
                        tr(l, "A cabeça umeral precisa de co-contração dinâmica do manguito rotador e escápula estável, evitando abdução extrema com rotação externa pesada ('posição high-five').",
                                "The humeral head requires dynamic cuff co-contraction and scapular stability while avoiding loaded extreme abduction + external rotation.",
                                "Requiere co-contracción del manguito y estabilidad escapular evitando abducción extrema cargada."),
                        tr(l, "Supino barra pegada aberta, mergulhos, pullover profundo, atrás da nuca, crucifixo amplo e barra fixa muito aberta.",
                                "Wide barbell bench, dips, deep pullovers, behind-neck presses, wide flyes and extra-wide pull-ups.",
                                "Press amplio, fondos, pullover profundo, tras nuca y aperturas amplias."),
                        tr(l, "Ativa estabilização escapular em cadeia fechada (scapula push-up), rotação externa com cotovelo junto ao corpo, remadas com retração limpa e supinos guiados em amplitude controlada.",
                                "Activates closed-chain scapular drills, adducted external rotation, crisp horizontal rows and controlled-ROM guided presses.",
                                "Activa escápulas en cadena cerrada, rotación externa pegada al tronco y press guiado controlado."),
                        List.of(
                                tr(l, "Estabilizadores escapulares (serrátil/trapézio inferior)", "Scapular stabilizers (serratus/lower traps)", "Estabilizadores escapulares"),
                                tr(l, "Manguito rotador em adução", "Adducted rotator cuff", "Manguito rotador en aducción"),
                                tr(l, "Costas e retração escapular", "Upper back & scapular retraction", "Espalda y retracción escapular")
                        ),
                        "3-1-1-0", standardPain, false, true
                ),
                new InjuryProtocolView(
                        "cotovelo_epicondilite",
                        InjuryArea.WRISTS_ELBOWS.name(),
                        "ARM", armReg,
                        tr(l, "Cotovelo: Epicondilite (Tenista / Golfista)", "Elbow: Tennis / Golfer's Epicondylitis", "Codo: Epicondilitis (Tenista / Golfista)"),
                        tr(l, "Dor na lateral externa ou interna do cotovelo ao segurar barras ou fazer rosca/tríceps", "Outer or inner elbow tendon pain gripping bars or curling", "Dolor externo o interno de codo al agarrar pesas"),
                        tr(l, "A tendinopatia dos extensores/flexores do punho responde ao protocolo excêntrico/HSR de antebraço combinado com pegada neutra (martelo/corda) e estabilização escapular.",
                                "Wrist extensor/flexor tendinopathy responds to slow eccentric/HSR forearm loading paired with neutral/hammer/rope grips and scapular support.",
                                "Responde a carga lenta excéntrica de antebrazo con agarres neutros/cuerda y soporte escapular."),
                        tr(l, "Rosca com barra reta, tríceps testa/francês pesado, rosca Scott barra reta, mergulhos e barra fixa supinada pesada.",
                                "Straight-bar curls, heavy skull crushers, barbell preacher curls, heavy dips and heavy chin-ups.",
                                "Curl con barra recta, press francés pesado y fondos."),
                        tr(l, "Troca automaticamente para pegada neutra/martelo e corda, adiciona mobilidade de punho + fortalecimento lento excêntrico de antebraço (3-1-2-0) no aquecimento/acessório.",
                                "Automatically swaps to hammer/neutral and rope grips, adding wrist mobility + slow eccentric forearm rehab (3-1-2-0).",
                                "Cambia a agarres martillo y cuerda, añadiendo movilidad y antebrazo excéntrico lento."),
                        List.of(
                                tr(l, "Extensores e flexores do antebraço (HSR lento)", "Forearm extensors & flexors (slow HSR)", "Antebrazo excéntrico lento"),
                                tr(l, "Pegada neutra/martelo (braquiorradial)", "Neutral/hammer grip mechanics", "Agarre neutro / martillo"),
                                tr(l, "Estabilidade escapular (reduz sobrecarga distal)", "Scapular stability (reduces elbow strain)", "Estabilidad escapular")
                        ),
                        "3-1-2-0", standardPain, false, true
                ),
                new InjuryProtocolView(
                        "punho_tendinite_carpo",
                        InjuryArea.WRISTS_ELBOWS.name(),
                        "ARM", armReg,
                        tr(l, "Punho: Tendinite / Síndrome do Túnel do Carpo", "Wrist: Tendinitis / Carpal Tunnel", "Muñeca: Tendinitis / Túnel Carpiano"),
                        tr(l, "Dor ou formigamento no punho em flexões no chão, supino com barra reta ou rosca", "Wrist pain/tingling on floor push-ups, straight bars or curls", "Dolor u hormigueo en muñeca con barras rectas"),
                        tr(l, "Hiperextensão ou desvio ulnar sob carga comprime o túnel do carpo e irrita tendões flexores. Alinhamento neutro de punho reduz a pressão intracarpal drasticamente.",
                                "Loaded wrist hyperextension or ulnar deviation spikes carpal tunnel pressure. Neutral wrist alignment drastically unloads the joint.",
                                "Mantener la muñeca neutra reduce drásticamente la presión intracarpiana y tendinosa."),
                        tr(l, "Barra reta em roscas/tríceps testa, extensão forçada de punho com carga alta e apoio direto sem alinhamento.",
                                "Straight-bar curls/extensions, heavy loaded wrist hyperextension and misaligned pressing.",
                                "Barra recta en curls/francés e hiperextensión cargada."),
                        tr(l, "Prioriza halteres em pegada neutra, corda, máquinas guiadas e inclui círculos de punho e alongamento suave no aquecimento.",
                                "Prioritizes neutral-grip dumbbells, ropes, guided machines and gentle wrist mobility warm-ups.",
                                "Prioriza mancuernas neutras, cuerda, máquinas y movilidad suave de muñeca."),
                        List.of(
                                tr(l, "Mobilidade suave de punho", "Gentle wrist mobility", "Movilidad suave de muñeca"),
                                tr(l, "Estabilizadores neutros de antebraço", "Neutral forearm stabilizers", "Estabilizadores neutros")
                        ),
                        "2-1-1-0", standardPain, false, true
                ),
                new InjuryProtocolView(
                        "quadril_impacto_pubalgia",
                        InjuryArea.HIPS.name(),
                        "HIP", hipReg,
                        tr(l, "Quadril: Impacto (FAI) / Pubalgia / Bursite", "Hip: FAI Impingement / Pubalgia / Bursitis", "Cadera: Pinzamiento (FAI) / Pubalgia / Bursitis"),
                        tr(l, "Pinçamento na virilha ao agachar fundo, dor lateral no quadril ou pubalgia", "Groin pinch at squat bottom, lateral hip pain or athletic pubalgia", "Pinzamiento inguinal o dolor lateral de cadera"),
                        tr(l, "Reequilibrar glúteo médio, adutores isométricos e estabilidade lombopélvica (core) centraliza a cabeça femoral e elimina o pinçamento anterior e sobrecarga púbica.",
                                "Balancing glute medius, controlled adductors and lumbopelvic core control centers the femoral head and relieves impingement and pubic shear.",
                                "Equilibrar glúteo medio, aductores y control lumbopélvico elimina el pinzamiento y la sobrecarga púbica."),
                        tr(l, "Agachamento profundo extremo, sumô muito aberto, búlgaro profundo, cossack e saltos.",
                                "Deep end-range squats, extra-wide sumo, deep Bulgarian splits, cossack squats and jumps.",
                                "Sentadilla profunda extrema, sumo amplio, búlgara profunda y saltos."),
                        tr(l, "Inclui mobilidade suave de piriforme/glúteo, ativação de glúteo médio (abdutora / ponte lateral), core (Dead Bug / Prancha) e exercícios em amplitude livre de pinçamento.",
                                "Adds gentle piriformis/glute mobility, glute medius activation, anti-extension core and impingement-free ROM leg work.",
                                "Incluye movilidad suave de piriforme, glúteo medio, core y piernas sin pinzamiento."),
                        List.of(
                                tr(l, "Glúteo médio e rotadores do quadril", "Glute medius & hip rotators", "Glúteo medio y rotadores"),
                                tr(l, "Controle lombopélvico (core profundo)", "Lumbopelvic core control", "Control lumbopélvico"),
                                tr(l, "Glúteo máximo e posteriores em amplitude confortável", "Comfortable-ROM glutes & hamstrings", "Glúteos y posteriores cómodos")
                        ),
                        "3-1-1-0", standardPain, true, false
                ),
                new InjuryProtocolView(
                        "cervical_pescoco",
                        InjuryArea.NECK_CERVICAL.name(),
                        "NECK", neckReg,
                        tr(l, "Cervical: Cervicalgia / Protusão C4–C7 / Trapézio", "Cervical: Neck Pain / C4–C7 / Upper Trap Tension", "Cervical: Cervicalgia / Tensión Trapecio"),
                        tr(l, "Rigidez no pescoço, dor irradiada nos ombros ou trapézio sempre contraído", "Neck stiffness, upper-trap hypertonicity or cervical disc sensitivity", "Rigidez cervical o trapecio sobrecargado"),
                        tr(l, "A cervicalgia melhora quando descomprimimos o trapézio superior, mobilizamos a coluna torácica e fortalecemos trapézio inferior, romboides e serrátil.",
                                "Cervical pain improves by unloading the upper traps, mobilizing the thoracic spine and strengthening lower traps, rhomboids and serratus.",
                                "Mejora descargando el trapecio superior, movilizando la torácica y fortaleciendo trapecio inferior y romboides."),
                        tr(l, "Encolhimentos pesados (shrug), remada alta, barra atrás da nuca, barra nas costas (agachamento) e abdominais puxando o pescoço.",
                                "Heavy shrugs, upright rows, behind-neck presses, barbell back squats and neck-pulling crunches.",
                                "Encogimientos pesados, remo al mentón, tras nuca y abdominales tirando del cuello."),
                        tr(l, "Inclui mobilidade cervical e torácica no aquecimento, prioriza máquinas apoiadas, deltoide posterior/romboides e core deitado sem flexão cervical (Dead Bug / Prancha).",
                                "Adds neck/thoracic mobility warm-up, favors supported machines, rear delts/rhomboids and neck-neutral core (Dead Bug/Plank).",
                                "Incluye movilidad cervical/torácica, máquinas apoyadas, espalda postural y core neutro."),
                        List.of(
                                tr(l, "Mobilidade torácica e cervical suave", "Thoracic & gentle neck mobility", "Movilidad torácica y cervical"),
                                tr(l, "Trapézio inferior, romboides e serrátil", "Lower traps, rhomboids & serratus", "Trapecio inferior y romboides"),
                                tr(l, "Core sem tensão cervical (Dead Bug / Prancha)", "Neck-neutral core (Dead Bug / Plank)", "Core sin tensión cervical")
                        ),
                        "2-1-1-0", standardPain, false, true
                ),
                new InjuryProtocolView(
                        "peitoral_esterno",
                        InjuryArea.CHEST_STERNUM.name(),
                        "CHEST", neckReg,
                        tr(l, "Peitoral / Esterno / Costela", "Chest / Pectoral / Sternum Sensitivity", "Pectoral / Esternón / Costillas"),
                        tr(l, "Histórico de distensão peitoral ou sensibilidade no esterno/costelas", "Pec strain history or sternal/costochondral sensitivity", "Distensión pectoral o molestia esternal"),
                        tr(l, "Reduzir estiramento extremo sob carga alta no peitoral e construir controle escapular progressivo em máquina guiada permite remodelação segura do tecido.",
                                "Limiting extreme loaded pec stretch while rebuilding scapular control and guided pressing enables safe tissue remodeling.",
                                "Limitar estiramiento extremo cargado y usar empuje guiado permite remodelación segura."),
                        tr(l, "Mergulho nas paralelas, crucifixo amplo com halter/cabo, supino guilhotina, barra aberta pesada e pullover.",
                                "Parallel dips, deep stretched flyes, guillotine presses, wide barbell bench and pullovers.",
                                "Fondos, aperturas amplias, press guillotina y barra ancha."),
                        tr(l, "Inclui mobilidade escapular suave, empurrada em máquina convergente com pegada neutra e amplitude confortável, e forte trabalho postural de costas.",
                                "Adds gentle scapular activation, neutral-grip machine pressing in pain-free ROM and strong upper-back balance.",
                                "Añade activación escapular, press guiado neutro y equilibrio de espalda."),
                        List.of(
                                tr(l, "Retração e estabilidade escapular", "Scapular retraction & stability", "Estabilidad escapular"),
                                tr(l, "Peitoral em máquina guiada sem dor", "Pain-free guided chest pressing", "Press guiado sin dolor")
                        ),
                        "3-1-1-0", standardPain, false, true
                )
        );
    }

    /**
     * Returns actionable catalog-verified rehab & mobility rules for each active injury area,
     * directly matched against actual exercises present in ExerciseDB.
     */
    public static List<RehabDrillRule> rulesForAreas(Set<InjuryArea> areas) {
        if (areas == null || areas.isEmpty()) {
            return List.of();
        }
        List<RehabDrillRule> out = new ArrayList<>();
        if (areas.contains(InjuryArea.ANKLES_FEET)) {
            out.add(new RehabDrillRule(
                    InjuryArea.ANKLES_FEET,
                    List.of("ankle circles", "calf stretch with hands against wall", "calf push stretch with hands against wall",
                            "seated calf stretch", "peroneals stretch", "posterior tibialis stretch", "standing calves calf stretch"),
                    List.of("lever seated calf raise", "lever rotary calf", "dumbbell seated one leg calf raise",
                            "lever seated hip abduction", "side bridge hip abduction", "glute bridge", "low glute bridge on floor"),
                    "3-1-2-0",
                    "12-15",
                    "Fisioterapia do tornozelo: mobilidade de dorsiflexão + controle lento de sóleo e estabilidade de quadril (dor ≤ 3/10).",
                    "Ankle physiotherapy: dorsiflexion mobility + slow soleus control and hip stability (keep discomfort ≤ 3/10).",
                    "Fisioterapia de tobillo: movilidad de dorsiflexión + control lento de sóleo y estabilidad de cadera.",
                    true, false
            ));
        }
        if (areas.contains(InjuryArea.KNEES)) {
            out.add(new RehabDrillRule(
                    InjuryArea.KNEES,
                    List.of("glute bridge march", "low glute bridge on floor", "pelvic tilt into bridge",
                            "side hip abduction", "side bridge hip abduction", "hamstring stretch", "leg up hamstring stretch",
                            "seated glute stretch", "circles knee stretch"),
                    List.of("lever seated hip abduction", "side bridge hip abduction", "barbell glute bridge",
                            "glute bridge", "lever seated leg curl", "lever lying leg curl", "lever seated calf raise",
                            "barbell romanian deadlift", "dumbbell romanian deadlift"),
                    "3-1-1-0",
                    "12-15",
                    "Fisioterapia do joelho: fortalece glúteo médio/máximo, posterior de coxa e panturrilha para aliviar a pressão patelar.",
                    "Knee physiotherapy: strengthens glute medius/maximus, hamstrings and calves to unload the kneecap.",
                    "Fisioterapia de rodilla: fortalece glúteos, isquiotibiales y pantorrillas para descargar la rótula.",
                    true, false
            ));
        }
        if (areas.contains(InjuryArea.LOWER_BACK)) {
            out.add(new RehabDrillRule(
                    InjuryArea.LOWER_BACK,
                    List.of("dead bug", "pelvic tilt", "pelvic tilt into bridge", "seated piriformis stretch",
                            "seated lower back stretch", "spine stretch", "rocking frog stretch", "roller back stretch"),
                    List.of("dead bug", "bodyweight incline side plank", "band horizontal pallof press",
                            "low glute bridge on floor", "glute bridge", "lever seated row", "lever seated leg curl"),
                    "3-1-1-0",
                    "35-45s",
                    "Fisioterapia lombar (McGill): estabilização profunda do core em coluna neutra + ativação de glúteos sem compressão axial.",
                    "Lumbar physiotherapy (McGill): deep neutral-spine core stabilization + glute activation without axial load.",
                    "Fisioterapia lumbar (McGill): estabilidad profunda de core neutro + glúteos sin carga axial.",
                    true, true
            ));
        }
        if (areas.contains(InjuryArea.SHOULDERS)) {
            out.add(new RehabDrillRule(
                    InjuryArea.SHOULDERS,
                    List.of("cable standing shoulder external rotation", "dumbbell lying external shoulder rotation",
                            "scapula push-up", "incline scapula push up", "chest and front of shoulder stretch",
                            "dynamic chest stretch", "rear deltoid stretch", "roller back stretch"),
                    List.of("cable standing shoulder external rotation", "dumbbell lying external shoulder rotation",
                            "cable rear delt row (with rope)", "cable kneeling rear delt row (with rope)",
                            "band reverse fly", "lever seated reverse fly", "scapula push-up", "band standing rear delt row"),
                    "3-1-1-0",
                    "12-15",
                    "Fisioterapia do ombro: manguito rotador (rotação externa), serrátil anterior e deltoide posterior para abrir o espaço subacromial.",
                    "Shoulder physiotherapy: rotator cuff external rotation, serratus anterior and rear delts to clear the subacromial space.",
                    "Fisioterapia de hombro: manguito rotador, serrato anterior y deltoide posterior para proteger el espacio subacromial.",
                    false, true
            ));
        }
        if (areas.contains(InjuryArea.WRISTS_ELBOWS)) {
            out.add(new RehabDrillRule(
                    InjuryArea.WRISTS_ELBOWS,
                    List.of("wrist circles", "side wrist pull stretch", "band reverse wrist curl",
                            "dumbbell one arm seated neutral wrist curl"),
                    List.of("band reverse wrist curl", "dumbbell one arm reverse wrist curl",
                            "dumbbell one arm seated neutral wrist curl", "dumbbell hammer curl", "cable hammer curl (with rope)"),
                    "3-1-2-0",
                    "12-15",
                    "Fisioterapia cotovelo/punho (HSR): carga lenta excêntrica e pegada neutra para remodelar tendões sem sobrecarga.",
                    "Elbow/wrist physiotherapy (HSR): slow eccentric tendon loading and neutral grip alignment.",
                    "Fisioterapia codo/muñeca (HSR): carga lenta excéntrica y agarre neutro.",
                    false, true
            ));
        }
        if (areas.contains(InjuryArea.HIPS)) {
            out.add(new RehabDrillRule(
                    InjuryArea.HIPS,
                    List.of("seated piriformis stretch", "seated glute stretch", "rocking frog stretch",
                            "pelvic tilt into bridge", "band seated hip internal rotation", "side hip abduction", "dead bug"),
                    List.of("lever seated hip abduction", "side bridge hip abduction", "side plank hip adduction",
                            "low glute bridge on floor", "glute bridge", "dead bug"),
                    "3-1-1-0",
                    "12-15",
                    "Fisioterapia do quadril: glúteo médio, rotadores e controle lombopélvico em amplitude livre de pinçamento.",
                    "Hip physiotherapy: glute medius, hip rotators and lumbopelvic control in impingement-free ROM.",
                    "Fisioterapia de cadera: glúteo medio, rotadores y control lumbopélvico sin pinzamiento.",
                    true, false
            ));
        }
        if (areas.contains(InjuryArea.NECK_CERVICAL)) {
            out.add(new RehabDrillRule(
                    InjuryArea.NECK_CERVICAL,
                    List.of("neck side stretch", "upper back stretch", "roller back stretch", "scapula push-up"),
                    List.of("cable rear delt row (with rope)", "lever seated reverse fly", "band reverse fly",
                            "scapula push-up", "dead bug"),
                    "2-1-1-0",
                    "12-15",
                    "Fisioterapia cervical: mobilidade torácica, fortalecimento de trapézio inferior/romboides e pescoço neutro.",
                    "Cervical physiotherapy: thoracic mobility, lower-trap/rhomboid strengthening and neutral neck.",
                    "Fisioterapia cervical: movilidad torácica, trapecio inferior/romboides y cuello neutro.",
                    false, true
            ));
        }
        if (areas.contains(InjuryArea.CHEST_STERNUM)) {
            out.add(new RehabDrillRule(
                    InjuryArea.CHEST_STERNUM,
                    List.of("scapula push-up", "incline scapula push up", "chest and front of shoulder stretch", "upper back stretch"),
                    List.of("scapula push-up", "lever seated reverse fly", "lever chest press"),
                    "3-1-1-0",
                    "12-15",
                    "Fisioterapia peitoral/esterno: controle escapular e empurrada guiada em amplitude confortável sem dor.",
                    "Chest/sternum physiotherapy: scapular control and pain-free guided pressing.",
                    "Fisioterapia pectoral: control escapular y empuje guiado sin dolor.",
                    false, true
            ));
        }
        return out;
    }

    /**
     * Scores how well a candidate exercise serves as a physiotherapy warm-up / mobility drill
     * for the user's active injuries on the current training day.
     */
    public static int scoreRehabWarmupMatch(
            Exercise ex,
            Set<InjuryArea> areas,
            boolean isLowerDay,
            boolean isUpperDay
    ) {
        if (ex == null || areas == null || areas.isEmpty()) {
            return 0;
        }
        String name = ex.getNameEn() == null ? "" : ex.getNameEn().trim().toLowerCase(Locale.ROOT);
        int score = 0;
        for (RehabDrillRule rule : rulesForAreas(areas)) {
            boolean dayMatches = (isLowerDay && rule.lowerDay()) || (isUpperDay && rule.upperDay());
            if (!dayMatches) {
                continue;
            }
            for (int i = 0; i < rule.warmupExactOrSubstrings().size(); i++) {
                String kw = rule.warmupExactOrSubstrings().get(i);
                if (name.equals(kw) || name.contains(kw)) {
                    score += Math.max(95, 165 - (i * 12));
                    break;
                }
            }
        }
        return score;
    }

    /**
     * Scores therapeutic strengthening alignment (e.g., glute medius, hamstrings, calves for knee;
     * seated soleus + hip abductors for ankle; McGill core + glutes for lumbar; external rotation
     * + rear delts + scapula for shoulder).
     */
    public static int scoreRehabStrengthBonus(Exercise ex, Set<InjuryArea> areas) {
        if (ex == null || areas == null || areas.isEmpty()) {
            return 0;
        }
        String name = ex.getNameEn() == null ? "" : ex.getNameEn().trim().toLowerCase(Locale.ROOT);
        int bonus = 0;
        for (RehabDrillRule rule : rulesForAreas(areas)) {
            for (int i = 0; i < rule.strengthExactOrSubstrings().size(); i++) {
                String kw = rule.strengthExactOrSubstrings().get(i);
                if (name.equals(kw) || name.contains(kw)) {
                    bonus += Math.max(45, 95 - (i * 6));
                    break;
                }
            }
        }
        return bonus;
    }

    public static String summarizeActiveRehabProtocols(
            Collection<String> rawInjuries,
            Set<InjuryArea> areas,
            AppLanguage lang
    ) {
        if (areas == null || areas.isEmpty()) {
            return "";
        }
        Set<String> labels = new LinkedHashSet<>();
        if (areas.contains(InjuryArea.ANKLES_FEET)) {
            labels.add(tr(lang,
                    "Tornozelo/Pé (mobilidade de dorsiflexão + sóleo controlado 3-1-2-0 + estabilidade de quadril, zero impacto)",
                    "Ankle/Foot (dorsiflexion mobility + slow soleus 3-1-2-0 + hip stability, zero impact)",
                    "Tobillo/Pie (dorsiflexión + sóleo controlado + estabilidad de cadera, cero impacto)"));
        }
        if (areas.contains(InjuryArea.KNEES)) {
            labels.add(tr(lang,
                    "Joelho (fortalecimento protetor de glúteo médio/máximo, posteriores de coxa e panturrilha + carga controlada sem impacto)",
                    "Knee (protective glute medius/maximus, hamstrings & calves + controlled zero-impact loading)",
                    "Rodilla (glúteos, isquiotibiales y pantorrillas protectores + carga controlada)"));
        }
        if (areas.contains(InjuryArea.LOWER_BACK)) {
            labels.add(tr(lang,
                    "Lombar (protocolo McGill com Dead Bug/Prancha/Glúteo + máquinas apoiadas sem compressão axial)",
                    "Lower Back (McGill core stabilization + supported machines with zero heavy axial compression)",
                    "Lumbar (estabilización McGill + máquinas con apoyo sin carga axial)"));
        }
        if (areas.contains(InjuryArea.SHOULDERS)) {
            labels.add(tr(lang,
                    "Ombro (rotação externa do manguito + controle escapular + deltoide posterior + empurradas neutras a 45°)",
                    "Shoulder (rotator cuff external rotation + scapular control + rear delts + neutral 45° pressing)",
                    "Hombro (manguito rotador + escápulas + deltoide posterior + press neutro)"));
        }
        if (areas.contains(InjuryArea.WRISTS_ELBOWS)) {
            labels.add(tr(lang,
                    "Cotovelo/Punho (pegada neutra/martelo/corda + mobilidade de punho + fortalecimento excêntrico lento)",
                    "Elbow/Wrist (neutral/hammer/rope grips + wrist mobility + slow eccentric loading)",
                    "Codo/Muñeca (agarres neutros/cuerda + movilidad + carga excéntrica lenta)"));
        }
        if (areas.contains(InjuryArea.HIPS)) {
            labels.add(tr(lang,
                    "Quadril (glúteo médio + controle lombopélvico + amplitude livre de pinçamento)",
                    "Hip (glute medius + lumbopelvic control + impingement-free range)",
                    "Cadera (glúteo medio + control lumbopélvico sin pinzamiento)"));
        }
        if (areas.contains(InjuryArea.NECK_CERVICAL)) {
            labels.add(tr(lang,
                    "Cervical (mobilidade torácica + trapézio inferior/romboides + zero sobrecarga no pescoço)",
                    "Cervical (thoracic mobility + lower traps/rhomboids + zero neck loading)",
                    "Cervical (movilidad torácica + trapecio inferior/romboides sin carga cervical)"));
        }
        if (areas.contains(InjuryArea.CHEST_STERNUM)) {
            labels.add(tr(lang,
                    "Peitoral/Esterno (controle escapular + empurradas guiadas sem estiramento extremo)",
                    "Chest/Sternum (scapular control + guided pressing without extreme stretch)",
                    "Pectoral/Esternón (control escapular + empuje guiado seguro)"));
        }
        return String.join("; ", labels);
    }

    private static String tr(AppLanguage lang, String pt, String en, String es) {
        if (lang == AppLanguage.EN) return en;
        if (lang == AppLanguage.ES) return es;
        return pt;
    }
}
