import type { EquipmentItemView, InjuryProtocolView } from "./types";

// Espelho local instantâneo (0ms, funciona offline) sincronizado 1:1 com
// com.fitraa.domain.engine.EquipmentCatalog e com.fitraa.domain.engine.InjuryRehabCatalog

export const GYM_EQUIPMENT_CATEGORIES = [
  { key: "ALL", label: "Todos" },
  { key: "LEGS", label: "Pernas e Glúteos" },
  { key: "PUSH", label: "Peito e Ombros" },
  { key: "BACK", label: "Costas" },
  { key: "ARMS", label: "Braços e Core" },
  { key: "FREE", label: "Polias e Livres" },
  { key: "ACC", label: "Acessórios e Cardio" },
] as const;

export const HOME_EQUIPMENT_CATEGORIES = [
  { key: "ALL", label: "Todos" },
  { key: "WEIGHTS", label: "Pesos Livres" },
  { key: "BANDS", label: "Elásticos e TRX" },
  { key: "BARS", label: "Barras e Apoios" },
  { key: "CORE", label: "Core e Mobilidade" },
] as const;

export const HOME_STARTER_PRESETS: {
  id: string;
  label: string;
  subtitle: string;
  codes: string[];
}[] = [
  {
    id: "bodyweight",
    label: "Só peso do corpo",
    subtitle: "Calistenia pura no chão/parede",
    codes: [],
  },
  {
    id: "bands",
    label: "Kit Elásticos",
    subtitle: "Superbands + Mini bands + Rolo",
    codes: ["home_resistance_bands", "home_minibands", "home_foam_roller"],
  },
  {
    id: "dumbbells",
    label: "Halteres + Banco",
    subtitle: "Halteres + Banco + Elásticos + Step",
    codes: ["home_dumbbells", "home_bench", "home_resistance_bands", "home_box_step"],
  },
  {
    id: "homegym",
    label: "Home Gym",
    subtitle: "Barra + Rack + Halteres + Banco + Barra Fixa",
    codes: [
      "home_dumbbells",
      "home_barbell",
      "home_ez_bar",
      "home_bench",
      "home_squat_rack",
      "home_pullup_bar",
      "home_resistance_bands",
    ],
  },
];

