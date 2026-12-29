-- V14: Validade estrita de 24h nos stories, 8 reações criativas, perfil esportivo na ficha,
-- classificação manual de aquecimento/mobilidade e 18 exercícios reais de mobilidade no catálogo.

-- 1. Garantir validade estrita de no máximo 24h em todos os stories existentes
UPDATE workout_posts
SET expires_at = created_at + INTERVAL '24 hours'
WHERE post_type = 'STORY'
  AND (expires_at IS NULL OR expires_at > created_at + INTERVAL '24 hours');

-- 2. Expandir reações criativas (8 reações expressivas fitness/esporte)
ALTER TABLE workout_post_reactions
    DROP CONSTRAINT IF EXISTS workout_post_reactions_emoji_check;

ALTER TABLE workout_post_reactions
    ADD CONSTRAINT workout_post_reactions_emoji_check
    CHECK (emoji IN ('FIRE', 'MUSCLE', 'ROCKET', 'TROPHY', 'SHOCK', 'CROWN', 'CLAP', 'HEART'));

-- 3. Ficha técnica esportiva do usuário (até 3 dos 12 principais esportes do Brasil + foco esportivo)
ALTER TABLE users
    ADD COLUMN IF NOT EXISTS practiced_sports JSONB NOT NULL DEFAULT '[]'::jsonb;

ALTER TABLE users
    ADD COLUMN IF NOT EXISTS sport_focus VARCHAR(40);

-- 4. Papel explícito de cada item no treino (Principal, Aquecimento ou Mobilidade) — manual e automático
ALTER TABLE workout_items
    ADD COLUMN IF NOT EXISTS item_role VARCHAR(24) NOT NULL DEFAULT 'MAIN';

ALTER TABLE workout_items
    DROP CONSTRAINT IF EXISTS chk_workout_items_role;

ALTER TABLE workout_items
    ADD CONSTRAINT chk_workout_items_role
    CHECK (item_role IN ('MAIN', 'WARMUP', 'MOBILITY'));

-- Backfill inteligente para itens já existentes criados como aquecimento/mobilidade
UPDATE workout_items
SET item_role = 'MOBILITY'
WHERE item_role = 'MAIN'
  AND notes IS NOT NULL
  AND (
      LOWER(notes) LIKE 'aquecimento fisioterap%'
      OR LOWER(notes) LIKE '%mobilidade%'
      OR LOWER(notes) LIKE '%proteger a articulação%'
      OR LOWER(notes) LIKE '%perfil articular%'
  );

UPDATE workout_items
SET item_role = 'WARMUP'
WHERE item_role = 'MAIN'
  AND notes IS NOT NULL
  AND LOWER(notes) LIKE 'aquecimento%';

