package com.fitraa.application.exercise.ingestion;

import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;

/**
 * Curated, biomechanically accurate PT-BR step-by-step execution guides for the most
 * prescribed gym and calisthenics exercises, replacing generic template descriptions with
 * authentic movement-specific cues (setup, eccentric path, drive/contraction, breathing & safety).
 */
public final class ExerciseInstructionCatalog {

    public record CuratedGuide(
            List<String> instructionsPt,
            String explanationPt
    ) {
    }

    private static final Map<String, CuratedGuide> BY_EXACT_EN = buildCatalog();

    private ExerciseInstructionCatalog() {
    }

    public static CuratedGuide find(String rawNameEn) {
        if (rawNameEn == null || rawNameEn.isBlank()) {
            return null;
        }
        String key = rawNameEn.trim().toLowerCase(Locale.ROOT)
                .replaceAll("\\s*\\((male|female|back pov|side pov|front pov|v\\.?\\s*\\d+|version\\s+\\d+)\\)\\s*", " ")
                .replaceAll("\\b(v\\.?\\s*\\d+|version\\s+\\d+)\\b", " ")
                .replaceAll("\\s+", " ")
                .trim();

        CuratedGuide exact = BY_EXACT_EN.get(key);
        if (exact != null) {
            return exact;
        }
        // Try hyphen/space normalized form
        String normalized = key.replace("-", " ");
        exact = BY_EXACT_EN.get(normalized);
        if (exact != null) {
            return exact;
        }
        return matchFamily(normalized);
    }

    private static CuratedGuide matchFamily(String name) {
        // Specific high-value pattern matches for variants (incline/decline/wide/close/etc.)
        if (name.contains("bulgarian split squat")) {
            return BY_EXACT_EN.get("dumbbell bulgarian split squat");
        }
        if (name.contains("hip thrust")) {
            return BY_EXACT_EN.get("barbell hip thrust");
        }
        if (name.contains("glute bridge")) {
            return BY_EXACT_EN.get("glute bridge");
        }
        if (name.contains("romanian deadlift")) {
            return BY_EXACT_EN.get("barbell romanian deadlift");
        }
        if (name.contains("stiff leg deadlift") || name.contains("straight leg deadlift")) {
            return BY_EXACT_EN.get("barbell stiff leg deadlift");
        }
        if (name.contains("sumo deadlift")) {
            return BY_EXACT_EN.get("barbell sumo deadlift");
        }
        if (name.contains("hack squat")) {
            return BY_EXACT_EN.get("sled hack squat");
        }
        if (name.contains("goblet squat")) {
            return BY_EXACT_EN.get("dumbbell goblet squat");
        }
        if (name.contains("front squat") || name.contains("front chest squat")) {
            return BY_EXACT_EN.get("barbell front squat");
        }
        if (name.contains("jump squat")) {
            return BY_EXACT_EN.get("barbell jump squat");
        }
        if (name.contains("leg press")) {
            return BY_EXACT_EN.get("sled 45° leg press");
        }
        if (name.contains("leg extension")) {
            return BY_EXACT_EN.get("lever leg extension");
        }
        if (name.contains("lying leg curl")) {
            return BY_EXACT_EN.get("lever lying leg curl");
        }
        if (name.contains("seated leg curl")) {
            return BY_EXACT_EN.get("lever seated leg curl");
        }
        if (name.contains("face pull")) {
            return BY_EXACT_EN.get("cable face pull");
        }
        if (name.contains("preacher curl")) {
            return BY_EXACT_EN.get("ez barbell preacher curl");
        }
        if (name.contains("hammer curl")) {
            return BY_EXACT_EN.get("dumbbell hammer curl");
        }
        if (name.contains("concentration curl")) {
            return BY_EXACT_EN.get("dumbbell concentration curl");
        }
        if (name.contains("incline bench press") || name.contains("incline chest press")) {
            return BY_EXACT_EN.get("barbell incline bench press");
        }
        if (name.contains("decline bench press") || name.contains("decline chest press")) {
            return BY_EXACT_EN.get("barbell decline bench press");
        }
        if (name.contains("close grip bench press") || name.contains("close-grip bench press")) {
            return BY_EXACT_EN.get("barbell close-grip bench press");
        }
        if (name.contains("bench press")) {
            return BY_EXACT_EN.get("barbell bench press");
        }
        if (name.contains("diamond push up") || name.contains("close grip push up")) {
            return BY_EXACT_EN.get("diamond push-up");
        }
        if (name.contains("pike push up") || name.contains("pike to cobra")) {
            return BY_EXACT_EN.get("pike push-up");
        }
        if (name.contains("incline push up")) {
            return BY_EXACT_EN.get("incline push-up");
        }
        if (name.contains("decline push up")) {
            return BY_EXACT_EN.get("decline push-up");
        }
        if (name.contains("lat pulldown") || name.contains("front pulldown")) {
            return BY_EXACT_EN.get("cable lat pulldown");
        }
        if (name.contains("straight arm pulldown")) {
            return BY_EXACT_EN.get("cable straight arm pulldown");
        }
        if (name.contains("inverted row")) {
            return BY_EXACT_EN.get("inverted row");
        }
        if (name.contains("t bar row")) {
            return BY_EXACT_EN.get("lever t bar row");
        }
        if (name.contains("one arm bent over row") || name.contains("one arm row")) {
            return BY_EXACT_EN.get("dumbbell one arm bent-over row");
        }
        if (name.contains("bent over row")) {
            return BY_EXACT_EN.get("barbell bent over row");
        }
        if (name.contains("seated row")) {
            if (name.contains("lever") || name.contains("machine")) {
                return BY_EXACT_EN.get("lever seated row");
            }
            return BY_EXACT_EN.get("cable seated row");
        }
        if (name.contains("lateral raise")) {
            return BY_EXACT_EN.get("dumbbell lateral raise");
        }
        if (name.contains("rear delt fly") || name.contains("reverse fly")) {
            return BY_EXACT_EN.get("dumbbell rear delt fly");
        }
        if (name.contains("overhead triceps extension") || name.contains("overhead tricep extension")) {
            return BY_EXACT_EN.get("dumbbell overhead triceps extension");
        }
        if (name.contains("lying triceps extension") || name.contains("skull crusher") || name.contains("skullcrusher")) {
            return BY_EXACT_EN.get("ez barbell lying triceps extension");
        }
        if (name.contains("tricep pushdown") || name.contains("triceps pushdown") || name.contains("cable pushdown")) {
            return BY_EXACT_EN.get("cable pushdown (with rope attachment)");
        }
        if (name.contains("standing calf raise")) {
            return BY_EXACT_EN.get("lever standing calf raise");
        }
        if (name.contains("seated calf raise")) {
            return BY_EXACT_EN.get("lever seated calf raise");
        }
        if (name.contains("hanging leg raise") || name.contains("hanging knee raise")) {
            return BY_EXACT_EN.get("hanging leg raise");
        }
        if (name.contains("ab wheel") || name.contains("wheel rollerout")) {
            return BY_EXACT_EN.get("ab wheel rollout");
        }
        if (name.contains("side plank")) {
            return BY_EXACT_EN.get("side plank");
        }
        if (name.contains("plank") && !name.contains("push")) {
            return BY_EXACT_EN.get("plank");
        }
        if (name.contains("dead bug")) {
            return BY_EXACT_EN.get("dead bug");
        }
        return null;
    }