export const GYM_EQUIPMENT_CATALOG: EquipmentItemView[] = [
  // Pernas e Glúteos
  { code: "leg_press", category: "LEGS", categoryLabel: "Pernas e Glúteos", name: "Leg Press (45° / Horizontal)", description: "Plataforma inclinada ou horizontal para quadríceps e glúteos", iconKey: "legs" },
  { code: "hack_squat", category: "LEGS", categoryLabel: "Pernas e Glúteos", name: "Hack Agachamento (Hack Machine)", description: "Agachamento guiado inclinado com apoio nas costas", iconKey: "legs" },
  { code: "leg_extension", category: "LEGS", categoryLabel: "Pernas e Glúteos", name: "Cadeira Extensora", description: "Máquina sentada para isolamento de quadríceps", iconKey: "legs" },
  { code: "lying_leg_curl", category: "LEGS", categoryLabel: "Pernas e Glúteos", name: "Mesa Flexora (Deitada)", description: "Flexão de joelhos deitado para posteriores de coxa", iconKey: "legs" },
  { code: "seated_leg_curl", category: "LEGS", categoryLabel: "Pernas e Glúteos", name: "Cadeira Flexora (Sentada)", description: "Flexão de joelhos sentado com alto alongamento posterior", iconKey: "legs" },
  { code: "hip_abductor", category: "LEGS", categoryLabel: "Pernas e Glúteos", name: "Cadeira Abdutora", description: "Abertura de pernas sentado para glúteo médio", iconKey: "legs" },
  { code: "hip_adductor", category: "LEGS", categoryLabel: "Pernas e Glúteos", name: "Cadeira Adutora", description: "Fechamento de pernas sentado para parte interna da coxa", iconKey: "legs" },
  { code: "calf_machine", category: "LEGS", categoryLabel: "Pernas e Glúteos", name: "Máquina de Panturrilha (Sentada / Em pé)", description: "Gêmeos sentado (sóleo) ou máquina de panturrilha em pé", iconKey: "legs" },
  { code: "hip_thrust_machine", category: "LEGS", categoryLabel: "Pernas e Glúteos", name: "Máquina de Glúteo / Elevação Pélvica", description: "Aparelho específico para extensão de quadril e glúteos", iconKey: "legs" },

  // Peito e Ombros
  { code: "chest_press_machine", category: "PUSH", categoryLabel: "Peito e Ombros", name: "Supino Máquina / Articulado", description: "Supino reto, inclinado ou declinado articulado/guiado", iconKey: "chest" },
  { code: "peck_deck", category: "PUSH", categoryLabel: "Peito e Ombros", name: "Peck Deck / Voador", description: "Crucifixo máquina (também usado para crucifixo inverso)", iconKey: "chest" },
  { code: "shoulder_press_machine", category: "PUSH", categoryLabel: "Peito e Ombros", name: "Desenvolvimento Máquina", description: "Aparelho guiado ou articulado para ombros", iconKey: "shoulders" },
  { code: "lateral_raise_machine", category: "PUSH", categoryLabel: "Peito e Ombros", name: "Elevação Lateral Máquina", description: "Aparelho específico para deltoide lateral", iconKey: "shoulders" },
  { code: "bench_adjustable", category: "PUSH", categoryLabel: "Peito e Ombros", name: "Bancos Reguláveis (Reto / Inclinado)", description: "Bancos livres para supino, crucifixo e remadas apoiadas", iconKey: "bench" },
  { code: "dip_station", category: "PUSH", categoryLabel: "Peito e Ombros", name: "Paralelas (Mergulho)", description: "Barras paralelas para mergulho de peitoral e tríceps", iconKey: "chest" },

  // Costas
  { code: "lat_pulldown", category: "BACK", categoryLabel: "Costas", name: "Puxada Alta (Pulley)", description: "Polia superior com apoio de joelhos para dorsais", iconKey: "back" },
  { code: "seated_cable_row", category: "BACK", categoryLabel: "Costas", name: "Remada Baixa (Polia)", description: "Polia baixa sentada com triângulo ou barra", iconKey: "back" },
  { code: "leverage_row", category: "BACK", categoryLabel: "Costas", name: "Remada Articulada / Cavalinho (T-Bar)", description: "Remada máquina com apoio de peito ou cavalinho", iconKey: "back" },
  { code: "pullup_bar", category: "BACK", categoryLabel: "Costas", name: "Barra Fixa", description: "Barra superior para barra fixa pronada ou supinada", iconKey: "back" },
  { code: "graviton", category: "BACK", categoryLabel: "Costas", name: "Graviton (Barra/Paralela Assistida)", description: "Aparelho com contrapeso para barra fixa e mergulho", iconKey: "back" },
  { code: "back_extension_bench", category: "BACK", categoryLabel: "Costas", name: "Banco Romano / Hiperextensão", description: "Banco 45° ou máquina para lombar e glúteos", iconKey: "back" },

  // Braços e Core
  { code: "preacher_bench", category: "ARMS", categoryLabel: "Braços e Core", name: "Banco Scott / Rosca Scott", description: "Apoio inclinado de braços para bíceps isolado", iconKey: "arms" },
  { code: "bicep_curl_machine", category: "ARMS", categoryLabel: "Braços e Core", name: "Máquina de Bíceps", description: "Rosca articulada ou guiada em máquina", iconKey: "arms" },
  { code: "tricep_machine", category: "ARMS", categoryLabel: "Braços e Core", name: "Máquina de Tríceps", description: "Extensão de tríceps ou mergulho sentado em máquina", iconKey: "arms" },
  { code: "ab_machine", category: "ARMS", categoryLabel: "Braços e Core", name: "Máquina Abdominal", description: "Aparelho articulado para flexão abdominal com carga", iconKey: "core" },

  // Polias, Barras e Pesos Livres
  { code: "cable_crossover", category: "FREE", categoryLabel: "Polias e Livres", name: "Cross Over / Polias Reguláveis", description: "Colunas de polias ajustáveis para peito, braços, ombros e glúteo", iconKey: "cable" },
  { code: "smith_machine", category: "FREE", categoryLabel: "Polias e Livres", name: "Smith (Barra Guiada)", description: "Barra presa a trilhos verticais para agachamento e supino", iconKey: "barbell" },
  { code: "power_rack", category: "FREE", categoryLabel: "Polias e Livres", name: "Gaiola / Suporte de Agachamento", description: "Suporte seguro para agachamento livre com barra", iconKey: "barbell" },
  { code: "barbell", category: "FREE", categoryLabel: "Polias e Livres", name: "Barra Reta / Olímpica", description: "Barras livres com anilhas para compostos", iconKey: "barbell" },
  { code: "ez_bar", category: "FREE", categoryLabel: "Polias e Livres", name: "Barra W (Barra EZ)", description: "Barra angulada confortável para roscas e tríceps", iconKey: "barbell" },
  { code: "trap_bar", category: "FREE", categoryLabel: "Polias e Livres", name: "Barra Hexagonal (Trap Bar)", description: "Barra fechada para levantamento terra neutro", iconKey: "barbell" },
  { code: "dumbbells", category: "FREE", categoryLabel: "Polias e Livres", name: "Halteres", description: "Jogo de halteres livres para exercícios uni e bilaterais", iconKey: "dumbbell" },

  // Acessórios e Cardio
  { code: "kettlebell", category: "ACC", categoryLabel: "Acessórios e Cardio", name: "Kettlebells", description: "Pesos com alça para swings e condicionamento", iconKey: "kettlebell" },
  { code: "resistance_bands", category: "ACC", categoryLabel: "Acessórios e Cardio", name: "Elásticos / Superbands", description: "Faixas elásticas para aquecimento, mobilidade e assistência", iconKey: "band" },
  { code: "ab_wheel", category: "ACC", categoryLabel: "Acessórios e Cardio", name: "Roda Abdominal", description: "Roda para core anti-extensão", iconKey: "core" },
  { code: "cardio_machines", category: "ACC", categoryLabel: "Acessórios e Cardio", name: "Cardio (Esteira / Bike / Escada)", description: "Esteira, bicicleta ergométrica, elíptico e escada", iconKey: "cardio" },
];