-- 5. Catálogo de 18 exercícios REAIS de mobilidade articular e pré-ativação esportiva
INSERT INTO exercises (
    id, external_id, name_en, name_pt, name_es,
    body_part, target_muscle, secondary_muscles, equipment,
    instructions_pt, instructions_en, instructions_es,
    explanation_pt, explanation_en, explanation_es,
    purpose_pt, purpose_en, purpose_es,
    media_object_key, media_content_type, source_media_url
) VALUES
(
    gen_random_uuid(), 'mob-ankle-wall',
    'wall knee-to-wall ankle dorsiflexion mobility',
    'Mobilidade de Tornozelo na Parede (Joelho à Parede)',
    'Movilidad de Tobillo en Pared',
    'lower legs', 'calves', '["quads","glutes"]'::jsonb, 'body weight',
    '["Posicione um pé a cerca de 8–10 cm de uma parede em posição semi-ajoelhada.","Mantenha o calcanhar inteiro colado no chão sem levantar nem rodar o arco do pé.","Leve o joelho suavemente à frente até tocar a parede, segure 2 segundos e retorne com controle.","Execute 10 a 15 repetições lentas de cada lado antes de agachar, saltar ou correr."]'::jsonb,
    '["Place one foot 8–10 cm from a wall in a half-kneeling stance.","Keep the entire heel glued to the floor without collapsing the arch.","Drive the knee gently forward to touch the wall, pause 2 seconds, and return.","Perform 10–15 slow reps per side before squatting, jumping, or running."]'::jsonb,
    '["Coloca un pie a 8–10 cm de la pared con talón firme en el suelo.","Lleva la rodilla hacia adelante hasta tocar la pared, pausa 2 segundos y vuelve."]'::jsonb,
    'Exercício real de mobilidade articular de tornozelo para ganhar amplitude de dorsiflexão, melhorar profundidade de agachamento e absorção de aterrissagem.',
    'True ankle dorsiflexion mobility drill to improve squat depth, running mechanics, and jump landing absorption.',
    'Ejercicio real de movilidad de tobillo para sentadillas, saltos y carrera.',
    'Desbloquear a dorsiflexão do tornozelo, reduzir sobrecarga no joelho/Aquiles e aumentar a segurança em saltos e cortes rápidos.',
    'Unlock ankle dorsiflexion, protect knees and Achilles tendon, and improve jumping and cutting mechanics.',
    'Mejorar dorsiflexión de tobillo y proteger rodillas en saltos y carrera.',
    NULL, NULL, NULL
),
(
    gen_random_uuid(), 'mob-hip-9090',
    '90/90 hip internal and external rotation mobility',
    'Mobilidade de Quadril 90/90 (Rotação Interna e Externa)',
    'Movilidad de Cadera 90/90',
    'upper legs', 'glutes', '["adductors","abductors","hamstrings"]'::jsonb, 'body weight',
    '["Sente-se no chão com a perna da frente dobrada a 90° e a perna de trás também a 90° ao lado.","Mantenha a coluna alta e o peito aberto; incline levemente o tronco sobre a perna da frente por 3 segundos.","Em seguida, transfira os joelhos de um lado para o outro com controle sem tirar o quadril do eixo.","Faça 8 a 10 trocas lentas respirando fundo em cada transição."]'::jsonb,
    '["Sit on the floor with both front and back legs bent at 90 degrees.","Keep your spine tall, hinge gently over the front shin, then smoothly switch sides.","Perform 8–10 slow controlled switches while breathing steadily."]'::jsonb,
    '["Siéntate con ambas piernas a 90 grados y alterna la rotación de cadera con control."]'::jsonb,
    'Drill clássico de mobilidade ativa do quadril que trabalha rotação interna e externa, essencial para agachamento profundo, chutes, giros e jiu-jitsu.',
    'Classic active hip mobility drill targeting internal and external rotation for squats, kicks, cuts, and grappling.',
    'Movilidad activa de rotación interna y externa de cadera.',
    'Liberar rigidez do quadril, aliviar compensações na lombar e dar amplitude fluida para chutes, mudanças de direção e agachamentos.',
    'Relieve hip stiffness, protect the lower back, and improve range for squats, kicks, and cuts.',
    'Liberar rigidez de cadera y mejorar agilidad y sentadilla.',
    NULL, NULL, NULL
),
(
    gen_random_uuid(), 'mob-worlds-greatest',
    'worlds greatest stretch hip thoracic mobility',
    'Maior Alongamento do Mundo (Quadril, Torácica e Posterior)',
    'Estiramiento Más Completo del Mundo',
    'upper legs', 'glutes', '["hamstrings","upper back","abs"]'::jsonb, 'body weight',
    '["Dê um passo largo à frente em posição de afundo baixo com a mão oposta apoiada no chão.","Leve o cotovelo do mesmo lado do pé da frente em direção ao solo para abrir o quadril.","Em seguida, gire o tronco abrindo esse braço para o teto acompanhando a mão com o olhar.","Retorne, estenda levemente o joelho da frente para mobilizar o posterior e troque o lado."]'::jsonb,
    '["Step into a deep lunge with the opposite hand planted on the floor.","Drop the inside elbow toward the ankle, then rotate the chest and reach overhead.","Lightly extend the front knee to glide the hamstring, then switch sides."]'::jsonb,
    '["Desde una zancada profunda, rota el torso abriendo el brazo al techo y estira el isquiotibial."]'::jsonb,
    'Sequência completa de mobilidade dinâmica que integra flexores de quadril, coluna torácica, posteriores de coxa e tornozelo em um único fluxo.',
    'All-in-one dynamic mobility flow targeting hip flexors, thoracic spine rotation, hamstrings, and ankles.',
    'Flujo dinámico completo para cadera, columna torácica e isquiotibiales.',
    'Preparar o corpo inteiro em 2 minutos antes de treinos de força, esportes de quadra, campo ou corrida.',
    'Prepare the entire kinetic chain before strength training, court sports, field sports, or running.',
    'Preparar todo el cuerpo antes de entrenar o competir.',
    NULL, NULL, NULL
),
(
    gen_random_uuid(), 'mob-thoracic-open-book',
    'side lying thoracic spine open book mobility',
    'Abertura Torácica Deitado (Open Book)',
    'Apertura Torácica Acostado (Open Book)',
    'back', 'upper back', '["pectorals","delts"]'::jsonb, 'body weight',
    '["Deite-se de lado com os joelhos flexionados a 90° e empilhados firmes no chão.","Estenda os dois braços à frente na altura dos ombros, palmas unidas.","Mantendo os joelhos colados no chão, abra o braço de cima em arco até o lado oposto soltando o ar.","Segure 2 segundos no final da rotação e volte devagar; faça 8 a 10 reps por lado."]'::jsonb,
    '["Lie on your side with knees stacked at 90 degrees and arms extended forward.","Keeping knees pinned down, sweep the top arm across into a thoracic rotation while exhaling.","Pause 2 seconds at end range and return slowly for 8–10 reps per side."]'::jsonb,
    '["Acostado de lado con rodillas juntas, abre el brazo superior rotando el pecho mientras exhalas."]'::jsonb,
    'Exercício real de mobilidade rotacional da coluna torácica, fundamental para aliviar rigidez nas costas, melhorar saque/cortada/arremesso e postura.',
    'True thoracic spine rotation mobility drill for overhead mechanics, throwing, serving, swimming, and desk posture.',
    'Movilidad rotacional torácica para postura, lanzamientos y natación.',
    'Destravar a rotação do tronco sem forçar a lombar, aumentando a segurança dos ombros e a potência de golpes rotacionais.',
    'Unlock thoracic rotation without twisting the lumbar spine, protecting shoulders and boosting rotational power.',
    'Desbloquear la columna torácica y proteger los hombros.',
    NULL, NULL, NULL
),
(
    gen_random_uuid(), 'mob-cat-cow',
    'cat cow spinal flexion extension mobility',
    'Mobilidade de Coluna Gato e Camelo (Cat-Cow)',
    'Movilidad de Columna Gato-Vaca',
    'back', 'spine', '["abs","upper back"]'::jsonb, 'body weight',
    '["Fique em quatro apoios com mãos alinhadas abaixo dos ombros e joelhos abaixo do quadril.","Inspire abrindo o peito e arqueando suavemente a coluna olhando à frente.","Expire empurrando o chão com as mãos, arredondando vértebra por vértebra e ativando o abdômen.","Alterne lentamente por 10 a 12 ciclos completos sem forçar dor."]'::jsonb,
    '["Start on hands and knees with wrists under shoulders and knees under hips.","Inhale into gentle spinal extension, then exhale while rounding segment by segment.","Flow smoothly for 10–12 pain-free breaths."]'::jsonb,
    '["En cuatro apoyos, alterna extensión y flexión suave de la columna al ritmo de la respiración."]'::jsonb,
    'Mobilidade segmentar da coluna vertebral que lubrifica discos e articulações antes de treinos com carga ou após longas horas sentado.',
    'Segmental spinal mobility drill to lubricate vertebrae and prep trunk control before lifting.',
    'Movilidad segmentaria de la columna antes del entrenamiento.',
    'Reduzir rigidez lombar e torácica, melhorar consciência postural e preparar o tronco para cargas.',
    'Ease spinal stiffness, improve postural awareness, and prepare the trunk for load.',
    'Aliviar rigidez lumbar y preparar el tronco.',
    NULL, NULL, NULL
),
(
    gen_random_uuid(), 'mob-shoulder-dislocates',
    'shoulder pass through mobility with stick or band',
    'Passada de Ombro com Bastão ou Elástico (Mobilidade)',
    'Pasada de Hombro con Bastón o Banda',
    'shoulders', 'delts', '["pectorals","upper back"]'::jsonb, 'band',
    '["Segure um bastão leve ou elástico com pegada bem aberta à frente das coxas.","Com os cotovelos estendidos e abdômen firme, leve o bastão acima da cabeça e para trás até onde for confortável.","Nunca force pontada no ombro; abra mais a pegada se sentir aperto.","Faça 10 a 12 passadas lentas e fluidas antes de supino, desenvolvimento, natação ou vôlei."]'::jsonb,
    '["Hold a light dowel or band with a wide grip in front of your thighs.","Keep elbows straight and ribs down as you arc overhead and behind comfortably.","Widen grip if tight; perform 10–12 smooth reps."]'::jsonb,
    '["Sostén una banda o bastón con agarre amplio y pásalo suavemente sobre la cabeza."]'::jsonb,
    'Mobilidade dinâmica de ombros e peitoral que amplia o alcance acima da cabeça e aquece o complexo escapuloumeral.',
    'Dynamic overhead shoulder and chest mobility drill to prepare pressing, swimming, and overhead sports.',
    'Movilidad dinámica de hombros y pecho para movimientos sobre la cabeza.',
    'Melhorar amplitude de ombros, abrir o peitoral encurtado e prevenir impacto subacromial em movimentos acima da cabeça.',
    'Improve overhead shoulder range, open tight pecs, and reduce shoulder impingement risk.',
    'Mejorar amplitud de hombros y prevenir pinzamiento.',
    NULL, NULL, NULL
),
(
    gen_random_uuid(), 'mob-scapular-wall-slide',
    'scapular wall slide overhead mobility and activation',
    'Deslizamento Escapular na Parede (Wall Slide)',
    'Deslizamiento Escapular en Pared',
    'shoulders', 'serratus anterior', '["delts","upper back","traps"]'::jsonb, 'body weight',
    '["Apoie lombar, costas altas, cabeça e antebraços contra uma parede com pés um passo à frente.","Mantenha as costelas fechadas (sem arquear a lombar) e deslize os braços para cima formando um Y.","Sinta as escápulas girarem suavemente para cima e retorne controlando até a posição de W.","Execute 2 séries de 10 a 12 repetições bem lentas."]'::jsonb,
    '["Stand with upper back, ribs tucked, and forearms pressed gently against a wall.","Slide arms overhead into a Y while keeping lower back quiet, then glide back down.","Perform 2 sets of 10–12 controlled reps."]'::jsonb,
    '["Con espalda y antebrazos contra la pared, desliza los brazos arriba controlando las escápulas."]'::jsonb,
    'Exercício terapêutico e esportivo que combina mobilidade acima da cabeça com ativação do serrátil anterior e trapézio inferior.',
    'Therapeutic and athletic drill combining overhead shoulder mobility with serratus anterior and lower-trap activation.',
    'Activación de serrato anterior y movilidad escapular en pared.',
    'Estabilizar as escápulas, proteger o manguito rotador em saques, natação, arremessos e desenvolvimentos.',
    'Stabilize scapulae and protect the rotator cuff for serving, swimming, throwing, and pressing.',
    'Estabilizar escápulas y proteger el manguito rotador.',
    NULL, NULL, NULL
),
(
    gen_random_uuid(), 'mob-cossack-shift',
    'dynamic cossack squat lateral hip adductor mobility',
    'Agachamento Cossaco Dinâmico (Mobilidade de Quadril e Adutores)',
    'Sentadilla Cosaca Dinámica de Movilidad',
    'upper legs', 'adductors', '["glutes","quads","hamstrings"]'::jsonb, 'body weight',
    '["Afaste bem os pés com pontas levemente voltadas para fora e tronco ereto.","Transfira o peso para um lado dobrando o joelho enquanto a outra perna fica estendida com o pé apontando para cima.","Desça apenas até onde o calcanhar permaneça firme no chão; segure 2 segundos e troque de lado.","Faça 6 a 8 repetições lentas para cada lado."]'::jsonb,
    '["Take a wide stance with toes angled slightly out.","Shift weight onto one bent leg while keeping the opposite leg straight and heel planted.","Pause 2 seconds at comfortable depth and glide to the other side for 6–8 reps per side."]'::jsonb,
    '["Con pies separados, desplaza el peso de un lado al otro manteniendo la pierna contraria extendida."]'::jsonb,
    'Mobilidade ativa no plano frontal para adutores, quadril e tornozelos, muito utilizada na preparação de futebol, futsal, tênis, basquete e lutas.',
    'Active frontal-plane mobility for adductors, hips, and ankles widely used in soccer, futsal, tennis, basketball, and combat sports.',
    'Movilidad activa de aductores y cadera en plano frontal.',
    'Aumentar amplitude lateral, prevenir estiramentos na virilha/adutores e melhorar cortes e trocas de direção.',
    'Build lateral mobility, reduce groin strain risk, and improve cutting agility.',
    'Prevenir molestias de aductores y mejorar cambios de dirección.',
    NULL, NULL, NULL
),
(
    gen_random_uuid(), 'mob-frog-stretch',
    'frog stretch hip adductor groin mobility',
    'Mobilidade de Quadril e Virilha Posição do Sapo (Frog Stretch)',
    'Movilidad de Cadera Postura de Rana',
    'upper legs', 'adductors', '["glutes"]'::jsonb, 'body weight',
    '["Apoie os joelhos bem afastados sobre um colchonete com tornozelos alinhados atrás dos joelhos e antebraços no chão.","Mantenha a coluna neutra e empurre o quadril suavemente para trás até sentir alongamento confortável na parte interna da coxa.","Oscile devagar para frente e para trás ou segure 30 a 45 segundos respirando fundo."]'::jsonb,
    '["Set knees wide on a mat with shins parallel and forearms resting on the floor.","Keep a neutral spine and rock hips gently back into a comfortable groin stretch.","Rock slowly or hold 30–45 seconds with slow breathing."]'::jsonb,
    '["Con rodillas abiertas en colchoneta, balancea la cadera suavemente atrás durante 30–45 segundos."]'::jsonb,
    'Mobilidade profunda de abdução e rotação de quadril para soltar adutores tensos de futebol, futsal, futevôlei e jiu-jitsu.',
    'Deep hip abduction mobility drill to open tight adductors for soccer, futsal, footvolley, and jiu-jitsu.',
    'Movilidad profunda de cadera e ingle.',
    'Soltar a região interna da coxa e aumentar o conforto em agachamentos, chutes altos e guarda de luta.',
    'Release inner-thigh stiffness and improve comfort in squats, high kicks, and grappling guards.',
    'Soltar aductores y ganar amplitud de cadera.',
    NULL, NULL, NULL
),
(
    gen_random_uuid(), 'mob-pigeon-glute',
    'pigeon pose glute piriformis hip mobility',
    'Mobilidade de Glúteo e Piriforme (Posição do Pombo)',
    'Movilidad de Glúteo y Piriforme (Paloma)',
    'upper legs', 'glutes', '["hamstrings","spine"]'::jsonb, 'body weight',
    '["A partir de quatro apoios, leve um joelho à frente próximo à mão do mesmo lado e estenda a perna de trás.","Ajuste o ângulo da canela para ficar confortável no joelho (nunca force dor no joelho).","Desça o tronco suavemente sobre a perna da frente e respire fundo por 30 a 45 segundos cada lado."]'::jsonb,
    '["Bring one shin forward in front of your hips while extending the back leg straight.","Keep the front knee completely pain-free and fold gently forward for 30–45 seconds per side."]'::jsonb,
    '["Lleva una pierna flexionada adelante y estira la trasera sosteniendo 30–45 segundos por lado."]'::jsonb,
    'Alongamento e mobilidade de rotadores externos do quadril (glúteo e piriforme) para descomprimir quadril e lombar.',
    'External hip rotator mobility targeting glutes and piriformis to decompress hips and lower back.',
    'Movilidad de glúteo y piriforme para aliviar tensión lumbar.',
    'Aliviar tensão profunda no quadril, melhorar conforto lombar e recuperar pernas após corridas e treinos pesados.',
    'Ease deep hip tension, decompress the lower back, and aid leg recovery after running or lifting.',
    'Aliviar tensión profunda de cadera y lumbar.',
    NULL, NULL, NULL
),
(
    gen_random_uuid(), 'mob-couch-hip-flexor',
    'half kneeling hip flexor couch stretch mobility',
    'Mobilidade de Flexores de Quadril Semi-Ajoelhado (Psoas)',
    'Movilidad de Flexores de Cadera (Psoas)',
    'upper legs', 'quads', '["glutes","abs"]'::jsonb, 'body weight',
    '["Apoie um joelho no colchonete (ou com o peito do pé atrás apoiado em um banco) e o outro pé firme à frente.","Contraia o glúteo da perna de trás e encaixe o quadril sem arquear a lombar.","Avance levemente o quadril à frente sentindo abrir a parte frontal da coxa e segure 30 segundos por lado."]'::jsonb,
    '["Kneel on one knee with the front foot planted flat (optional back foot elevated on a bench).","Squeeze the rear glute and tuck the pelvis slightly without arching the lower back.","Glide forward gently and hold 30 seconds per side."]'::jsonb,
    '["Con una rodilla en el suelo, contrae el glúteo trasero y adelanta suavemente la cadera 30 segundos."]'::jsonb,
    'Mobilidade essencial de psoas e reto femoral para quem passa muito tempo sentado, pedala ou corre com frequência.',
    'Essential hip flexor and rectus femoris mobility for desk workers, cyclists, and runners.',
    'Movilidad esencial de flexores de cadera para corredores y ciclistas.',
    'Restaurar extensão completa do quadril, liberar passada na corrida, melhorar postura no ciclismo e ativar melhor os glúteos.',
    'Restore full hip extension, lengthen running stride, offset cycling posture, and improve glute recruitment.',
    'Restaurar extensión de cadera y mejorar zancada y postura.',
    NULL, NULL, NULL
),
(
    gen_random_uuid(), 'mob-deep-squat-pry',
    'deep squat pry hip and ankle mobility hold',
    'Mobilidade de Agachamento Profundo com Abertura de Joelhos',
    'Movilidad de Sentadilla Profunda',
    'upper legs', 'quads', '["glutes","adductors","calves"]'::jsonb, 'body weight',
    '["Desça em um agachamento confortável (pode segurar em um espaldar ou rack para equilibrar).","Encaixe os cotovelos por dentro dos joelhos e empurre suavemente os joelhos para fora mantendo o peito alto.","Balance levemente de um tornozelo para o outro por 30 a 45 segundos respirando calmo."]'::jsonb,
    '["Drop into a comfortable deep squat holding a rack if needed for balance.","Press elbows gently inside the knees while lifting the chest and shifting weight side to side.","Hold 30–45 seconds with calm breathing."]'::jsonb,
    '["Baja a una sentadilla profunda cómoda y abre suavemente las rodillas con los codos 30–45 segundos."]'::jsonb,
    'Mobilidade integrada de tornozelos, joelhos, quadris e coluna torácica na posição de base do agachamento.',
    'Integrated ankle, hip, and thoracic mobility drill in the bottom squat position.',
    'Movilidad integral de tobillos, cadera y torso en sentadilla.',
    'Preparar imediatamente as articulações para treinos de perna, saltos e esportes que exigem base baixa.',
    'Rapidly prime lower-body joints before leg workouts, jumping, and athletic stance sports.',
    'Preparar articulaciones inferiores antes de entrenar piernas.',
    NULL, NULL, NULL
),
(
    gen_random_uuid(), 'mob-hamstring-floss',
    'dynamic leg swings hamstring hip mobility',
    'Mobilidade Dinâmica de Posterior e Quadril (Pêndulo de Perna)',
    'Balanceo Dinámico de Pierna (Movilidad Posterior)',
    'upper legs', 'hamstrings', '["glutes","adductors"]'::jsonb, 'body weight',
    '["Apoie uma mão na parede ou rack para manter o tronco estável.","Balance a perna livre para frente e para trás em arco controlado, aumentando gradualmente a altura sem arredondar a lombar.","Faça 12 balanços frontais e 12 laterais por perna antes de correr, chutar ou fazer terra/stiff."]'::jsonb,
    '["Hold a wall or rack for balance and swing one leg forward and back in a smooth controlled arc.","Keep the torso steady and gradually build range for 12 front-back and 12 side-to-side swings per leg."]'::jsonb,
    '["Apoyado en una pared, balancea la pierna adelante-atrás y lateralmente con control."]'::jsonb,
    'Aquecimento dinâmico balístico controlado que eleva a temperatura muscular e prepara posteriores e adutores para sprints e chutes.',
    'Controlled dynamic warm-up that raises muscle temperature and preps hamstrings and adductors for sprints and kicks.',
    'Calentamiento dinámico de isquiotibiales y cadera para carrera y fútbol.',
    'Reduzir risco de estiramento posterior em arrancadas, futebol, futsal, corrida e treinos de posteriores.',
    'Reduce hamstring strain risk before sprints, soccer, futsal, running, and hinge days.',
    'Reducir riesgo de tirón de isquiotibiales en sprints y fútbol.',
    NULL, NULL, NULL
),
(
    gen_random_uuid(), 'mob-wrist-prep',
    'quadruped wrist circles and flexor extension mobility',
    'Mobilidade e Preparação de Punhos em Quatro Apoios',
    'Movilidad y Preparación de Muñecas',
    'lower arms', 'forearms', '["biceps"]'::jsonb, 'body weight',
    '["Apoie as palmas das mãos no chão em quatro apoios com dedos bem abertos.","Faça círculos suaves com os ombros sobre as mãos (5 para cada lado) mantendo as palmas coladas.","Depois gire os dedos levemente para fora e para trás balançando suavemente para alongar antebraços sem dor."]'::jsonb,
    '["Place palms flat on the floor in tabletop with fingers spread wide.","Trace gentle shoulder circles over the wrists, then angle fingers outward/back gently within comfort."]'::jsonb,
    '["En cuatro apoyos con dedos abiertos, realiza círculos suaves sobre las muñecas."]'::jsonb,
    'Preparação articular de punhos e antebraços para flexões, calistenia, barras, tênis, beach tennis, vôlei e lutas.',
    'Wrist and forearm joint prep for push-ups, barbells, tennis, volleyball, and grappling.',
    'Preparación articular de muñecas y antebrazos.',
    'Lubrificar punhos, aliviar desconforto em apoios no solo e reduzir sobrecarga em cotovelos e antebraços.',
    'Lubricate wrists, ease floor-support discomfort, and reduce forearm/elbow overload.',
    'Proteger muñecas y reducir sobrecarga en antebrazos.',
    NULL, NULL, NULL
),
(
    gen_random_uuid(), 'mob-dead-bug-core',
    'dead bug anti-extension core stability activation',
    'Dead Bug (Estabilização Profunda de Core e Lombar)',
    'Dead Bug (Estabilidad Profunda de Core)',
    'waist', 'abs', '["quads","spine"]'::jsonb, 'body weight',
    '["Deite-se de costas com braços apontando para o teto e joelhos dobrados a 90° acima do quadril.","Pressione suavemente a lombar contra o colchonete ativando o abdômen profundo.","Estenda lentamente braço direito e perna esquerda próximos ao chão expirando, sem deixar a lombar descolar.","Volte ao centro e alterne os lados por 8 a 10 repetições lentas cada lado."]'::jsonb,
    '["Lie supine with arms toward the ceiling and knees bent at 90 degrees over hips.","Press your lower back gently into the floor and extend opposite arm and leg slowly while exhaling.","Return to center and alternate for 8–10 slow reps per side."]'::jsonb,
    '["Acostado boca arriba, extiende brazo y pierna contrarios lentamente manteniendo la lumbar pegada al suelo."]'::jsonb,
    'Exercício padrão-ouro da biomecânica (Stuart McGill) para ativação do core anti-extensão antes de qualquer treino ou esporte.',
    'Gold-standard anti-extension core activation drill for spinal stability before lifting or sports.',
    'Ejercicio de referencia para estabilidad lumbar y core profundo.',
    'Blindar a coluna lombar, melhorar transferência de força entre pernas e tronco e ativar o abdômen sem impacto.',
    'Brace the lumbar spine, improve force transfer between lower and upper body, and activate deep abs safely.',
    'Proteger la columna lumbar y activar el core profundo.',
    NULL, NULL, NULL
),
(
    gen_random_uuid(), 'mob-bird-dog',
    'bird dog lumbar stability glute core activation',
    'Perdigueiro / Bird-Dog (Estabilidade Lombar e Glúteo)',
    'Bird-Dog (Estabilidad Lumbar y Glúteo)',
    'back', 'spine', '["glutes","abs","upper back"]'::jsonb, 'body weight',
    '["Fique em quatro apoios com coluna neutra e abdômen firme.","Estenda simultaneamente o braço direito à frente e a perna esquerda para trás sem girar o quadril.","Segure 2 segundos contraindo o glúteo e mantendo o tronco alinhado; volte com controle e troque o lado."]'::jsonb,
    '["Start in tabletop with neutral spine and braced abs.","Extend opposite arm and leg straight out without letting hips twist or sag.","Pause 2 seconds squeezing the glute and alternate sides cleanly."]'::jsonb,
    '["En cuatro apoyos, extiende brazo y pierna contrarios sin rotar la cadera y sostén 2 segundos."]'::jsonb,
    'Um dos Big 3 de Stuart McGill para controle motor lombar, ativação de glúteos e estabilidade antirrotacional.',
    'One of Stuart McGill Big 3 drills for lumbar motor control, glute activation, and anti-rotation stability.',
    'Control motor lumbar, glúteo y estabilidad antirrotación.',
    'Fortalecer estabilizadores da coluna e glúteos, prevenindo lombalgia em musculação, corrida, ciclismo e esportes de contato.',
    'Strengthen spinal stabilizers and glutes to prevent low back pain across lifting, running, and sports.',
    'Prevenir dolor lumbar y mejorar estabilidad del tronco.',
    NULL, NULL, NULL
),
(
    gen_random_uuid(), 'mob-ankle-tibialis',
    'wall tibialis raise shin splint ankle protection',
    'Elevação de Tibial na Parede (Proteção de Canelite e Tornozelo)',
    'Elevación de Tibial en Pared',
    'lower legs', 'calves', '["quads"]'::jsonb, 'body weight',
    '["Encoste as costas e o quadril em uma parede e dê um passo à frente mantendo as pernas estendidas.","Puxe as pontas dos pés o máximo possível em direção às canelas sentindo a frente da canela trabalhar.","Segure 1 segundo no topo e desça devagar até quase tocar o chão; faça 15 a 20 repetições."]'::jsonb,
    '["Lean your back against a wall with feet stepped forward and knees straight.","Pull toes up toward shins as high as possible, pause 1 second, and lower slowly.","Perform 15–20 controlled reps."]'::jsonb,
    '["Apoya la espalda en la pared con pies adelante y eleva las puntas de los pies hacia las tibias."]'::jsonb,
    'Fortalecimento direto do tibial anterior — o principal amortecedor de impacto na aterrissagem, corrida, futsal, basquete e vôlei.',
    'Direct anterior tibialis strengthening — the first shock absorber during running, jumping, futsal, basketball, and volleyball.',
    'Fortalecimiento directo del tibial anterior contra periostitis.',
    'Prevenir canelite, estabilizar tornozelos em freadas rápidas e proteger joelhos em aterrissagens repetidas.',
    'Prevent shin splints, stabilize ankles during rapid stops, and protect knees on repeated landings.',
    'Prevenir periostitis tibial y estabilizar tobillos.',
    NULL, NULL, NULL
),
(
    gen_random_uuid(), 'mob-copenhagen-adductor',
    'copenhagen adductor plank groin injury prevention',
    'Prancha Copenhagen (Proteção de Adutores e Pubalgia)',
    'Plancha Copenhague (Aductores)',
    'upper legs', 'adductors', '["abs","glutes"]'::jsonb, 'body weight',
    '["Deite-se de lado próximo a um banco baixo apoiando o antebraço no chão.","Apoie o joelho ou o tornozelo da perna de cima sobre o banco (joelho apoiado é a versão mais fácil).","Eleve o quadril mantendo o corpo alinhado e a perna de baixo suspensa; segure 15 a 30 segundos por lado."]'::jsonb,
    '["Lie on your side propped on your forearm next to a low bench.","Place top knee (easier) or top ankle (harder) on the bench and lift hips into a straight side plank.","Hold 15–30 seconds per side with steady breathing."]'::jsonb,
    '["En plancha lateral, apoya la rodilla o tobillo superior en un banco y eleva la cadera 15–30 segundos."]'::jsonb,
    'Exercício padrão FIFA 11+ comprovado cientificamente para reduzir em até 41% lesões de virilha e adutores em esportes de corte e chute.',
    'Evidence-backed FIFA 11+ drill proven to cut groin and adductor injury rates in cutting and kicking sports.',
    'Ejercicio FIFA 11+ comprobado para prevenir lesiones de aductores y pubalgia.',
    'Blindar adutores e virilha para chutes fortes, mudanças bruscas de direção no futebol, futsal, tênis, handebol e basquete.',
    'Bulletproof adductors and groin for powerful kicks and rapid changes of direction.',
    'Fortalecer aductores para cambios de dirección y pateo.',
    NULL, NULL, NULL
)
ON CONFLICT (external_id) DO NOTHING;