    private static Map<String, CuratedGuide> buildCatalog() {
        Map<String, CuratedGuide> m = new LinkedHashMap<>();

        // ==================== PEITORAL (CHEST) ====================
        m.put("barbell bench press", new CuratedGuide(
                List.of(
                        "Deite no banco reto com os olhos alinhados sob a barra, pés firmemente plantados no chão e escápulas retraídas e deprimidas contra o estofado.",
                        "Segure a barra em pegada pronada um pouco mais aberta que a largura dos ombros, retire do suporte e estabilize acima da linha média do peito.",
                        "Desça a barra em trajetória controlada em direção à parte inferior do esterno mantendo os cotovelos a cerca de 45° a 60° do tronco (sem abri-los a 90°).",
                        "Toque suavemente o peito sem quicar e empurre a barra para cima e levemente para trás até estender os cotovelos, expirando na subida."
                ),
                "Supino Reto com Barra é o principal exercício multiarticular com barra de empurrar horizontal, recrutando intensamente o peitoral maior (porção medial) com forte participação do deltoide anterior e tríceps."
        ));

        m.put("barbell incline bench press", new CuratedGuide(
                List.of(
                        "Ajuste o banco entre 30° e 45° de inclinação, apoie firmemente as costas e os pés no chão e retraia as escápulas antes de retirar a carga.",
                        "Desça a carga com controle em direção à parte superior do peitoral (logo abaixo das clavículas), mantendo os cotovelos inclinados a cerca de 45°.",
                        "Empurre verticalmente de forma coordenada concentrando o esforço nas fibras superiores (claviculares) do peitoral sem tirar os ombros do banco.",
                        "Controle a fase excêntrica por 2 a 3 segundos em cada repetição, inspirando na descida e expirando durante a subida."
                ),
                "Supino Inclinado prioriza o recrutamento da porção clavicular (superior) do peitoral maior e do deltoide anterior, trazendo volume e preenchimento à parte alta do tórax."
        ));

        m.put("barbell decline bench press", new CuratedGuide(
                List.of(
                        "Prenda bem os tornozelos no apoio do banco declinado, mantenha escápulas estabilizadas e alinhe os punhos diretamente sobre os cotovelos.",
                        "Desça a carga de forma controlada até a linha inferior do peitoral, mantendo os cotovelos em ângulo seguro de 45° em relação ao tronco.",
                        "Empurre a carga para cima convergindo levemente sem travar bruscamente os cotovelos e sem perder a estabilidade escapular.",
                        "Mantenha respiração ritmada (inspire descendo, expire subindo) e evite quicar a barra no tórax."
                ),
                "Supino Declinado enfatiza a porção esternocostal inferior do peitoral maior com menor estresse na articulação anterior do ombro."
        ));

        m.put("barbell close-grip bench press", new CuratedGuide(
                List.of(
                        "Deite no banco reto, firme os pés e segure a barra na largura dos ombros (evitando pegadas estreitas demais que forcem os punhos).",
                        "Retire a barra do suporte e desça controladamente em direção à base do esterno mantendo os cotovelos próximos ao corpo.",
                        "Empurre a barra para cima estendendo os cotovelos com força para maximizar o recrutamento das três cabeças do tríceps.",
                        "Mantenha escápulas estáveis durante toda a série, inspirando na descida controlada e expirando ao empurrar."
                ),
                "Supino Fechado com Barra é um exercício composto de alta carga voltado ao desenvolvimento de força e hipertrofia do tríceps braquial e peitoral interno."
        ));

        m.put("dumbbell bench press", new CuratedGuide(
                List.of(
                        "Sente no banco com os halteres apoiados nas coxas e deite conduzindo-os ao peito, mantendo pés firmes e escápulas retraídas.",
                        "Posicione os halteres na linha do peito com cotovelos a ~45° do tronco e antebraços perpendiculares ao solo.",
                        "Empurre os halteres para cima em arco suave até quase se encontrarem no topo, sem batê-los nem perder a retração escapular.",
                        "Desça devagar até sentir alongamento profundo e seguro do peitoral, inspirando na descida e expirando ao empurrar."
                ),
                "Supino Reto com Halteres permite maior amplitude articular e trabalho independente de cada lado, corrigindo assimetrias no peitoral maior."
        ));

        m.put("dumbbell fly", new CuratedGuide(
                List.of(
                        "Deite no banco com os halteres acima do peito, palmas voltadas uma para a outra e uma leve flexão fixa de ~15° nos cotovelos.",
                        "Abra os braços lateralmente em arco amplo até os cotovelos chegarem na linha do tronco, sentindo o alongamento controlado do peitoral.",
                        "Retorne aproximando os braços como se abraçasse um tronco de árvore, focando na adução do úmero pelo peitoral maior.",
                        "Pause 1 segundo na contração de pico sem encostar os halteres no topo, expirando ao fechar e inspirando ao abrir."
                ),
                "Crucifixo isola o movimento de adução horizontal do ombro, gerando alto alongamento sob carga no peitoral maior com mínima fadiga de tríceps."
        ));

        m.put("cable standing fly", new CuratedGuide(
                List.of(
                        "Ajuste as polias na altura desejada, segure os pegadores e dê um passo à frente com leve inclinação do tronco e pés em base estável.",
                        "Mantenha os cotovelos levemente flexionados em ângulo fixo e abra os braços até sentir o peitoral alongar sem projetar os ombros para frente.",
                        "Conduza as mãos à frente do peito em arco contínuo até quase se tocarem, contraindo firmemente o peitoral por 1 segundo.",
                        "Retorne de forma lenta resistindo à tração dos cabos do início ao fim, expirando ao fechar e inspirando ao abrir."
                ),
                "Crucifixo na Polia (Crossover) oferece tensão mecânica contínua em toda a amplitude do movimento, inclusive no pico de contração do peitoral."
        ));

        m.put("lever seated fly", new CuratedGuide(
                List.of(
                        "Ajuste a altura do banco do Peck Deck para que as mãos fiquem alinhadas à linha média do peitoral e apoie firmemente as costas no encosto.",
                        "Segure as alças mantendo os ombros baixos e uma leve flexão constante nos cotovelos.",
                        "Feche os braços à frente do peito em movimento fluido até as mãos se aproximarem, espremendo o peitoral por 1 segundo.",
                        "Retorne lentamente controlando o peso até o alongamento confortável sem deixar as placas baterem, expirando ao fechar."
                ),
                "Peck Deck (Crucifixo na Máquina) isola o peitoral maior com máxima estabilidade postural e perfil de resistência constante."
        ));

        m.put("push-up", new CuratedGuide(
                List.of(
                        "Apoie as mãos no solo ligeiramente mais abertas que a largura dos ombros, corpo reto da cabeça aos calcanhares, abdômen e glúteos contraídos.",
                        "Desça o corpo em bloco mantendo os cotovelos apontados para trás a cerca de 45° do tronco (nunca totalmente abertos na linha das orelhas).",
                        "Aproxime o peito a poucos centímetros do chão preservando a lombar neutra e sem deixar o quadril cair.",
                        "Empurre o chão com firmeza até estender os braços completamente, inspirando na descida e expirando na subida."
                ),
                "Flexão de Braços é o clássico da calistenia de empurrar horizontal, fortalecendo peitoral maior, deltoide anterior, tríceps e estabilidade do core."
        ));

        m.put("incline push-up", new CuratedGuide(
                List.of(
                        "Apoie as mãos sobre uma superfície firme e elevada (banco, caixa ou parede) um pouco mais abertas que os ombros e alinhe todo o corpo.",
                        "Contraia abdômen e glúteos e desça o peito em direção à borda do apoio com cotovelos a ~45° do tronco.",
                        "Empurre firmemente até estender os braços mantendo a linha reta dos ombros aos tornozelos.",
                        "Execute em cadência controlada (3 segundos na descida) para maximizar a tensão no peitoral inferior e tríceps."
                ),
                "Flexão Inclinada reduz a fração do peso corporal suportada pelos braços, sendo ideal para progressão ou maior foco no peitoral inferior em casa."
        ));

        m.put("decline push-up", new CuratedGuide(
                List.of(
                        "Apoie a ponta dos pés sobre um banco ou cadeira firme e posicione as mãos no chão ligeiramente além da largura dos ombros.",
                        "Ative intensamente o core para evitar queda da lombar e desça a parte superior do peito em direção ao solo com cotovelos a ~45°.",
                        "Empurre o chão com potência controlada até estender os cotovelos, concentrando o trabalho no peitoral superior e deltoide anterior.",
                        "Mantenha a descida lenta (2–3s), inspirando ao descer e expirando ao empurrar."
                ),
                "Flexão Declinada aumenta a sobrecarga corporal e direciona o estímulo para a porção superior do peitoral e ombros sem necessidade de equipamentos."
        ));

        m.put("diamond push-up", new CuratedGuide(
                List.of(
                        "Em posição de prancha, aproxime as mãos abaixo do centro do peito formando um triângulo ou diamante com polegares e indicadores.",
                        "Mantenha o corpo alinhado, abdômen firme e desça o peito em direção às mãos mantendo os cotovelos próximos às costelas.",
                        "Empurre o solo estendendo completamente os cotovelos com foco máximo na contração do tríceps e parte interna do peitoral.",
                        "Se necessário, apoie os joelhos mantendo o quadril alinhado para preservar a técnica limpa durante todas as repetições."
                ),
                "Flexão Diamante é uma das variações calistênicas mais eficientes para hipertrofia do tríceps braquial e peitoral medial."
        ));

        m.put("pike push-up", new CuratedGuide(
                List.of(
                        "A partir da posição de flexão, caminhe com os pés em direção às mãos elevando o quadril alto até o corpo formar um 'V' invertido.",
                        "Mantenha as mãos na largura dos ombros, olhar voltado para os pés e flexione os cotovelos descendo o topo da cabeça à frente da linha das mãos.",
                        "Empurre o solo estendendo os braços acima da linha dos ombros, simulando o padrão mecânico de um desenvolvimento militar.",
                        "Controle a descida por 2–3 segundos sem arquear a lombar, expirando ao empurrar."
                ),
                "Flexão em V (Pike Push-Up) reproduz o padrão de empurrar vertical na calistenia, recrutando diretamente deltoides anterior/lateral e tríceps."
        ));

        m.put("chest dip", new CuratedGuide(
                List.of(
                        "Apoie-se nas barras paralelas com braços estendidos, ombros deprimidos (longe das orelhas) e incline levemente o tronco à frente (~20°–30°).",
                        "Desça controladamente abrindo ligeiramente os cotovelos até os ombros alcançarem a linha dos cotovelos sem forçar a cápsula articular.",
                        "Empurre as barras para baixo estendendo os braços com foco na contração do peitoral inferior e tríceps.",
                        "Evite balançar as pernas para ganhar impulso, inspirando na descida e expirando na subida."
                ),
                "Mergulho nas Paralelas com inclinação do tronco é um composto de altíssima ativação para peitoral inferior, tríceps e deltoide anterior."
        ));

        // ==================== COSTAS (BACK) ====================
        m.put("pull-up", new CuratedGuide(
                List.of(
                        "Segure a barra fixa com pegada pronada (palmas para frente) um pouco além da largura dos ombros e comece com braços totalmente estendidos.",
                        "Inicie o movimento puxando as escápulas para baixo e para trás (depressão escapular) antes de flexionar os cotovelos.",
                        "Conduza o peito em direção à barra puxando os cotovelos para baixo até o queixo ultrapassar a barra sem dar trancos com as pernas.",
                        "Desça de maneira lenta e controlada até estender completamente os braços, expirando na subida e inspirando na descida."
                ),
                "Barra Fixa Pronada é o padrão-ouro de puxada vertical com peso corporal, desenvolvendo largura de grande dorsal, redondo maior, romboides e pegada."
        ));

        m.put("chin-up", new CuratedGuide(
                List.of(
                        "Segure a barra fixa com pegada supinada (palmas voltadas para você) na largura dos ombros e estabilize o tronco com core ativado.",
                        "Ative a depressão escapular e puxe o corpo para cima conduzindo os cotovelos junto às costelas até o queixo passar da barra.",
                        "Sustente brevemente no topo contraindo dorsais e bíceps sem encolher os ombros em direção às orelhas.",
                        "Desça lentamente até a extensão completa dos braços sob controle total, expirando ao subir."
                ),
                "Barra Fixa Supinada (Chin-Up) combina enorme recrutamento do grande dorsal com altíssima ativação mecânica do bíceps braquial."
        ));

        m.put("cable lat pulldown", new CuratedGuide(
                List.of(
                        "Sente na máquina, ajuste a trava sobre as coxas e segure a barra ligeiramente além da largura dos ombros com tronco quase vertical (leve inclinação de ~10°).",
                        "Inicie deprimindo as escápulas e puxe a barra em direção à parte superior do peito conduzindo os cotovelos para baixo e ligeiramente para frente.",
                        "Segure 1 segundo próximo ao peito contraindo a dorsal sem jogar o tronco excessivamente para trás.",
                        "Retorne a barra para cima controladamente até alongar completamente os dorsais, expirando ao puxar e inspirando ao subir."
                ),
                "Puxada Frontal na Polia desenvolve largura e espessura do grande dorsal, redondo maior e romboides com controle preciso de carga."
        ));

        m.put("cable straight arm pulldown", new CuratedGuide(
                List.of(
                        "Em pé de frente para a polia alta, segure a barra reta ou corda com braços quase estendidos (leve flexão fixa nos cotovelos) e incline levemente o tronco.",
                        "Mantenha o core travado e puxe o pegador em arco amplo para baixo até as mãos encostarem nas coxas usando a força dos dorsais.",
                        "Contraia intensamente o grande dorsal no fundo mantendo o peito aberto e sem dobrar os cotovelos para compensar com tríceps.",
                        "Retorne lentamente até os braços alcançarem a altura acima da cabeça sentindo o alongamento completo da dorsal."
                ),
                "Puxada com Braços Estendidos (Pulldown) isola a extensão de ombro pelo grande dorsal, eliminando a limitação do bíceps."
        ));

        m.put("barbell bent over row", new CuratedGuide(
                List.of(
                        "Segure a barra na largura dos ombros, destrave os joelhos e incline o tronco à frente entre 35° e 45° mantendo a coluna rigorosamente neutra.",
                        "Com o abdômen travado e barra próxima às pernas, puxe a barra em direção à região do umbigo conduzindo os cotovelos para trás.",
                        "Aperte as escápulas no topo da contração sem levantar o tronco para dar impulso lombar.",
                        "Desça a barra lentamente até estender os braços mantendo a postura fixa do tronco, expirando ao remar e inspirando na descida."
                ),
                "Remada Curvada com Barra constrói espessura geral das costas (grande dorsal, romboides, trapézio médio) e força isométrica da cadeia posterior."
        ));

        m.put("dumbbell one arm bent-over row", new CuratedGuide(
                List.of(
                        "Apoie uma mão e o joelho do mesmo lado sobre um banco reto (ou apoie a mão na ponta do banco em base tripla) mantendo a coluna paralela ao chão.",
                        "Segure o halter com o braço livre estendido abaixo do ombro permitindo leve alongamento escapular sem girar a lombar.",
                        "Puxe o halter em arco em direção ao quadril (e não reto para o ombro), conduzindo o cotovelo junto ao corpo para ativar o grande dorsal.",
                        "Desça lentamente controlando toda a fase excêntrica e repita o mesmo número de repetições do outro lado."
                ),
                "Remada Unilateral Serrote permite grande amplitude de movimento e trabalho independente de cada dorsal com suporte lombar seguro."
        ));

        m.put("cable seated row", new CuratedGuide(
                List.of(
                        "Sente no aparelho com pés apoiados na plataforma, joelhos levemente flexionados, peito aberto e coluna ereta.",
                        "Segure o triângulo ou barra com braços estendidos e inicie a remada retraindo as escápulas e trazendo o pegador em direção ao abdômen.",
                        "Mantenha os cotovelos próximos ao corpo e sustente 1 segundo de contração firme no meio das costas sem inclinar o tronco para trás.",
                        "Estenda os braços lentamente acompanhando o retorno com controle até alongar as escápulas à frente, expirando ao puxar."
                ),
                "Remada Baixa na Polia promove espessura no meio das costas (romboides, trapézio médio e grande dorsal) com tensão constante."
        ));

        m.put("lever seated row", new CuratedGuide(
                List.of(
                        "Ajuste a altura do banco e do apoio peitoral para manter o tórax firme contra a almofada e a coluna totalmente neutra.",
                        "Segure os pegadores da máquina e puxe conduzindo os cotovelos para trás, fechando as escápulas com controle sem desencostar o peito.",
                        "Sustente 1 segundo no ponto de contração máxima no meio das costas evitando encolher os ombros em direção às orelhas.",
                        "Retorne os braços lentamente controlando o peso até o alongamento completo das escápulas, expirando ao puxar."
                ),
                "Remada Sentada na Máquina desenvolve a espessura da região central das costas (romboides, trapézio médio e grande dorsal) com alto suporte lombar."
        ));

        m.put("lever t bar row", new CuratedGuide(
                List.of(
                        "Posicione o peito firmemente contra o apoio (ou mantenha o tronco inclinado com coluna neutra na versão livre) e segure os pegadores.",
                        "Puxe a carga conduzindo os cotovelos para trás e apertando as escápulas no topo do movimento.",
                        "Evite encolher os ombros em direção às orelhas ou desencostar o tórax do apoio durante a puxada.",
                        "Retorne de forma lenta até o alongamento completo da parte superior das costas, expirando na subida."
                ),
                "Remada Cavalinho é excelente para densidade da região central das costas, romboides, trapézio médio e grande dorsal."
        ));

        m.put("inverted row", new CuratedGuide(
                List.of(
                        "Posicione-se abaixo de uma barra baixa ou mesa resistente, segure firme com pegada pronada na largura dos ombros e mantenha o corpo reto (joelhos estendidos ou flexionados para facilitar).",
                        "Contraia glúteos e abdômen para manter o corpo alinhado em bloco e puxe o peito em direção à barra aproximando as escápulas.",
                        "Pause por 1 segundo no topo com os cotovelos atrás do tronco evitando deixar o quadril cair.",
                        "Desça lentamente até os braços ficarem totalmente estendidos, expirando ao subir e inspirando ao descer."
                ),
                "Remada Invertida (Remada Australiana) é a principal remada horizontal da calistenia, fortalecendo romboides, grande dorsal, trapézio médio e bíceps."
        ));

        // ==================== PERNAS E GLÚTEOS (LEGS & GLUTES) ====================
        m.put("barbell full squat", new CuratedGuide(
                List.of(
                        "Apoie a barra firmemente sobre o trapézio (barra alta) ou deltoide posterior (barra baixa), pés na largura dos ombros com pontas levemente apontadas para fora (~15°–30°).",
                        "Inspire fundo travando o abdômen (bracing) e inicie a descida flexionando simultaneamente joelhos e quadril, mantendo o peso distribuído no tripé do pé.",
                        "Desça de forma controlada até as coxas ficarem pelo menos paralelas ao solo (ou mais fundo conforme sua mobilidade sem perder a curvatura neutra lombar), alinhando joelhos às pontas dos pés.",
                        "Empurre o chão com firmeza estendendo joelhos e quadril ao mesmo tempo até retornar em pé, expirando ao superar o ponto mais difícil da subida."
                ),
                "Agachamento Livre com Barra é o exercício composto fundamental de membros inferiores, recrutando fortemente quadríceps e glúteos com estabilização intensa de core e posteriores."
        ));

        m.put("barbell squat", m.get("barbell full squat"));
        m.put("barbell high bar squat", m.get("barbell full squat"));
        m.put("barbell low bar squat", m.get("barbell full squat"));
        m.put("smith squat", m.get("barbell full squat"));
        m.put("bodyweight squat", new CuratedGuide(
                List.of(
                        "Fique em pé com os pés na largura dos ombros, pontas levemente abertas (~15°–30°), peito erguido e braços estendidos à frente para equilíbrio.",
                        "Inspire, ative o abdômen e agache empurrando o quadril para trás e dobrando os joelhos sempre alinhados às pontas dos pés.",
                        "Desça até as coxas ficarem paralelas ou abaixo da paralela sem tirar os calcanhares do chão nem arredondar a lombar.",
                        "Empurre pelo meio do pé e calcanhar retornando à posição ereta com cadência controlada (3s descida, 1s pausa no fundo), expirando na subida."
                ),
                "Agachamento Livre com Peso Corporal fortalece quadríceps, glúteos e mobilidade de quadril/tornozelo, sendo a base de membros inferiores no treino em casa."
        ));

        m.put("barbell front squat", new CuratedGuide(
                List.of(
                        "Apoie a barra na frente dos ombros (sobre o deltoide anterior), mantendo os cotovelos apontados bem altos para frente na pegada clean ou braços cruzados.",
                        "Com o tronco o mais vertical possível e abdômen travado, desça flexionando joelhos e quadril até atingir boa profundidade.",
                        "Mantenha os cotovelos elevados durante toda a subida para impedir que a barra role para frente.",
                        "Empurre o chão com firmeza estendendo os joelhos com ênfase máxima no quadríceps e estabilidade torácica."
                ),
                "Agachamento Frontal posiciona a carga à frente do centro de massa, aumentando a demanda de quadríceps e eretores torácicos com menor cisalhamento lombar."
        ));

        m.put("dumbbell goblet squat", new CuratedGuide(
                List.of(
                        "Segure um halter verticalmente junto ao peito com ambas as mãos, cotovelos apontados para baixo e pés um pouco além da largura dos ombros.",
                        "Ative o core, mantenha o peito alto e desça controladamente encaixando os cotovelos por dentro dos joelhos no ponto mais baixo.",
                        "Mantenha os calcanhares totalmente apoiados no chão e a coluna neutra durante toda a amplitude.",
                        "Suba empurrando o solo com firmeza e contraindo quadríceps e glúteos no topo, expirando na subida."
                ),
                "Agachamento Goblet facilita a postura ereta e a profundidade segura do agachamento, recrutando fortemente quadríceps, glúteos e core."
        ));

        m.put("barbell jump squat", new CuratedGuide(
                List.of(
                        "Posicione uma carga leve com a barra firme sobre o trapézio (ou use apenas peso corporal), pés na largura dos ombros e abdômen bem estabilizado.",
                        "Agache com controle até cerca de 90° de flexão dos joelhos acumulando energia elástica nos quadríceps e glúteos.",
                        "Exploda verticalmente estendendo quadril, joelhos e tornozelos para saltar tirando os pés do solo com segurança.",
                        "Amorteça a aterrissagem de forma suave pela ponta do pé passando ao calcanhar diretamente em semiagachamento antes da próxima repetição."
                ),
                "Agachamento com Salto é um exercício pliométrico voltado ao desenvolvimento de potência explosiva de quadríceps, glúteos e panturrilhas."
        ));

        m.put("sled 45° leg press", new CuratedGuide(
                List.of(
                        "Sente na máquina apoiando totalmente lombar e glúteos no encosto; posicione os pés na plataforma na largura dos ombros com pontas levemente abertas.",
                        "Destrave a plataforma e desça a carga lentamente flexionando os joelhos em direção aos ombros até o limite em que o quadril não desgruda do banco.",
                        "Empurre a plataforma pelo centro dos pés e calcanhares até quase estender os joelhos — nunca hiperestenda (trave) os joelhos no topo.",
                        "Mantenha tensão contínua durante toda a série, inspirando na descida e expirando na fase de empurrão."
                ),
                "Leg Press 45° permite aplicar altas cargas em quadríceps e glúteos com total suporte lombar e menor fadiga sistêmica que o agachamento livre."
        ));

        m.put("sled hack squat", new CuratedGuide(
                List.of(
                        "Apoie firmemente costas e ombros nos estofados do aparelho Hack e posicione os pés na plataforma na largura do quadril.",
                        "Destrave a trava de segurança e desça de forma profunda e controlada permitindo que os joelhos avancem alinhados às pontas dos pés.",
                        "Empurre a plataforma com firmeza focando na extensão dos joelhos (quadríceps) sem desencostar a lombar do encosto.",
                        "Evite travar completamente os joelhos no topo, mantendo controle excêntrico de 2–3 segundos em cada repetição."
                ),
                "Agachamento Hack na Máquina proporciona flexão profunda de joelho com máxima estabilidade, sendo um dos melhores exercícios para hipertrofia de quadríceps."
        ));

        m.put("dumbbell bulgarian split squat", new CuratedGuide(
                List.of(
                        "Fique de costas para um banco, apoie o peito do pé traseiro sobre ele e posicione a perna da frente a uma distância confortável que permita boa descida.",
                        "Mantenha o tronco ereto (mais foco em quadríceps) ou ligeiramente inclinado à frente (mais foco em glúteo) e desça verticalmente dobrando o joelho de trás em direção ao chão.",
                        "Mantenha o joelho da frente alinhado à ponta do pé e o peso centrado no pé da frente durante toda a descida.",
                        "Empurre o chão com a perna da frente até retornar ao topo e execute todas as repetições de um lado antes de trocar."
                ),
                "Agachamento Búlgaro é um poderoso exercício unilateral para quadríceps e glúteos, eliminando desequilíbrios entre as pernas e desafiando a estabilidade pélvica."
        ));

        m.put("dumbbell lunge", new CuratedGuide(
                List.of(
                        "Em pé com tronco ereto e olhar à frente, dê um passo amplo à frente mantendo os pés alinhados na largura do quadril (evite pisar em linha reta como corda bamba).",
                        "Desça o quadril verticalmente até ambos os joelhos formarem aproximadamente 90°, mantendo o joelho traseiro próximo ao chão sem bater.",
                        "Empurre o chão firmemente com o pé da frente para retornar à posição inicial (ou avance na passada) mantendo o joelho alinhado.",
                        "Alterne as pernas ou complete um lado por vez mantendo controle respiratório e tronco estável."
                ),
                "Avanço (Passada) trabalha quadríceps e glúteos de forma unilateral e dinâmica, aprimorando força funcional, equilíbrio e coordenação."
        ));

        m.put("barbell deadlift", new CuratedGuide(
                List.of(
                        "Aproxime as canelas a 2–3 cm da barra (barra sobre o meio do pé), pés na largura do quadril e segure a barra logo fora das pernas.",
                        "Abaixe o quadril até as canelas encostarem na barra, abra o peito, trave as dorsais ('esmagando uma laranja nas axilas') e retire a folga da barra.",
                        "Empurre o chão com as pernas mantendo a barra colada ao corpo; assim que passar dos joelhos, estenda o quadril contraindo firmemente glúteos e posteriores sem hiperestender a lombar.",
                        "Retorne a barra ao chão invertendo o movimento: projete o quadril para trás primeiro e dobre os joelhos apenas quando a barra passar deles."
                ),
                "Levantamento Terra com Barra é um exercício multiarticular completo de cadeia posterior, recrutando posteriores de coxa, glúteos, eretores da espinha, costas e pegada."
        ));

        m.put("barbell sumo deadlift", new CuratedGuide(
                List.of(
                        "Afaste bem os pés com pontas rotacionadas para fora (~35°–45°), aproxime as canelas da barra e segure a barra por dentro das pernas com braços verticais.",
                        "Empurre os joelhos para fora na direção das pontas dos pés, eleve o peito deixando o tronco mais ereto e trave o core e as dorsais.",
                        "Empurre o chão lateralmente com os pés elevando a barra rente às pernas até estender completamente joelhos e quadril.",
                        "Desça de maneira controlada acompanhando a mesma linha vertical até repousar a barra no solo."
                ),
                "Levantamento Terra Sumô aumenta a participação de adutores, quadríceps e glúteos reduzindo o braço de alavanca sobre a região lombar."
        ));

        m.put("barbell romanian deadlift", new CuratedGuide(
                List.of(
                        "Em pé com pés na largura do quadril e carga próxima às coxas, retraia levemente as escápulas e destrave os joelhos em flexão fixa de ~15°.",
                        "Inicie empurrando o quadril bem para trás (dobradiça de quadril) enquanto desliza a carga rente às coxas e canelas com a coluna rigorosamente neutra.",
                        "Desça até sentir alongamento máximo dos posteriores de coxa (geralmente logo abaixo dos joelhos) sem arredondar a lombar.",
                        "Estenda o quadril trazendo a pelve à frente e contraindo posteriores e glúteos no topo sem jogar o tronco para trás."
                ),
                "Levantamento Terra Romeno (RDL) enfatiza o alongamento sob alta tensão dos posteriores de coxa (isquiotibiais) e glúteos através do padrão de dobradiça de quadril."
        ));

        m.put("barbell stiff leg deadlift", new CuratedGuide(
                List.of(
                        "Posicione os pés na largura do quadril, segure a barra ou halteres à frente das coxas e mantenha os joelhos quase estendidos (apenas destravados).",
                        "Com coluna neutra e peito aberto, flexione o tronco à frente empurrando o quadril para trás e mantendo a carga próxima às pernas.",
                        "Interrompa a descida no ponto de máximo alongamento seguro dos posteriores de coxa sem perder o alinhamento lombar.",
                        "Retorne à posição vertical contraindo intensamente posteriores de coxa e glúteos, expirando na subida."
                ),
                "Stiff é um dos exercícios mais eficazes para hipertrofia de posteriores de coxa (isquiotibiais) e fortalecimento de glúteos e eretores espinais."
        ));

        m.put("barbell hip thrust", new CuratedGuide(
                List.of(
                        "Apoie a parte inferior das escápulas na borda de um banco firme, posicione a barra acolchoada sobre a dobra do quadril e deixe os pés afastados na largura dos ombros.",
                        "Mantenha o queixo levemente recolhido ao peito (olhar à frente) para manter costelas fechadas e pelve neutra.",
                        "Empurre pelos calcanhares elevando o quadril até formar uma linha reta dos ombros aos joelhos, com tíbias verticais (90° nos joelhos) no topo.",
                        "Segure a contração máxima dos glúteos por 1 segundo sem arquear a lombar e desça com controle até quase encostar no solo."
                ),
                "Elevação Pélvica com Barra (Hip Thrust) gera altíssima ativação mecânica do glúteo máximo no ponto de pico de contração com segurança articular."
        ));

        m.put("glute bridge", new CuratedGuide(
                List.of(
                        "Deite de costas no colchonete com joelhos flexionados, pés apoiados no chão na largura do quadril e braços ao lado do corpo.",
                        "Ative o abdômen realizando leve retroversão pélvica e empurre o chão pelos calcanhares elevando o quadril.",
                        "Suba até alinhar ombros, quadril e joelhos, espremendo firmemente os glúteos por 1 a 2 segundos no topo sem hiperestender a lombar.",
                        "Desça lentamente vértebra por vértebra mantendo tensão contínua antes da próxima repetição."
                ),
                "Ponte de Glúteo fortalece glúteo máximo e estabilizadores pélvicos sem necessidade de equipamentos, sendo excelente tanto para ativação quanto para treino em casa."
        ));

        m.put("lever leg extension", new CuratedGuide(
                List.of(
                        "Ajuste o encosto para que a dobra dos joelhos fique alinhada ao eixo de rotação da máquina e posicione o rolo logo acima dos tornozelos.",
                        "Segure as alças laterais mantendo o quadril colado ao banco e estenda os joelhos de forma controlada até a extensão completa.",
                        "Sustente 1 segundo no topo contraindo firmemente o quadríceps (especialmente o reto femoral) sem dar trancos.",
                        "Desça a carga lentamente em 2–3 segundos sem deixar as placas encostarem entre as repetições."
                ),
                "Cadeira Extensora isola completamente o quadríceps femoral, sendo insubstituível para estimular o reto femoral com máxima segurança."
        ));

        m.put("lever lying leg curl", new CuratedGuide(
                List.of(
                        "Deite de bruços na mesa flexora alinhando os joelhos à articulação da máquina e posicione o rolo sobre a parte posterior dos tornozelos.",
                        "Pressione o quadril firmemente contra o estofado e contraia o abdômen para evitar que a pelve levante durante o exercício.",
                        "Flexione os joelhos trazendo o rolo em direção aos glúteos em movimento fluido e sustente 1 segundo no pico de contração.",
                        "Estenda as pernas lentamente controlando toda a fase excêntrica sem soltar o peso de uma vez."
                ),
                "Mesa Flexora isola os posteriores de coxa (isquiotibiais) com o quadril estendido, complementando perfeitamente exercícios de dobradiça de quadril."
        ));

        m.put("lever seated leg curl", new CuratedGuide(
                List.of(
                        "Ajuste o encosto e a trava sobre as coxas bem firme para impedir que as pernas subam, com o rolo apoiado atrás dos tornozelos.",
                        "Inicie com as pernas estendidas sentindo os posteriores pré-alongados e puxe o rolo para baixo flexionando os joelhos ao máximo.",
                        "Faça uma breve pausa na flexão total mantendo o tronco apoiado e sem balançar os ombros.",
                        "Retorne lentamente até a extensão completa controlando o peso por 2–3 segundos em cada repetição."
                ),
                "Cadeira Flexora trabalha os posteriores de coxa em posição pré-alongada (quadril flexionado), gerando excelente hipertrofia dos isquiotibiais."
        ));

        m.put("lever standing calf raise", new CuratedGuide(
                List.of(
                        "Apoie a parte frontal dos pés (metatarsos) na borda da plataforma mantendo joelhos quase totalmente estendidos e tornozelos alinhados.",
                        "Desça os calcanhares ao máximo possível e faça uma pausa de 1 segundo no ponto de alongamento para eliminar o efeito mola do tendão de Aquiles.",
                        "Eleve os calcanhares o mais alto possível empurrando pela ponta dos pés e segure 1 segundo no pico de contração.",
                        "Controle a descida lentamente (3 segundos) em toda a série, evitando quicar rapidamente no fundo."
                ),
                "Elevação de Panturrilha em Pé com joelhos estendidos recruta prioritariamente o gastrocnêmio, principal responsável pelo volume visual da panturrilha."
        ));

        m.put("lever seated calf raise", new CuratedGuide(
                List.of(
                        "Sente na máquina com os joelhos flexionados a 90°, apoie a almofada sobre a parte distal das coxas e a ponta dos pés no degrau.",
                        "Desça os calcanhares até o alongamento completo com breve pausa no fundo para retirar o impulso elástico.",
                        "Eleve os calcanhares ao ponto máximo contraindo firmemente a panturrilha por 1 segundo no topo.",
                        "Retorne de forma lenta e constante, respirando de maneira ritmada."
                ),
                "Elevação de Panturrilha Sentado com joelhos flexionados direciona o trabalho ao músculo sóleo, fundamental para espessura e estabilidade do tornozelo."
        ));

        // ==================== OMBROS (SHOULDERS) ====================
        m.put("barbell standing overhead press", new CuratedGuide(
                List.of(
                        "Em pé com pés na largura dos ombros, segure a barra logo fora dos ombros na linha das clavículas, cotovelos ligeiramente à frente da barra e abdômen/glúteos contraídos.",
                        "Empurre a barra verticalmente passando rente ao rosto (afaste levemente o queixo) até estender os braços acima da cabeça com a barra alinhada sobre o meio do pé.",
                        "Evite hiperestender a lombar inclinando o tronco para trás; mantenha costelas fechadas e glúteos firmes no topo.",
                        "Desça a barra lentamente de volta à frente dos ombros sob controle total, inspirando na descida e expirando na subida."
                ),
                "Desenvolvimento Militar com Barra constrói força e volume nos deltoides anterior e lateral, tríceps e estabilidade do tronco."
        ));

        m.put("dumbbell shoulder press", new CuratedGuide(
                List.of(
                        "Sente no banco com encosto vertical (ou ligeiramente inclinado a ~80°), pés firmes e halteres na altura das orelhas com cotovelos levemente à frente do plano dos ombros (~30°).",
                        "Empurre os halteres para cima em trajetória levemente convergente até quase estender os cotovelos sem bater os pesos.",
                        "Mantenha as costas totalmente apoiadas no banco evitando arquear excessivamente a lombar.",
                        "Desça lentamente até os halteres voltarem à linha das orelhas, inspirando na descida e expirando ao empurrar."
                ),
                "Desenvolvimento com Halteres recruta intensamente deltoide anterior e lateral com trajetória mais natural e confortável para os ombros."
        ));

        m.put("dumbbell lateral raise", new CuratedGuide(
                List.of(
                        "Em pé com tronco ereto (ou leve inclinação à frente), segure os halteres ao lado das coxas com leve flexão fixa nos cotovelos.",
                        "Eleve os braços no plano escapular (~20°–30° à frente da linha lateral pura) conduzindo o movimento pelos cotovelos até a altura dos ombros.",
                        "Evite encolher o trapézio ou balançar o tronco para jogar os halteres; pense em afastar os pesos lateralmente para as paredes.",
                        "Desça de forma controlada em 2–3 segundos resistindo à gravidade, expirando ao subir e inspirando ao descer."
                ),
                "Elevação Lateral isola o deltoide lateral (porção medial), principal responsável pela largura estética dos ombros."
        ));

        m.put("dumbbell rear delt fly", new CuratedGuide(
                List.of(
                        "Incline o tronco à frente (ou apoie o peito em banco inclinado a 30°–45°) mantendo coluna neutra e braços pendentes abaixo dos ombros.",
                        "Com leve flexão fixa nos cotovelos, abra os braços lateralmente para trás focando em afastar as mãos em arco amplo.",
                        "Conduza o movimento pelo deltoide posterior sem apenas esmagar as escápulas com o trapézio superior.",
                        "Controle a descida de volta à posição inicial sem deixar os halteres balançarem, expirando na abertura."
                ),
                "Crucifixo Invertido isola o deltoide posterior, equilibrando a postura dos ombros e dando aspecto tridimensional ao ombro."
        ));

        m.put("cable face pull", new CuratedGuide(
                List.of(
                        "Ajuste a polia na altura do rosto ou ligeiramente acima, use a corda e segure com polegares apontados para trás dando um passo para tensionar o cabo.",
                        "Puxe a corda em direção à testa/orelhas abrindo as mãos e realizando rotação externa dos ombros (posição de 'duplo bíceps' no final).",
                        "Segure 1 segundo no pico da contração mantendo ombros baixos e abdômen firme sem jogar o corpo para trás.",
                        "Estenda os braços lentamente de volta sob tensão contínua, expirando ao puxar."
                ),
                "Face Pull na Polia fortalece deltoide posterior, romboides e manguito rotador (rotação externa), sendo essencial para saúde articular dos ombros."
        ));

        // ==================== BRAÇOS (BICEPS & TRICEPS) ====================
        m.put("barbell curl", new CuratedGuide(
                List.of(
                        "Em pé com pés na largura dos ombros, segure a barra em pegada supinada (palmas para cima) na largura dos ombros com braços estendidos.",
                        "Mantenha os cotovelos estabilizados ao lado das costelas e flexione-os elevando a barra em arco até o peitoral superior.",
                        "Contraia o bíceps por 1 segundo no topo sem balançar a lombar ou projetar os cotovelos excessivamente para frente.",
                        "Desça a barra lentamente por 2–3 segundos até a extensão quase completa, expirando na subida e inspirando na descida."
                ),
                "Rosca Direta com Barra é o construtor clássico de massa e força para o bíceps braquial e braquial anterior."
        ));

        m.put("dumbbell bicep curl", new CuratedGuide(
                List.of(
                        "Em pé ou sentado com postura ereta, segure um halter em cada mão com os braços ao lado do corpo e cotovelos colados às costelas.",
                        "Flexione os cotovelos subindo os halteres e rotacionando as palmas para cima (supinação completa) para máxima ativação do bíceps.",
                        "Aperte o bíceps no ponto mais alto evitando usar impulso do tronco ou elevar os ombros.",
                        "Desça lentamente até alongar totalmente o bíceps na base antes da próxima repetição."
                ),
                "Rosca Direta com Halteres permite supinação completa do antebraço e trabalho bilateral equilibrado do bíceps braquial."
        ));

        m.put("dumbbell hammer curl", new CuratedGuide(
                List.of(
                        "Em pé com tronco firme, segure os halteres ao lado do corpo em pegada neutra (palmas voltadas uma para a outra, como segurando martelos).",
                        "Mantenha os cotovelos fixos junto às costelas e flexione os braços levando os halteres em direção aos ombros sem girar os punhos.",
                        "Sustente 1 segundo no pico de contração mantendo os punhos firmes e alinhados aos antebraços.",
                        "Desça de forma controlada até a extensão completa dos braços, expirando na subida."
                ),
                "Rosca Martelo com pegada neutra enfatiza fortemente o braquiorradial (antebraço) e o braquial, aumentando a espessura geral do braço."
        ));

        m.put("ez barbell preacher curl", new CuratedGuide(
                List.of(
                        "Ajuste a altura do banco Scott de modo que as axilas fiquem confortavelmente apoiadas na borda superior e os tríceps totalmente encostados no suporte.",
                        "Segure a barra W em pegada supinada e flexione os cotovelos conduzindo a carga para cima sem levantar os ombros do apoio.",
                        "Contraia firmemente o bíceps próximo ao topo mantendo a tensão (sem descansar a barra verticalmente sobre os cotovelos).",
                        "Desça devagar até quase estender totalmente os braços aproveitando o forte alongamento inicial com segurança."
                ),
                "Rosca Scott estabiliza os ombros eliminando qualquer impulso do tronco, isolando o bíceps braquial com alta tensão na porção inicial."
        ));

        m.put("dumbbell concentration curl", new CuratedGuide(
                List.of(
                        "Sente na borda de um banco com pernas afastadas, incline levemente o tronco e apoie a parte posterior do braço na face interna da coxa.",
                        "Com o braço estendido e ombro relaxado, flexione o cotovelo elevando o halter em direção ao ombro com supinação firme.",
                        "Sustente 1 segundo na contração máxima no topo sem mexer o ombro ou usar impulso das costas.",
                        "Desça lentamente até o alongamento completo e repita o mesmo número de repetições no outro braço."
                ),
                "Rosca Concentrada proporciona isolamento máximo do bíceps braquial e excelente conexão mente-músculo unilateral."
        ));

        m.put("cable pushdown (with rope attachment)", new CuratedGuide(
                List.of(
                        "Em pé de frente para a polia alta, segure as extremidades da corda, incline levemente o tronco e fixe os cotovelos ao lado das costelas.",
                        "Estenda os cotovelos empurrando a corda para baixo e abra levemente as pontas ao final do movimento para contrair completamente o tríceps.",
                        "Mantenha os braços (úmeros) imóveis durante toda a execução — somente os antebraços devem se mover.",
                        "Retorne lentamente controlando o peso até os antebraços ultrapassarem levemente 90°, expirando na extensão."
                ),
                "Tríceps Corda na Polia proporciona tensão contínua e excelente ativação das cabeças lateral e medial do tríceps com conforto para os punhos."
        ));

        m.put("ez barbell lying triceps extension", new CuratedGuide(
                List.of(
                        "Deite no banco reto segurando a barra W acima do peito com braços levemente inclinados para trás (~15° acima da linha da cabeça) para manter tensão contínua.",
                        "Mantendo os cotovelos apontados para cima e relativamente próximos, flexione apenas os cotovelos descendo a barra em direção à testa ou logo atrás da cabeça.",
                        "Estenda os cotovelos com controle retornando a barra à posição inicial sem abrir excessivamente os braços.",
                        "Controle a fase excêntrica por 2–3 segundos protegendo a articulação dos cotovelos, inspirando na descida e expirando na extensão."
                ),
                "Tríceps Testa com Barra W trabalha as três cabeças do tríceps com grande ênfase na cabeça longa em posição alongada."
        ));

        m.put("dumbbell overhead triceps extension", new CuratedGuide(
                List.of(
                        "Sentado ou em pé com abdômen firme, eleve o halter (ou cabo) acima da cabeça mantendo os braços próximos às orelhas.",
                        "Flexione os cotovelos lentamente descendo a carga atrás da nuca até sentir alongamento profundo do tríceps sem arquear a lombar.",
                        "Estenda os cotovelos empurrando a carga de volta ao topo mantendo os cotovelos apontados para frente/cima.",
                        "Execute em ritmo controlado, inspirando no alongamento e expirando na extensão."
                ),
                "Tríceps Francês coloca a cabeça longa do tríceps em alongamento máximo (ombro flexionado), otimizando a hipertrofia do braço."
        ));

        m.put("bench dip", new CuratedGuide(
                List.of(
                        "Apoie as palmas das mãos na borda de um banco firme atrás do corpo com dedos voltados para frente e pés apoiados no chão (joelhos dobrados para facilitar ou estendidos para dificultar).",
                        "Mantenha o quadril próximo ao banco e desça flexionando os cotovelos apontados para trás até os braços ficarem paralelos ao solo (~90°).",
                        "Empurre o banco para baixo estendendo completamente os cotovelos e contraindo o tríceps no topo.",
                        "Evite descer além do limite confortável dos ombros e mantenha os ombros deprimidos durante toda a série."
                ),
                "Mergulho no Banco é um excelente exercício calistênico composto para tríceps braquial, ideal para treinar em casa com apenas uma cadeira ou banco."
        ));

        // ==================== CORE E ABDÔMEN ====================
        m.put("plank", new CuratedGuide(
                List.of(
                        "Apoie os antebraços no solo com cotovelos exatamente abaixo dos ombros e estenda as pernas apoiando a ponta dos pés.",
                        "Contraia intensamente abdômen, glúteos e quadríceps realizando leve retroversão pélvica (encaixando o quadril) para formar uma linha reta.",
                        "Evite deixar a lombar afundar ou o quadril subir demais; empurre suavemente o chão com os antebraços estabilizando as escápulas.",
                        "Mantenha a posição pelo tempo prescrito com respiração diafragmática contínua, sem prender o ar."
                ),
                "Prancha Isométrica fortalece toda a parede anterior do core (reto abdominal e transverso) com segurança lombar por meio de anti-extensão."
        ));

        m.put("side plank", new CuratedGuide(
                List.of(
                        "Deite de lado apoiando o antebraço no chão com o cotovelo diretamente abaixo do ombro e empilhe os pés (ou apoie o joelho inferior para adaptar).",
                        "Eleve o quadril do solo alinhando cabeça, tronco, pelve e tornozelos em linha reta lateral.",
                        "Contraia oblíquos e glúteo médio impedindo que o quadril caia ou gire para frente/trás.",
                        "Sustente pelo tempo definido respirando normalmente e repita o mesmo tempo do outro lado."
                ),
                "Prancha Lateral desenvolve força anti-flexão lateral dos oblíquos, quadrado lombar e estabilizadores do quadril."
        ));

        m.put("dead bug", new CuratedGuide(
                List.of(
                        "Deite de costas com braços estendidos para o teto, quadris e joelhos flexionados a 90° e pressione firmemente a região lombar contra o solo.",
                        "Estenda simultaneamente o braço direito atrás da cabeça e a perna esquerda próxima ao chão, sem deixar a lombar desencostar do colchonete.",
                        "Expire durante a extensão mantendo o abdômen travado e retorne lentamente à posição inicial.",
                        "Alterne os lados de forma cadenciada e controlada durante toda a série."
                ),
                "Dead Bug é um exercício científico de estabilização profunda do core (transverso e reto abdominal) que protege a coluna lombar."
        ));

        m.put("hanging leg raise", new CuratedGuide(
                List.of(
                        "Segure-se na barra fixa (ou apoio de cotovelos) com ombros ativos e pernas estendidas sem balançar o corpo.",
                        "Eleve as pernas (ou joelhos flexionados) realizando flexão real da pelve (trazendo o púbis em direção às costelas), e não apenas subindo as coxas.",
                        "Pause brevemente no topo contraindo o abdômen e evite usar impulso de balanço para subir.",
                        "Desça lentamente controlando o retorno até a posição inicial, expirando ao subir e inspirando ao descer."
                ),
                "Elevação de Pernas na Barra Fixa recruta intensamente o reto abdominal (ênfase na porção inferior) e flexores de quadril."
        ));

        m.put("ab wheel rollout", new CuratedGuide(
                List.of(
                        "Ajoelhe sobre um colchonete segurando a roda abdominal com braços estendidos, glúteos contraídos e pelve levemente encaixada (retroversão).",
                        "Role a roda à frente de forma controlada estendendo o corpo até o limite máximo em que você consegue manter a lombar sem arquear.",
                        "Pause por um instante no ponto de extensão mantendo o abdômen e dorsais completamente tensionados.",
                        "Puxe a roda de volta usando a contração do abdômen (sem apenas sentar o quadril nos calcanhares), expirando no retorno."
                ),
                "Extensão na Roda Abdominal gera uma das mais altas ativações eletromiográficas do reto abdominal e estabilizadores do core."
        ));

        return m;
    }
}