export const HOME_EQUIPMENT_CATALOG: EquipmentItemView[] = [
  // Pesos Livres
  { code: "home_dumbbells", category: "WEIGHTS", categoryLabel: "Pesos Livres", name: "Halteres (Fixos ou Ajustáveis)", description: "Par de halteres ou barras curtas com anilhas", iconKey: "dumbbell" },
  { code: "home_barbell", category: "WEIGHTS", categoryLabel: "Pesos Livres", name: "Barra Reta + Anilhas", description: "Barra longa com anilhas para compostos pesados", iconKey: "barbell" },
  { code: "home_ez_bar", category: "WEIGHTS", categoryLabel: "Pesos Livres", name: "Barra W (EZ)", description: "Barra angulada confortável para bíceps e tríceps", iconKey: "barbell" },
  { code: "home_kettlebell", category: "WEIGHTS", categoryLabel: "Pesos Livres", name: "Kettlebell", description: "Excelente para agachamento goblet, swing, remada e ombros", iconKey: "kettlebell" },
  { code: "home_plates_backpack", category: "WEIGHTS", categoryLabel: "Pesos Livres", name: "Colete de Peso / Mochila / Anilhas", description: "Sobrecarga extra para flexões, barra fixa e agachamentos", iconKey: "dumbbell" },
  { code: "home_ankle_weights", category: "WEIGHTS", categoryLabel: "Pesos Livres", name: "Caneleiras de Peso", description: "Carga extra para glúteos, abdução, adução e abdômen", iconKey: "legs" },

  // Elásticos e Suspensão
  { code: "home_resistance_bands", category: "BANDS", categoryLabel: "Elásticos e TRX", name: "Elásticos / Superbands (Longos)", description: "Ótimos para remadas, puxadas, empurradas e fisioterapia", iconKey: "band" },
  { code: "home_minibands", category: "BANDS", categoryLabel: "Elásticos e TRX", name: "Mini Bands (Faixas Circulares)", description: "Ideais para glúteo médio, abdução, manguito e joelhos", iconKey: "band" },
  { code: "home_tube_bands", category: "BANDS", categoryLabel: "Elásticos e TRX", name: "Extensor Elástico com Pegadores", description: "Simula polias de academia usando âncora de porta", iconKey: "band" },
  { code: "home_trx", category: "BANDS", categoryLabel: "Elásticos e TRX", name: "Fita de Suspensão (TRX)", description: "Remadas suspensas, flexões instáveis, posterior e core", iconKey: "cable" },

  // Barras e Apoios
  { code: "home_pullup_bar", category: "BARS", categoryLabel: "Barras e Apoios", name: "Barra Fixa (Porta ou Parede)", description: "Barra fixa pronada/supinada e abdômen pendurado", iconKey: "back" },
  { code: "home_bench", category: "BARS", categoryLabel: "Barras e Apoios", name: "Banco de Supino / Regulável", description: "Permite supinos, remada apoiada, búlgaro e elevação pélvica", iconKey: "bench" },
  { code: "home_dip_bars", category: "BARS", categoryLabel: "Barras e Apoios", name: "Paralelas / Parallettes", description: "Mergulho, remada australiana e flexões profundas", iconKey: "chest" },
  { code: "home_box_step", category: "BARS", categoryLabel: "Barras e Apoios", name: "Step / Caixa Firme / Banco", description: "Para step-up, búlgaro, panturrilha em degrau e tríceps banco", iconKey: "legs" },
  { code: "home_squat_rack", category: "BARS", categoryLabel: "Barras e Apoios", name: "Suporte / Cavalete de Agachamento", description: "Permite agachamento livre e supino com barra em segurança", iconKey: "barbell" },

  // Core, Mobilidade e Cardio
  { code: "home_ab_wheel", category: "CORE", categoryLabel: "Core e Mobilidade", name: "Roda Abdominal", description: "Fortalecimento intenso de core anti-extensão", iconKey: "core" },
  { code: "home_swiss_ball", category: "CORE", categoryLabel: "Core e Mobilidade", name: "Bola Suíça (Pilates)", description: "Flexão de posterior na bola, core, alongamento e lombar", iconKey: "core" },
  { code: "home_medicine_ball", category: "CORE", categoryLabel: "Core e Mobilidade", name: "Medicine Ball / Bola com Peso", description: "Core rotacional e sobrecarga funcional", iconKey: "core" },
  { code: "home_foam_roller", category: "CORE", categoryLabel: "Core e Mobilidade", name: "Rolo de Liberação (Foam Roller)", description: "Mobilidade torácica, lombar, quadril e liberação miofascial", iconKey: "core" },
  { code: "home_jump_rope", category: "CORE", categoryLabel: "Core e Mobilidade", name: "Corda de Pular", description: "Aquecimento cardiovascular e condicionamento metabólico", iconKey: "cardio" },
  { code: "home_bosu", category: "CORE", categoryLabel: "Core e Mobilidade", name: "Meia Bola BOSU / Disco Equilíbrio", description: "Propriocepção de tornozelo/joelho e estabilidade", iconKey: "core" },
  { code: "home_cardio_bike", category: "CORE", categoryLabel: "Core e Mobilidade", name: "Bicicleta Ergométrica / Esteira", description: "Aquecimento articular de baixo impacto e aeróbico", iconKey: "cardio" },
];

export const INJURY_PROTOCOL_CATALOG: InjuryProtocolView[] = [
  {
    code: "tornozelo_entorse",
    area: "ANKLES_FEET",
    region: "ANKLE",
    regionLabel: "Tornozelo e Pé",
    name: "Entorse / Instabilidade de Tornozelo",
    shortDescription: "Torções recorrentes, fraqueza lateral ou rigidez para dobrar o tornozelo",
    clinicalMechanism: "A instabilidade crônica nasce de déficit proprioceptivo, dorsiflexão limitada e fraqueza de fibulares, sóleo e glúteo médio.",
    avoidSummary: "Saltos, pliometria, burpees, corda, corridas explosivas e passadas instáveis pesadas.",
    rehabFocusSummary: "Injeta mobilidade de tornozelo/panturrilha no aquecimento, fortalecimento lento de sóleo (3-1-2-0), estabilidade de quadril (glúteo médio) e pernas sem impacto.",
    protectiveMuscles: ["Mobilidade de tornozelo", "Sóleo e panturrilha lenta", "Glúteo médio e quadril", "Pernas sem impacto"],
    prescribedTempo: "3-1-2-0",
    painRule: "Desconforto leve ≤ 3/10 aceitável se ceder em 24h sem piorar.",
    lowerBodyRelevant: true,
    upperBodyRelevant: false,
  },
  {
    code: "tornozelo_aquiles_fascite",
    area: "ANKLES_FEET",
    region: "ANKLE",
    regionLabel: "Tornozelo e Pé",
    name: "Tendinite de Aquiles / Fascite Plantar / Canelite",
    shortDescription: "Dor no calcanhar, tendão de Aquiles rígido ou dor na canela",
    clinicalMechanism: "Tendão de Aquiles e fáscia plantar se remodelam com Carga Lenta (HSR 3-2-2-0) e controle excêntrico, nunca com impacto repetitivo.",
    avoidSummary: "Saltos, impacto, corrida explosiva e panturrilha com quique brusco.",
    rehabFocusSummary: "Aquecimento de panturrilha/tibial posterior, sóleo sentado lento (3-2-2-0) para síntese de colágeno e glúteo/posterior para absorção de carga.",
    protectiveMuscles: ["Sóleo / Aquiles (HSR lento)", "Tibial posterior e pé", "Glúteos e posteriores"],
    prescribedTempo: "3-2-2-0",
    painRule: "Desconforto leve ≤ 3/10 aceitável se ceder em 24h sem piorar.",
    lowerBodyRelevant: true,
    upperBodyRelevant: false,
  },
  {
    code: "joelho_condromalacia",
    area: "KNEES",
    region: "KNEE",
    regionLabel: "Joelhos",
    name: "Condromalácia Patelar / Dor Anterior (PFPS)",
    shortDescription: "Dor ao redor da patela ao agachar, subir escadas ou ficar sentado",
    clinicalMechanism: "Fraqueza de glúteo médio (valgo dinâmico), posterior de coxa e panturrilha aumenta a compressão patelar. Fortalecer essa cadeia protege o joelho.",
    avoidSummary: "Agachamento profundo com barra, sissy squat, saltos, pliometria, pistol e avanços bruscos.",
    rehabFocusSummary: "Prioriza os grupos que protegem o joelho: Glúteo médio e máximo (abdutora, ponte), Posteriores (flexora/RDL), Panturrilha e Leg Press controlado.",
    protectiveMuscles: ["Glúteo médio (controle valgo)", "Glúteo máximo", "Posteriores de coxa", "Panturrilhas"],
    prescribedTempo: "3-1-1-0",
    painRule: "Desconforto leve ≤ 3/10 aceitável se ceder em 24h sem piorar.",
    lowerBodyRelevant: true,
    upperBodyRelevant: false,
  },
  {
    code: "joelho_ligamento_menisco",
    area: "KNEES",
    region: "KNEE",
    regionLabel: "Joelhos",
    name: "Pós-LCA / Menisco / Tendinite Patelar",
    shortDescription: "Histórico ligamentar, lesão meniscal ou dor no tendão abaixo da patela",
    clinicalMechanism: "Isquiotibiais protegem diretamente o LCA limitando a translação anterior da tíbia, enquanto glúteos e cadeia fechada controlada estabilizam a articulação.",
    avoidSummary: "Impacto, pivoteamento, saltos, flexão profunda (>90° com carga) e extensora explosiva.",
    rehabFocusSummary: "Aquecimento de quadril e glúteos, prioridade máxima em posteriores de coxa, glúteos, panturrilha e Leg Press em amplitude confortável (3-2-1-0).",
    protectiveMuscles: ["Posteriores de coxa (proteção LCA)", "Glúteos e abdutores", "Panturrilhas"],
    prescribedTempo: "3-2-1-0",
    painRule: "Desconforto leve ≤ 3/10 aceitável se ceder em 24h sem piorar.",
    lowerBodyRelevant: true,
    upperBodyRelevant: false,
  },
  {
    code: "lombar_hernia",
    area: "LOWER_BACK",
    region: "LUMBAR",
    regionLabel: "Coluna Lombar",
    name: "Hérnia de Disco / Protusão / Ciático",
    shortDescription: "Pinçamento lombar, irradiação ciática ou intolerância à carga axial",
    clinicalMechanism: "Baseado em Stuart McGill: remover compressão axial e flexão lombar sob carga enquanto fortalece core anti-extensão e glúteos protege os discos.",
    avoidSummary: "Terra convencional, stiff pesado, agachamento livre/Smith com barra nas costas, remada curvada livre, sit-up e swings.",
    rehabFocusSummary: "Injeta core estabilizador (Dead Bug, Prancha Lateral, Pallof, Ponte de Glúteo), mobilidade de piriforme/quadril e máquinas com apoio de peito e encosto.",
    protectiveMuscles: ["Core profundo (Dead Bug / Prancha)", "Glúteos (descarga lombar)", "Mobilidade de quadril/piriforme"],
    prescribedTempo: "3-1-1-0",
    painRule: "Zero dor irradiada; mantenha coluna sempre neutra e desconforto ≤ 3/10.",
    lowerBodyRelevant: true,
    upperBodyRelevant: true,
  },
  {
    code: "lombar_lombalgia",
    area: "LOWER_BACK",
    region: "LUMBAR",
    regionLabel: "Coluna Lombar",
    name: "Lombalgia / Fadiga Lombar",
    shortDescription: "Cansaço ou dor na base das costas ao agachar, remar ou ficar sentado",
    clinicalMechanism: "Melhora ativando o transverso abdominal, fortalecendo glúteos e mobilizando quadril e coluna torácica para aliviar os paravertebrais.",
    avoidSummary: "Cargas axiais máximas, remadas curvadas pesadas sem apoio e hiperextensões bruscas.",
    rehabFocusSummary: "Ativação de core e ponte de glúteo no aquecimento, remadas apoiadas, puxadas, Leg Press e cadeira flexora controlada.",
    protectiveMuscles: ["Core estabilizador", "Glúteos e posteriores seguros", "Mobilidade torácica e quadril"],
    prescribedTempo: "2-1-1-0",
    painRule: "Desconforto leve ≤ 3/10 aceitável se ceder em 24h sem piorar.",
    lowerBodyRelevant: true,
    upperBodyRelevant: true,
  },
  {
    code: "ombro_manguito_impacto",
    area: "SHOULDERS",
    region: "SHOULDER",
    regionLabel: "Ombros",
    name: "Manguito Rotador / Impacto / Bursite",
    shortDescription: "Fisgada ao elevar o braço, no supino aberto ou desenvolvimento",
    clinicalMechanism: "Impacto subacromial nasce de discinese escapular e fraqueza de rotadores externos, serrátil anterior e deltoide posterior.",
    avoidSummary: "Barra atrás da nuca, remada alta fechada, mergulho profundo, crucifixo aberto pesado e desenvolvimento militar barra.",
    rehabFocusSummary: "Injeta aquecimento de rotação externa e serrátil (Scapula Push-Up), reforça deltoide posterior/puxadas e usa empurradas neutras a ~45°.",
    protectiveMuscles: ["Manguito (rotação externa)", "Serrátil e escápulas", "Deltoide posterior e romboides"],
    prescribedTempo: "3-1-1-0",
    painRule: "Sem pinçamento agudo; mantenha cotovelos a ~45° e desconforto ≤ 3/10.",
    lowerBodyRelevant: false,
    upperBodyRelevant: true,
  },
  {
    code: "ombro_instabilidade_labrum",
    area: "SHOULDERS",
    region: "SHOULDER",
    regionLabel: "Ombros",
    name: "Instabilidade / Luxação / Labrum (SLAP)",
    shortDescription: "Sensação de ombro saindo do lugar ou histórico de luxação",
    clinicalMechanism: "Exige co-contração dinâmica do manguito em adução e controle escapular firme, evitando abdução extrema com carga.",
    avoidSummary: "Supino barra pegada aberta, mergulhos, pullover profundo, atrás da nuca e barra fixa muito aberta.",
    rehabFocusSummary: "Estabilização escapular (Scapula Push-Up), rotação externa com cotovelo junto ao tronco, remadas horizontais e supino máquina controlado.",
    protectiveMuscles: ["Estabilizadores escapulares", "Manguito em adução", "Retração escapular / costas"],
    prescribedTempo: "3-1-1-0",
    painRule: "Evite amplitudes que gerem sensação de apreensão articular.",
    lowerBodyRelevant: false,
    upperBodyRelevant: true,
  },
  {
    code: "cotovelo_epicondilite",
    area: "WRISTS_ELBOWS",
    region: "ARM",
    regionLabel: "Cotovelos e Punhos",
    name: "Epicondilite (Cotovelo de Tenista / Golfista)",
    shortDescription: "Dor lateral ou interna no cotovelo ao segurar barras ou treinar braços",
    clinicalMechanism: "Responde à carga excêntrica lenta (HSR 3-1-2-0) de antebraço + pegada neutra (martelo/corda) + estabilidade escapular.",
    avoidSummary: "Rosca barra reta, tríceps testa/francês pesado, rosca Scott barra reta e barra fixa supinada pesada.",
    rehabFocusSummary: "Troca para pegada neutra/martelo e corda, adiciona mobilidade de punho e fortalecimento lento excêntrico de antebraço.",
    protectiveMuscles: ["Extensores/flexores (HSR lento)", "Pegada neutra / martelo", "Estabilidade escapular"],
    prescribedTempo: "3-1-2-0",
    painRule: "Desconforto leve ≤ 3/10 durante carga lenta excêntrica é esperado e terapêutico.",
    lowerBodyRelevant: false,
    upperBodyRelevant: true,
  },
  {
    code: "punho_tendinite_carpo",
    area: "WRISTS_ELBOWS",
    region: "ARM",
    regionLabel: "Cotovelos e Punhos",
    name: "Tendinite de Punho / Túnel do Carpo",
    shortDescription: "Dor ou formigamento no punho em flexões, barra reta ou rosca",
    clinicalMechanism: "Alinhamento neutro do punho reduz drasticamente a pressão sobre o túnel do carpo e tendões flexores.",
    avoidSummary: "Barra reta em roscas/tríceps, hiperextensão carregada de punho e apoios forçados.",
    rehabFocusSummary: "Prioriza halteres em pegada neutra, corda e máquinas guiadas + mobilidade suave de punho no aquecimento.",
    protectiveMuscles: ["Mobilidade suave de punho", "Estabilizadores neutros"],
    prescribedTempo: "2-1-1-0",
    painRule: "Mantenha o punho alinhado ao antebraço; interrompa se houver formigamento.",
    lowerBodyRelevant: false,
    upperBodyRelevant: true,
  },
  {
    code: "quadril_impacto_pubalgia",
    area: "HIPS",
    region: "HIP",
    regionLabel: "Quadril",
    name: "Impacto de Quadril (FAI) / Pubalgia / Bursite",
    shortDescription: "Pinçamento na virilha ao agachar fundo ou dor lateral no quadril",
    clinicalMechanism: "Equilibrar glúteo médio, adutores controlados e estabilidade lombopélvica elimina pinçamento anterior e cisalhamento púbico.",
    avoidSummary: "Agachamento profundo extremo, sumô muito aberto, búlgaro profundo, cossack e saltos.",
    rehabFocusSummary: "Mobilidade suave de piriforme/glúteo, ativação de glúteo médio, core (Dead Bug/Prancha) e pernas em amplitude sem pinçamento.",
    protectiveMuscles: ["Glúteo médio e rotadores", "Core lombopélvico", "Glúteo máximo e posteriores"],
    prescribedTempo: "3-1-1-0",
    painRule: "Nunca force profundidade com sensação de bloqueio/pinçamento frontal.",
    lowerBodyRelevant: true,
    upperBodyRelevant: false,
  },
  {
    code: "cervical_pescoco",
    area: "NECK_CERVICAL",
    region: "NECK",
    regionLabel: "Cervical e Tronco",
    name: "Cervicalgia / Protusão Cervical / Trapézio",
    shortDescription: "Rigidez no pescoço, dor irradiada nos ombros ou trapézio travado",
    clinicalMechanism: "Aliviar o trapézio superior, mobilizar a coluna torácica e fortalecer trapézio inferior e romboides descomprime a cervical.",
    avoidSummary: "Encolhimentos pesados, remada alta, barra atrás da nuca, agachamento barra nas costas e abdominais puxando o pescoço.",
    rehabFocusSummary: "Mobilidade torácica e cervical suave no aquecimento, máquinas com apoio, deltoide posterior/romboides e core neutro (Dead Bug/Prancha).",
    protectiveMuscles: ["Mobilidade torácica/cervical", "Trapézio inferior e romboides", "Core sem tensão cervical"],
    prescribedTempo: "2-1-1-0",
    painRule: "Olhar neutro e ombros longe das orelhas em todos os exercícios.",
    lowerBodyRelevant: false,
    upperBodyRelevant: true,
  },
  {
    code: "peitoral_esterno",
    area: "CHEST_STERNUM",
    region: "CHEST",
    regionLabel: "Cervical e Tronco",
    name: "Peitoral / Esterno / Costela",
    shortDescription: "Histórico de distensão peitoral ou sensibilidade no esterno/costelas",
    clinicalMechanism: "Evitar estiramento extremo sob carga alta e evoluir em máquina guiada permite remodelação segura das fibras.",
    avoidSummary: "Mergulho nas paralelas, crucifixo amplo pesado, supino guilhotina, barra aberta pesada e pullover.",
    rehabFocusSummary: "Controle escapular (Scapula Push-Up), empurrada guiada em máquina com pegada neutra e foco postural de costas.",
    protectiveMuscles: ["Estabilidade escapular", "Empurrada guiada indolor"],
    prescribedTempo: "3-1-1-0",
    painRule: "Evite estiramento máximo doloroso no fundo do movimento.",
    lowerBodyRelevant: false,
    upperBodyRelevant: true,
  },
];

// Mapa de compatibilidade para códigos legados salvos em fichas antigas
const LEGACY_INJURY_MAP: Record<string, string> = {
  lombar: "lombar_lombalgia",
  hernia_disco: "lombar_hernia",
  ombro: "ombro_manguito_impacto",
  joelho: "joelho_ligamento_menisco",
  condromalacia: "joelho_condromalacia",
  punho_cotovelo: "cotovelo_epicondilite",
  quadril: "quadril_impacto_pubalgia",
  pescoco: "cervical_pescoco",
  tornozelo: "tornozelo_entorse",
  peitoral: "peitoral_esterno",
};

export function normalizeInjuryCodes(raw: string[] | null | undefined): string[] {
  if (!raw || raw.length === 0) return [];
  const valid = new Set(INJURY_PROTOCOL_CATALOG.map((p) => p.code));
  const out = new Set<string>();
  for (const item of raw) {
    const key = item.trim().toLowerCase();
    if (!key) continue;
    if (valid.has(key)) out.add(key);
    else if (LEGACY_INJURY_MAP[key]) out.add(LEGACY_INJURY_MAP[key]);
    else out.add(key);
  }
  return Array.from(out);
}

export function findInjuryProtocol(code: string): InjuryProtocolView | undefined {
  const key = code.trim().toLowerCase();
  const mapped = LEGACY_INJURY_MAP[key] ?? key;
  return INJURY_PROTOCOL_CATALOG.find((p) => p.code === mapped);
}

export function summarizeHomeGearShort(codes: string[] | null | undefined): string {
  if (!codes || codes.length === 0) return "Apenas peso do corpo";
  const byCode = new Map(HOME_EQUIPMENT_CATALOG.map((e) => [e.code, e.name]));
  const names = codes.map((c) => byCode.get(c)).filter((n): n is string => Boolean(n));
  if (names.length === 0) return `${codes.length} itens configurados`;
  if (names.length <= 2) return names.join(" · ");
  return `${names[0]}, ${names[1]} +${names.length - 2}`;
}

export function summarizeGymMissingShort(codes: string[] | null | undefined): string {
  if (!codes || codes.length === 0) return "Academia completa";
  return codes.length === 1
    ? "1 aparelho marcado ausente"
    : `${codes.length} aparelhos marcados ausentes`;
}
