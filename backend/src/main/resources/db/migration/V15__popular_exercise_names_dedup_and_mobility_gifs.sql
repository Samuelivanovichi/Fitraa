-- V15: Nomes populares em PT-BR, deduplicação segura de variações repetidas (v.2 / back pov / side pov)
-- e associação de GIFs reais verificados (HTTP 200) para todas as 18 mobilidades do catálogo.

-- 1. Mobilidades reais com nomes curtos e GIFs verificados
UPDATE exercises SET name_pt = 'Mobilidade de Tornozelo na Parede', source_media_url = 'https://static.exercisedb.dev/media/m0tCHqc.gif', media_content_type = 'image/gif', updated_at = NOW() WHERE external_id = 'mob-ankle-wall';
UPDATE exercises SET name_pt = 'Mobilidade de Quadril 90/90', source_media_url = 'https://static.exercisedb.dev/media/bWlZvXh.gif', media_content_type = 'image/gif', updated_at = NOW() WHERE external_id = 'mob-hip-9090';
UPDATE exercises SET name_pt = 'Mobilidade Global (Maior Alongamento)', source_media_url = 'https://static.exercisedb.dev/media/DFGXwZr.gif', media_content_type = 'image/gif', updated_at = NOW() WHERE external_id = 'mob-worlds-greatest';
UPDATE exercises SET name_pt = 'Abertura Torácica Deitado (Open Book)', source_media_url = 'https://static.exercisedb.dev/media/2jl9K55.gif', media_content_type = 'image/gif', updated_at = NOW() WHERE external_id = 'mob-thoracic-open-book';
UPDATE exercises SET name_pt = 'Mobilidade de Coluna (Gato e Camelo)', source_media_url = 'https://static.exercisedb.dev/media/JbC2iaV.gif', media_content_type = 'image/gif', updated_at = NOW() WHERE external_id = 'mob-cat-cow';
UPDATE exercises SET name_pt = 'Passada de Ombro (Mobilidade)', source_media_url = 'https://static.exercisedb.dev/media/3uj0Ozg.gif', media_content_type = 'image/gif', updated_at = NOW() WHERE external_id = 'mob-shoulder-dislocates';
UPDATE exercises SET name_pt = 'Wall Slide na Parede (Escápula)', source_media_url = 'https://static.exercisedb.dev/media/jV65tKx.gif', media_content_type = 'image/gif', updated_at = NOW() WHERE external_id = 'mob-scapular-wall-slide';
UPDATE exercises SET name_pt = 'Agachamento Cossaco (Mobilidade)', source_media_url = 'https://static.exercisedb.dev/media/GWoKnIm.gif', media_content_type = 'image/gif', updated_at = NOW() WHERE external_id = 'mob-cossack-shift';
UPDATE exercises SET name_pt = 'Alongamento do Sapo (Quadril)', source_media_url = 'https://static.exercisedb.dev/media/2Dk4xQV.gif', media_content_type = 'image/gif', updated_at = NOW() WHERE external_id = 'mob-frog-stretch';
UPDATE exercises SET name_pt = 'Posição do Pombo (Glúteo e Quadril)', source_media_url = 'https://static.exercisedb.dev/media/QY39eBr.gif', media_content_type = 'image/gif', updated_at = NOW() WHERE external_id = 'mob-pigeon-glute';
UPDATE exercises SET name_pt = 'Alongamento de Psoas (Quadril)', source_media_url = 'https://static.exercisedb.dev/media/tFGKm99.gif', media_content_type = 'image/gif', updated_at = NOW() WHERE external_id = 'mob-couch-hip-flexor';
UPDATE exercises SET name_pt = 'Mobilidade no Agachamento Profundo', source_media_url = 'https://static.exercisedb.dev/media/QChZi3x.gif', media_content_type = 'image/gif', updated_at = NOW() WHERE external_id = 'mob-deep-squat-pry';
UPDATE exercises SET name_pt = 'Pêndulo de Perna (Posterior e Quadril)', source_media_url = 'https://static.exercisedb.dev/media/sU5BrfP.gif', media_content_type = 'image/gif', updated_at = NOW() WHERE external_id = 'mob-hamstring-floss';
UPDATE exercises SET name_pt = 'Mobilidade de Punhos (4 Apoios)', source_media_url = 'https://static.exercisedb.dev/media/2zNKRUB.gif', media_content_type = 'image/gif', updated_at = NOW() WHERE external_id = 'mob-wrist-prep';
UPDATE exercises SET name_pt = 'Dead Bug (Estabilidade de Core)', source_media_url = 'https://static.exercisedb.dev/media/iny3m5y.gif', media_content_type = 'image/gif', updated_at = NOW() WHERE external_id = 'mob-dead-bug-core';
UPDATE exercises SET name_pt = 'Perdigueiro / Bird-Dog (Lombar)', source_media_url = 'https://static.exercisedb.dev/media/NKJ8o6x.gif', media_content_type = 'image/gif', updated_at = NOW() WHERE external_id = 'mob-bird-dog';
UPDATE exercises SET name_pt = 'Elevação de Tibial na Parede', source_media_url = 'https://static.exercisedb.dev/media/DEEqoI2.gif', media_content_type = 'image/gif', updated_at = NOW() WHERE external_id = 'mob-ankle-tibialis';
UPDATE exercises SET name_pt = 'Prancha Copenhagen (Adutores)', source_media_url = 'https://static.exercisedb.dev/media/VO2qeJg.gif', media_content_type = 'image/gif', updated_at = NOW() WHERE external_id = 'mob-copenhagen-adductor';

-- 2. Deduplicação segura de variações repetidas (v.2 / v.3 / back pov / side pov / duplicatas)
DO $$
DECLARE
    canonical_id UUID;
    dup_id UUID;
BEGIN
    SELECT id INTO canonical_id FROM exercises WHERE external_id = 'DOoWcnA' LIMIT 1;
    SELECT id INTO dup_id FROM exercises WHERE external_id = 'T0yTjgW' LIMIT 1;
    IF canonical_id IS NOT NULL AND dup_id IS NOT NULL AND canonical_id <> dup_id THEN
        UPDATE workout_items SET exercise_id = canonical_id WHERE exercise_id = dup_id;
        UPDATE workout_set_logs SET exercise_id = canonical_id WHERE exercise_id = dup_id;
        DELETE FROM exercises WHERE id = dup_id;
    END IF;
    SELECT id INTO canonical_id FROM exercises WHERE external_id = '84RyJf8' LIMIT 1;
    SELECT id INTO dup_id FROM exercises WHERE external_id = '1TkiAFK' LIMIT 1;
    IF canonical_id IS NOT NULL AND dup_id IS NOT NULL AND canonical_id <> dup_id THEN
        UPDATE workout_items SET exercise_id = canonical_id WHERE exercise_id = dup_id;
        UPDATE workout_set_logs SET exercise_id = canonical_id WHERE exercise_id = dup_id;
        DELETE FROM exercises WHERE id = dup_id;
    END IF;
    SELECT id INTO canonical_id FROM exercises WHERE external_id = 'qXTaZnJ' LIMIT 1;
    SELECT id INTO dup_id FROM exercises WHERE external_id = 'DhMl549' LIMIT 1;
    IF canonical_id IS NOT NULL AND dup_id IS NOT NULL AND canonical_id <> dup_id THEN
        UPDATE workout_items SET exercise_id = canonical_id WHERE exercise_id = dup_id;
        UPDATE workout_set_logs SET exercise_id = canonical_id WHERE exercise_id = dup_id;
        DELETE FROM exercises WHERE id = dup_id;
    END IF;
    SELECT id INTO canonical_id FROM exercises WHERE external_id = 'qXTaZnJ' LIMIT 1;
    SELECT id INTO dup_id FROM exercises WHERE external_id = 'iYzB0Cz' LIMIT 1;
    IF canonical_id IS NOT NULL AND dup_id IS NOT NULL AND canonical_id <> dup_id THEN
        UPDATE workout_items SET exercise_id = canonical_id WHERE exercise_id = dup_id;
        UPDATE workout_set_logs SET exercise_id = canonical_id WHERE exercise_id = dup_id;
        DELETE FROM exercises WHERE id = dup_id;
    END IF;
    SELECT id INTO canonical_id FROM exercises WHERE external_id = '82LxxkW' LIMIT 1;
    SELECT id INTO dup_id FROM exercises WHERE external_id = '6kSxYnw' LIMIT 1;
    IF canonical_id IS NOT NULL AND dup_id IS NOT NULL AND canonical_id <> dup_id THEN
        UPDATE workout_items SET exercise_id = canonical_id WHERE exercise_id = dup_id;
        UPDATE workout_set_logs SET exercise_id = canonical_id WHERE exercise_id = dup_id;
        DELETE FROM exercises WHERE id = dup_id;
    END IF;
    SELECT id INTO canonical_id FROM exercises WHERE external_id = 'b6hQYMb' LIMIT 1;
    SELECT id INTO dup_id FROM exercises WHERE external_id = 'ye84CTU' LIMIT 1;
    IF canonical_id IS NOT NULL AND dup_id IS NOT NULL AND canonical_id <> dup_id THEN
        UPDATE workout_items SET exercise_id = canonical_id WHERE exercise_id = dup_id;
        UPDATE workout_set_logs SET exercise_id = canonical_id WHERE exercise_id = dup_id;
        DELETE FROM exercises WHERE id = dup_id;
    END IF;
    SELECT id INTO canonical_id FROM exercises WHERE external_id = 'ecpY0rH' LIMIT 1;
    SELECT id INTO dup_id FROM exercises WHERE external_id = 'ky8FLU8' LIMIT 1;
    IF canonical_id IS NOT NULL AND dup_id IS NOT NULL AND canonical_id <> dup_id THEN
        UPDATE workout_items SET exercise_id = canonical_id WHERE exercise_id = dup_id;
        UPDATE workout_set_logs SET exercise_id = canonical_id WHERE exercise_id = dup_id;
        DELETE FROM exercises WHERE id = dup_id;
    END IF;
    SELECT id INTO canonical_id FROM exercises WHERE external_id = 'ipvgBnC' LIMIT 1;
    SELECT id INTO dup_id FROM exercises WHERE external_id = 'ktsFQAZ' LIMIT 1;
    IF canonical_id IS NOT NULL AND dup_id IS NOT NULL AND canonical_id <> dup_id THEN
        UPDATE workout_items SET exercise_id = canonical_id WHERE exercise_id = dup_id;
        UPDATE workout_set_logs SET exercise_id = canonical_id WHERE exercise_id = dup_id;
        DELETE FROM exercises WHERE id = dup_id;
    END IF;
    SELECT id INTO canonical_id FROM exercises WHERE external_id = 'Wgaz7pm' LIMIT 1;
    SELECT id INTO dup_id FROM exercises WHERE external_id = 'eXFXCY0' LIMIT 1;
    IF canonical_id IS NOT NULL AND dup_id IS NOT NULL AND canonical_id <> dup_id THEN
        UPDATE workout_items SET exercise_id = canonical_id WHERE exercise_id = dup_id;
        UPDATE workout_set_logs SET exercise_id = canonical_id WHERE exercise_id = dup_id;
        DELETE FROM exercises WHERE id = dup_id;
    END IF;
    SELECT id INTO canonical_id FROM exercises WHERE external_id = 'hxyTtWj' LIMIT 1;
    SELECT id INTO dup_id FROM exercises WHERE external_id = 'hrrS0Ed' LIMIT 1;
    IF canonical_id IS NOT NULL AND dup_id IS NOT NULL AND canonical_id <> dup_id THEN
        UPDATE workout_items SET exercise_id = canonical_id WHERE exercise_id = dup_id;
        UPDATE workout_set_logs SET exercise_id = canonical_id WHERE exercise_id = dup_id;
        DELETE FROM exercises WHERE id = dup_id;
    END IF;
    SELECT id INTO canonical_id FROM exercises WHERE external_id = '67n3r98' LIMIT 1;
    SELECT id INTO dup_id FROM exercises WHERE external_id = 'vqsbmL0' LIMIT 1;
    IF canonical_id IS NOT NULL AND dup_id IS NOT NULL AND canonical_id <> dup_id THEN
        UPDATE workout_items SET exercise_id = canonical_id WHERE exercise_id = dup_id;
        UPDATE workout_set_logs SET exercise_id = canonical_id WHERE exercise_id = dup_id;
        DELETE FROM exercises WHERE id = dup_id;
    END IF;
    SELECT id INTO canonical_id FROM exercises WHERE external_id = '67n3r98' LIMIT 1;
    SELECT id INTO dup_id FROM exercises WHERE external_id = 'dNFYIU1' LIMIT 1;
    IF canonical_id IS NOT NULL AND dup_id IS NOT NULL AND canonical_id <> dup_id THEN
        UPDATE workout_items SET exercise_id = canonical_id WHERE exercise_id = dup_id;
        UPDATE workout_set_logs SET exercise_id = canonical_id WHERE exercise_id = dup_id;
        DELETE FROM exercises WHERE id = dup_id;
    END IF;
    SELECT id INTO canonical_id FROM exercises WHERE external_id = 'f91FwXG' LIMIT 1;
    SELECT id INTO dup_id FROM exercises WHERE external_id = 'cbuFJrn' LIMIT 1;
    IF canonical_id IS NOT NULL AND dup_id IS NOT NULL AND canonical_id <> dup_id THEN
        UPDATE workout_items SET exercise_id = canonical_id WHERE exercise_id = dup_id;
        UPDATE workout_set_logs SET exercise_id = canonical_id WHERE exercise_id = dup_id;
        DELETE FROM exercises WHERE id = dup_id;
    END IF;
    SELECT id INTO canonical_id FROM exercises WHERE external_id = '10Z2DXU' LIMIT 1;
    SELECT id INTO dup_id FROM exercises WHERE external_id = 'yn2lLSI' LIMIT 1;
    IF canonical_id IS NOT NULL AND dup_id IS NOT NULL AND canonical_id <> dup_id THEN
        UPDATE workout_items SET exercise_id = canonical_id WHERE exercise_id = dup_id;
        UPDATE workout_set_logs SET exercise_id = canonical_id WHERE exercise_id = dup_id;
        DELETE FROM exercises WHERE id = dup_id;
    END IF;
    SELECT id INTO canonical_id FROM exercises WHERE external_id = '10Z2DXU' LIMIT 1;
    SELECT id INTO dup_id FROM exercises WHERE external_id = '2Qh2J1e' LIMIT 1;
    IF canonical_id IS NOT NULL AND dup_id IS NOT NULL AND canonical_id <> dup_id THEN
        UPDATE workout_items SET exercise_id = canonical_id WHERE exercise_id = dup_id;
        UPDATE workout_set_logs SET exercise_id = canonical_id WHERE exercise_id = dup_id;
        DELETE FROM exercises WHERE id = dup_id;
    END IF;
    SELECT id INTO canonical_id FROM exercises WHERE external_id = 'zGSIWQi' LIMIT 1;
    SELECT id INTO dup_id FROM exercises WHERE external_id = 'K3dIO25' LIMIT 1;
    IF canonical_id IS NOT NULL AND dup_id IS NOT NULL AND canonical_id <> dup_id THEN
        UPDATE workout_items SET exercise_id = canonical_id WHERE exercise_id = dup_id;
        UPDATE workout_set_logs SET exercise_id = canonical_id WHERE exercise_id = dup_id;
        DELETE FROM exercises WHERE id = dup_id;
    END IF;
    SELECT id INTO canonical_id FROM exercises WHERE external_id = 'jHAnWmT' LIMIT 1;
    SELECT id INTO dup_id FROM exercises WHERE external_id = 'o17Jfkt' LIMIT 1;
    IF canonical_id IS NOT NULL AND dup_id IS NOT NULL AND canonical_id <> dup_id THEN
        UPDATE workout_items SET exercise_id = canonical_id WHERE exercise_id = dup_id;
        UPDATE workout_set_logs SET exercise_id = canonical_id WHERE exercise_id = dup_id;
        DELETE FROM exercises WHERE id = dup_id;
    END IF;
    SELECT id INTO canonical_id FROM exercises WHERE external_id = 'cwsAI4G' LIMIT 1;
    SELECT id INTO dup_id FROM exercises WHERE external_id = 'bRlbdjK' LIMIT 1;
    IF canonical_id IS NOT NULL AND dup_id IS NOT NULL AND canonical_id <> dup_id THEN
        UPDATE workout_items SET exercise_id = canonical_id WHERE exercise_id = dup_id;
        UPDATE workout_set_logs SET exercise_id = canonical_id WHERE exercise_id = dup_id;
        DELETE FROM exercises WHERE id = dup_id;
    END IF;
    SELECT id INTO canonical_id FROM exercises WHERE external_id = 'fUBheHs' LIMIT 1;
    SELECT id INTO dup_id FROM exercises WHERE external_id = 'hvV79Si' LIMIT 1;
    IF canonical_id IS NOT NULL AND dup_id IS NOT NULL AND canonical_id <> dup_id THEN
        UPDATE workout_items SET exercise_id = canonical_id WHERE exercise_id = dup_id;
        UPDATE workout_set_logs SET exercise_id = canonical_id WHERE exercise_id = dup_id;
        DELETE FROM exercises WHERE id = dup_id;
    END IF;
    SELECT id INTO canonical_id FROM exercises WHERE external_id = 'Y4BRNQF' LIMIT 1;
    SELECT id INTO dup_id FROM exercises WHERE external_id = 'tgryw5Y' LIMIT 1;
    IF canonical_id IS NOT NULL AND dup_id IS NOT NULL AND canonical_id <> dup_id THEN
        UPDATE workout_items SET exercise_id = canonical_id WHERE exercise_id = dup_id;
        UPDATE workout_set_logs SET exercise_id = canonical_id WHERE exercise_id = dup_id;
        DELETE FROM exercises WHERE id = dup_id;
    END IF;
    SELECT id INTO canonical_id FROM exercises WHERE external_id = 'C0eCeEt' LIMIT 1;
    SELECT id INTO dup_id FROM exercises WHERE external_id = 'yT9tk17' LIMIT 1;
    IF canonical_id IS NOT NULL AND dup_id IS NOT NULL AND canonical_id <> dup_id THEN
        UPDATE workout_items SET exercise_id = canonical_id WHERE exercise_id = dup_id;
        UPDATE workout_set_logs SET exercise_id = canonical_id WHERE exercise_id = dup_id;
        DELETE FROM exercises WHERE id = dup_id;
    END IF;
    SELECT id INTO canonical_id FROM exercises WHERE external_id = 'UDlhcO8' LIMIT 1;
    SELECT id INTO dup_id FROM exercises WHERE external_id = '83HoW9X' LIMIT 1;
    IF canonical_id IS NOT NULL AND dup_id IS NOT NULL AND canonical_id <> dup_id THEN
        UPDATE workout_items SET exercise_id = canonical_id WHERE exercise_id = dup_id;
        UPDATE workout_set_logs SET exercise_id = canonical_id WHERE exercise_id = dup_id;
        DELETE FROM exercises WHERE id = dup_id;
    END IF;
    SELECT id INTO canonical_id FROM exercises WHERE external_id = 'UDlhcO8' LIMIT 1;
    SELECT id INTO dup_id FROM exercises WHERE external_id = 'fI18Rbc' LIMIT 1;
    IF canonical_id IS NOT NULL AND dup_id IS NOT NULL AND canonical_id <> dup_id THEN
        UPDATE workout_items SET exercise_id = canonical_id WHERE exercise_id = dup_id;
        UPDATE workout_set_logs SET exercise_id = canonical_id WHERE exercise_id = dup_id;
        DELETE FROM exercises WHERE id = dup_id;
    END IF;
    SELECT id INTO canonical_id FROM exercises WHERE external_id = 'QfAKy1G' LIMIT 1;
    SELECT id INTO dup_id FROM exercises WHERE external_id = 'BqgCRif' LIMIT 1;
    IF canonical_id IS NOT NULL AND dup_id IS NOT NULL AND canonical_id <> dup_id THEN
        UPDATE workout_items SET exercise_id = canonical_id WHERE exercise_id = dup_id;
        UPDATE workout_set_logs SET exercise_id = canonical_id WHERE exercise_id = dup_id;
        DELETE FROM exercises WHERE id = dup_id;
    END IF;
    SELECT id INTO canonical_id FROM exercises WHERE external_id = 'bZGHsAZ' LIMIT 1;
    SELECT id INTO dup_id FROM exercises WHERE external_id = 'uX3sUBz' LIMIT 1;
    IF canonical_id IS NOT NULL AND dup_id IS NOT NULL AND canonical_id <> dup_id THEN
        UPDATE workout_items SET exercise_id = canonical_id WHERE exercise_id = dup_id;
        UPDATE workout_set_logs SET exercise_id = canonical_id WHERE exercise_id = dup_id;
        DELETE FROM exercises WHERE id = dup_id;
    END IF;
    SELECT id INTO canonical_id FROM exercises WHERE external_id = 'ae9UoXQ' LIMIT 1;
    SELECT id INTO dup_id FROM exercises WHERE external_id = 'RaflbWD' LIMIT 1;
    IF canonical_id IS NOT NULL AND dup_id IS NOT NULL AND canonical_id <> dup_id THEN
        UPDATE workout_items SET exercise_id = canonical_id WHERE exercise_id = dup_id;
        UPDATE workout_set_logs SET exercise_id = canonical_id WHERE exercise_id = dup_id;
        DELETE FROM exercises WHERE id = dup_id;
    END IF;
    SELECT id INTO canonical_id FROM exercises WHERE external_id = 'W31mMjd' LIMIT 1;
    SELECT id INTO dup_id FROM exercises WHERE external_id = 'HUEqZ1y' LIMIT 1;
    IF canonical_id IS NOT NULL AND dup_id IS NOT NULL AND canonical_id <> dup_id THEN
        UPDATE workout_items SET exercise_id = canonical_id WHERE exercise_id = dup_id;
        UPDATE workout_set_logs SET exercise_id = canonical_id WHERE exercise_id = dup_id;
        DELETE FROM exercises WHERE id = dup_id;
    END IF;
    SELECT id INTO canonical_id FROM exercises WHERE external_id = 'LsZkfU6' LIMIT 1;
    SELECT id INTO dup_id FROM exercises WHERE external_id = 'qDnGfDb' LIMIT 1;
    IF canonical_id IS NOT NULL AND dup_id IS NOT NULL AND canonical_id <> dup_id THEN
        UPDATE workout_items SET exercise_id = canonical_id WHERE exercise_id = dup_id;
        UPDATE workout_set_logs SET exercise_id = canonical_id WHERE exercise_id = dup_id;
        DELETE FROM exercises WHERE id = dup_id;
    END IF;
    SELECT id INTO canonical_id FROM exercises WHERE external_id = '2kattbR' LIMIT 1;
    SELECT id INTO dup_id FROM exercises WHERE external_id = 'Ye5Qxb0' LIMIT 1;
    IF canonical_id IS NOT NULL AND dup_id IS NOT NULL AND canonical_id <> dup_id THEN
        UPDATE workout_items SET exercise_id = canonical_id WHERE exercise_id = dup_id;
        UPDATE workout_set_logs SET exercise_id = canonical_id WHERE exercise_id = dup_id;
        DELETE FROM exercises WHERE id = dup_id;
    END IF;
    SELECT id INTO canonical_id FROM exercises WHERE external_id = 'Qyk5J3p' LIMIT 1;
    SELECT id INTO dup_id FROM exercises WHERE external_id = 'HDYiZcY' LIMIT 1;
    IF canonical_id IS NOT NULL AND dup_id IS NOT NULL AND canonical_id <> dup_id THEN
        UPDATE workout_items SET exercise_id = canonical_id WHERE exercise_id = dup_id;
        UPDATE workout_set_logs SET exercise_id = canonical_id WHERE exercise_id = dup_id;
        DELETE FROM exercises WHERE id = dup_id;
    END IF;
    SELECT id INTO canonical_id FROM exercises WHERE external_id = 'ZgsNQ6d' LIMIT 1;
    SELECT id INTO dup_id FROM exercises WHERE external_id = 'TV87DNB' LIMIT 1;
    IF canonical_id IS NOT NULL AND dup_id IS NOT NULL AND canonical_id <> dup_id THEN
        UPDATE workout_items SET exercise_id = canonical_id WHERE exercise_id = dup_id;
        UPDATE workout_set_logs SET exercise_id = canonical_id WHERE exercise_id = dup_id;
        DELETE FROM exercises WHERE id = dup_id;
    END IF;
    SELECT id INTO canonical_id FROM exercises WHERE external_id = 'Xy4jlWA' LIMIT 1;
    SELECT id INTO dup_id FROM exercises WHERE external_id = 'eOrFCnx' LIMIT 1;
    IF canonical_id IS NOT NULL AND dup_id IS NOT NULL AND canonical_id <> dup_id THEN
        UPDATE workout_items SET exercise_id = canonical_id WHERE exercise_id = dup_id;
        UPDATE workout_set_logs SET exercise_id = canonical_id WHERE exercise_id = dup_id;
        DELETE FROM exercises WHERE id = dup_id;
    END IF;
    SELECT id INTO canonical_id FROM exercises WHERE external_id = '3eGE2JC' LIMIT 1;
    SELECT id INTO dup_id FROM exercises WHERE external_id = 'Rr7S3yg' LIMIT 1;
    IF canonical_id IS NOT NULL AND dup_id IS NOT NULL AND canonical_id <> dup_id THEN
        UPDATE workout_items SET exercise_id = canonical_id WHERE exercise_id = dup_id;
        UPDATE workout_set_logs SET exercise_id = canonical_id WHERE exercise_id = dup_id;
        DELETE FROM exercises WHERE id = dup_id;
    END IF;
    SELECT id INTO canonical_id FROM exercises WHERE external_id = 'kont8Ut' LIMIT 1;
    SELECT id INTO dup_id FROM exercises WHERE external_id = 'FQXdXzY' LIMIT 1;
    IF canonical_id IS NOT NULL AND dup_id IS NOT NULL AND canonical_id <> dup_id THEN
        UPDATE workout_items SET exercise_id = canonical_id WHERE exercise_id = dup_id;
        UPDATE workout_set_logs SET exercise_id = canonical_id WHERE exercise_id = dup_id;
        DELETE FROM exercises WHERE id = dup_id;
    END IF;
    SELECT id INTO canonical_id FROM exercises WHERE external_id = 'VaP75jl' LIMIT 1;
    SELECT id INTO dup_id FROM exercises WHERE external_id = '62Nw60O' LIMIT 1;
    IF canonical_id IS NOT NULL AND dup_id IS NOT NULL AND canonical_id <> dup_id THEN
        UPDATE workout_items SET exercise_id = canonical_id WHERE exercise_id = dup_id;
        UPDATE workout_set_logs SET exercise_id = canonical_id WHERE exercise_id = dup_id;
        DELETE FROM exercises WHERE id = dup_id;
    END IF;
    SELECT id INTO canonical_id FROM exercises WHERE external_id = 'LIlE5Tn' LIMIT 1;
    SELECT id INTO dup_id FROM exercises WHERE external_id = 'TDYiji6' LIMIT 1;
    IF canonical_id IS NOT NULL AND dup_id IS NOT NULL AND canonical_id <> dup_id THEN
        UPDATE workout_items SET exercise_id = canonical_id WHERE exercise_id = dup_id;
        UPDATE workout_set_logs SET exercise_id = canonical_id WHERE exercise_id = dup_id;
        DELETE FROM exercises WHERE id = dup_id;
    END IF;
    SELECT id INTO canonical_id FROM exercises WHERE external_id = 'ainizkb' LIMIT 1;
    SELECT id INTO dup_id FROM exercises WHERE external_id = 'Iptlv6x' LIMIT 1;
    IF canonical_id IS NOT NULL AND dup_id IS NOT NULL AND canonical_id <> dup_id THEN
        UPDATE workout_items SET exercise_id = canonical_id WHERE exercise_id = dup_id;
        UPDATE workout_set_logs SET exercise_id = canonical_id WHERE exercise_id = dup_id;
        DELETE FROM exercises WHERE id = dup_id;
    END IF;
    SELECT id INTO canonical_id FROM exercises WHERE external_id = 'Lsqrgh4' LIMIT 1;
    SELECT id INTO dup_id FROM exercises WHERE external_id = 'ywaNfuh' LIMIT 1;
    IF canonical_id IS NOT NULL AND dup_id IS NOT NULL AND canonical_id <> dup_id THEN
        UPDATE workout_items SET exercise_id = canonical_id WHERE exercise_id = dup_id;
        UPDATE workout_set_logs SET exercise_id = canonical_id WHERE exercise_id = dup_id;
        DELETE FROM exercises WHERE id = dup_id;
    END IF;
    SELECT id INTO canonical_id FROM exercises WHERE external_id = 'slDvUAU' LIMIT 1;
    SELECT id INTO dup_id FROM exercises WHERE external_id = '2NpxjC1' LIMIT 1;
    IF canonical_id IS NOT NULL AND dup_id IS NOT NULL AND canonical_id <> dup_id THEN
        UPDATE workout_items SET exercise_id = canonical_id WHERE exercise_id = dup_id;
        UPDATE workout_set_logs SET exercise_id = canonical_id WHERE exercise_id = dup_id;
        DELETE FROM exercises WHERE id = dup_id;
    END IF;
    SELECT id INTO canonical_id FROM exercises WHERE external_id = 'G7xoEzr' LIMIT 1;
    SELECT id INTO dup_id FROM exercises WHERE external_id = 'BCs0G2F' LIMIT 1;
    IF canonical_id IS NOT NULL AND dup_id IS NOT NULL AND canonical_id <> dup_id THEN
        UPDATE workout_items SET exercise_id = canonical_id WHERE exercise_id = dup_id;
        UPDATE workout_set_logs SET exercise_id = canonical_id WHERE exercise_id = dup_id;
        DELETE FROM exercises WHERE id = dup_id;
    END IF;
    SELECT id INTO canonical_id FROM exercises WHERE external_id = 'E4PwJqI' LIMIT 1;
    SELECT id INTO dup_id FROM exercises WHERE external_id = 'GwYwElT' LIMIT 1;
    IF canonical_id IS NOT NULL AND dup_id IS NOT NULL AND canonical_id <> dup_id THEN
        UPDATE workout_items SET exercise_id = canonical_id WHERE exercise_id = dup_id;
        UPDATE workout_set_logs SET exercise_id = canonical_id WHERE exercise_id = dup_id;
        DELETE FROM exercises WHERE id = dup_id;
    END IF;
    SELECT id INTO canonical_id FROM exercises WHERE external_id = 'fZFZ704' LIMIT 1;
    SELECT id INTO dup_id FROM exercises WHERE external_id = 'YIUAtYf' LIMIT 1;
    IF canonical_id IS NOT NULL AND dup_id IS NOT NULL AND canonical_id <> dup_id THEN
        UPDATE workout_items SET exercise_id = canonical_id WHERE exercise_id = dup_id;
        UPDATE workout_set_logs SET exercise_id = canonical_id WHERE exercise_id = dup_id;
        DELETE FROM exercises WHERE id = dup_id;
    END IF;
END $$;

-- 3. Atualização de nomes populares e curtos em PT-BR para todo o catálogo
UPDATE exercises AS e
SET name_pt = v.name_pt,
    source_media_url = COALESCE(NULLIF(e.source_media_url, ''), v.gif_url),
    updated_at = NOW()
FROM (VALUES
    ('trmte8s', 'Encolhimento de Ombros com Elástico', 'https://static.exercisedb.dev/media/trmte8s.gif'),
    ('LMGXZn8', 'Tríceps Testa Declinado Pegada Fechada com Barra', 'https://static.exercisedb.dev/media/LMGXZn8.gif'),
    ('0br45wL', 'Flexão de Braços com Chute Cruzado de Perna', 'https://static.exercisedb.dev/media/0br45wL.gif'),
    ('27NNGFr', 'Crucifixo Inclinado na Polia (na Bola Suíça)', 'https://static.exercisedb.dev/media/27NNGFr.gif'),
    ('a4F9Oyc', 'Arremesso Alternado Duplo Suspenso com Kettlebell', 'https://static.exercisedb.dev/media/a4F9Oyc.gif'),
    ('ecl28tP', 'Avanço Contralateral para Frente com Halteres', 'https://static.exercisedb.dev/media/ecl28tP.gif'),
    ('wnEscH8', 'Abdominal com Desenvolvimento com Barra', 'https://static.exercisedb.dev/media/wnEscH8.gif'),
    ('gVlnLIJ', 'Rosca Invertida Unilateral na Polia', 'https://static.exercisedb.dev/media/gVlnLIJ.gif'),
    ('mtXengz', 'Flexão de Dedos com Halteres', 'https://static.exercisedb.dev/media/mtXengz.gif'),
    ('kuMiR2T', 'Stiff com Elástico', 'https://static.exercisedb.dev/media/kuMiR2T.gif'),
    ('ZA8b5hc', 'Agachamento Goblet com Kettlebell', 'https://static.exercisedb.dev/media/ZA8b5hc.gif'),
    ('DOoWcnA', 'Supino na Máquina', 'https://static.exercisedb.dev/media/DOoWcnA.gif'),
    ('F3xgbjF', 'Rosca Inclinada no Banco (Halteres)', 'https://static.exercisedb.dev/media/F3xgbjF.gif'),
    ('ZZTGMKh', 'Exercício Unilateral na Parede', 'https://static.exercisedb.dev/media/ZZTGMKh.gif'),
    ('T2fA5Ir', 'Agachamento no BOSU', 'https://static.exercisedb.dev/media/T2fA5Ir.gif'),
    ('x6KpKpq', 'Flexão de Braços Fechada', 'https://static.exercisedb.dev/media/x6KpKpq.gif'),
    ('84RyJf8', 'Desenvolvimento Unilateral com Halter', 'https://static.exercisedb.dev/media/84RyJf8.gif'),
    ('UKWTJWR', 'Crucifixo Cruzado em Pé na Polia', 'https://static.exercisedb.dev/media/UKWTJWR.gif'),
    ('obe5LMq', 'Extensão de Tríceps Lateral com Elástico', 'https://static.exercisedb.dev/media/obe5LMq.gif'),
    ('IpONWYv', 'Inclinação Lateral com Halter', 'https://static.exercisedb.dev/media/IpONWYv.gif'),
    ('H6ybluc', 'Agachamento Unilateral com Halter', 'https://static.exercisedb.dev/media/H6ybluc.gif'),
    ('REXmfVC', 'Marretada Funcional', 'https://static.exercisedb.dev/media/REXmfVC.gif'),
    ('72BC5Za', 'Barra Fixa Pronada Arqueiro', 'https://static.exercisedb.dev/media/72BC5Za.gif'),
    ('qRZ5S1N', 'Tríceps Pulley Unilateral na Polia', 'https://static.exercisedb.dev/media/qRZ5S1N.gif'),
    ('PnZJIrk', 'Paralelas Pegada Aberta no Gráviton', 'https://static.exercisedb.dev/media/PnZJIrk.gif'),
    ('H1PESYI', 'Corrida Bicicleta Ergométrica', 'https://static.exercisedb.dev/media/H1PESYI.gif'),
    ('KXyoEtA', 'Rosca Bíceps Sentada Interno com Halteres', 'https://static.exercisedb.dev/media/KXyoEtA.gif'),
    ('CHpahtl', 'Cadeira Abdutora', 'https://static.exercisedb.dev/media/CHpahtl.gif'),
    ('LQFOrMn', 'Paralelas (Peitoral) Reta na Barra', 'https://static.exercisedb.dev/media/LQFOrMn.gif'),
    ('33AzZeV', 'Pullover Frontal com Barra', 'https://static.exercisedb.dev/media/33AzZeV.gif'),
    ('OeL23VY', 'Desenvolvimento Sentado Bíceps com Halteres', 'https://static.exercisedb.dev/media/OeL23VY.gif'),
    ('SGY8Zui', 'Arremesso com Desenvolvimento com Barra', 'https://static.exercisedb.dev/media/SGY8Zui.gif'),
    ('MrgP9L6', 'Rotativo Panturrilha na Máquina', 'https://static.exercisedb.dev/media/MrgP9L6.gif'),
    ('82LxxkW', 'Rosca de Punho com Barra', 'https://static.exercisedb.dev/media/82LxxkW.gif'),
    ('RtyAsy1', 'Braços Afastado Circular Ponta dos Pés Toque', 'https://static.exercisedb.dev/media/RtyAsy1.gif'),
    ('VPPtusI', 'Remada Invertida com Joelhos Flexionados', 'https://static.exercisedb.dev/media/VPPtusI.gif'),
    ('GNhAeJ0', 'Rosca Pegada Martelo com Halteres (com Apoio de Braço)', 'https://static.exercisedb.dev/media/GNhAeJ0.gif'),
    ('8d8qJQI', 'Remada Inclinada Pegada Invertida no Banco com Barra', 'https://static.exercisedb.dev/media/8d8qJQI.gif'),
    ('JGKowMS', 'Remada Pegada Estreita no Smith', 'https://static.exercisedb.dev/media/JGKowMS.gif'),
    ('YUYAMEj', 'Alongamento de Quadríceps Deitado', 'https://static.exercisedb.dev/media/YUYAMEj.gif'),
    ('VW88JNd', 'Panturrilha Unilateral Sentada Palma para Cima com Halter', 'https://static.exercisedb.dev/media/VW88JNd.gif'),
    ('FWdVhcW', 'Rotação Externa de Ombro em Pé na Polia', 'https://static.exercisedb.dev/media/FWdVhcW.gif'),
    ('XooAdhl', 'Parada de Mão', 'https://static.exercisedb.dev/media/XooAdhl.gif'),
    ('gw9PqGk', 'Flexão de Braços em Prancha Avançada', 'https://static.exercisedb.dev/media/gw9PqGk.gif'),
    ('bmBf7LN', 'Rotação Deitada Externo Ombro com Halteres', 'https://static.exercisedb.dev/media/bmBf7LN.gif'),
    ('iaapw0g', 'Extensão de Tríceps Sentada com Barra W', 'https://static.exercisedb.dev/media/iaapw0g.gif'),
    ('Kzg30R7', 'Abdominal em Pé com Elástico', 'https://static.exercisedb.dev/media/Kzg30R7.gif'),
    ('oom75KC', 'Stiff Pernas Estendidas com Halteres', 'https://static.exercisedb.dev/media/oom75KC.gif'),
    ('WcHl7ru', 'Supino Pegada Fechada no Smith', 'https://static.exercisedb.dev/media/WcHl7ru.gif'),
    ('8xUv4J7', 'Abdominal Sentado na Polia', 'https://static.exercisedb.dev/media/8xUv4J7.gif'),
    ('IaGQCrC', 'Flexão de Braços em Suspensão', 'https://static.exercisedb.dev/media/IaGQCrC.gif'),
    ('daBmy1Y', 'Terra Unilateral com Apoio (Halter)', 'https://static.exercisedb.dev/media/daBmy1Y.gif'),
    ('qFpAkpP', 'Elevação em Pé na Polia', 'https://static.exercisedb.dev/media/qFpAkpP.gif'),
    ('bWxq4op', 'Rosca Scott Invertida Unilateral com Halter', 'https://static.exercisedb.dev/media/bWxq4op.gif'),
    ('F1KxjBa', 'Rosca Martelo Scott com Halteres', 'https://static.exercisedb.dev/media/F1KxjBa.gif'),
    ('u2X71Np', 'Elevação Frontal na Polia', 'https://static.exercisedb.dev/media/u2X71Np.gif'),
    ('uxJcFUU', 'Extensão de Tríceps Deitada na Polia', 'https://static.exercisedb.dev/media/uxJcFUU.gif'),
    ('5KLbZWx', 'Desenvolvimento Alternado com Kettlebell', 'https://static.exercisedb.dev/media/5KLbZWx.gif'),
    ('U3ffHlY', 'Extensão de Tríceps Deitada no Solo com Corda na Polia', 'https://static.exercisedb.dev/media/U3ffHlY.gif'),
    ('CI6baTY', 'Base Invertida', 'https://static.exercisedb.dev/media/CI6baTY.gif'),
    ('d5bTEPV', 'Subida no Banco (Step-Up) com Elástico', 'https://static.exercisedb.dev/media/d5bTEPV.gif'),
    ('Gchi5Tr', 'Extensão de Tríceps Alternada na Polia', 'https://static.exercisedb.dev/media/Gchi5Tr.gif'),
    ('REGM1dE', 'Supino Declinado Unilateral com Halter', 'https://static.exercisedb.dev/media/REGM1dE.gif'),
    ('NN8nSNT', 'Extensão de Tríceps Acima da Cabeça Alta com Corda na Polia', 'https://static.exercisedb.dev/media/NN8nSNT.gif'),
    ('dmgMp3n', 'Remada no Banco Inclinado com Barra', 'https://static.exercisedb.dev/media/dmgMp3n.gif'),
    ('1jXLYEw', 'Alongamento Lateral em Pé', 'https://static.exercisedb.dev/media/1jXLYEw.gif'),
    ('PQcUlDi', 'Crucifixo Invertido Deitado na Polia', 'https://static.exercisedb.dev/media/PQcUlDi.gif'),
    ('gKozT8X', 'Levantamento Terra Unilateral com Halter', 'https://static.exercisedb.dev/media/gKozT8X.gif'),
    ('lyKCLmK', 'Rosca Concentrada Invertida Sentada Pegada com Halter', 'https://static.exercisedb.dev/media/lyKCLmK.gif'),
    ('4dUn2iv', 'Rosca em Pé Pegada Fechada com Barra', 'https://static.exercisedb.dev/media/4dUn2iv.gif'),
    ('jDnrkar', 'Supino Inclinado Martelo Unilateral na Bola Suíça', 'https://static.exercisedb.dev/media/jDnrkar.gif'),
    ('oQRJYkC', 'Alongamento Lateral de Pescoço com Apoio', 'https://static.exercisedb.dev/media/oQRJYkC.gif'),
    ('vM5YS2g', 'Extensão Invertida Hiperextensão (na Bola Suíça)', 'https://static.exercisedb.dev/media/vM5YS2g.gif'),
    ('VBAWRPG', 'Prancha Frontal com Peso', 'https://static.exercisedb.dev/media/VBAWRPG.gif'),
    ('7RWNjiB', 'Pronação Deitado no Solo com Halteres', 'https://static.exercisedb.dev/media/7RWNjiB.gif'),
    ('7F1DVzn', 'Puxada Frontal na Máquina', 'https://static.exercisedb.dev/media/7F1DVzn.gif'),
    ('03lzqwk', 'Elevação de Joelhos Suspensa Assistido', 'https://static.exercisedb.dev/media/03lzqwk.gif'),
    ('ayAHcEm', 'Elevação Inclinada Ombro no Smith', 'https://static.exercisedb.dev/media/ayAHcEm.gif'),
    ('DIVyqrU', 'Esfinge', 'https://static.exercisedb.dev/media/DIVyqrU.gif'),
    ('isAAZWA', 'Lateral', 'https://static.exercisedb.dev/media/isAAZWA.gif'),
    ('W9pFVv1', 'Agachamento no Banco com Barra', 'https://static.exercisedb.dev/media/W9pFVv1.gif'),
    ('s0HKO2I', 'Extensão de Tríceps Ajoelhada com Peso Corporal', 'https://static.exercisedb.dev/media/s0HKO2I.gif'),
    ('gAwDzB3', 'Tríceps Pulley na Polia (Barra V)', 'https://static.exercisedb.dev/media/gAwDzB3.gif'),
    ('x306lCW', 'Rotação Externa de Ombro em Pé com Halteres', 'https://static.exercisedb.dev/media/x306lCW.gif'),
    ('xLYSdtg', 'Crucifixo Médio na Polia', 'https://static.exercisedb.dev/media/xLYSdtg.gif'),
    ('6HiHHe0', 'Panturrilha em Pé Balanço Perna com Barra', 'https://static.exercisedb.dev/media/6HiHHe0.gif'),
    ('17lJ1kr', 'Mesa Flexora', 'https://static.exercisedb.dev/media/17lJ1kr.gif'),
    ('zkgRrbK', 'Extensão Lombar (no Banco)', 'https://static.exercisedb.dev/media/zkgRrbK.gif'),
    ('JrOHAZc', 'Bom Dia Pernas Estendidas com Barra', 'https://static.exercisedb.dev/media/JrOHAZc.gif'),
    ('s8nrDXF', 'Abdominal com Peso', 'https://static.exercisedb.dev/media/s8nrDXF.gif'),
    ('r1XNRYB', 'Barra Fixa Pronada com Elástico', 'https://static.exercisedb.dev/media/r1XNRYB.gif'),
    ('wQ2c4XD', 'Stiff (Terra Romeno) com Barra', 'https://static.exercisedb.dev/media/wQ2c4XD.gif'),
    ('Ezpnw9d', 'Rosca de Punho Invertida com Elástico', 'https://static.exercisedb.dev/media/Ezpnw9d.gif'),
    ('Ha7SZ3y', 'Levantamento Turco com Kettlebell (Estilo Agachamento)', 'https://static.exercisedb.dev/media/Ha7SZ3y.gif'),
    ('prbWx1D', 'Crucifixo Invertido com Rotação (Halteres)', 'https://static.exercisedb.dev/media/prbWx1D.gif'),
    ('BMMolZ3', 'Abdominal Encolhimento', 'https://static.exercisedb.dev/media/BMMolZ3.gif'),
    ('ecpY0rH', 'Puxada Frontal Pegada Invertida na Máquina', 'https://static.exercisedb.dev/media/ecpY0rH.gif'),
    ('jgbvVJ0', 'Elevação Inclinada T com Halteres', 'https://static.exercisedb.dev/media/jgbvVJ0.gif'),
    ('HEJ6DIX', 'Tríceps Coice na Polia', 'https://static.exercisedb.dev/media/HEJ6DIX.gif'),
    ('Gnfo4FM', 'Agachamento Livre Barra Alta', 'https://static.exercisedb.dev/media/Gnfo4FM.gif'),
    ('OVTZ65k', 'Rosca Bíceps em Pé Pegada Aberta com Barra W', 'https://static.exercisedb.dev/media/OVTZ65k.gif'),
    ('ipvgBnC', 'Panturrilha Sentada com Barra', 'https://static.exercisedb.dev/media/ipvgBnC.gif'),
    ('5VXmnV5', 'Prancha Lateral Inclinada', 'https://static.exercisedb.dev/media/5VXmnV5.gif'),
    ('2Ryn564', 'Alongamento de Reto Femoral Deitado', 'https://static.exercisedb.dev/media/2Ryn564.gif'),
    ('1PLE8e9', 'Crucifixo Inclinado com Rotação com Halteres', 'https://static.exercisedb.dev/media/1PLE8e9.gif'),
    ('CB8WET1', 'Flexão de Braços Inclinada em Profundidade', 'https://static.exercisedb.dev/media/CB8WET1.gif'),
    ('mWBtgmb', 'Caminhada com Carga Acima da Cabeça Unilateral com Halter', 'https://static.exercisedb.dev/media/mWBtgmb.gif'),
    ('PAgTVaK', 'Paralelas no Gráviton (Peitoral)', 'https://static.exercisedb.dev/media/PAgTVaK.gif'),
    ('AQ0mC4Y', 'Elevação Lateral Completo Latinha com Halteres', 'https://static.exercisedb.dev/media/AQ0mC4Y.gif'),
    ('OaE7CpD', 'Moinho Duplo com Kettlebell', 'https://static.exercisedb.dev/media/OaE7CpD.gif'),
    ('G61cXLk', 'Remada Posterior Ajoelhada Deltoide na Polia (Corda)', 'https://static.exercisedb.dev/media/G61cXLk.gif'),
    ('Wgaz7pm', 'Abdominal na Máquina', 'https://static.exercisedb.dev/media/Wgaz7pm.gif'),
    ('9pa4H5m', 'Pallof Press Horizontal com Elástico', 'https://static.exercisedb.dev/media/9pa4H5m.gif'),
    ('ZqNOWQ6', 'Remada Pegada Invertida Vertical na Máquina', 'https://static.exercisedb.dev/media/ZqNOWQ6.gif'),
    ('EyLrNC2', 'Braço Elevações Alternado na Bola Suíça', 'https://static.exercisedb.dev/media/EyLrNC2.gif'),
    ('DB0n8AG', 'Agachamento Frontal com Kettlebell', 'https://static.exercisedb.dev/media/DB0n8AG.gif'),
    ('w2oRpuH', 'Remada Alternada Sentada Pegada Estreita na Máquina', 'https://static.exercisedb.dev/media/w2oRpuH.gif'),
    ('zYmNaoY', 'Elevador', 'https://static.exercisedb.dev/media/zYmNaoY.gif'),
    ('NKJ8o6x', 'Inclinação Pélvica no Solo', 'https://static.exercisedb.dev/media/NKJ8o6x.gif'),
    ('cAvTaSg', 'Tríceps Coice na Bola Suíça com Halteres', 'https://static.exercisedb.dev/media/cAvTaSg.gif'),
    ('kXaIn5A', 'Rosca Zottman com Halteres', 'https://static.exercisedb.dev/media/kXaIn5A.gif'),
    ('wDN97Ca', 'Supino na Máquina Interno', 'https://static.exercisedb.dev/media/wDN97Ca.gif'),
    ('C0MA9bC', 'Remada Unilateral Serrote com Halter', 'https://static.exercisedb.dev/media/C0MA9bC.gif'),
    ('nCU1Ekp', 'Abdominal Invertido', 'https://static.exercisedb.dev/media/nCU1Ekp.gif'),
    ('zZlORz6', 'Extensão de Tríceps Unilateral Deitada Pegada Supinada com Halter', 'https://static.exercisedb.dev/media/zZlORz6.gif'),
    ('yn0LjwL', 'Alongamento de Glúteos Deitado', 'https://static.exercisedb.dev/media/yn0LjwL.gif'),
    ('J60bN17', 'Paralelas no Gráviton (Tríceps)', 'https://static.exercisedb.dev/media/J60bN17.gif'),
    ('qLpO4vV', 'Extensão Lombar na Bola Suíça', 'https://static.exercisedb.dev/media/qLpO4vV.gif'),
    ('8K0w2yA', 'Elevação de Joelhos Suspensa com Impulso', 'https://static.exercisedb.dev/media/8K0w2yA.gif'),
    ('nUwVh7b', 'Levantamento Terra com Halteres', 'https://static.exercisedb.dev/media/nUwVh7b.gif'),
    ('2JCuFTU', 'Rosca Bíceps Ajoelhada Exercício com Bola com Halteres', 'https://static.exercisedb.dev/media/2JCuFTU.gif'),
    ('UFGF6gk', 'Crucifixo Cruzado Sentado com Corda na Polia', 'https://static.exercisedb.dev/media/UFGF6gk.gif'),
    ('c8oybX6', 'Remada Sentada com Corda Elevado na Polia', 'https://static.exercisedb.dev/media/c8oybX6.gif'),
    ('uSkDMYl', 'Rosca Bíceps com Cegonha Base com Halteres', 'https://static.exercisedb.dev/media/uSkDMYl.gif'),
    ('QLRmNeT', 'Rosca Martelo Alternada na Bola Suíça', 'https://static.exercisedb.dev/media/QLRmNeT.gif'),
    ('f9lVSSI', 'Salto Afastado', 'https://static.exercisedb.dev/media/f9lVSSI.gif'),
    ('wXvUZC8', 'Puxada com Peso Corporal', 'https://static.exercisedb.dev/media/wXvUZC8.gif'),
    ('z6TAHoT', 'Supino com Rotação com Halteres', 'https://static.exercisedb.dev/media/z6TAHoT.gif'),
    ('YRaCa5Y', 'Completo Maltês', 'https://static.exercisedb.dev/media/YRaCa5Y.gif'),
    ('CjETvlw', 'Liberação de Ombro no Rolo (Unilateral)', 'https://static.exercisedb.dev/media/CjETvlw.gif'),
    ('jK2hZ6n', 'Rosca Martelo Unilateral Sentada com Halter', 'https://static.exercisedb.dev/media/jK2hZ6n.gif'),
    ('9sgNE2O', 'Pullover Declinado com Barra', 'https://static.exercisedb.dev/media/9sgNE2O.gif'),
    ('KOpzGBL', 'Rosca Bíceps Garçom com Halteres', 'https://static.exercisedb.dev/media/KOpzGBL.gif'),
    ('UGhRD1A', 'Elevação de Pernas Deitado com Impulso Lateral', 'https://static.exercisedb.dev/media/UGhRD1A.gif'),
    ('ZNgOYQU', 'Elevação de Pernas Vertical (nas Paralelas)', 'https://static.exercisedb.dev/media/ZNgOYQU.gif'),
    ('Q2Eu1Ax', 'Pullover Deitado na Polia (Corda)', 'https://static.exercisedb.dev/media/Q2Eu1Ax.gif'),
    ('b9kqlBy', 'Remada Renegada Alternada com Kettlebell', 'https://static.exercisedb.dev/media/b9kqlBy.gif'),
    ('6pTkI99', 'Arranco Unilateral com Halter', 'https://static.exercisedb.dev/media/6pTkI99.gif'),
    ('8coXSYU', 'Liberação de Ombro e Peitoral no Rolo', 'https://static.exercisedb.dev/media/8coXSYU.gif'),
    ('hxyTtWj', 'Elevação Lateral Sentado com Halteres', 'https://static.exercisedb.dev/media/hxyTtWj.gif'),
    ('sVvXT5J', 'Flexão de Braços em V na Bola Suíça', 'https://static.exercisedb.dev/media/sVvXT5J.gif'),
    ('Wgbn9qo', 'Paralelas (Tríceps) (entre Bancos)', 'https://static.exercisedb.dev/media/Wgbn9qo.gif'),
    ('q6y3OhV', 'Rosca Bíceps na Máquina', 'https://static.exercisedb.dev/media/q6y3OhV.gif'),
    ('IvV6C9M', 'Rosca de Punho Unilateral no Banco Neutro com Halter', 'https://static.exercisedb.dev/media/IvV6C9M.gif'),
    ('wdRZISl', 'Desenvolvimento Militar em Pé Pegada Fechada com Barra', 'https://static.exercisedb.dev/media/wdRZISl.gif'),
    ('hacCyUv', 'Rosca Scott Pegada Fechada com Barra W', 'https://static.exercisedb.dev/media/hacCyUv.gif'),
    ('3TZduzM', 'Supino Inclinado com Barra', 'https://static.exercisedb.dev/media/3TZduzM.gif'),
    ('O2K9Vb5', 'Paralelas Pegada Aberta (Peitoral)', 'https://static.exercisedb.dev/media/O2K9Vb5.gif'),
    ('RxayqAZ', 'Supino Fechado com Halteres', 'https://static.exercisedb.dev/media/RxayqAZ.gif'),
    ('LkoAWAE', 'Paralelas Cotovelo', 'https://static.exercisedb.dev/media/LkoAWAE.gif'),
    ('reFHapa', 'Crucifixo Declinado com Giro (Halteres)', 'https://static.exercisedb.dev/media/reFHapa.gif'),
    ('QpXqiq8', 'Afundo em Suspensão', 'https://static.exercisedb.dev/media/QpXqiq8.gif'),
    ('da4cXST', 'Supino Pegada Fechada com Barra W', 'https://static.exercisedb.dev/media/da4cXST.gif'),
    ('tj41Nu6', 'Leg Press Pés Afastados 45° na Máquina', 'https://static.exercisedb.dev/media/tj41Nu6.gif'),
    ('tc5dYrf', 'Remada Posterior em Pé Deltoide com Elástico', 'https://static.exercisedb.dev/media/tc5dYrf.gif'),
    ('rmEukuS', 'Ponte Unilateral com Estendido Perna', 'https://static.exercisedb.dev/media/rmEukuS.gif'),
    ('KgI0tqW', 'Levantamento Terra Sumô com Barra', 'https://static.exercisedb.dev/media/KgI0tqW.gif'),
    ('17bqEXD', 'Alongamento Sentado Panturrilha', 'https://static.exercisedb.dev/media/17bqEXD.gif'),
    ('JzQbv7J', 'Elevação Lateral Sentada com Braços Flexionados com Halteres', 'https://static.exercisedb.dev/media/JzQbv7J.gif'),
    ('c16nYGA', 'Supino com Rotação Unilateral com Elástico', 'https://static.exercisedb.dev/media/c16nYGA.gif'),
    ('PSlvNMs', 'Flexão de Braços Pliométrica com Carga', 'https://static.exercisedb.dev/media/PSlvNMs.gif'),
    ('WCAvOfC', 'Para Ponta dos Pés Toque Lateral', 'https://static.exercisedb.dev/media/WCAvOfC.gif'),
    ('bndCa3Q', 'Supino para Tríceps com Pino com Barra', 'https://static.exercisedb.dev/media/bndCa3Q.gif'),
    ('xMjBKwn', 'Elevação Frontal Lateral com Halteres', 'https://static.exercisedb.dev/media/xMjBKwn.gif'),
    ('aTNKZiC', 'Elevação Lateral Inclinada Unilateral com Halter', 'https://static.exercisedb.dev/media/aTNKZiC.gif'),
    ('k5IpyHg', 'Rosca Concentrada Unilateral com Halter (na Bola Suíça)', 'https://static.exercisedb.dev/media/k5IpyHg.gif'),
    ('Ys97II0', 'Elevação Frontal Sentada com Halteres', 'https://static.exercisedb.dev/media/Ys97II0.gif'),
    ('S37C94C', 'Impulso Unilateral com Kettlebell', 'https://static.exercisedb.dev/media/S37C94C.gif'),
    ('VO2qeJg', 'Adução de Quadril Lateral', 'https://static.exercisedb.dev/media/VO2qeJg.gif'),
    ('J74XlNf', 'Rosca Bíceps Alternada Sentada na Bola Suíça com Halteres', 'https://static.exercisedb.dev/media/J74XlNf.gif'),
    ('2IxROQ1', 'Tríceps Francês na Polia (Corda)', 'https://static.exercisedb.dev/media/2IxROQ1.gif'),
    ('lBDjFxJ', 'Barra Fixa Pronada', 'https://static.exercisedb.dev/media/lBDjFxJ.gif'),
    ('SYJ4Bkt', 'Rosca Scott Deitada com Barra', 'https://static.exercisedb.dev/media/SYJ4Bkt.gif'),
    ('WME869U', 'Extensão Lombar Suspensa na Bola Suíça', 'https://static.exercisedb.dev/media/WME869U.gif'),
    ('VX5YKR5', 'Elevação de Pernas Deitado com Impulso', 'https://static.exercisedb.dev/media/VX5YKR5.gif'),
    ('QFmz6ch', 'Alongamento Sentado Inferior Costas', 'https://static.exercisedb.dev/media/QFmz6ch.gif'),
    ('wOLmCXc', 'Tríceps Coice com Cegonha Base com Halteres', 'https://static.exercisedb.dev/media/wOLmCXc.gif'),
    ('oLrKqDH', 'Corrida', 'https://static.exercisedb.dev/media/oLrKqDH.gif'),
    ('gUjqdei', 'Agachamento Cruzado', 'https://static.exercisedb.dev/media/gUjqdei.gif'),
    ('WrYPP2g', 'Remada Alta Unilateral na Polia (Ajoelhado)', 'https://static.exercisedb.dev/media/WrYPP2g.gif'),
    ('qdRxqCj', 'Puxada Frontal na Polia (Barra Reta)', 'https://static.exercisedb.dev/media/qdRxqCj.gif'),
    ('Qoujh3Q', 'Tiros de Velocidade', 'https://static.exercisedb.dev/media/Qoujh3Q.gif'),
    ('13TpY4H', 'Flexão de Braços com Elevação Unilateral', 'https://static.exercisedb.dev/media/13TpY4H.gif'),
    ('MCkqdKE', 'Muscle-Up na Barra com Peso', 'https://static.exercisedb.dev/media/MCkqdKE.gif'),
    ('yJUHKTn', 'Subida na Barra (Muscle-Up)', 'https://static.exercisedb.dev/media/yJUHKTn.gif'),
    ('fhZQPlV', 'Rotação de Tronco na Polia (Alternado)', 'https://static.exercisedb.dev/media/fhZQPlV.gif'),
    ('Zg3XY7P', 'Cadeira Flexora', 'https://static.exercisedb.dev/media/Zg3XY7P.gif'),
    ('NCmbLCw', 'Flexão de Braços (na Parede)', 'https://static.exercisedb.dev/media/NCmbLCw.gif'),
    ('km0sQC0', 'Remada Baixa Unilateral em Pé com Elástico', 'https://static.exercisedb.dev/media/km0sQC0.gif'),
    ('E4R8Hz1', 'Elevação Quadril com Elástico', 'https://static.exercisedb.dev/media/E4R8Hz1.gif'),
    ('WW95auq', 'Abdominal Ajoelhado na Polia', 'https://static.exercisedb.dev/media/WW95auq.gif'),
    ('mKwcrHn', 'Mola de Pegada Mãos na Máquina', 'https://static.exercisedb.dev/media/mKwcrHn.gif'),
    ('ZOuKWir', 'Flexão de Braços Ajoelhada', 'https://static.exercisedb.dev/media/ZOuKWir.gif'),
    ('wkgnGfb', 'Supino para Tríceps Inclinado na Bola Suíça Pegada Martelo com Halteres', 'https://static.exercisedb.dev/media/wkgnGfb.gif'),
    ('HbSG1Pw', 'Contração de Peitoral Isométrica', 'https://static.exercisedb.dev/media/HbSG1Pw.gif'),
    ('Pjbc0Kt', 'Elevação Pélvica Ajoelhada Quadril com Faixa Elástica', 'https://static.exercisedb.dev/media/Pjbc0Kt.gif'),
    ('DU7I633', 'Supino Inclinado Pegada Invertida com Barra', 'https://static.exercisedb.dev/media/DU7I633.gif'),
    ('EAs3xL9', 'Crucifixo Invertido com Halteres', 'https://static.exercisedb.dev/media/EAs3xL9.gif'),
    ('x69MAlq', 'Pulldown com Braços Estendidos na Polia', 'https://static.exercisedb.dev/media/x69MAlq.gif'),
    ('cuKYxhu', 'Inclinação Pélvica em Pé', 'https://static.exercisedb.dev/media/cuKYxhu.gif'),
    ('8ozhUIZ', 'Elevação de Panturrilha em Pé com Barra', 'https://static.exercisedb.dev/media/8ozhUIZ.gif'),
    ('Eg98Ft9', 'Encolhimento de Ombros na Polia', 'https://static.exercisedb.dev/media/Eg98Ft9.gif'),
    ('2IHEa2T', 'Panturrilha no Solo com Barra', 'https://static.exercisedb.dev/media/2IHEa2T.gif'),
    ('LmaFNZS', 'Panturrilha Burrinho com Peso', 'https://static.exercisedb.dev/media/LmaFNZS.gif'),
    ('BWnJR72', 'Alongamento Deitado Quadríceps (Lateral)', 'https://static.exercisedb.dev/media/BWnJR72.gif'),
    ('hC6oYY5', 'Alongamento de Adutores Deitado', 'https://static.exercisedb.dev/media/hC6oYY5.gif'),
    ('jl6uxZV', 'Panturrilha Bilateral Pernas com Elástico (Elástico sob os Pés)', 'https://static.exercisedb.dev/media/jl6uxZV.gif'),
    ('CcWEoWV', 'Corrida Curto Passada', 'https://static.exercisedb.dev/media/CcWEoWV.gif'),
    ('Ca76jUE', 'Remada Alternada com Kettlebell', 'https://static.exercisedb.dev/media/Ca76jUE.gif'),
    ('uOV3Itw', 'Alongamento Tríceps', 'https://static.exercisedb.dev/media/uOV3Itw.gif'),
    ('DptumMx', 'Puxada Pegada Fechada com Elástico', 'https://static.exercisedb.dev/media/DptumMx.gif'),
    ('5BZHW9s', 'Agachamento com Giro e Braços Acima', 'https://static.exercisedb.dev/media/5BZHW9s.gif'),
    ('ZX9UZmj', 'Remada Curvada no Smith', 'https://static.exercisedb.dev/media/ZX9UZmj.gif'),
    ('ktf3nvW', 'Flexão de Braços Pliométrica com Kettlebell', 'https://static.exercisedb.dev/media/ktf3nvW.gif'),
    ('QT5Q0nK', 'Desenvolvimento Alternado Sentado com Halteres', 'https://static.exercisedb.dev/media/QT5Q0nK.gif'),
    ('L2V5Nan', 'Extensão de Tríceps Deitada com Halteres (Cruzado)', 'https://static.exercisedb.dev/media/L2V5Nan.gif'),
    ('wWFspEi', 'Afundo Unilateral no Smith', 'https://static.exercisedb.dev/media/wWFspEi.gif'),
    ('UgDm3oy', 'Agachamento com Salto Ajoelhado com Barra', 'https://static.exercisedb.dev/media/UgDm3oy.gif'),
    ('7xeukSt', 'Paralelas Escápula', 'https://static.exercisedb.dev/media/7xeukSt.gif'),
    ('mTT3KLn', 'Elevação Frontal Ombro na Polia', 'https://static.exercisedb.dev/media/mTT3KLn.gif'),
    ('AxFoqAD', 'Panturrilha Unilateral Hack', 'https://static.exercisedb.dev/media/AxFoqAD.gif'),
    ('LCtQPn8', 'Rosca Bíceps Inclinada Interno com Halteres', 'https://static.exercisedb.dev/media/LCtQPn8.gif'),
    ('VdLZ3nB', 'Rosca Aranha Invertida Unilateral com Halter', 'https://static.exercisedb.dev/media/VdLZ3nB.gif'),
    ('yzYH9pI', 'Rosca de Punho Pegada Pronada no Banco com Barra', 'https://static.exercisedb.dev/media/yzYH9pI.gif'),
    ('xbkPfaw', 'Remada Unilateral em Pé com Peso Corporal', 'https://static.exercisedb.dev/media/xbkPfaw.gif'),
    ('bKWbrTA', 'Remada Unilateral com Toalha', 'https://static.exercisedb.dev/media/bKWbrTA.gif'),
    ('5MRH8H2', 'Passada Lateral Esqui', 'https://static.exercisedb.dev/media/5MRH8H2.gif'),
    ('xGgAGPm', 'Alongamento na Cadeira Perna Estendido', 'https://static.exercisedb.dev/media/xGgAGPm.gif'),
    ('MUic5zN', 'Flexão de Braços Unilateral', 'https://static.exercisedb.dev/media/MUic5zN.gif'),
    ('hl8DUh8', 'Supino Declinado Pegada Aberta com Barra', 'https://static.exercisedb.dev/media/hl8DUh8.gif'),
    ('UNAB8ak', 'Rosca Bíceps Acima da Cabeça Unilateral com Elástico', 'https://static.exercisedb.dev/media/UNAB8ak.gif'),
    ('wDUqY2u', 'Rosca Acima da Cabeça na Polia', 'https://static.exercisedb.dev/media/wDUqY2u.gif'),
    ('gSw59a4', 'Deltoide Posterior Unilateral Deitado com Halter', 'https://static.exercisedb.dev/media/gSw59a4.gif'),
    ('QTXKWPh', 'Puxada Bíceps na Polia', 'https://static.exercisedb.dev/media/QTXKWPh.gif'),
    ('wPypxFY', 'Inclinação Lateral de Tronco na Polia', 'https://static.exercisedb.dev/media/wPypxFY.gif'),
    ('kj3hy6W', 'Rosca Scott Pegada Invertida na Máquina', 'https://static.exercisedb.dev/media/kj3hy6W.gif'),
    ('UDm6cGl', 'Desenvolvimento Gangorra com Kettlebell', 'https://static.exercisedb.dev/media/UDm6cGl.gif'),
    ('vtusOWT', 'Supino no Solo Unilateral com Barra', 'https://static.exercisedb.dev/media/vtusOWT.gif'),
    ('ffQsyBj', 'Rosca Unilateral em Pé com Halter', 'https://static.exercisedb.dev/media/ffQsyBj.gif'),
    ('XeMvLgE', 'Corporal Serra no Rolo', 'https://static.exercisedb.dev/media/XeMvLgE.gif'),
    ('ZXnjcOQ', 'Rosca Scott Invertida Unilateral na Polia', 'https://static.exercisedb.dev/media/ZXnjcOQ.gif'),
    ('mbkgB44', 'Abdominal Canivete', 'https://static.exercisedb.dev/media/mbkgB44.gif'),
    ('1gFNTZV', 'Agachamento com Salto com Barra', 'https://static.exercisedb.dev/media/1gFNTZV.gif'),
    ('bZq4bwK', 'Paralelas Tríceps com Peso', 'https://static.exercisedb.dev/media/bZq4bwK.gif'),
    ('VjYliFZ', 'Tríceps Pulley Pegada Invertida', 'https://static.exercisedb.dev/media/VjYliFZ.gif'),
    ('XFc3vpY', 'Rosca Bíceps Sentada com Faixa Elástica', 'https://static.exercisedb.dev/media/XFc3vpY.gif'),
    ('xnInPfE', 'Extensão Abdominal na Roda em Pé com Barra', 'https://static.exercisedb.dev/media/xnInPfE.gif'),
    ('SpYC0Kp', 'Supino Reto com Halteres', 'https://static.exercisedb.dev/media/SpYC0Kp.gif'),
    ('XUUD0Fs', 'Remada Posterior Deitada Deltoide com Halteres', 'https://static.exercisedb.dev/media/XUUD0Fs.gif'),
    ('KHGNa16', 'Supino Declinado Unilateral na Polia', 'https://static.exercisedb.dev/media/KHGNa16.gif'),
    ('Fhdtwf3', 'Remada Curvada Unilateral na Máquina', 'https://static.exercisedb.dev/media/Fhdtwf3.gif'),
    ('xiA6lRr', 'Rosca Bíceps Sentada com Halteres', 'https://static.exercisedb.dev/media/xiA6lRr.gif'),
    ('PNtsX17', 'Remada Alta Sentada Pegada Supinada na Polia', 'https://static.exercisedb.dev/media/PNtsX17.gif'),
    ('1YB40kg', 'Flexão de Braços Inclinada Pegada Fechada', 'https://static.exercisedb.dev/media/1YB40kg.gif'),
    ('cwsAI4G', 'Encolhimento de Ombros Declinado com Halteres', 'https://static.exercisedb.dev/media/cwsAI4G.gif'),
    ('t8iSghb', 'Avanço com Barra', 'https://static.exercisedb.dev/media/t8iSghb.gif'),
    ('aqvSOQE', 'Crucifixo Invertido Cruzado na Polia', 'https://static.exercisedb.dev/media/aqvSOQE.gif'),
    ('dCPESfR', 'Desenvolvimento Bradford em Pé com Barra', 'https://static.exercisedb.dev/media/dCPESfR.gif'),
    ('f7Y9eDZ', 'Agachamento com Desenvolvimento com Barra', 'https://static.exercisedb.dev/media/f7Y9eDZ.gif'),
    ('r5DgrW9', 'Agachamento Apoiado com Halteres', 'https://static.exercisedb.dev/media/r5DgrW9.gif'),
    ('JhYSVwT', 'Extensão de Tríceps Sentada no Banco com Halteres', 'https://static.exercisedb.dev/media/JhYSVwT.gif'),
    ('7saC5zz', 'Crucifixo Declinado na Polia', 'https://static.exercisedb.dev/media/7saC5zz.gif'),
    ('gfk9kD4', 'Agachamento Overhead com Barra', 'https://static.exercisedb.dev/media/gfk9kD4.gif'),
    ('DotAgEF', 'Supino Declinado Pegada Invertida com Barra', 'https://static.exercisedb.dev/media/DotAgEF.gif'),
    ('xmM75XG', 'Abdominal Acima da Cabeça com Peso (na Bola Suíça)', 'https://static.exercisedb.dev/media/xmM75XG.gif'),
    ('i11JWU7', 'Extensão de Tríceps Acima da Cabeça Unilateral em Pé Pegada Invertida na Polia', 'https://static.exercisedb.dev/media/i11JWU7.gif'),
    ('IeTIEqg', 'Agachamento Frontal Cruzado com Barra', 'https://static.exercisedb.dev/media/IeTIEqg.gif'),
    ('M72BExt', 'Rotação de Quadril Unilateral na Bola Suíça', 'https://static.exercisedb.dev/media/M72BExt.gif'),
    ('GUT8I22', 'Levantamento Terra na Máquina', 'https://static.exercisedb.dev/media/GUT8I22.gif'),
    ('yU7w7CA', 'Alongamento Lombar na Bola Suíça', 'https://static.exercisedb.dev/media/yU7w7CA.gif'),
    ('zHEpuuc', 'Flexão de Pernas Inversa na Polia', 'https://static.exercisedb.dev/media/zHEpuuc.gif'),
    ('ykA5tU7', 'Alongamento Peitoral na Bola Suíça', 'https://static.exercisedb.dev/media/ykA5tU7.gif'),
    ('4cWjYEN', 'Flexão de Braços na Bola Suíça Pegada Estreita', 'https://static.exercisedb.dev/media/4cWjYEN.gif'),
    ('HBYyX94', 'Afundo com Barra', 'https://static.exercisedb.dev/media/HBYyX94.gif'),
    ('KtRomty', 'Extensão Abdominal na Roda em Pé com Roda', 'https://static.exercisedb.dev/media/KtRomty.gif'),
    ('Snj1wSv', 'Flexão de Braços Pliométrica', 'https://static.exercisedb.dev/media/Snj1wSv.gif'),
    ('y5p0H8a', 'Corrida na Esteira', 'https://static.exercisedb.dev/media/y5p0H8a.gif'),
    ('zd4P4B2', 'Supino para Tríceps Stalder', 'https://static.exercisedb.dev/media/zd4P4B2.gif'),
    ('3s4NnTh', 'Rosca Bíceps em Pé com Halteres', 'https://static.exercisedb.dev/media/3s4NnTh.gif'),
    ('tZkGYZ9', 'Abdominal Bicicleta com Elástico', 'https://static.exercisedb.dev/media/tZkGYZ9.gif'),
    ('bTpEUcm', 'Agachamento Livre Barra Baixa', 'https://static.exercisedb.dev/media/bTpEUcm.gif'),
    ('OmQ8w0p', 'Remada Palma Rotacional na Polia', 'https://static.exercisedb.dev/media/OmQ8w0p.gif'),
    ('CvPn9WV', 'Puxada em Pé na Polia (Corda)', 'https://static.exercisedb.dev/media/CvPn9WV.gif'),
    ('TUZLh71', 'Agachamento com Elástico', 'https://static.exercisedb.dev/media/TUZLh71.gif'),
    ('6sMAmNv', 'Rosca Aranha Invertida com Halteres', 'https://static.exercisedb.dev/media/6sMAmNv.gif'),
    ('75Bgtjy', 'Agachamento Profundo', 'https://static.exercisedb.dev/media/75Bgtjy.gif'),
    ('945zpRg', 'Supino Pegada Invertida Aberta com Barra', 'https://static.exercisedb.dev/media/945zpRg.gif'),
    ('Am02iPd', 'Crucifixo Unilateral (1 Braço) na Bola Suíça', 'https://static.exercisedb.dev/media/Am02iPd.gif'),
    ('7vG5o25', 'Remada Apoiada no Banco Inclinado com Halteres', 'https://static.exercisedb.dev/media/7vG5o25.gif'),
    ('BIb1tGo', 'Rosca Unilateral em Pé com Halter (no Banco Inclinado)', 'https://static.exercisedb.dev/media/BIb1tGo.gif'),
    ('AQIhRjM', 'Cotovelo para Joelho Deitado', 'https://static.exercisedb.dev/media/AQIhRjM.gif'),
    ('cALKspW', 'Remada Alta na Polia', 'https://static.exercisedb.dev/media/cALKspW.gif'),
    ('tFGKm99', 'Alongamento de Flexor de Quadril e Quadríceps', 'https://static.exercisedb.dev/media/tFGKm99.gif'),
    ('9WTm7dq', 'Paralelas (Peitoral)', 'https://static.exercisedb.dev/media/9WTm7dq.gif'),
    ('Gu2rNJd', 'Agachamento na Cadeira no Smith', 'https://static.exercisedb.dev/media/Gu2rNJd.gif'),
    ('HjdqmZa', 'Barra Fixa Supinada Unilateral', 'https://static.exercisedb.dev/media/HjdqmZa.gif'),
    ('OAguZoG', 'Rosca Scott Pegada Martelo na Máquina', 'https://static.exercisedb.dev/media/OAguZoG.gif'),
    ('bBi35y3', 'Desenvolvimento Alternado em Pé com Halteres', 'https://static.exercisedb.dev/media/bBi35y3.gif'),
    ('Z5YStHW', 'Alongamento Acima da Cabeça Tríceps', 'https://static.exercisedb.dev/media/Z5YStHW.gif'),
    ('JsOV1SU', 'Muscle-Up com Peso', 'https://static.exercisedb.dev/media/JsOV1SU.gif'),
    ('7B4F5nZ', 'Panturrilha no Leg Press na Máquina', 'https://static.exercisedb.dev/media/7B4F5nZ.gif'),
    ('CfKsRbG', 'Rosca Alternada com Halteres (com Apoio de Braço)', 'https://static.exercisedb.dev/media/CfKsRbG.gif'),
    ('I1OBLnn', 'Supino Isométrico SVEND com Peso', 'https://static.exercisedb.dev/media/I1OBLnn.gif'),
    ('RYcV1kH', 'Afundo Reverso com Salto na Barra', 'https://static.exercisedb.dev/media/RYcV1kH.gif'),
    ('v3vLFW0', 'Flexão de Braços Pegada Fechada (Ajoelhado)', 'https://static.exercisedb.dev/media/v3vLFW0.gif'),
    ('RqOtqD7', 'Abdominal Invertido na Polia', 'https://static.exercisedb.dev/media/RqOtqD7.gif'),
    ('uKyN64F', 'Agachamento Unilateral com Barra', 'https://static.exercisedb.dev/media/uKyN64F.gif'),
    ('YtaCTYl', 'Rosca de Punho Unilateral Sentada Neutro com Halter', 'https://static.exercisedb.dev/media/YtaCTYl.gif'),
    ('3ZflifB', 'Tríceps Pulley na Polia', 'https://static.exercisedb.dev/media/3ZflifB.gif'),
    ('LYJodFS', 'Inclinação Prancha Avançada', 'https://static.exercisedb.dev/media/LYJodFS.gif'),
    ('9Tkqa9O', 'Moinho com Kettlebell', 'https://static.exercisedb.dev/media/9Tkqa9O.gif'),
    ('cALkHHX', 'Ferro Cruzado com Halteres', 'https://static.exercisedb.dev/media/cALkHHX.gif'),
    ('b6hQYMb', 'Rosca Scott na Máquina', 'https://static.exercisedb.dev/media/b6hQYMb.gif'),
    ('4Jt8QsQ', 'Flexão de Braços no Inferior', 'https://static.exercisedb.dev/media/4Jt8QsQ.gif'),
    ('HfqciZF', 'Pernas Afastadas Maltês', 'https://static.exercisedb.dev/media/HfqciZF.gif'),
    ('nFc4FyV', 'Rosca Bíceps Invertida com Halteres', 'https://static.exercisedb.dev/media/nFc4FyV.gif'),
    ('5eLRITT', 'Stiff com Halteres', 'https://static.exercisedb.dev/media/5eLRITT.gif'),
    ('7OeHptV', 'Barra Fixa Supinada em Pé no Gráviton', 'https://static.exercisedb.dev/media/7OeHptV.gif'),
    ('RgJDRR1', 'Remada Alta Pegada Aberta com Barra', 'https://static.exercisedb.dev/media/RgJDRR1.gif'),
    ('U7D9Fx3', 'Extensão de Tríceps Inclinada Bilateral com Halteres', 'https://static.exercisedb.dev/media/U7D9Fx3.gif'),
    ('qcNN2FN', 'Glúteos Elevações', 'https://static.exercisedb.dev/media/qcNN2FN.gif'),
    ('mpKZGWz', 'Tríceps Testa com Halteres', 'https://static.exercisedb.dev/media/mpKZGWz.gif'),
    ('0xDpB4L', 'Abdução de Quadril Sentada com Faixa Elástica', 'https://static.exercisedb.dev/media/0xDpB4L.gif'),
    ('x825CZm', 'Elevação Lateral Posterior Sentada na Polia', 'https://static.exercisedb.dev/media/x825CZm.gif'),
    ('wf24o8S', 'Remada Bilateral com Kettlebell', 'https://static.exercisedb.dev/media/wf24o8S.gif'),
    ('Ln9iTbU', 'Elevação Posterior de Ombros com Barra', 'https://static.exercisedb.dev/media/Ln9iTbU.gif'),
    ('CJwa0vD', 'Extensão de Tríceps Unilateral em Pé Curvada com Halter', 'https://static.exercisedb.dev/media/CJwa0vD.gif'),
    ('rDAiRf9', 'Supino Inclinado Unilateral com Halter', 'https://static.exercisedb.dev/media/rDAiRf9.gif'),
    ('XDOiFns', 'Panturrilha para Frente Angulado na Máquina', 'https://static.exercisedb.dev/media/XDOiFns.gif'),
    ('niXESDw', 'Agachamento com Rosca Bíceps com Halteres', 'https://static.exercisedb.dev/media/niXESDw.gif'),
    ('aee2Fcj', 'Rosca Bíceps com Barra (com Apoio de Braço)', 'https://static.exercisedb.dev/media/aee2Fcj.gif'),
    ('iZop9xO', 'Tríceps Testa com Barra', 'https://static.exercisedb.dev/media/iZop9xO.gif'),
    ('4LIG9xr', 'Rosca Scott Invertida com Barra', 'https://static.exercisedb.dev/media/4LIG9xr.gif'),
    ('xUwnBMT', 'Desenvolvimento Sentado no Smith', 'https://static.exercisedb.dev/media/xUwnBMT.gif'),
    ('pM07UxU', 'Subida na Barra (Muscle-Up) com Impulso', 'https://static.exercisedb.dev/media/pM07UxU.gif'),
    ('rWoBmi5', 'Paralelas Coreana', 'https://static.exercisedb.dev/media/rWoBmi5.gif'),
    ('oHsrypV', 'Cadeira Adutora', 'https://static.exercisedb.dev/media/oHsrypV.gif'),
    ('i6LWjok', 'Pullover com Barra', 'https://static.exercisedb.dev/media/i6LWjok.gif'),
    ('H1XAdpk', 'Rosca Bíceps no BOSU V Sentado com Halteres', 'https://static.exercisedb.dev/media/H1XAdpk.gif'),
    ('9XjtHvS', 'Pullover com Halter', 'https://static.exercisedb.dev/media/9XjtHvS.gif'),
    ('D5yqP2p', 'Paralelas (Tríceps) Pegada Pronada na Máquina', 'https://static.exercisedb.dev/media/D5yqP2p.gif'),
    ('YZ4961r', 'Completo Prancha Avançada', 'https://static.exercisedb.dev/media/YZ4961r.gif'),
    ('SLKj2pX', 'Abdominal Casulo', 'https://static.exercisedb.dev/media/SLKj2pX.gif'),
    ('jTkSc6o', 'Quadril Lateral (nas Paralelas)', 'https://static.exercisedb.dev/media/jTkSc6o.gif'),
    ('XhfS1DZ', 'Alongamento Fibulares', 'https://static.exercisedb.dev/media/XhfS1DZ.gif'),
    ('BReCuOn', 'Remada Agachando com Peso Corporal (com Toalha)', 'https://static.exercisedb.dev/media/BReCuOn.gif'),
    ('XVzF3iZ', 'Rosca Bíceps Deitada Deitado com Halteres', 'https://static.exercisedb.dev/media/XVzF3iZ.gif'),
    ('qaZVsGk', 'Calcanhar Toques Alternado', 'https://static.exercisedb.dev/media/qaZVsGk.gif'),
    ('XgWyAiA', 'Paralelas (Peitoral) (na Estação de Barra Fixa)', 'https://static.exercisedb.dev/media/XgWyAiA.gif'),
    ('oROuvrX', 'Remada Unilateral na Máquina', 'https://static.exercisedb.dev/media/oROuvrX.gif'),
    ('84sESNy', 'Rosca Bíceps Unilateral Sentada na Bola Suíça com Perna Elevado com Halter', 'https://static.exercisedb.dev/media/84sESNy.gif'),
    ('EmlJR2y', 'Rosca Inclinada Unilateral em Pé no Banco com Halter', 'https://static.exercisedb.dev/media/EmlJR2y.gif'),
    ('isofgzg', 'Alongamento Costas no Rolo', 'https://static.exercisedb.dev/media/isofgzg.gif'),
    ('IENzBdA', 'Rosca Arrastada com Barra', 'https://static.exercisedb.dev/media/IENzBdA.gif'),
    ('PDaMuyV', 'Supino Inclinado Unilateral com Halter (Peito)', 'https://static.exercisedb.dev/media/PDaMuyV.gif'),
    ('rEhi2o5', 'Supinação Deitado no Solo com Halteres', 'https://static.exercisedb.dev/media/rEhi2o5.gif'),
    ('OM46QHm', 'Puxada Através na Polia (Corda)', 'https://static.exercisedb.dev/media/OM46QHm.gif'),
    ('TVdivgY', 'Supino Inclinado Alternado com Halteres', 'https://static.exercisedb.dev/media/TVdivgY.gif'),
    ('TXtXc84', 'Abdominal Invertido Encolhimento na Polia', 'https://static.exercisedb.dev/media/TXtXc84.gif'),
    ('euI1BwR', 'Agachamento Explosivo com Barra', 'https://static.exercisedb.dev/media/euI1BwR.gif'),
    ('ykHcWme', 'Panturrilha no Leg Press Perna na Máquina', 'https://static.exercisedb.dev/media/ykHcWme.gif'),
    ('0S75mYG', 'Panturrilha Unilateral Sentada no Smith', 'https://static.exercisedb.dev/media/0S75mYG.gif'),
    ('Y5X65IB', 'Rosca Pegada Invertida com Barra W', 'https://static.exercisedb.dev/media/Y5X65IB.gif'),
    ('EcaV7aL', 'Supino para Tríceps Deitado Pegada Fechada com Barra', 'https://static.exercisedb.dev/media/EcaV7aL.gif'),
    ('EZeDVzO', 'Abdominal Completo Declinado com Peso', 'https://static.exercisedb.dev/media/EZeDVzO.gif'),
    ('SSsBDwB', 'Avanço Posterior com Halteres', 'https://static.exercisedb.dev/media/SSsBDwB.gif'),
    ('2qTvJAZ', 'Rosca de Punho em Pé Costas com Barra', 'https://static.exercisedb.dev/media/2qTvJAZ.gif'),
    ('FxhcxUW', 'Panturrilha Unilateral Sentada Pegada Martelo com Halter', 'https://static.exercisedb.dev/media/FxhcxUW.gif'),
    ('u0pLNgz', 'Panturrilha no Leg Press Unilateral Perna na Máquina', 'https://static.exercisedb.dev/media/u0pLNgz.gif'),
    ('RoV1Rfa', 'Alongamento Sentado Peitoral Maior com Bola Assistido', 'https://static.exercisedb.dev/media/RoV1Rfa.gif'),
    ('1LVFcEn', 'Alongamento Panturrilha com Corda', 'https://static.exercisedb.dev/media/1LVFcEn.gif'),
    ('kmVVAfu', 'Rosca Concentrada com Elástico', 'https://static.exercisedb.dev/media/kmVVAfu.gif'),
    ('2kr2lWy', 'Flexão de Braços (no BOSU)', 'https://static.exercisedb.dev/media/2kr2lWy.gif'),
    ('oZjMu1t', 'Com Pneu Virada', 'https://static.exercisedb.dev/media/oZjMu1t.gif'),
    ('BU15nH4', 'Rosca Alternada com Halteres', 'https://static.exercisedb.dev/media/BU15nH4.gif'),
    ('LWuA3aZ', 'Rosca em Pé Pegada Invertida com Barra', 'https://static.exercisedb.dev/media/LWuA3aZ.gif'),
    ('TiaZTxx', 'Rosca Sentada com Halteres', 'https://static.exercisedb.dev/media/TiaZTxx.gif'),
    ('c9MnDRp', 'Elevação com Halteres', 'https://static.exercisedb.dev/media/c9MnDRp.gif'),
    ('PsVS1QP', 'Arremesso Acima da Cabeça Recepção com Bola Medicinal', 'https://static.exercisedb.dev/media/PsVS1QP.gif'),
    ('P9GFBME', 'Flexão de Braços Aranha Deslocamento', 'https://static.exercisedb.dev/media/P9GFBME.gif'),
    ('W6PxUkg', 'Tríceps Coice com Halter', 'https://static.exercisedb.dev/media/W6PxUkg.gif'),
    ('lHeUULr', 'Stiff com Coluna Neutra no Elástico', 'https://static.exercisedb.dev/media/lHeUULr.gif'),
    ('S9zHIvU', 'Remada Posterior Deltoide com Barra', 'https://static.exercisedb.dev/media/S9zHIvU.gif'),
    ('tnaj0mT', 'Balanço 360', 'https://static.exercisedb.dev/media/tnaj0mT.gif'),
    ('T2mxWqc', 'Barra Fixa Supinada', 'https://static.exercisedb.dev/media/T2mxWqc.gif'),
    ('gH5fRsC', 'Elevação Frontal Alternada Sentada com Halteres', 'https://static.exercisedb.dev/media/gH5fRsC.gif'),
    ('AR0ig3o', 'Abdominal Completo Perna (Joelhos Flexionados)', 'https://static.exercisedb.dev/media/AR0ig3o.gif'),
    ('s999Hdo', 'Rosca Bíceps Unilateral Sentada na Bola Suíça com Halter', 'https://static.exercisedb.dev/media/s999Hdo.gif'),
    ('wpbD28t', 'Flexão de Braços Lateral', 'https://static.exercisedb.dev/media/wpbD28t.gif'),
    ('V4ryaZa', 'Rosca Pegada Fechada com Barra W', 'https://static.exercisedb.dev/media/V4ryaZa.gif'),
    ('lCKm4Rs', 'Elevação de Pernas Deitado (Peito Apoiado) na Bola Suíça', 'https://static.exercisedb.dev/media/lCKm4Rs.gif'),
    ('7w6i0vE', 'Supino Alternado no Solo com Kettlebell', 'https://static.exercisedb.dev/media/7w6i0vE.gif'),
    ('nnmCTLN', 'Flexão de Pernas Ajoelhada na Máquina', 'https://static.exercisedb.dev/media/nnmCTLN.gif'),
    ('2Pya1cP', 'Supino Declinado na Polia', 'https://static.exercisedb.dev/media/2Pya1cP.gif'),
    ('UDlhcO8', 'Remada Alta com Barra', 'https://static.exercisedb.dev/media/UDlhcO8.gif'),
    ('n5cWCsI', 'Elevação Lateral Unilateral com Halter', 'https://static.exercisedb.dev/media/n5cWCsI.gif'),
    ('QfAKy1G', 'Desenvolvimento Cubano com Halteres', 'https://static.exercisedb.dev/media/QfAKy1G.gif'),
    ('11wrviz', 'Limpador Abdominal Isométrico', 'https://static.exercisedb.dev/media/11wrviz.gif'),
    ('B3Rxp6L', 'Abertura Inclinado com Halteres', 'https://static.exercisedb.dev/media/B3Rxp6L.gif'),
    ('faHKVkK', 'Rosca Bíceps em Pé Pegada Aberta com Barra', 'https://static.exercisedb.dev/media/faHKVkK.gif'),
    ('oR7O9LW', 'Agachamento Livre com Barra (Ajoelhado)', 'https://static.exercisedb.dev/media/oR7O9LW.gif'),
    ('SJAA2IQ', 'Rosca de Punho Pegada Supinada no Banco com Barra', 'https://static.exercisedb.dev/media/SJAA2IQ.gif'),
    ('nFUwqG6', 'Remada Posterior Deltoide no Smith', 'https://static.exercisedb.dev/media/nFUwqG6.gif'),
    ('s34Y4LR', 'Rotação de Tronco Sentada com Peso (na Bola Suíça)', 'https://static.exercisedb.dev/media/s34Y4LR.gif'),
    ('bZGHsAZ', 'Remada Invertida', 'https://static.exercisedb.dev/media/bZGHsAZ.gif'),
    ('vAwm6rK', 'Supino na Polia (Bola Suíça)', 'https://static.exercisedb.dev/media/vAwm6rK.gif'),
    ('OTgkHwR', 'Extensão de Tríceps Declinada com Halteres', 'https://static.exercisedb.dev/media/OTgkHwR.gif'),
    ('otqIxU4', 'Rosca Bíceps Deitada na Polia', 'https://static.exercisedb.dev/media/otqIxU4.gif'),
    ('d960PgE', 'Bom Dia Sentado com Barra', 'https://static.exercisedb.dev/media/d960PgE.gif'),
    ('GWoKnIm', 'Agachamento Cossaco com Carga', 'https://static.exercisedb.dev/media/GWoKnIm.gif'),
    ('eOG0r6v', 'Rosca Inversa na Polia', 'https://static.exercisedb.dev/media/eOG0r6v.gif'),
    ('dzz6BiV', 'Agachamento Sumô no Smith', 'https://static.exercisedb.dev/media/dzz6BiV.gif'),
    ('U5INZY6', 'Puxada Unilateral na Polia', 'https://static.exercisedb.dev/media/U5INZY6.gif'),
    ('ae9UoXQ', 'Rosca Inclinada com Halteres', 'https://static.exercisedb.dev/media/ae9UoXQ.gif'),
    ('y5U5B9Y', 'Rosca Scott Zottman com Halteres', 'https://static.exercisedb.dev/media/y5U5B9Y.gif'),
    ('VedGSby', 'Flexão de Posteriores Assistida', 'https://static.exercisedb.dev/media/VedGSby.gif'),
    ('pQ0Mx1Z', 'Bandeira', 'https://static.exercisedb.dev/media/pQ0Mx1Z.gif'),
    ('AX1kB0o', 'Rotação de Tronco Quadril', 'https://static.exercisedb.dev/media/AX1kB0o.gif'),
    ('1xHyxys', 'Extensão de Tríceps Acima da Cabeça Alta na Polia', 'https://static.exercisedb.dev/media/1xHyxys.gif'),
    ('OVIKwsd', 'Extensão de Tríceps Inclinada com Halteres', 'https://static.exercisedb.dev/media/OVIKwsd.gif'),
    ('YwnI4ja', 'Rosca em Pé Interno na Polia', 'https://static.exercisedb.dev/media/YwnI4ja.gif'),
    ('rseLfH3', 'Supino Unilateral no Solo Estendido com Kettlebell', 'https://static.exercisedb.dev/media/rseLfH3.gif'),
    ('W31mMjd', 'Afundo Lateral com Barra', 'https://static.exercisedb.dev/media/W31mMjd.gif'),
    ('jFtipLl', 'Agachamento no Smith', 'https://static.exercisedb.dev/media/jFtipLl.gif'),
    ('PrQbjvB', 'Arrancada de Corrida', 'https://static.exercisedb.dev/media/PrQbjvB.gif'),
    ('LLNh6q5', 'Crucifixo Inclinado Unilateral na Bola Suíça', 'https://static.exercisedb.dev/media/LLNh6q5.gif'),
    ('yCvYdi7', 'Desenvolvimento Militar Lateral Unilateral com Kettlebell', 'https://static.exercisedb.dev/media/yCvYdi7.gif'),
    ('uTv34oq', 'Remada em Pé com Peso Corporal (com Toalha)', 'https://static.exercisedb.dev/media/uTv34oq.gif'),
    ('X6ytgYZ', 'Crucifixo Posterior Lateral com Halteres', 'https://static.exercisedb.dev/media/X6ytgYZ.gif'),
    ('w4dLzSx', 'Crucifixo Declinado Unilateral Peitoral na Polia', 'https://static.exercisedb.dev/media/w4dLzSx.gif'),
    ('Hx1WC8I', 'Extensão de Tríceps Inclinada na Polia', 'https://static.exercisedb.dev/media/Hx1WC8I.gif'),
    ('BCGQ6J5', 'Rosca Pegada Fechada na Polia', 'https://static.exercisedb.dev/media/BCGQ6J5.gif'),
    ('GKEH6jj', 'Supino Inclinado Unilateral na Polia', 'https://static.exercisedb.dev/media/GKEH6jj.gif'),
    ('dG5Smob', 'Arranco', 'https://static.exercisedb.dev/media/dG5Smob.gif'),
    ('4ievMJ9', 'Extensão de Tríceps Sentada Curvada com Halteres', 'https://static.exercisedb.dev/media/4ievMJ9.gif'),
    ('aXcUyKb', 'Arranco Unilateral com Kettlebell', 'https://static.exercisedb.dev/media/aXcUyKb.gif'),
    ('Bg5JKSH', 'Supino Inclinado Unilateral na Bola Suíça', 'https://static.exercisedb.dev/media/Bg5JKSH.gif'),
    ('mExgrF9', 'Barra Fixa Pronada no Banco', 'https://static.exercisedb.dev/media/mExgrF9.gif'),
    ('gEyURal', 'Levantamento Terra Unilateral com Barra', 'https://static.exercisedb.dev/media/gEyURal.gif'),
    ('aWedzZX', 'Ponte de Glúteo no Banco Bilateral Pernas', 'https://static.exercisedb.dev/media/aWedzZX.gif'),
    ('7Ba7bQ2', 'Arremesso Bilateral com Kettlebell', 'https://static.exercisedb.dev/media/7Ba7bQ2.gif'),
    ('JsKq9so', 'Supino Pegada Aberta com Barra', 'https://static.exercisedb.dev/media/JsKq9so.gif'),
    ('53Ttlck', 'Elevação Lateral Posterior Deitada com Halteres', 'https://static.exercisedb.dev/media/53Ttlck.gif'),
    ('xXm4nYq', 'Crucifixo Declinado com Halteres', 'https://static.exercisedb.dev/media/xXm4nYq.gif'),
    ('gscGLOU', 'Rosca Bíceps Lateral Deitada com Peso Corporal', 'https://static.exercisedb.dev/media/gscGLOU.gif'),
    ('5WiFcYk', 'Avanço com Balanço de Carga', 'https://static.exercisedb.dev/media/5WiFcYk.gif'),
    ('F7vjXqT', 'Flexão de Braços Inclinada (na Caixa)', 'https://static.exercisedb.dev/media/F7vjXqT.gif'),
    ('v3xmPAR', 'Peck Deck (Crucifixo na Máquina)', 'https://static.exercisedb.dev/media/v3xmPAR.gif'),
    ('yg8Totb', 'Extensão de Tríceps Deitada Costas Cabeça com Barra', 'https://static.exercisedb.dev/media/yg8Totb.gif'),
    ('Gxg9lDc', 'Extensão Abdominal na Roda no Banco com Barra', 'https://static.exercisedb.dev/media/Gxg9lDc.gif'),
    ('eOCOwIR', 'Supino para Tríceps Deitado Cotovelo com Halteres', 'https://static.exercisedb.dev/media/eOCOwIR.gif'),
    ('PG1kcIb', 'Supino Inclinado Pegada Martelo com Halteres', 'https://static.exercisedb.dev/media/PG1kcIb.gif'),
    ('OYFhXVD', 'Barra Fixa Pronada Posterior Pegada Aberta', 'https://static.exercisedb.dev/media/OYFhXVD.gif'),
    ('6e2DcYX', 'Elevação Inclinada Ombro com Halteres', 'https://static.exercisedb.dev/media/6e2DcYX.gif'),
    ('gtO1ErP', 'Tríceps Banco (Pés Elevados) com Peso', 'https://static.exercisedb.dev/media/gtO1ErP.gif'),
    ('Lt3iWnf', 'Crucifixo na Bola Suíça com Halteres', 'https://static.exercisedb.dev/media/Lt3iWnf.gif'),
    ('8fgqP5a', 'Rosca Concentrada Unilateral em Pé com Halter', 'https://static.exercisedb.dev/media/8fgqP5a.gif'),
    ('kjJ3VoQ', 'Abdominal (Mãos Acima da Cabeça)', 'https://static.exercisedb.dev/media/kjJ3VoQ.gif'),
    ('y8bYM8w', 'Afundo com Elástico', 'https://static.exercisedb.dev/media/y8bYM8w.gif'),
    ('j74M6Zn', 'Panturrilha na Parede na Bola Suíça (Bola entre os Joelhos)', 'https://static.exercisedb.dev/media/j74M6Zn.gif'),
    ('IMRsOCn', 'Arremesso Olímpico em Agachamento', 'https://static.exercisedb.dev/media/IMRsOCn.gif'),
    ('yq3GAJX', 'Mãos Entrelaçadas Circular Ponta dos Pés Toque Invertido', 'https://static.exercisedb.dev/media/yq3GAJX.gif'),
    ('HYe1ZqR', 'Crucifixo Inclinado na Bola Suíça (Halteres)', 'https://static.exercisedb.dev/media/HYe1ZqR.gif'),
    ('dB07vDu', 'Lateral Unilateral Curvado na Polia', 'https://static.exercisedb.dev/media/dB07vDu.gif'),
    ('pP8wP2P', 'Supino Pegada Neutra com Halteres', 'https://static.exercisedb.dev/media/pP8wP2P.gif'),
    ('wi2H9QX', 'Supino Declinado Pegada Aberta no Smith', 'https://static.exercisedb.dev/media/wi2H9QX.gif'),
    ('G70mEAJ', 'Barra Fixa Supinada (Pegada Neutra Fechada)', 'https://static.exercisedb.dev/media/G70mEAJ.gif'),
    ('HJ63mSO', 'Extensão de Tríceps Deitada Pegada Fechada com Barra', 'https://static.exercisedb.dev/media/HJ63mSO.gif'),
    ('KHPZL0b', 'Desenvolvimento Alternado na Polia', 'https://static.exercisedb.dev/media/KHPZL0b.gif'),
    ('vYk8lqw', 'Elevação Lateral Inclinada Posterior com Halteres', 'https://static.exercisedb.dev/media/vYk8lqw.gif'),
    ('RKjH6Lt', 'Ponte Lateral', 'https://static.exercisedb.dev/media/RKjH6Lt.gif'),
    ('CQHoDm0', 'Extensão de Tríceps Declinada com Barra W', 'https://static.exercisedb.dev/media/CQHoDm0.gif'),
    ('6HmFgmx', 'Panturrilha em Pé (na Escada)', 'https://static.exercisedb.dev/media/6HmFgmx.gif'),
    ('vBNyir7', 'Rosca Scott Pegada Invertida com Barra W', 'https://static.exercisedb.dev/media/vBNyir7.gif'),
    ('FVM1AUZ', 'Remada Cavalinho Pegada Supinada', 'https://static.exercisedb.dev/media/FVM1AUZ.gif'),
    ('6FMU51h', 'Agachamento Semi', 'https://static.exercisedb.dev/media/6FMU51h.gif'),
    ('qKBpF7I', 'Ponte de Glúteo com Barra', 'https://static.exercisedb.dev/media/qKBpF7I.gif'),
    ('UVL20oz', 'Abdominal com Elevação de Carga', 'https://static.exercisedb.dev/media/UVL20oz.gif'),
    ('VQ3sNCn', 'Tríceps Coice Unilateral Sentado com Halter', 'https://static.exercisedb.dev/media/VQ3sNCn.gif'),
    ('j9Q5crt', 'Caminhada no Escada', 'https://static.exercisedb.dev/media/j9Q5crt.gif'),
    ('LsZkfU6', 'Rosca de Punho Invertida com Barra', 'https://static.exercisedb.dev/media/LsZkfU6.gif'),
    ('f38OEuO', 'Alongamento Ajoelhado Dorsal', 'https://static.exercisedb.dev/media/f38OEuO.gif'),
    ('6CKUx7o', 'Extensão de Tríceps Deitada Pegada Fechada Atrás Cabeça com Barra W', 'https://static.exercisedb.dev/media/6CKUx7o.gif'),
    ('DEEqoI2', 'Alongamento Tibial Anterior', 'https://static.exercisedb.dev/media/DEEqoI2.gif'),
    ('rQhGcin', 'Sapo Prancha Avançada', 'https://static.exercisedb.dev/media/rQhGcin.gif'),
    ('v1qBec9', 'Elevação Lateral Posterior com Halteres', 'https://static.exercisedb.dev/media/v1qBec9.gif'),
    ('ufaxB52', 'Flexão de Braços Pegada Fechada com Elástico', 'https://static.exercisedb.dev/media/ufaxB52.gif'),
    ('BkxB8LW', 'Desenvolvimento Sentado com Kettlebell', 'https://static.exercisedb.dev/media/BkxB8LW.gif'),
    ('bpJL2Qs', 'Extensão de Tríceps Pronação Pegada com Halteres', 'https://static.exercisedb.dev/media/bpJL2Qs.gif'),
    ('JF8AkMX', 'Arqueiro em Pé', 'https://static.exercisedb.dev/media/JF8AkMX.gif'),
    ('WL4EmxJ', 'Prancha Lateral com Abdução de Quadril', 'https://static.exercisedb.dev/media/WL4EmxJ.gif'),
    ('FkBIE6a', 'Femoral Deitado com Halteres', 'https://static.exercisedb.dev/media/FkBIE6a.gif'),
    ('K1vlode', 'Paralelas com Peso (Tríceps)', 'https://static.exercisedb.dev/media/K1vlode.gif'),
    ('qx4fgX7', 'Afundo Unilateral com Halter', 'https://static.exercisedb.dev/media/qx4fgX7.gif'),
    ('mweqJin', 'Rápido Pés', 'https://static.exercisedb.dev/media/mweqJin.gif'),
    ('DsgkuIt', 'Elevação Lateral com Halteres', 'https://static.exercisedb.dev/media/DsgkuIt.gif'),
    ('9E25EOx', 'Agachamento Afundo', 'https://static.exercisedb.dev/media/9E25EOx.gif'),
    ('LIGZSTA', 'Rosca Martelo Unilateral Deitado (Peito Apoiado) com Halter', 'https://static.exercisedb.dev/media/LIGZSTA.gif'),
    ('Mz6lLcW', 'Avanço com Rosca Bíceps com Halteres', 'https://static.exercisedb.dev/media/Mz6lLcW.gif'),
    ('2kattbR', 'Rosca Aranha com Barra W', 'https://static.exercisedb.dev/media/2kattbR.gif'),
    ('eGDudUV', 'Levantamento Terra na Polia', 'https://static.exercisedb.dev/media/eGDudUV.gif'),
    ('aHDy5O5', 'Elevação com Elástico', 'https://static.exercisedb.dev/media/aHDy5O5.gif'),
    ('BJ0Hz5L', 'Remada Curvada com Halteres', 'https://static.exercisedb.dev/media/BJ0Hz5L.gif'),
    ('Qyk5J3p', 'Rosca Martelo Cruzada com Halteres', 'https://static.exercisedb.dev/media/Qyk5J3p.gif'),
    ('zCgxPbV', 'Puxada com Rotação na Polia', 'https://static.exercisedb.dev/media/zCgxPbV.gif'),
    ('4LoWllp', 'Puxada Pegada Fechada com Tronco Fixo no Elástico', 'https://static.exercisedb.dev/media/4LoWllp.gif'),
    ('gvsWLQw', 'Rosca Concentrada com Halter', 'https://static.exercisedb.dev/media/gvsWLQw.gif'),
    ('bdWcbaU', 'Agachamento Frontal Braços Estendidos', 'https://static.exercisedb.dev/media/bdWcbaU.gif'),
    ('13VW2VO', 'Avanço Profundo com Peso', 'https://static.exercisedb.dev/media/13VW2VO.gif'),
    ('eXMFHww', 'Elevação Lateral no Landmine', 'https://static.exercisedb.dev/media/eXMFHww.gif'),
    ('R1WYG5D', 'Abdominal Invertido em Suspensão', 'https://static.exercisedb.dev/media/R1WYG5D.gif'),
    ('LrV4s90', 'Rosca de Punho na Polia', 'https://static.exercisedb.dev/media/LrV4s90.gif'),
    ('dCJnuVq', 'Arremesso de Peito em 3 Apoios (Bola Medicinal)', 'https://static.exercisedb.dev/media/dCJnuVq.gif'),
    ('3XFdb1Z', 'Rosca Bíceps Agachado na Polia', 'https://static.exercisedb.dev/media/3XFdb1Z.gif'),
    ('ZgsNQ6d', 'Lagarta', 'https://static.exercisedb.dev/media/ZgsNQ6d.gif'),
    ('SzX3uzM', 'Remada Curvada Pegada Supinada com Barra', 'https://static.exercisedb.dev/media/SzX3uzM.gif'),
    ('2ORFMoR', 'Panturrilha Hack', 'https://static.exercisedb.dev/media/2ORFMoR.gif'),
    ('UVo2Qs2', 'Tesoura Vertical Abdominal', 'https://static.exercisedb.dev/media/UVo2Qs2.gif'),
    ('i5cEhka', 'Flexão de Braços Declinada', 'https://static.exercisedb.dev/media/i5cEhka.gif'),
    ('Qqi7bko', 'Barra Fixa Pegada Aberta', 'https://static.exercisedb.dev/media/Qqi7bko.gif'),
    ('1V1gj1u', 'Rosca Concentrada Sentada Pegada Fechada com Barra', 'https://static.exercisedb.dev/media/1V1gj1u.gif'),
    ('qg2PGl6', 'Ponte de Glúteo no Banco Bilateral Pernas com Barra', 'https://static.exercisedb.dev/media/qg2PGl6.gif'),
    ('wEulIzp', 'Elevação Lateral Unilateral na Polia', 'https://static.exercisedb.dev/media/wEulIzp.gif'),
    ('1kB3Wmk', 'Panturrilha Unilateral com Halter', 'https://static.exercisedb.dev/media/1kB3Wmk.gif'),
    ('1qrWgZ2', 'Supino Declinado Pegada Martelo com Halteres', 'https://static.exercisedb.dev/media/1qrWgZ2.gif'),
    ('9pQSkH8', 'Remada Inclinada Bilateral Pegada Invertida no Banco com Halteres', 'https://static.exercisedb.dev/media/9pQSkH8.gif'),
    ('c8f5cSY', 'Adução de Quadril Lateral Deitada', 'https://static.exercisedb.dev/media/c8f5cSY.gif'),
    ('kuXhl0o', 'Pirata Superior Pernas com Kettlebell', 'https://static.exercisedb.dev/media/kuXhl0o.gif'),
    ('H6ETwO9', 'Abdominal Canivete com Elástico', 'https://static.exercisedb.dev/media/H6ETwO9.gif'),
    ('f4xtKBj', 'Barra Fixa Pronada em Pé no Gráviton', 'https://static.exercisedb.dev/media/f4xtKBj.gif'),
    ('7xI5MXA', 'Supino na Polia', 'https://static.exercisedb.dev/media/7xI5MXA.gif'),
    ('10Z2DXU', 'Leg Press 45°', 'https://static.exercisedb.dev/media/10Z2DXU.gif'),
    ('99rWm7w', 'Alongamento Posterior de Coxa', 'https://static.exercisedb.dev/media/99rWm7w.gif'),
    ('trqKQv2', 'Supino Reto no Smith', 'https://static.exercisedb.dev/media/trqKQv2.gif'),
    ('I3tsCnC', 'Elevação de Pernas na Barra Fixa', 'https://static.exercisedb.dev/media/I3tsCnC.gif'),
    ('4hATdoB', 'Rosca Scott Unilateral Pegada Martelo com Corda na Polia', 'https://static.exercisedb.dev/media/4hATdoB.gif'),
    ('61GrD55', 'Rosca Deitada Pegada Fechada na Polia', 'https://static.exercisedb.dev/media/61GrD55.gif'),
    ('xBYcQHj', 'Puxada Supinada na Polia', 'https://static.exercisedb.dev/media/xBYcQHj.gif'),
    ('DQ0cqkT', 'Tríceps Banco Três', 'https://static.exercisedb.dev/media/DQ0cqkT.gif'),
    ('lI7easp', 'Pullover na Bola Suíça Quadril com Halteres', 'https://static.exercisedb.dev/media/lI7easp.gif'),
    ('2dImyQ8', 'Rosca de Punho Sentada Pegada Supinada com Halteres', 'https://static.exercisedb.dev/media/2dImyQ8.gif'),
    ('Y7YcmIJ', 'Agachamento Frontal no Banco com Barra', 'https://static.exercisedb.dev/media/Y7YcmIJ.gif'),
    ('9c6T1YX', 'Escalador (Cruzado)', 'https://static.exercisedb.dev/media/9c6T1YX.gif'),
    ('MCUhf1F', 'Abdominal (na Bola Suíça)', 'https://static.exercisedb.dev/media/MCUhf1F.gif'),
    ('hMEptv0', 'Pullover Declinado com Braços Flexionados na Barra', 'https://static.exercisedb.dev/media/hMEptv0.gif'),
    ('ztAa1RK', 'Abdominal Canivete Alternado com Elástico', 'https://static.exercisedb.dev/media/ztAa1RK.gif'),
    ('R5swFnc', 'Remada Deitada Barra Curvada na Barra', 'https://static.exercisedb.dev/media/R5swFnc.gif'),
    ('WLvTAv5', 'Rosca Inclinada Deitado (Peito Apoiado) com Barra', 'https://static.exercisedb.dev/media/WLvTAv5.gif'),
    ('zfNHMN9', 'Patinador Saltitos', 'https://static.exercisedb.dev/media/zfNHMN9.gif'),
    ('4x5Okof', 'Supino Sentado com Faixa Elástica', 'https://static.exercisedb.dev/media/4x5Okof.gif'),
    ('6ZCiYWQ', 'Abdominal Completo Braços no Peitoral', 'https://static.exercisedb.dev/media/6ZCiYWQ.gif'),
    ('cQ19bBP', 'Barra Fixa Alternada Frente e Nuca', 'https://static.exercisedb.dev/media/cQ19bBP.gif'),
    ('EIeI8Vf', 'Supino Reto com Barra', 'https://static.exercisedb.dev/media/EIeI8Vf.gif'),
    ('b4b6afT', 'Rosca Bíceps Sentada com Peso (na Bola Suíça)', 'https://static.exercisedb.dev/media/b4b6afT.gif'),
    ('JZuApnB', 'Agachamento com Peso', 'https://static.exercisedb.dev/media/JZuApnB.gif'),
    ('OPqShYN', 'Extensão Quadril na Máquina', 'https://static.exercisedb.dev/media/OPqShYN.gif'),
    ('ezTvXcr', 'Paralelas nas Argolas', 'https://static.exercisedb.dev/media/ezTvXcr.gif'),
    ('OrETs32', 'Hiperextensão Reto Invertido no Banco', 'https://static.exercisedb.dev/media/OrETs32.gif'),
    ('o1HGDSq', 'Extensão Lombar com Mãos Atrás Cabeça na Bola Suíça', 'https://static.exercisedb.dev/media/o1HGDSq.gif'),
    ('0mB6wHO', 'Alongamento de Corredor', 'https://static.exercisedb.dev/media/0mB6wHO.gif'),
    ('pZwUsKB', 'Alongamento Cruzado Ferro', 'https://static.exercisedb.dev/media/pZwUsKB.gif'),
    ('s5PdDyY', 'Extensão de Tríceps Tate com Halteres', 'https://static.exercisedb.dev/media/s5PdDyY.gif'),
    ('nDK1HJ0', 'Pullover Deitado com Braços Flexionados na Barra W', 'https://static.exercisedb.dev/media/nDK1HJ0.gif'),
    ('PQ2AtC3', 'Elevação de Pernas Sentada na Máquina', 'https://static.exercisedb.dev/media/PQ2AtC3.gif'),
    ('1IG6gVF', 'Rotação de Tronco Deitado (Peito Apoiado) na Bola Suíça', 'https://static.exercisedb.dev/media/1IG6gVF.gif'),
    ('8ARQ9Hw', 'Puxada Alta Sumô com Kettlebell', 'https://static.exercisedb.dev/media/8ARQ9Hw.gif'),
    ('PERjVm8', 'Extensão Lombar com Braços Estendido na Bola Suíça', 'https://static.exercisedb.dev/media/PERjVm8.gif'),
    ('QsSQWbf', 'Panturrilha Invertida Unilateral com Elástico', 'https://static.exercisedb.dev/media/QsSQWbf.gif'),
    ('mr7pkqP', 'Burpee com Polichinelo', 'https://static.exercisedb.dev/media/mr7pkqP.gif'),
    ('jDOKRM5', 'Alongamento Lateral Deitado no Solo', 'https://static.exercisedb.dev/media/jDOKRM5.gif'),
    ('bOOdeyc', 'Elevação de Panturrilha Sentado na Máquina', 'https://static.exercisedb.dev/media/bOOdeyc.gif'),
    ('x2chWLO', 'Alongamento Lateral de Pescoço', 'https://static.exercisedb.dev/media/x2chWLO.gif'),
    ('zK8Fu1W', 'Supino Pegada Invertida no Smith', 'https://static.exercisedb.dev/media/zK8Fu1W.gif'),
    ('wd4ds3s', 'Remada em Pé com Peso Corporal', 'https://static.exercisedb.dev/media/wd4ds3s.gif'),
    ('ealLwvX', 'Joelho Alto na Parede', 'https://static.exercisedb.dev/media/ealLwvX.gif'),
    ('1ZFqTDN', 'No Ar Bicicleta', 'https://static.exercisedb.dev/media/1ZFqTDN.gif'),
    ('YTur5nR', 'Rosca Unilateral na Polia', 'https://static.exercisedb.dev/media/YTur5nR.gif'),
    ('jivWf8n', 'Rosca Scott com Halter', 'https://static.exercisedb.dev/media/jivWf8n.gif'),
    ('q7qkONO', 'Ombro Alternado Sentado com Halteres', 'https://static.exercisedb.dev/media/q7qkONO.gif'),
    ('euq4pwp', 'Abdominal com Rotação em Pé com Elástico', 'https://static.exercisedb.dev/media/euq4pwp.gif'),
    ('Bn6TXyO', 'Abdominal Completo', 'https://static.exercisedb.dev/media/Bn6TXyO.gif'),
    ('ETZfAbZ', 'Supino Declinado no Smith', 'https://static.exercisedb.dev/media/ETZfAbZ.gif'),
    ('UtmIqcI', 'Alongamento Lateral Punho', 'https://static.exercisedb.dev/media/UtmIqcI.gif'),
    ('v7p5bYl', 'Chute para Fora Sentado', 'https://static.exercisedb.dev/media/v7p5bYl.gif'),
    ('eZyBC3j', 'Remada Curvada com Barra', 'https://static.exercisedb.dev/media/eZyBC3j.gif'),
    ('RrLske5', 'Tríceps Banco (Joelhos Flexionados)', 'https://static.exercisedb.dev/media/RrLske5.gif'),
    ('dZl9Q27', 'Extensão de Tríceps Acima da Cabeça em Pé com Barra', 'https://static.exercisedb.dev/media/dZl9Q27.gif'),
    ('196HJGw', 'Elevação Quadril (Joelhos Flexionados)', 'https://static.exercisedb.dev/media/196HJGw.gif'),
    ('cWemPG8', 'Rosca Martelo Inclinada Deitado (Peito Apoiado) com Halteres', 'https://static.exercisedb.dev/media/cWemPG8.gif'),
    ('OyoZ3Pu', 'Puxada Reta Perna no Banco', 'https://static.exercisedb.dev/media/OyoZ3Pu.gif'),
    ('d9Xaxq6', 'Rotação de Tronco Russo na Polia (na Bola Suíça)', 'https://static.exercisedb.dev/media/d9Xaxq6.gif'),
    ('aXtJhlg', 'Subida no Banco com Halteres', 'https://static.exercisedb.dev/media/aXtJhlg.gif'),
    ('Vvwjz6N', 'Elevação Glúteo Posterior', 'https://static.exercisedb.dev/media/Vvwjz6N.gif'),
    ('M2Pm3zj', 'Supinação Deitado com Halteres', 'https://static.exercisedb.dev/media/M2Pm3zj.gif'),
    ('BaE7O6U', 'Elevação de Joelhos Suspensa Oblíquo', 'https://static.exercisedb.dev/media/BaE7O6U.gif'),
    ('ZujAdR9', 'Extensão de Tríceps Inclinada com Corda na Polia', 'https://static.exercisedb.dev/media/ZujAdR9.gif'),
    ('vsMcDi9', 'Rosca Concentrada em Pé com Barra', 'https://static.exercisedb.dev/media/vsMcDi9.gif'),
    ('IwX5NqK', 'Rosca Scott Invertida na Polia', 'https://static.exercisedb.dev/media/IwX5NqK.gif'),
    ('4U7iLb5', 'Pullover na Máquina', 'https://static.exercisedb.dev/media/4U7iLb5.gif'),
    ('0dCyly0', 'Desenvolvimento Sentado Rocky com Barra', 'https://static.exercisedb.dev/media/0dCyly0.gif'),
    ('LEH9jxP', 'Flexão de Braços na Parede', 'https://static.exercisedb.dev/media/LEH9jxP.gif'),
    ('vzAxBtt', 'Arremesso Olímpico Unilateral com Kettlebell', 'https://static.exercisedb.dev/media/vzAxBtt.gif'),
    ('sTfvVsG', 'Crucifixo Invertido com Elástico', 'https://static.exercisedb.dev/media/sTfvVsG.gif'),
    ('bfiHMpI', 'Supino Inclinado na Bola Suíça (Halteres)', 'https://static.exercisedb.dev/media/bfiHMpI.gif'),
    ('JOZhu2h', 'Remada em Pé com Giro na Polia (Barra V)', 'https://static.exercisedb.dev/media/JOZhu2h.gif'),
    ('o8aOcrz', 'Extensão de Tríceps Inclinada no Smith', 'https://static.exercisedb.dev/media/o8aOcrz.gif'),
    ('iny3m5y', 'Dead Bug (Core e Lombar)', 'https://static.exercisedb.dev/media/iny3m5y.gif'),
    ('o1ntciW', 'Rosca Martelo com Barra Olímpica', 'https://static.exercisedb.dev/media/o1ntciW.gif'),
    ('ZuXu4Eq', 'V Sentado no Solo', 'https://static.exercisedb.dev/media/ZuXu4Eq.gif'),
    ('wVompEp', 'Flexão de Braços no BOSU', 'https://static.exercisedb.dev/media/wVompEp.gif'),
    ('7WaDzyL', 'Abdução de Quadril Deitado', 'https://static.exercisedb.dev/media/7WaDzyL.gif'),
    ('IGtBdNT', 'Rosca Martelo Sentada com Halteres', 'https://static.exercisedb.dev/media/IGtBdNT.gif'),
    ('225x2Vd', 'Abdominal com Rotação Ajoelhado com Elástico', 'https://static.exercisedb.dev/media/225x2Vd.gif'),
    ('rjiM4L3', 'Caminhada Inclinada na Esteira', 'https://static.exercisedb.dev/media/rjiM4L3.gif'),
    ('bd5b860', 'Punho', 'https://static.exercisedb.dev/media/bd5b860.gif'),
    ('0lQnxMZ', 'Agachamento Sissy com Peso', 'https://static.exercisedb.dev/media/0lQnxMZ.gif'),
    ('gFyFj9z', 'Subida no Banco com Avanço (Halteres)', 'https://static.exercisedb.dev/media/gFyFj9z.gif'),
    ('2jl9K55', 'Rotação de Tronco Coluna', 'https://static.exercisedb.dev/media/2jl9K55.gif'),
    ('QY39eBr', 'Alongamento Sentado Piriforme', 'https://static.exercisedb.dev/media/QY39eBr.gif'),
    ('HIgYKAB', 'Ângulo Postura Sequência Sentado Base Aberta', 'https://static.exercisedb.dev/media/HIgYKAB.gif'),
    ('qXTaZnJ', 'Agachamento Livre com Barra', 'https://static.exercisedb.dev/media/qXTaZnJ.gif'),
    ('yUdIGNs', 'Remada Posterior Deltoide na Polia (com Estribos)', 'https://static.exercisedb.dev/media/yUdIGNs.gif'),
    ('Xy4jlWA', 'Desenvolvimento Arnold com Halteres', 'https://static.exercisedb.dev/media/Xy4jlWA.gif'),
    ('UpWmA5E', 'Isometria em L no Solo (L-Sit)', 'https://static.exercisedb.dev/media/UpWmA5E.gif'),
    ('3xK09Sk', 'Remada Agachando com Peso Corporal', 'https://static.exercisedb.dev/media/3xK09Sk.gif'),
    ('VLYXo8S', 'Braço com Peso', 'https://static.exercisedb.dev/media/VLYXo8S.gif'),
    ('KUaZst7', 'Rosca Deitada Deitado com Halteres', 'https://static.exercisedb.dev/media/KUaZst7.gif'),
    ('cA9FuWG', 'Pullover com Braços Flexionados na Barra', 'https://static.exercisedb.dev/media/cA9FuWG.gif'),
    ('ioTf098', 'Rosca Acima da Cabeça na Polia (Bola Suíça)', 'https://static.exercisedb.dev/media/ioTf098.gif'),
    ('SNFfUff', 'Elevação Deitada com Barra (no Quadril)', 'https://static.exercisedb.dev/media/SNFfUff.gif'),
    ('w1NOByi', 'Agachamento com Remada no Elástico', 'https://static.exercisedb.dev/media/w1NOByi.gif'),
    ('s7HX1BY', 'Agachamento Base Aberta com Barra', 'https://static.exercisedb.dev/media/s7HX1BY.gif'),
    ('nIR4Rwl', 'Supino Sentado na Polia', 'https://static.exercisedb.dev/media/nIR4Rwl.gif'),
    ('rg59QCH', 'Supino no Solo Unilateral com Kettlebell', 'https://static.exercisedb.dev/media/rg59QCH.gif'),
    ('FS63wTN', 'Desenvolvimento com Impulso com Halteres', 'https://static.exercisedb.dev/media/FS63wTN.gif'),
    ('5v7KYld', 'Supino Inclinado no Smith', 'https://static.exercisedb.dev/media/5v7KYld.gif'),
    ('jCrtE9b', 'Arremesso ao Solo Unilateral (com Bola Medicinal)', 'https://static.exercisedb.dev/media/jCrtE9b.gif'),
    ('vIICElP', 'Rotação Deitada Quadril Interno com Elástico', 'https://static.exercisedb.dev/media/vIICElP.gif'),
    ('I4hDWkc', 'Flexão de Braços', 'https://static.exercisedb.dev/media/I4hDWkc.gif'),
    ('kiJ4Z2K', 'Barra Fixa no Gráviton', 'https://static.exercisedb.dev/media/kiJ4Z2K.gif'),
    ('RJgzwny', 'Escalador', 'https://static.exercisedb.dev/media/RJgzwny.gif'),
    ('fy7Tgy4', 'Rosca Scott Alternada Pegada Martelo com Halteres', 'https://static.exercisedb.dev/media/fy7Tgy4.gif'),
    ('tBWXbIT', 'Crucifixo Inclinado na Polia', 'https://static.exercisedb.dev/media/tBWXbIT.gif'),
    ('LHWF7us', 'Arremesso Suspenso com Kettlebell', 'https://static.exercisedb.dev/media/LHWF7us.gif'),
    ('8DiFDVA', 'Crucifixo Posterior com Halteres', 'https://static.exercisedb.dev/media/8DiFDVA.gif'),
    ('hq2hyDH', 'Rosca Scott em Pé com Halteres', 'https://static.exercisedb.dev/media/hq2hyDH.gif'),
    ('wu5LXwz', 'Extensão de Tríceps com Barra Olímpica', 'https://static.exercisedb.dev/media/wu5LXwz.gif'),
    ('DpWMFP5', 'Rosca Acima da Cabeça Sentada na Polia', 'https://static.exercisedb.dev/media/DpWMFP5.gif'),
    ('rUXfn3R', 'Extensão Lombar na Máquina', 'https://static.exercisedb.dev/media/rUXfn3R.gif'),
    ('aaxA3cm', 'Remada Curvada Pegada Invertida no Smith', 'https://static.exercisedb.dev/media/aaxA3cm.gif'),
    ('JWjujiY', 'Rosca Unilateral Deitado (Peito Apoiado) com Halter', 'https://static.exercisedb.dev/media/JWjujiY.gif'),
    ('Q4DSJPC', 'Remada Unilateral no Smith', 'https://static.exercisedb.dev/media/Q4DSJPC.gif'),
    ('3eGE2JC', 'Elevação Frontal com Halteres', 'https://static.exercisedb.dev/media/3eGE2JC.gif'),
    ('rGwhJ5o', 'Panturrilha em Pé Perna com Barra', 'https://static.exercisedb.dev/media/rGwhJ5o.gif'),
    ('P5p0j8B', 'Crucifixo Invertido Cruzado Alto em Pé na Polia', 'https://static.exercisedb.dev/media/P5p0j8B.gif'),
    ('IL0JUxR', 'Gironda Esterno', 'https://static.exercisedb.dev/media/IL0JUxR.gif'),
    ('lFhb2Rw', 'Agachamento Frontal no Smith (Pegada Clean)', 'https://static.exercisedb.dev/media/lFhb2Rw.gif'),
    ('A6wtbuL', 'Desenvolvimento em Pé com Halteres', 'https://static.exercisedb.dev/media/A6wtbuL.gif'),
    ('SpsOSXk', 'Puxada Posterior na Polia', 'https://static.exercisedb.dev/media/SpsOSXk.gif'),
    ('VYmYxK5', 'Supino para Tríceps Unilateral na Bola Suíça Pegada Martelo com Halter', 'https://static.exercisedb.dev/media/VYmYxK5.gif'),
    ('RSOsp5d', 'Em Volta em Pé com Halteres', 'https://static.exercisedb.dev/media/RSOsp5d.gif'),
    ('aaXr7ld', 'Remada Cavalinho na Máquina', 'https://static.exercisedb.dev/media/aaXr7ld.gif'),
    ('arvaszz', 'Flexão de Braços Modificado para Inferior', 'https://static.exercisedb.dev/media/arvaszz.gif'),
    ('Qa55kX1', 'Agachamento Hack na Máquina', 'https://static.exercisedb.dev/media/Qa55kX1.gif'),
    ('kont8Ut', 'Extensão de Tríceps Sentada com Halteres', 'https://static.exercisedb.dev/media/kont8Ut.gif'),
    ('UfePqpx', 'Levantamento Terra no Smith', 'https://static.exercisedb.dev/media/UfePqpx.gif'),
    ('wt6rwjk', 'Remada Curvada Palma Rotacional com Halteres', 'https://static.exercisedb.dev/media/wt6rwjk.gif'),
    ('PdmaD0N', 'Extensão de Tríceps em Pé com Halteres', 'https://static.exercisedb.dev/media/PdmaD0N.gif'),
    ('dXz8zjF', 'Rosca Arrastada na Polia', 'https://static.exercisedb.dev/media/dXz8zjF.gif'),
    ('u4bAmKp', 'Desenvolvimento com Rotação com Elástico', 'https://static.exercisedb.dev/media/u4bAmKp.gif'),
    ('jpgqxiS', 'Abdominal em Pé na Polia', 'https://static.exercisedb.dev/media/jpgqxiS.gif'),
    ('UzkLrem', 'Elevação Lateral Posterior com Halteres (com Apoio na Cabeça)', 'https://static.exercisedb.dev/media/UzkLrem.gif'),
    ('GOJKFfO', 'Flexão de Posteriores Diagonal Unilateral na Bola Suíça', 'https://static.exercisedb.dev/media/GOJKFfO.gif'),
    ('1PK5Uo3', 'Tríceps Pulley Inclinado', 'https://static.exercisedb.dev/media/1PK5Uo3.gif'),
    ('YtgD7Xq', 'Barra Fixa Pegada na Largura dos Ombros', 'https://static.exercisedb.dev/media/YtgD7Xq.gif'),
    ('GdMa1ET', 'Flexão de Braços Inclinada Escápula', 'https://static.exercisedb.dev/media/GdMa1ET.gif'),
    ('H9y3Dkr', 'Rosca Inclinada Bilateral no Banco na Polia', 'https://static.exercisedb.dev/media/H9y3Dkr.gif'),
    ('4Ml7QFO', 'Elevação de Pernas Reta Suspensa', 'https://static.exercisedb.dev/media/4Ml7QFO.gif'),
    ('aumB2IV', 'Abdominal Completo Assistido', 'https://static.exercisedb.dev/media/aumB2IV.gif'),
    ('NdIb5Z1', 'Rosca em Pé Pegada Aberta com Barra', 'https://static.exercisedb.dev/media/NdIb5Z1.gif'),
    ('RJa4tCo', 'Corda Naval', 'https://static.exercisedb.dev/media/RJa4tCo.gif'),
    ('fY68AyX', 'Rosca Martelo na Bola Suíça (Halteres)', 'https://static.exercisedb.dev/media/fY68AyX.gif'),
    ('BgljGjd', 'Remada Cavalinho Invertida na Máquina', 'https://static.exercisedb.dev/media/BgljGjd.gif'),
    ('I4KkPdl', 'Desenvolvimento com Impulso Duplo com Kettlebell', 'https://static.exercisedb.dev/media/I4KkPdl.gif'),
    ('K5xgdvI', 'Amplo Ponta dos Pés Postura com Corda Reclinado', 'https://static.exercisedb.dev/media/K5xgdvI.gif'),
    ('T8UpLkb', 'Barra Fixa Supinada Pegada Mista', 'https://static.exercisedb.dev/media/T8UpLkb.gif'),
    ('vptOQ4N', 'Flexão de Braços Profunda', 'https://static.exercisedb.dev/media/vptOQ4N.gif'),
    ('xgsGFVM', 'Rotação de Tronco Caranguejo Ponta dos Pés Toque', 'https://static.exercisedb.dev/media/xgsGFVM.gif'),
    ('LIlE5Tn', 'Agachamento com Salto', 'https://static.exercisedb.dev/media/LIlE5Tn.gif'),
    ('ainizkb', 'Remada Alta com Halteres', 'https://static.exercisedb.dev/media/ainizkb.gif'),
    ('eHBlPsa', 'Rosca Scott Unilateral na Polia', 'https://static.exercisedb.dev/media/eHBlPsa.gif'),
    ('tznL2Ad', 'Impulso Duplo com Kettlebell', 'https://static.exercisedb.dev/media/tznL2Ad.gif'),
    ('Kxquu2E', 'Subida no Banco (Step-Up) com Barra', 'https://static.exercisedb.dev/media/Kxquu2E.gif'),
    ('sTg7iys', 'Elevação Lateral Frontal com Elástico', 'https://static.exercisedb.dev/media/sTg7iys.gif'),
    ('bWlZvXh', 'Borboleta Ioga Postura', 'https://static.exercisedb.dev/media/bWlZvXh.gif'),
    ('p195zsJ', 'Bilateral Ponta dos Pés Toque', 'https://static.exercisedb.dev/media/p195zsJ.gif'),
    ('CuaWCmC', 'Puxada Frontal na Polia (Corda)', 'https://static.exercisedb.dev/media/CuaWCmC.gif'),
    ('pAIWRGu', 'Mãos Bicicleta', 'https://static.exercisedb.dev/media/pAIWRGu.gif'),
    ('nZZZy9m', 'Remada Alta na Máquina', 'https://static.exercisedb.dev/media/nZZZy9m.gif'),
    ('dTg95eZ', 'Abdominal Joelho Toque', 'https://static.exercisedb.dev/media/dTg95eZ.gif'),
    ('Q497lAE', 'Flexão de Braços Queda', 'https://static.exercisedb.dev/media/Q497lAE.gif'),
    ('GXoaSgn', 'Supino Guilhotina com Barra', 'https://static.exercisedb.dev/media/GXoaSgn.gif'),
    ('2sQGZ5b', 'Rosca Martelo Unilateral em Pé com Halter', 'https://static.exercisedb.dev/media/2sQGZ5b.gif'),
    ('rR0LJzx', 'Stiff (Terra Romeno) com Halteres', 'https://static.exercisedb.dev/media/rR0LJzx.gif'),
    ('pwt0pnM', 'Remada Alta Sentada na Polia (Barra V)', 'https://static.exercisedb.dev/media/pwt0pnM.gif'),
    ('SxHteRW', 'Elevação Alternada em Pé com Halteres', 'https://static.exercisedb.dev/media/SxHteRW.gif'),
    ('NfP83rA', 'Extensão de Tríceps Alternada Deitada com Halteres', 'https://static.exercisedb.dev/media/NfP83rA.gif'),
    ('M5Y7GPg', 'Rosca em Pé com Peso', 'https://static.exercisedb.dev/media/M5Y7GPg.gif'),
    ('q2ADGqV', 'Abdominal Lateral na Polia', 'https://static.exercisedb.dev/media/q2ADGqV.gif'),
    ('Gn5FwYT', 'Abdominal na Bola Suíça (Amplitude Completa, Mãos na Nuca)', 'https://static.exercisedb.dev/media/Gn5FwYT.gif'),
    ('dG7tG5y', 'Encolhimento de Ombros com Barra', 'https://static.exercisedb.dev/media/dG7tG5y.gif'),
    ('ZZKbeMw', 'Encolhimento de Ombros na Máquina', 'https://static.exercisedb.dev/media/ZZKbeMw.gif'),
    ('CMAxnsG', 'Flexão de Braços Relógio', 'https://static.exercisedb.dev/media/CMAxnsG.gif'),
    ('NJzBsGJ', 'Encolhimento de Ombros com Halteres', 'https://static.exercisedb.dev/media/NJzBsGJ.gif'),
    ('khlHMqs', 'Supino com Elástico', 'https://static.exercisedb.dev/media/khlHMqs.gif'),
    ('goJ6ezq', 'Elevação Lateral na Polia', 'https://static.exercisedb.dev/media/goJ6ezq.gif'),
    ('hvHhCv8', 'Elevação para Frente na Polia', 'https://static.exercisedb.dev/media/hvHhCv8.gif'),
    ('UilDHSs', 'Desenvolvimento em Pé Pegada Neutra com Halteres', 'https://static.exercisedb.dev/media/UilDHSs.gif'),
    ('sM84pE4', 'Alongamento Dorsal na Bola Suíça', 'https://static.exercisedb.dev/media/sM84pE4.gif'),
    ('ANbbry2', 'Rosca Inferior Costas', 'https://static.exercisedb.dev/media/ANbbry2.gif'),
    ('VuoerH0', 'Paralelas (Tríceps) (Apoio no Banco)', 'https://static.exercisedb.dev/media/VuoerH0.gif'),
    ('Al3tP0D', 'Arremesso Deitado Peitoral com Bola Medicinal', 'https://static.exercisedb.dev/media/Al3tP0D.gif'),
    ('wSScovH', 'Extensão Curvada Quadril com Elástico', 'https://static.exercisedb.dev/media/wSScovH.gif'),
    ('guT8YnS', 'Barra Fixa Supinada (Foco em Bíceps)', 'https://static.exercisedb.dev/media/guT8YnS.gif'),
    ('b63ZzGe', 'Agachamento Profundo com Apoio', 'https://static.exercisedb.dev/media/b63ZzGe.gif'),
    ('yl2IYyy', 'Panturrilha em Pé na Polia', 'https://static.exercisedb.dev/media/yl2IYyy.gif'),
    ('Yza7XrQ', 'Rosca Bíceps Alternada com Barra', 'https://static.exercisedb.dev/media/Yza7XrQ.gif'),
    ('v2DfH14', 'Remada Unilateral em Pé Pegada Fechada com Peso Corporal', 'https://static.exercisedb.dev/media/v2DfH14.gif'),
    ('uZKq7lo', 'Salto para Frente', 'https://static.exercisedb.dev/media/uZKq7lo.gif'),
    ('veXwo0D', 'Remada Sentada no Solo Pegada Aberta na Polia', 'https://static.exercisedb.dev/media/veXwo0D.gif'),
    ('Y1MsI1l', 'Cadeira Extensora com Faixa Elástica', 'https://static.exercisedb.dev/media/Y1MsI1l.gif'),
    ('C31LMnP', 'Agachamento Unilateral', 'https://static.exercisedb.dev/media/C31LMnP.gif'),
    ('QZFv5ui', 'Supino Unilateral na Bola Suíça com Halter', 'https://static.exercisedb.dev/media/QZFv5ui.gif'),
    ('dK9394r', 'Burpee', 'https://static.exercisedb.dev/media/dK9394r.gif'),
    ('Eh2v5Iu', 'Salto Tesoura', 'https://static.exercisedb.dev/media/Eh2v5Iu.gif'),
    ('7f2jsqP', 'Rotação Unilateral Sentado com Halter', 'https://static.exercisedb.dev/media/7f2jsqP.gif'),
    ('xifhB5W', 'Alongamento Posterior Deltoide', 'https://static.exercisedb.dev/media/xifhB5W.gif'),
    ('01qpYSe', 'Postura da Cobra Alta', 'https://static.exercisedb.dev/media/01qpYSe.gif'),
    ('Gk1r408', 'Barra Fixa Supinada Pegada Fechada na Gaiola com Peso', 'https://static.exercisedb.dev/media/Gk1r408.gif'),
    ('Ff18ItA', 'Paralelas Reta na Barra com Peso', 'https://static.exercisedb.dev/media/Ff18ItA.gif'),
    ('KCBKjma', 'Abdominal Completo Canivete com Elástico', 'https://static.exercisedb.dev/media/KCBKjma.gif'),
    ('qOgPVf6', 'Rosca Scott com Barra', 'https://static.exercisedb.dev/media/qOgPVf6.gif'),
    ('rZ80Gbp', 'Rosca Concentrada Unilateral Sentada na Polia', 'https://static.exercisedb.dev/media/rZ80Gbp.gif'),
    ('TFA88iB', 'Elevação Frontal com Elástico', 'https://static.exercisedb.dev/media/TFA88iB.gif'),
    ('9ZGZuOD', 'Abdominal Completo Inclinado com Rotação', 'https://static.exercisedb.dev/media/9ZGZuOD.gif'),
    ('Krmb3cB', 'Hiperextensão Lombar Invertida na Máquina', 'https://static.exercisedb.dev/media/Krmb3cB.gif'),
    ('Y4BRNQF', 'Flexão de Braços (na Bola Suíça)', 'https://static.exercisedb.dev/media/Y4BRNQF.gif'),
    ('kjE55n5', 'Desenvolvimento Inclinado Unilateral com Kettlebell', 'https://static.exercisedb.dev/media/kjE55n5.gif'),
    ('9KU9TYF', 'Leg Press Unilateral Horizontal na Máquina', 'https://static.exercisedb.dev/media/9KU9TYF.gif'),
    ('OxJk1fg', 'Tríceps Pulley na Polia (Barra V) (com Apoio de Braço)', 'https://static.exercisedb.dev/media/OxJk1fg.gif'),
    ('jNU1gFQ', 'Flexão de Braços com Abertura Lateral de Perna', 'https://static.exercisedb.dev/media/jNU1gFQ.gif'),
    ('UEjSrKI', 'Rotação de Tronco Sentada na Polia', 'https://static.exercisedb.dev/media/UEjSrKI.gif'),
    ('zG0zs85', 'Agachamento Frontal com Barra', 'https://static.exercisedb.dev/media/zG0zs85.gif'),
    ('CosupLu', 'Prancha Frontal', 'https://static.exercisedb.dev/media/CosupLu.gif'),
    ('J6Dx1Mu', 'Supino Fechado com Barra', 'https://static.exercisedb.dev/media/J6Dx1Mu.gif'),
    ('4Jc36XM', 'Rosca de Punho Invertida Unilateral no Banco com Halter', 'https://static.exercisedb.dev/media/4Jc36XM.gif'),
    ('Sn8wxAI', 'Abdominal (na Bola Suíça, Braços Estendidos)', 'https://static.exercisedb.dev/media/Sn8wxAI.gif'),
    ('7HcfMBP', 'Tríceps Francês em Pé com Toalha', 'https://static.exercisedb.dev/media/7HcfMBP.gif'),
    ('WVD66ff', 'Extensão Lombar com Rotação na Bola Suíça', 'https://static.exercisedb.dev/media/WVD66ff.gif'),
    ('pkSoCW9', 'Agachamento Jefferson com Barra', 'https://static.exercisedb.dev/media/pkSoCW9.gif'),
    ('Ze7MoIb', 'Supino Unilateral Pegada Invertida com Halter', 'https://static.exercisedb.dev/media/Ze7MoIb.gif'),
    ('rkg41Fb', 'Puxada Frontal Pegada Neutra com Pegador Duplo', 'https://static.exercisedb.dev/media/rkg41Fb.gif'),
    ('vi8EhoE', 'Pullover em Volta com Halteres', 'https://static.exercisedb.dev/media/vi8EhoE.gif'),
    ('B6dAO1t', 'Rosca de Punho Sentada no Smith', 'https://static.exercisedb.dev/media/B6dAO1t.gif'),
    ('Af0EW2I', 'Subida na Barra (Muscle-Up) (na Barra Vertical)', 'https://static.exercisedb.dev/media/Af0EW2I.gif'),
    ('fUBheHs', 'Remada Baixa na Polia', 'https://static.exercisedb.dev/media/fUBheHs.gif'),
    ('sU5BrfP', 'Alongamento Perna para Cima Posterior de Coxa', 'https://static.exercisedb.dev/media/sU5BrfP.gif'),
    ('jQGwmxN', 'Levantamento Terra com Barra Hexagonal', 'https://static.exercisedb.dev/media/jQGwmxN.gif'),
    ('xAySMB0', 'Equilíbrio na Prancha', 'https://static.exercisedb.dev/media/xAySMB0.gif'),
    ('nxW6BkN', 'Elevação Inclinada com Halteres', 'https://static.exercisedb.dev/media/nxW6BkN.gif'),
    ('vKilzz3', 'Rosca Bíceps em Pé Interno com Halteres', 'https://static.exercisedb.dev/media/vKilzz3.gif'),
    ('hoXt6wv', 'Esquerdo Boxe', 'https://static.exercisedb.dev/media/hoXt6wv.gif'),
    ('g376LuL', 'Panturrilha no Leg Press Deitada na Máquina', 'https://static.exercisedb.dev/media/g376LuL.gif'),
    ('kprile3', 'Paralelas na Bola Suíça', 'https://static.exercisedb.dev/media/kprile3.gif'),
    ('4f8RXP8', 'Remada em Pé na Polia (Barra V)', 'https://static.exercisedb.dev/media/4f8RXP8.gif'),
    ('awG04cF', 'Flexão de Dedos', 'https://static.exercisedb.dev/media/awG04cF.gif'),
    ('e1e76I2', 'Pular Corda', 'https://static.exercisedb.dev/media/e1e76I2.gif'),
    ('qm9veZw', 'Rosca Deitada Pegada Aberta com Halteres', 'https://static.exercisedb.dev/media/qm9veZw.gif'),
    ('vpp9Ku2', 'Remada Alternada Unilateral Sentada na Polia', 'https://static.exercisedb.dev/media/vpp9Ku2.gif'),
    ('1DN3iz4', 'Remada Alta no Smith', 'https://static.exercisedb.dev/media/1DN3iz4.gif'),
    ('WbNq5Xu', 'Supino em Pé na Máquina', 'https://static.exercisedb.dev/media/WbNq5Xu.gif'),
    ('4CBIBOM', 'Extensão de Tríceps Atrás da Nuca Sentada Pegada Fechada com Barra', 'https://static.exercisedb.dev/media/4CBIBOM.gif'),
    ('znQUdHY', 'Desenvolvimento Sentado com Halteres', 'https://static.exercisedb.dev/media/znQUdHY.gif'),
    ('tig3PXb', 'Remada em Pé Pegada Fechada com Peso Corporal', 'https://static.exercisedb.dev/media/tig3PXb.gif'),
    ('uJmK7Z1', 'Rosca de Punho Sentada Neutro com Halteres', 'https://static.exercisedb.dev/media/uJmK7Z1.gif'),
    ('FY3UdNT', 'Panturrilha na Parede na Bola Suíça (Bola entre os Tornozelos)', 'https://static.exercisedb.dev/media/FY3UdNT.gif'),
    ('A9qxk2F', 'Flexão de Braços Arqueiro', 'https://static.exercisedb.dev/media/A9qxk2F.gif'),
    ('VnfUNW7', 'Barra Fixa Supinada Pegada Fechada', 'https://static.exercisedb.dev/media/VnfUNW7.gif'),
    ('mnzcrIB', 'Agachamento no Banco com Halteres', 'https://static.exercisedb.dev/media/mnzcrIB.gif'),
    ('Gw2HFvW', 'Crucifixo Inclinado Unilateral com Halter', 'https://static.exercisedb.dev/media/Gw2HFvW.gif'),
    ('7aVz15j', 'Paralelas no Solo Tríceps', 'https://static.exercisedb.dev/media/7aVz15j.gif'),
    ('znLogoF', 'Pullover com Supino na Barra', 'https://static.exercisedb.dev/media/znLogoF.gif'),
    ('nqs5HGV', 'Agachamento Unilateral (Pistola)', 'https://static.exercisedb.dev/media/nqs5HGV.gif'),
    ('Hy9D21L', 'Inclinação Lateral de Tronco 45°', 'https://static.exercisedb.dev/media/Hy9D21L.gif'),
    ('UM8mgyG', 'Desenvolvimento Arnold com Kettlebell', 'https://static.exercisedb.dev/media/UM8mgyG.gif'),
    ('arsYEd3', 'Afundo Unilateral com Elástico (1 Braço)', 'https://static.exercisedb.dev/media/arsYEd3.gif'),
    ('0Yz8WdV', 'Caminhada do Urso', 'https://static.exercisedb.dev/media/0Yz8WdV.gif'),
    ('Ion0XWz', 'Elevação Posterior de Ombros Deitada no Solo com Halteres', 'https://static.exercisedb.dev/media/Ion0XWz.gif'),
    ('wqNPGCg', 'Remada Posterior Deltoide na Polia (Corda)', 'https://static.exercisedb.dev/media/wqNPGCg.gif'),
    ('8K7m2SS', 'Flexão de Braços Pegada Fechada com Bola Medicinal', 'https://static.exercisedb.dev/media/8K7m2SS.gif'),
    ('xo6sENf', 'Panturrilha na Parede na Bola Suíça', 'https://static.exercisedb.dev/media/xo6sENf.gif'),
    ('MvQPqVW', 'Judô Virada na Polia', 'https://static.exercisedb.dev/media/MvQPqVW.gif'),
    ('m0tCHqc', 'Alongamento de Panturrilha na Parede', 'https://static.exercisedb.dev/media/m0tCHqc.gif'),
    ('u5ESqzH', 'Panturrilha Burrinho', 'https://static.exercisedb.dev/media/u5ESqzH.gif'),
    ('4GqRrAk', 'Flexão de Braços Super-Homem', 'https://static.exercisedb.dev/media/4GqRrAk.gif'),
    ('C5jncD2', 'Flexão de Pernas Unilateral em Pé', 'https://static.exercisedb.dev/media/C5jncD2.gif'),
    ('Lsqrgh4', 'Elevação Invertida Panturrilha no Smith', 'https://static.exercisedb.dev/media/Lsqrgh4.gif'),
    ('KyLtiLT', 'Extensão de Tríceps Inclinada com Barra W', 'https://static.exercisedb.dev/media/KyLtiLT.gif'),
    ('OQ1otBN', 'Puxada Frontal Cruzada na Polia', 'https://static.exercisedb.dev/media/OQ1otBN.gif'),
    ('ht8xDrP', 'Desenvolvimento Militar em Pé Atrás Cabeça no Smith', 'https://static.exercisedb.dev/media/ht8xDrP.gif'),
    ('ZuPXtCK', 'Agachamento Hack no Smith', 'https://static.exercisedb.dev/media/ZuPXtCK.gif'),
    ('CqhoytW', 'Elevação Quadril no Smith', 'https://static.exercisedb.dev/media/CqhoytW.gif'),
    ('RQNVT10', 'Alongamento de Glúteo e Piriforme', 'https://static.exercisedb.dev/media/RQNVT10.gif'),
    ('S4pwGlc', 'Agachamento Pliométrico com Halteres', 'https://static.exercisedb.dev/media/S4pwGlc.gif'),
    ('GaSzzuh', 'Costas na Máquina', 'https://static.exercisedb.dev/media/GaSzzuh.gif'),
    ('IZVHb27', 'Passada (Avanço Caminhando)', 'https://static.exercisedb.dev/media/IZVHb27.gif'),
    ('NlfIbzq', 'Rosca Scott Alternada com Halteres', 'https://static.exercisedb.dev/media/NlfIbzq.gif'),
    ('76vfTdU', 'Subida no Banco com Rosca Bíceps com Halteres', 'https://static.exercisedb.dev/media/76vfTdU.gif'),
    ('1VpF8db', 'Avanço com Rosca Bíceps e Rotação com Halteres', 'https://static.exercisedb.dev/media/1VpF8db.gif'),
    ('FVmZVhk', 'Crucifixo Baixo na Polia', 'https://static.exercisedb.dev/media/FVmZVhk.gif'),
    ('DeDThfG', 'Alongamento Sentado Glúteo', 'https://static.exercisedb.dev/media/DeDThfG.gif'),
    ('mwpPcr1', 'Rosca Inclinada Deitado (Peito Apoiado) com Halteres', 'https://static.exercisedb.dev/media/mwpPcr1.gif'),
    ('sYCcnon', 'Extensão de Tríceps Unilateral em Pé na Polia', 'https://static.exercisedb.dev/media/sYCcnon.gif'),
    ('hrVQWvE', 'Stiff Pernas Estendidas com Barra', 'https://static.exercisedb.dev/media/hrVQWvE.gif'),
    ('6TG6x2w', 'Rosca Direta com Barra W', 'https://static.exercisedb.dev/media/6TG6x2w.gif'),
    ('g2oKspu', 'Abdominal Supra no Solo', 'https://static.exercisedb.dev/media/g2oKspu.gif'),
    ('LSTChY9', 'Agachamento Zercher com Barra', 'https://static.exercisedb.dev/media/LSTChY9.gif'),
    ('hnOYgH3', 'Supino com Barra W', 'https://static.exercisedb.dev/media/hnOYgH3.gif'),
    ('EMpUwRI', 'Extensão de Tríceps Deitada com Barra', 'https://static.exercisedb.dev/media/EMpUwRI.gif'),
    ('6cKQC5E', 'Remada Alta Unilateral com Halter', 'https://static.exercisedb.dev/media/6cKQC5E.gif'),
    ('k6tUeqS', 'Puxada Pegada Supinada com Elástico', 'https://static.exercisedb.dev/media/k6tUeqS.gif'),
    ('my33uHU', 'Cadeira Extensora', 'https://static.exercisedb.dev/media/my33uHU.gif'),
    ('km2Ljzj', 'Corrida com Roda', 'https://static.exercisedb.dev/media/km2Ljzj.gif'),
    ('vmwLyCg', 'Desenvolvimento W com Halteres', 'https://static.exercisedb.dev/media/vmwLyCg.gif'),
    ('Vh0GsK4', 'Supino Inclinado na Polia', 'https://static.exercisedb.dev/media/Vh0GsK4.gif'),
    ('PQStVXH', 'Remada Superior na Polia', 'https://static.exercisedb.dev/media/PQStVXH.gif'),
    ('dU605di', 'Tríceps Corda na Polia', 'https://static.exercisedb.dev/media/dU605di.gif'),
    ('vvNjDJS', 'Tríceps Coice Bilateral na Polia', 'https://static.exercisedb.dev/media/vvNjDJS.gif'),
    ('XlZ4lAC', 'Bom Dia com Barra', 'https://static.exercisedb.dev/media/XlZ4lAC.gif'),
    ('U6G2gk9', 'Extensão de Tríceps na Prancha', 'https://static.exercisedb.dev/media/U6G2gk9.gif'),
    ('PzQanLE', 'Desenvolvimento na Polia', 'https://static.exercisedb.dev/media/PzQanLE.gif'),
    ('4IKbhHV', 'Puxada Frontal Alternada', 'https://static.exercisedb.dev/media/4IKbhHV.gif'),
    ('hwygydB', 'Rosca Scott na Bola Suíça (Halteres)', 'https://static.exercisedb.dev/media/hwygydB.gif'),
    ('qcY50ZD', 'Remada Sentada Pegada Aberta na Polia', 'https://static.exercisedb.dev/media/qcY50ZD.gif'),
    ('Db7eEgw', 'Extensão de Tríceps Concentrada na Polia (sobre o Joelho)', 'https://static.exercisedb.dev/media/Db7eEgw.gif'),
    ('c3Pfhti', 'Alongamento Lateral Dorsal no Rolo', 'https://static.exercisedb.dev/media/c3Pfhti.gif'),
    ('dFSNDOA', 'Rotação de Tronco Sentada com Barra', 'https://static.exercisedb.dev/media/dFSNDOA.gif'),
    ('f91FwXG', 'Encolhimento na Máquina', 'https://static.exercisedb.dev/media/f91FwXG.gif'),
    ('GSDioYu', 'Alongamento Superior Costas', 'https://static.exercisedb.dev/media/GSDioYu.gif'),
    ('QYysSLV', '180 no Landmine', 'https://static.exercisedb.dev/media/QYysSLV.gif'),
    ('DwhEmmE', 'Supino Declinado com Halteres', 'https://static.exercisedb.dev/media/DwhEmmE.gif'),
    ('UQr48Oi', 'Puxada (na Bola Suíça)', 'https://static.exercisedb.dev/media/UQr48Oi.gif'),
    ('X3TCNEU', 'Abdominal Extensão Suspensa em Suspensão', 'https://static.exercisedb.dev/media/X3TCNEU.gif'),
    ('yz9nUhF', 'Crucifixo Reto com Halteres', 'https://static.exercisedb.dev/media/yz9nUhF.gif'),
    ('yRLPCLu', 'Tríceps Testa Pegada Invertida com Barra', 'https://static.exercisedb.dev/media/yRLPCLu.gif'),
    ('ila4NZS', 'Levantamento Terra com Barra', 'https://static.exercisedb.dev/media/ila4NZS.gif'),
    ('ZH68exZ', 'Puxada Pegada Supinada com Tronco Fixo no Elástico', 'https://static.exercisedb.dev/media/ZH68exZ.gif'),
    ('fKZgDEO', 'Panturrilha Unilateral (sobre Halter)', 'https://static.exercisedb.dev/media/fKZgDEO.gif'),
    ('Kpajagk', 'Extensão em Pé Quadril na Polia', 'https://static.exercisedb.dev/media/Kpajagk.gif'),
    ('XsCcxCC', 'Bom Dia Sentado na Máquina', 'https://static.exercisedb.dev/media/XsCcxCC.gif'),
    ('PcPe0P5', 'Rosca Scott Pegada Martelo com Corda na Polia', 'https://static.exercisedb.dev/media/PcPe0P5.gif'),
    ('D9qe7CM', 'Inclinação Pélvica para Ponte de Glúteo', 'https://static.exercisedb.dev/media/D9qe7CM.gif'),
    ('DU5Kkj2', 'Rosca Inversa Unilateral em Pé com Halter', 'https://static.exercisedb.dev/media/DU5Kkj2.gif'),
    ('yRYyfdA', 'Alongamento Sentado Posterior de Coxa na Bola Suíça', 'https://static.exercisedb.dev/media/yRYyfdA.gif'),
    ('P14Dz9D', 'Crucifixo Inclinado Unilateral na Bola Suíça na Polia', 'https://static.exercisedb.dev/media/P14Dz9D.gif'),
    ('vR1vold', 'Agachamento Zercher Completo com Barra', 'https://static.exercisedb.dev/media/vR1vold.gif'),
    ('7ePTw4B', 'Alongamento Sentado Tríceps na Bola Suíça', 'https://static.exercisedb.dev/media/7ePTw4B.gif'),
    ('uWpxD4v', 'Elevação de Joelhos Suspenso com Alças', 'https://static.exercisedb.dev/media/uWpxD4v.gif'),
    ('G7PXMlT', 'Pallof Press Vertical com Elástico', 'https://static.exercisedb.dev/media/G7PXMlT.gif'),
    ('XalXcvM', 'Avanço com Tríceps Francês com Halteres', 'https://static.exercisedb.dev/media/XalXcvM.gif'),
    ('neonEDL', 'Crucifixo no Solo (com Barra)', 'https://static.exercisedb.dev/media/neonEDL.gif'),
    ('sJFIDIp', 'Rosca Concentrada Bíceps Perna', 'https://static.exercisedb.dev/media/sJFIDIp.gif'),
    ('2zNKRUB', 'Punho Círculos', 'https://static.exercisedb.dev/media/2zNKRUB.gif'),
    ('3T12T87', 'Extensão de Tríceps Bilateral em Pé Curvada com Halteres', 'https://static.exercisedb.dev/media/3T12T87.gif'),
    ('WU9BLIs', 'Rotação Russa com Peso (Pernas Elevadas)', 'https://static.exercisedb.dev/media/WU9BLIs.gif'),
    ('BmrwWzo', 'Puxada Sumô Através com Halteres', 'https://static.exercisedb.dev/media/BmrwWzo.gif'),
    ('1bQkKZK', 'Bom Dia com Joelho Flexionado no Smith', 'https://static.exercisedb.dev/media/1bQkKZK.gif'),
    ('wyaqzOS', 'Extensão de Tríceps Unilateral Deitada Pegada Pronada com Halter', 'https://static.exercisedb.dev/media/wyaqzOS.gif'),
    ('NAgVB3t', 'Extensão na Roda Abdominal', 'https://static.exercisedb.dev/media/NAgVB3t.gif'),
    ('1g5bPpA', 'Polichinelo com Salto', 'https://static.exercisedb.dev/media/1g5bPpA.gif'),
    ('OUQ0ZyW', 'Encolhimento de Ombros no Smith', 'https://static.exercisedb.dev/media/OUQ0ZyW.gif'),
    ('hCjGsRQ', 'Prancha Potência Apoios', 'https://static.exercisedb.dev/media/hCjGsRQ.gif'),
    ('KZXAtKQ', 'Flexão de Braços Pegada Fechada Fora com Halteres', 'https://static.exercisedb.dev/media/KZXAtKQ.gif'),
    ('jjUPrze', 'Desenvolvimento Militar em Pé no Smith', 'https://static.exercisedb.dev/media/jjUPrze.gif'),
    ('K9VL0Jq', 'Avanço com Rotação de Tronco', 'https://static.exercisedb.dev/media/K9VL0Jq.gif'),
    ('ZEkjZDi', 'Desenvolvimento Militar Bilateral Sentado com Kettlebell', 'https://static.exercisedb.dev/media/ZEkjZDi.gif'),
    ('mWppALS', 'Abdominal Adutores', 'https://static.exercisedb.dev/media/mWppALS.gif'),
    ('r29jP7S', 'Panturrilha Sentada com Halteres', 'https://static.exercisedb.dev/media/r29jP7S.gif'),
    ('peAeMR3', 'Desenvolvimento com Elástico', 'https://static.exercisedb.dev/media/peAeMR3.gif'),
    ('hfmQ0Tz', 'Rosca de Punho em Pé Costas no Smith', 'https://static.exercisedb.dev/media/hfmQ0Tz.gif'),
    ('Y9hNPcN', 'Abdominal Lateral Sentado (na Parede)', 'https://static.exercisedb.dev/media/Y9hNPcN.gif'),
    ('MgKwAAo', 'Remada Inclinada com Corda no Banco na Polia', 'https://static.exercisedb.dev/media/MgKwAAo.gif'),
    ('LEprlgG', 'Puxada Frontal Completo Amplitude Completa na Polia', 'https://static.exercisedb.dev/media/LEprlgG.gif'),
    ('VaP75jl', 'Avanço Posterior com Barra', 'https://static.exercisedb.dev/media/VaP75jl.gif'),
    ('P2lNrGL', 'Rosca Scott na Polia', 'https://static.exercisedb.dev/media/P2lNrGL.gif'),
    ('IeDEXTe', 'Panturrilha Sentada no Perna na Máquina', 'https://static.exercisedb.dev/media/IeDEXTe.gif'),
    ('mgejmGP', 'Abdominal Completo Mãos na Nuca Meio', 'https://static.exercisedb.dev/media/mgejmGP.gif'),
    ('SKXQAx3', 'Abdominal Invertido no Rolo', 'https://static.exercisedb.dev/media/SKXQAx3.gif'),
    ('Ia7tumC', 'Panturrilha Unilateral Sentada com Halter', 'https://static.exercisedb.dev/media/Ia7tumC.gif'),
    ('GibBPPg', 'Ponte de Glúteo Marcha', 'https://static.exercisedb.dev/media/GibBPPg.gif'),
    ('UHJlbu3', 'Balanço com Kettlebell', 'https://static.exercisedb.dev/media/UHJlbu3.gif'),
    ('epOSYUZ', 'Flexão de Braços Hindu Modificado', 'https://static.exercisedb.dev/media/epOSYUZ.gif'),
    ('JbC2iaV', 'Alongamento Coluna', 'https://static.exercisedb.dev/media/JbC2iaV.gif'),
    ('S8mo30S', 'Elevação Frontal em Pé Cabeça com Barra', 'https://static.exercisedb.dev/media/S8mo30S.gif'),
    ('O4oIqQD', 'Remada Unilateral em Pé com Peso Corporal (com Toalha)', 'https://static.exercisedb.dev/media/O4oIqQD.gif'),
    ('p9cCe2r', 'Rotação Diagonal', 'https://static.exercisedb.dev/media/p9cCe2r.gif'),
    ('WKMQzCD', 'Avanço Passe Através com Kettlebell', 'https://static.exercisedb.dev/media/WKMQzCD.gif'),
    ('C9LuR4A', 'Panturrilha Burrinho na Máquina', 'https://static.exercisedb.dev/media/C9LuR4A.gif'),
    ('3tAXPQ6', 'Rosca de Punho Invertida no Banco com Halteres', 'https://static.exercisedb.dev/media/3tAXPQ6.gif'),
    ('ZIViNh1', 'Remada Inclinada Unilateral Pegada Invertida no Banco com Halter', 'https://static.exercisedb.dev/media/ZIViNh1.gif'),
    ('b2Uoz54', 'Elevação Frontal com Barra', 'https://static.exercisedb.dev/media/b2Uoz54.gif'),
    ('7uFJuXp', 'Ajoelhado com Elevação de Peso', 'https://static.exercisedb.dev/media/7uFJuXp.gif'),
    ('BCUR88E', 'Extensão de Tríceps Unilateral em Pé com Halter', 'https://static.exercisedb.dev/media/BCUR88E.gif'),
    ('e4ojVhP', 'Rosca Bíceps Pegada Invertida com Halteres', 'https://static.exercisedb.dev/media/e4ojVhP.gif'),
    ('hbY9wqG', 'Repetições Frontal na Máquina', 'https://static.exercisedb.dev/media/hbY9wqG.gif'),
    ('XSCHmiI', 'Ciclo Treinador Cruzado', 'https://static.exercisedb.dev/media/XSCHmiI.gif'),
    ('Hgs6Nl1', 'Elevação de Pernas Sentada', 'https://static.exercisedb.dev/media/Hgs6Nl1.gif'),
    ('UmpPAAe', 'Tríceps Coice em Pé com Halteres', 'https://static.exercisedb.dev/media/UmpPAAe.gif'),
    ('ZsiqXYa', 'Supino com Barra', 'https://static.exercisedb.dev/media/ZsiqXYa.gif'),
    ('pX9Elbe', 'Arremesso de Peito com Corrida (Bola Medicinal)', 'https://static.exercisedb.dev/media/pX9Elbe.gif'),
    ('f1jf47L', 'Desenvolvimento Sentado com Halteres (Pegada Neutra)', 'https://static.exercisedb.dev/media/f1jf47L.gif'),
    ('HMzLjXx', 'Barra Fixa Pronada com Peso', 'https://static.exercisedb.dev/media/HMzLjXx.gif'),
    ('OVLmUuL', 'Supino Inclinado Palma com Halteres', 'https://static.exercisedb.dev/media/OVLmUuL.gif'),
    ('6sYyrRX', 'Rotação de Tronco Deitada com Joelho Flexionado', 'https://static.exercisedb.dev/media/6sYyrRX.gif'),
    ('zhF9lW4', 'Extensão Abdominal na Roda com Roda com Elástico', 'https://static.exercisedb.dev/media/zhF9lW4.gif'),
    ('bmwlYvD', 'Gorila', 'https://static.exercisedb.dev/media/bmwlYvD.gif'),
    ('Gi2BXfK', 'Tríceps Coice Alternado em Pé com Halteres', 'https://static.exercisedb.dev/media/Gi2BXfK.gif'),
    ('QChZi3x', 'Agachamento com Braços Acima', 'https://static.exercisedb.dev/media/QChZi3x.gif'),
    ('CmEr4pM', 'Puxada Atrás da Nuca Posterior Pegada Aberta na Polia', 'https://static.exercisedb.dev/media/CmEr4pM.gif'),
    ('iK59oEA', 'Pullover Deitado na Bola Suíça com Halteres', 'https://static.exercisedb.dev/media/iK59oEA.gif'),
    ('B1EVP9F', 'Flexão de Braços Inclinada', 'https://static.exercisedb.dev/media/B1EVP9F.gif'),
    ('Ser9eQp', 'Extensão de Tríceps na Máquina', 'https://static.exercisedb.dev/media/Ser9eQp.gif'),
    ('r7cT9YD', 'Rotação Russa Movimento Assistido', 'https://static.exercisedb.dev/media/r7cT9YD.gif'),
    ('MU9HnE7', 'Tríceps Banco com Peso', 'https://static.exercisedb.dev/media/MU9HnE7.gif'),
    ('zFzbBfL', 'Abdominal Completo com Elástico', 'https://static.exercisedb.dev/media/zFzbBfL.gif'),
    ('ziFKQXP', 'Supino para Tríceps Unilateral na Bola Suíça Francês com Halter', 'https://static.exercisedb.dev/media/ziFKQXP.gif'),
    ('S1JXDAG', 'Rotação de Tronco Sentada com Elástico', 'https://static.exercisedb.dev/media/S1JXDAG.gif'),
    ('9IxJdtC', 'Elevação Deitada Perna Quadril', 'https://static.exercisedb.dev/media/9IxJdtC.gif'),
    ('4KJEpzb', 'Arremesso Suspenso Base Invertida de Posição com Kettlebell', 'https://static.exercisedb.dev/media/4KJEpzb.gif'),
    ('ZgwWBoC', 'Remada Thibaudeau Caiaque na Polia', 'https://static.exercisedb.dev/media/ZgwWBoC.gif'),
    ('0rHfvy9', 'Flexão de Pernas Inversa (na Polia de Barra Fixa)', 'https://static.exercisedb.dev/media/0rHfvy9.gif'),
    ('641mIfk', 'Supino para Tríceps Inclinado Pegada Invertida com Barra', 'https://static.exercisedb.dev/media/641mIfk.gif'),
    ('yaAxcQr', 'Com Corda Escalada', 'https://static.exercisedb.dev/media/yaAxcQr.gif'),
    ('aDoFKrE', 'Peitoral Passe com Bola Medicinal', 'https://static.exercisedb.dev/media/aDoFKrE.gif'),
    ('xi0yckC', 'Elevação Inclinada Ombro com Barra', 'https://static.exercisedb.dev/media/xi0yckC.gif'),
    ('P2nRiUa', 'Rosca Scott Zottman em Pé com Halteres', 'https://static.exercisedb.dev/media/P2nRiUa.gif'),
    ('O8Aq69u', 'Rosca Scott Invertida com Halteres', 'https://static.exercisedb.dev/media/O8Aq69u.gif'),
    ('9RT8oQW', 'Tríceps Banco no Solo', 'https://static.exercisedb.dev/media/9RT8oQW.gif'),
    ('1GPHRyK', 'Abdominal Completo Janda', 'https://static.exercisedb.dev/media/1GPHRyK.gif'),
    ('RGLscZM', 'Agachamento Barra Baixa no Smith', 'https://static.exercisedb.dev/media/RGLscZM.gif'),
    ('7inpWch', 'Rosca Concentrada em Pé com Halter', 'https://static.exercisedb.dev/media/7inpWch.gif'),
    ('0IgNjSM', 'Rosca Inversa em Pé com Halteres', 'https://static.exercisedb.dev/media/0IgNjSM.gif'),
    ('5vfAI0I', 'Desenvolvimento Scott com Halteres', 'https://static.exercisedb.dev/media/5vfAI0I.gif'),
    ('nAuHPcD', 'Tríceps Francês Unilateral com Halter (no Banco)', 'https://static.exercisedb.dev/media/nAuHPcD.gif'),
    ('znP9SIh', 'Abraço Joelhos para Peitoral', 'https://static.exercisedb.dev/media/znP9SIh.gif'),
    ('8oYqOt9', 'Rosca Sentada na Polia', 'https://static.exercisedb.dev/media/8oYqOt9.gif'),
    ('BwSNDGt', 'Rosca de Punho Invertida Unilateral com Halter', 'https://static.exercisedb.dev/media/BwSNDGt.gif'),
    ('PzNxakt', 'Empurrão de Panturrilha na Parede', 'https://static.exercisedb.dev/media/PzNxakt.gif'),
    ('vUTfFHw', 'Rosca de Punho com Elástico', 'https://static.exercisedb.dev/media/vUTfFHw.gif'),
    ('BbfB8Gb', 'Básico Ponta dos Pés Toque', 'https://static.exercisedb.dev/media/BbfB8Gb.gif'),
    ('TFqbd8t', 'Abdominal no Solo', 'https://static.exercisedb.dev/media/TFqbd8t.gif'),
    ('zGSIWQi', 'Supino Unilateral Deitado com Halter', 'https://static.exercisedb.dev/media/zGSIWQi.gif'),
    ('YqJw82s', 'Supino Pegada Invertida Fechada com Barra', 'https://static.exercisedb.dev/media/YqJw82s.gif'),
    ('M74kdvm', 'Arranco Duplo com Kettlebell', 'https://static.exercisedb.dev/media/M74kdvm.gif'),
    ('HsvHqgf', 'Agachamento com Halteres', 'https://static.exercisedb.dev/media/HsvHqgf.gif'),
    ('ByX0WxV', 'Rosca Martelo Inclinada com Halteres', 'https://static.exercisedb.dev/media/ByX0WxV.gif'),
    ('VtTbiP3', 'Puxada Através com Elástico', 'https://static.exercisedb.dev/media/VtTbiP3.gif'),
    ('3d7wHyd', 'Desenvolvimento Sentado no Banco com Halteres', 'https://static.exercisedb.dev/media/3d7wHyd.gif'),
    ('yB9SvIF', 'Supino Declinado Pegada Fechada no Smith', 'https://static.exercisedb.dev/media/yB9SvIF.gif'),
    ('ThKP69G', 'Tríceps Pulley Pegada Invertida (Barra W) (com Apoio de Braço)', 'https://static.exercisedb.dev/media/ThKP69G.gif'),
    ('4OaumBr', 'Remada em Suspensão', 'https://static.exercisedb.dev/media/4OaumBr.gif'),
    ('Y4QlY8z', 'Elevação Ponta dos Pés no Smith', 'https://static.exercisedb.dev/media/Y4QlY8z.gif'),
    ('QLL2gdc', 'Abdominal Completo Declinado', 'https://static.exercisedb.dev/media/QLL2gdc.gif'),
    ('PkCN2lv', 'Frontal na Máquina', 'https://static.exercisedb.dev/media/PkCN2lv.gif'),
    ('pvBMLHA', 'Flexão de Braços Plus', 'https://static.exercisedb.dev/media/pvBMLHA.gif'),
    ('0JtKWum', 'Burpee com Halteres', 'https://static.exercisedb.dev/media/0JtKWum.gif'),
    ('6t00BsF', 'Supino Inclinado Unilateral na Polia (Bola Suíça)', 'https://static.exercisedb.dev/media/6t00BsF.gif'),
    ('j7XMAyn', 'Crucifixo Cruzado Superior Peitoral na Polia', 'https://static.exercisedb.dev/media/j7XMAyn.gif'),
    ('Pr9Rhf4', 'Crucifixo em Pé na Polia', 'https://static.exercisedb.dev/media/Pr9Rhf4.gif'),
    ('UpAlold', 'Ponte Declinada Posterior', 'https://static.exercisedb.dev/media/UpAlold.gif'),
    ('h8LFzo9', 'Tríceps Testa Deitado com Barra', 'https://static.exercisedb.dev/media/h8LFzo9.gif'),
    ('ia6kIIl', 'Inclinação Meio Joelho', 'https://static.exercisedb.dev/media/ia6kIIl.gif'),
    ('q8aHNoF', 'Rosca de Punho Unilateral com Halter', 'https://static.exercisedb.dev/media/q8aHNoF.gif'),
    ('JmMVpR3', 'Flexão de Braços Pegada Aberta', 'https://static.exercisedb.dev/media/JmMVpR3.gif'),
    ('2DxtqHL', 'Levantamento Terra Lateral Unilateral com Barra', 'https://static.exercisedb.dev/media/2DxtqHL.gif'),
    ('xNrS20v', 'Rosca Inversa com Barra', 'https://static.exercisedb.dev/media/xNrS20v.gif'),
    ('tFToB7l', 'Prancha Invertida com Perna', 'https://static.exercisedb.dev/media/tFToB7l.gif'),
    ('soIB2rj', 'Flexão de Braços Diamante', 'https://static.exercisedb.dev/media/soIB2rj.gif'),
    ('ZSY3MsL', 'Flexão Nórdica Assistida no Solo', 'https://static.exercisedb.dev/media/ZSY3MsL.gif'),
    ('ErqK3UL', 'Passada Atrás com Braços Acima', 'https://static.exercisedb.dev/media/ErqK3UL.gif'),
    ('zoOvPcx', 'Supino Pegada Aberta no Smith', 'https://static.exercisedb.dev/media/zoOvPcx.gif'),
    ('zhMwOwE', 'Extensão Lombar', 'https://static.exercisedb.dev/media/zhMwOwE.gif'),
    ('r0z6xzQ', 'Remada Pendlay com Barra', 'https://static.exercisedb.dev/media/r0z6xzQ.gif'),
    ('5bpPTHv', 'Agachamento Pistola com Kettlebell', 'https://static.exercisedb.dev/media/5bpPTHv.gif'),
    ('rTbyBYV', 'Alongamento Lateral Deitado Dorsal na Bola Suíça', 'https://static.exercisedb.dev/media/rTbyBYV.gif'),
    ('Jsgsc27', 'Remada Curvada Unilateral com Barra', 'https://static.exercisedb.dev/media/Jsgsc27.gif'),
    ('fNGumX0', 'Vai e Vem Degrau', 'https://static.exercisedb.dev/media/fNGumX0.gif'),
    ('aVs3BR3', 'Rotação de Tronco na Polia', 'https://static.exercisedb.dev/media/aVs3BR3.gif'),
    ('5VCj6iH', 'Agachamento Hack com Barra', 'https://static.exercisedb.dev/media/5VCj6iH.gif'),
    ('2KGnL6M', 'Desenvolvimento Unilateral na Máquina', 'https://static.exercisedb.dev/media/2KGnL6M.gif'),
    ('a8VDgLw', 'Caminhada Bicicleta Ergométrica', 'https://static.exercisedb.dev/media/a8VDgLw.gif'),
    ('9gbyYKk', 'Rotação Sentada Quadril Interno com Elástico', 'https://static.exercisedb.dev/media/9gbyYKk.gif'),
    ('67n3r98', 'Desenvolvimento na Máquina', 'https://static.exercisedb.dev/media/67n3r98.gif'),
    ('bbLR7fB', 'Elevação de Pernas Reta Deitada com Elástico', 'https://static.exercisedb.dev/media/bbLR7fB.gif'),
    ('mQ1tBXn', 'Externo Quadril Abdutor Pernas Estendidas', 'https://static.exercisedb.dev/media/mQ1tBXn.gif'),
    ('OIFMAp1', 'Remada Lateral Alta Unilateral na Máquina', 'https://static.exercisedb.dev/media/OIFMAp1.gif'),
    ('6bOA1Oi', 'Inclinação Lateral de Tronco com Peso (na Bola Suíça)', 'https://static.exercisedb.dev/media/6bOA1Oi.gif'),
    ('MSfvriJ', 'Rotação Completa na Barra', 'https://static.exercisedb.dev/media/MSfvriJ.gif'),
    ('7M66AVi', 'Extensão Abdominal na Roda com Barra', 'https://static.exercisedb.dev/media/7M66AVi.gif'),
    ('qOKcgVP', 'Alongamento em Pé Panturrilhas Panturrilha', 'https://static.exercisedb.dev/media/qOKcgVP.gif'),
    ('KhHJ338', 'Flexão de Braços com Prancha Lateral', 'https://static.exercisedb.dev/media/KhHJ338.gif'),
    ('5uFK1xr', 'Extensão de Tríceps Acima da Cabeça Sentada com Barra', 'https://static.exercisedb.dev/media/5uFK1xr.gif'),
    ('qi996YS', 'Agachamento Frontal Pegada Clean com Barra', 'https://static.exercisedb.dev/media/qi996YS.gif'),
    ('78VqWQK', 'Supino Inclinado Pegada Invertida no Smith', 'https://static.exercisedb.dev/media/78VqWQK.gif'),
    ('4c9BhzB', 'Puxada Frontal com V na Barra na Polia', 'https://static.exercisedb.dev/media/4c9BhzB.gif'),
    ('PM1PZjg', 'Avanço com Salto (Pliométrico)', 'https://static.exercisedb.dev/media/PM1PZjg.gif'),
    ('jV65tKx', 'Flexão de Braços Escápula', 'https://static.exercisedb.dev/media/jV65tKx.gif'),
    ('QOA0FD0', 'Elevação Suspensa Perna Quadril com Peso', 'https://static.exercisedb.dev/media/QOA0FD0.gif'),
    ('fTlkJop', 'Elevação Lateral Unilateral Deitada com Halteres', 'https://static.exercisedb.dev/media/fTlkJop.gif'),
    ('WWD6FzI', 'Leg Press 45° Unilateral na Máquina', 'https://static.exercisedb.dev/media/WWD6FzI.gif'),
    ('9n2149Z', 'Agachamento Deitado na Máquina', 'https://static.exercisedb.dev/media/9n2149Z.gif'),
    ('ngPpyRS', 'Desenvolvimento Militar Sentado Atrás Cabeça com Barra', 'https://static.exercisedb.dev/media/ngPpyRS.gif'),
    ('JymLInS', 'Encolhimento de Ombros Inclinado com Halteres', 'https://static.exercisedb.dev/media/JymLInS.gif'),
    ('BKa8dmT', 'Rosca de Punho no Banco Neutro com Halteres', 'https://static.exercisedb.dev/media/BKa8dmT.gif'),
    ('CggQhII', 'Desenvolvimento Militar na Máquina', 'https://static.exercisedb.dev/media/CggQhII.gif'),
    ('9Ap7miY', 'Abdominal Declinado', 'https://static.exercisedb.dev/media/9Ap7miY.gif'),
    ('blBXysN', 'Desenvolvimento Militar Bilateral com Kettlebell', 'https://static.exercisedb.dev/media/blBXysN.gif'),
    ('WgJnBH5', 'Rosca Bíceps Sentada com Halteres (na Bola Suíça)', 'https://static.exercisedb.dev/media/WgJnBH5.gif'),
    ('Mxa7Cr8', 'Remada Invertida no Banco', 'https://static.exercisedb.dev/media/Mxa7Cr8.gif'),
    ('QUDd8WS', 'Abdominal no Solo Oblíquo', 'https://static.exercisedb.dev/media/QUDd8WS.gif'),
    ('i4JkUaL', 'Flexionado Lateral com Barra', 'https://static.exercisedb.dev/media/i4JkUaL.gif'),
    ('qEse6fe', 'Flexão de Braços Ombro Toque', 'https://static.exercisedb.dev/media/qEse6fe.gif'),
    ('YPoVrBi', 'Rotação Sentada Ombro Interno na Polia', 'https://static.exercisedb.dev/media/YPoVrBi.gif'),
    ('kesXOpB', 'Remada Declinada Sentada Pegada Aberta na Polia', 'https://static.exercisedb.dev/media/kesXOpB.gif'),
    ('ms7tjSG', 'Flexão de Pernas Inversa (Apoio no Banco)', 'https://static.exercisedb.dev/media/ms7tjSG.gif'),
    ('1cTf2Ux', 'Supino para Tríceps em Pé Francês com Barra W', 'https://static.exercisedb.dev/media/1cTf2Ux.gif'),
    ('vpQaQkH', 'Esqui Ergômetro', 'https://static.exercisedb.dev/media/vpQaQkH.gif'),
    ('pj0X0tF', 'Elevação Pernas Estendidas Suspensa Quadril', 'https://static.exercisedb.dev/media/pj0X0tF.gif'),
    ('WhuFnR7', 'Elevação de Pernas Reta Deitada no Banco', 'https://static.exercisedb.dev/media/WhuFnR7.gif'),
    ('nlJsbkW', 'Rosca Direta com Halteres (com Apoio de Braço)', 'https://static.exercisedb.dev/media/nlJsbkW.gif'),
    ('MKIelrR', 'Supino Unilateral na Bola Suíça na Polia', 'https://static.exercisedb.dev/media/MKIelrR.gif'),
    ('FAoIFMw', 'Paralelas Unilateral', 'https://static.exercisedb.dev/media/FAoIFMw.gif'),
    ('NvfE43H', 'Rosca Concentrada na Polia', 'https://static.exercisedb.dev/media/NvfE43H.gif'),
    ('7jGOBF3', 'Supino Fechado com Halteres (Tríceps)', 'https://static.exercisedb.dev/media/7jGOBF3.gif'),
    ('xdYPUtE', 'Agachamento Sissy', 'https://static.exercisedb.dev/media/xdYPUtE.gif'),
    ('hBGWILP', 'Adução de Quadril na Polia', 'https://static.exercisedb.dev/media/hBGWILP.gif'),
    ('G7xoEzr', 'Elevação de Pernas Alternada Sentada com Barra', 'https://static.exercisedb.dev/media/G7xoEzr.gif'),
    ('3omWx6P', 'Rosca Bíceps Alternada com Elástico', 'https://static.exercisedb.dev/media/3omWx6P.gif'),
    ('sVQCCeG', 'Marcha Sentado (na Parede)', 'https://static.exercisedb.dev/media/sVQCCeG.gif'),
    ('3uj0Ozg', 'Alongamento Dinâmico Peitoral', 'https://static.exercisedb.dev/media/3uj0Ozg.gif'),
    ('oHg8eop', 'Arremesso ao Solo Acima da Cabeça com Bola Medicinal', 'https://static.exercisedb.dev/media/oHg8eop.gif'),
    ('Yg7MJAT', 'Elevação Lateral Unilateral com Apoio com Halter', 'https://static.exercisedb.dev/media/Yg7MJAT.gif'),
    ('tJ5nYqo', 'Rosca Bíceps com Barra W (com Apoio de Braço)', 'https://static.exercisedb.dev/media/tJ5nYqo.gif'),
    ('u27Kcdz', 'Extensão no Banco Quadril', 'https://static.exercisedb.dev/media/u27Kcdz.gif'),
    ('QoHIhPl', 'Alongamento Atrás Cabeça Peitoral', 'https://static.exercisedb.dev/media/QoHIhPl.gif'),
    ('7aolH9D', 'Arremesso de Peito Contínuo com Bola Medicinal', 'https://static.exercisedb.dev/media/7aolH9D.gif'),
    ('HsjbB1z', 'Avanço no Smith', 'https://static.exercisedb.dev/media/HsjbB1z.gif'),
    ('GxDwDX0', 'Alongamento de Panturrilha Deitado', 'https://static.exercisedb.dev/media/GxDwDX0.gif'),
    ('rjtuP6X', 'Caminhada Cruzada Elíptico Treinador', 'https://static.exercisedb.dev/media/rjtuP6X.gif'),
    ('LeaZOIz', 'Rosca Martelo Alternada em Pé com Halteres', 'https://static.exercisedb.dev/media/LeaZOIz.gif'),
    ('uTBt1HV', 'Barra Fixa Escapular', 'https://static.exercisedb.dev/media/uTBt1HV.gif'),
    ('gx7s7uF', 'Supino Inclinado Pegada Fechada com Barra', 'https://static.exercisedb.dev/media/gx7s7uF.gif'),
    ('g9AsZ8P', 'Remada Unilateral com Kettlebell', 'https://static.exercisedb.dev/media/g9AsZ8P.gif'),
    ('iQ241UP', 'Abdominal Completo Meio', 'https://static.exercisedb.dev/media/iQ241UP.gif'),
    ('ZSJNetl', 'Remada Alta na Polia (Ajoelhado)', 'https://static.exercisedb.dev/media/ZSJNetl.gif'),
    ('eYnzaCm', 'Puxada Frontal na Barra na Polia', 'https://static.exercisedb.dev/media/eYnzaCm.gif'),
    ('wfotm7S', 'Agachamento com Salto em Queda', 'https://static.exercisedb.dev/media/wfotm7S.gif'),
    ('VEcJRo2', 'Elevação Suspensa Perna Quadril', 'https://static.exercisedb.dev/media/VEcJRo2.gif'),
    ('PbzNu7c', 'Elevação em Y no Banco Inclinado (Halteres)', 'https://static.exercisedb.dev/media/PbzNu7c.gif'),
    ('RRWFUcw', 'Avanço com Halteres', 'https://static.exercisedb.dev/media/RRWFUcw.gif'),
    ('A2upspL', 'Panturrilha Burrinho Unilateral', 'https://static.exercisedb.dev/media/A2upspL.gif'),
    ('elhhVgj', 'Agachamento Base Estreita com Barra', 'https://static.exercisedb.dev/media/elhhVgj.gif'),
    ('4dF3maG', 'Rosca Scott Unilateral Pegada Martelo com Halter', 'https://static.exercisedb.dev/media/4dF3maG.gif'),
    ('Hj4FOCd', 'Pullover Declinado Pegada Aberta com Barra', 'https://static.exercisedb.dev/media/Hj4FOCd.gif'),
    ('yRpV5TC', 'Ombro Toque', 'https://static.exercisedb.dev/media/yRpV5TC.gif'),
    ('NNoHCEA', 'Agachamento Profundo no Smith', 'https://static.exercisedb.dev/media/NNoHCEA.gif'),
    ('E4PwJqI', 'Flexão Nórdica Assistida', 'https://static.exercisedb.dev/media/E4PwJqI.gif'),
    ('d7z1Y7V', 'Abraço na Bola Suíça', 'https://static.exercisedb.dev/media/d7z1Y7V.gif'),
    ('O95afRA', 'Caminhada Monstro', 'https://static.exercisedb.dev/media/O95afRA.gif'),
    ('bJYHBIN', 'Panturrilha em Pé com Peso Corporal', 'https://static.exercisedb.dev/media/bJYHBIN.gif'),
    ('LuBEORI', 'Remada Curvada na Barra na Máquina', 'https://static.exercisedb.dev/media/LuBEORI.gif'),
    ('MY9P1WA', 'Supino Declinado Pegada Invertida no Smith', 'https://static.exercisedb.dev/media/MY9P1WA.gif'),
    ('szIn2UK', 'Abdominal Negativo', 'https://static.exercisedb.dev/media/szIn2UK.gif'),
    ('0V2YQjW', 'Barra Fixa (Pegada Neutra)', 'https://static.exercisedb.dev/media/0V2YQjW.gif'),
    ('ESOd5Pl', 'Crucifixo Inclinado com Halteres', 'https://static.exercisedb.dev/media/ESOd5Pl.gif'),
    ('KUaoUV8', 'Stiff Pernas Estendidas no Elástico', 'https://static.exercisedb.dev/media/KUaoUV8.gif'),
    ('x0lwvfq', 'Tríceps Coice Alternado Sentado Curvado com Halteres', 'https://static.exercisedb.dev/media/x0lwvfq.gif'),
    ('MzNnwx9', 'Encolhimento de Ombros Costas no Smith', 'https://static.exercisedb.dev/media/MzNnwx9.gif'),
    ('Bpkf41o', 'Crucifixo Unilateral na Bola Suíça Peitoral com Halter', 'https://static.exercisedb.dev/media/Bpkf41o.gif'),
    ('EIsE3u8', 'Remada Curvada Unilateral na Polia', 'https://static.exercisedb.dev/media/EIsE3u8.gif'),
    ('P9ZRyLT', 'Crucifixo Hyght com Halteres', 'https://static.exercisedb.dev/media/P9ZRyLT.gif'),
    ('pmnrOp0', 'Puxada Unilateral Ajoelhada com Elástico', 'https://static.exercisedb.dev/media/pmnrOp0.gif'),
    ('ocYc6Db', 'Desenvolvimento Unilateral em Pé Palma com Halter', 'https://static.exercisedb.dev/media/ocYc6Db.gif'),
    ('2gPfomN', 'Abdominal Completo 3 4', 'https://static.exercisedb.dev/media/2gPfomN.gif'),
    ('xHKN2s8', 'Arranco Unilateral com Barra', 'https://static.exercisedb.dev/media/xHKN2s8.gif'),
    ('jdiExfW', 'Remada Invertida com Alças', 'https://static.exercisedb.dev/media/jdiExfW.gif'),
    ('dPmaUaU', 'Elevação de Panturrilha em Pé com Halteres', 'https://static.exercisedb.dev/media/dPmaUaU.gif'),
    ('6MaEjVA', 'Panturrilha em Pé Perna no Smith', 'https://static.exercisedb.dev/media/6MaEjVA.gif'),
    ('KZn52RC', 'Abdominal Completo Perna (Braços Estendidos)', 'https://static.exercisedb.dev/media/KZn52RC.gif'),
    ('X7jbxra', 'Alongamento Círculos Joelho', 'https://static.exercisedb.dev/media/X7jbxra.gif'),
    ('fZFZ704', 'Rotação Russa com Peso', 'https://static.exercisedb.dev/media/fZFZ704.gif'),
    ('PXTIwgu', 'Braço Estilingue Pernas Reto Suspenso', 'https://static.exercisedb.dev/media/PXTIwgu.gif'),
    ('oMypNrz', 'Alongamento Quadril no Rolo', 'https://static.exercisedb.dev/media/oMypNrz.gif'),
    ('QyO6Uma', 'Supino Declinado Pegada Invertida Fechada no Smith', 'https://static.exercisedb.dev/media/QyO6Uma.gif'),
    ('HtfCpfi', 'Salto Estrela', 'https://static.exercisedb.dev/media/HtfCpfi.gif'),
    ('0jp9Rlz', 'Panturrilha Unilateral no Solo', 'https://static.exercisedb.dev/media/0jp9Rlz.gif'),
    ('J9zIWig', 'Avanço Alto Joelhos', 'https://static.exercisedb.dev/media/J9zIWig.gif'),
    ('wbUYILZ', 'Flexão de Braços Invertida Cotovelo', 'https://static.exercisedb.dev/media/wbUYILZ.gif'),
    ('fXfqg1E', 'Barra Fixa Pronada Unilateral com Peso', 'https://static.exercisedb.dev/media/fXfqg1E.gif'),
    ('25GPyDY', 'Rosca Direta com Barra', 'https://static.exercisedb.dev/media/25GPyDY.gif'),
    ('e25F58f', 'Crucifixo Invertido Unilateral com Halter (com Apoio)', 'https://static.exercisedb.dev/media/e25F58f.gif'),
    ('2NImIAG', 'Rosca Bíceps na Bola Suíça com Perna Elevado com Halteres', 'https://static.exercisedb.dev/media/2NImIAG.gif'),
    ('2LQkNPW', 'Alongamento Quadril Flexor na Bola Suíça', 'https://static.exercisedb.dev/media/2LQkNPW.gif'),
    ('UXpKJoq', 'Mesa Flexora (2 Sobe / 1 Desce)', 'https://static.exercisedb.dev/media/UXpKJoq.gif'),
    ('VhX2JdE', 'Rosca de Punho em Pé Costas na Polia', 'https://static.exercisedb.dev/media/VhX2JdE.gif'),
    ('BRImeP8', 'Paralelas Sentada na Máquina', 'https://static.exercisedb.dev/media/BRImeP8.gif'),
    ('XIHEoCG', 'Panturrilhas em Pé', 'https://static.exercisedb.dev/media/XIHEoCG.gif'),
    ('8eqjhOl', 'Supino Inclinado Pegada Neutra com Halteres', 'https://static.exercisedb.dev/media/8eqjhOl.gif'),
    ('yQe5HpE', 'Rotação de Tronco em Pé com Barra', 'https://static.exercisedb.dev/media/yQe5HpE.gif'),
    ('sZOR9EV', 'Rotação de Tronco Ajoelhada na Máquina', 'https://static.exercisedb.dev/media/sZOR9EV.gif'),
    ('eVxAzgz', 'Elevação Inclinada Perna Quadril (Pernas Estendidas)', 'https://static.exercisedb.dev/media/eVxAzgz.gif'),
    ('i8BdLTK', 'Pullover Braços Estendidos com Halteres', 'https://static.exercisedb.dev/media/i8BdLTK.gif'),
    ('yn8yg1r', 'Agachamento Goblet com Halter', 'https://static.exercisedb.dev/media/yn8yg1r.gif'),
    ('GrO65fd', 'Supino Declinado com Barra', 'https://static.exercisedb.dev/media/GrO65fd.gif'),
    ('MaMuGH6', 'Barra Fixa Supinada na Máquina', 'https://static.exercisedb.dev/media/MaMuGH6.gif'),
    ('V07qpXy', 'Leg Press Alternado na Máquina', 'https://static.exercisedb.dev/media/V07qpXy.gif'),
    ('7E06s6d', 'Flexão de Braços Peitoral Toque', 'https://static.exercisedb.dev/media/7E06s6d.gif'),
    ('7D5bgLT', 'Rosca Scott Sentada com Halteres', 'https://static.exercisedb.dev/media/7D5bgLT.gif'),
    ('e4aFmFY', 'Elevação Frontal com Peso', 'https://static.exercisedb.dev/media/e4aFmFY.gif'),
    ('NZ5Qqkz', 'Paralelas Invertida', 'https://static.exercisedb.dev/media/NZ5Qqkz.gif'),
    ('5fKX7wi', 'Extensão de Tríceps Acima da Cabeça Unilateral Sentada Pegada Invertida com Halter', 'https://static.exercisedb.dev/media/5fKX7wi.gif'),
    ('osdXT3K', 'Desenvolvimento com Impulso Unilateral com Kettlebell', 'https://static.exercisedb.dev/media/osdXT3K.gif'),
    ('6em2Dxj', 'Rosca Martelo Alternada Sentada com Halteres', 'https://static.exercisedb.dev/media/6em2Dxj.gif'),
    ('YAk5dIw', 'Barra Fixa Pronada Pegada Invertida', 'https://static.exercisedb.dev/media/YAk5dIw.gif'),
    ('weoDEpH', 'Elevação de Pernas Reta Cadeira Abdominal', 'https://static.exercisedb.dev/media/weoDEpH.gif'),
    ('SiWCcTN', 'Arremesso Potência', 'https://static.exercisedb.dev/media/SiWCcTN.gif'),
    ('Dsfz0Id', 'Rosca Concentrada Sentada Pegada Fechada com Barra W', 'https://static.exercisedb.dev/media/Dsfz0Id.gif'),
    ('kMzUs9Y', 'Avanço para Frente', 'https://static.exercisedb.dev/media/kMzUs9Y.gif'),
    ('Zwiw7XR', 'Rosca Bíceps Alternada na Bola Suíça com Perna Elevado com Halteres', 'https://static.exercisedb.dev/media/Zwiw7XR.gif'),
    ('X6C6i5Y', 'Paralelas (Tríceps)', 'https://static.exercisedb.dev/media/X6C6i5Y.gif'),
    ('7I6LNUG', 'Remada Sentada na Máquina', 'https://static.exercisedb.dev/media/7I6LNUG.gif'),
    ('DgZQ11d', 'Supino para Tríceps Declinado Pegada Fechada Facial com Barra W', 'https://static.exercisedb.dev/media/DgZQ11d.gif'),
    ('9GXrTE6', 'Panturrilha Unilateral no Solo no Smith', 'https://static.exercisedb.dev/media/9GXrTE6.gif'),
    ('Q6bvyen', 'Elevação Reta com Rotação Suspensa Perna Quadril', 'https://static.exercisedb.dev/media/Q6bvyen.gif'),
    ('ZnJHhMk', 'Abdominal na Máquina (Apoio no Peito)', 'https://static.exercisedb.dev/media/ZnJHhMk.gif'),
    ('hHy8tQG', 'Crucifixo Unilateral na Bola Suíça na Polia', 'https://static.exercisedb.dev/media/hHy8tQG.gif'),
    ('cJgSTmh', 'Abdominal Oblíquo', 'https://static.exercisedb.dev/media/cJgSTmh.gif'),
    ('0CXGHya', 'Variação Cruzado na Polia', 'https://static.exercisedb.dev/media/0CXGHya.gif'),
    ('D1xYJAU', 'Rosca de Punho no Banco com Halteres', 'https://static.exercisedb.dev/media/D1xYJAU.gif'),
    ('gGNQmVt', 'Afundo Unilateral com Barra', 'https://static.exercisedb.dev/media/gGNQmVt.gif'),
    ('6MfS53i', 'Extensão de Tríceps Unilateral Deitada com Halteres', 'https://static.exercisedb.dev/media/6MfS53i.gif'),
    ('LL1UiTX', 'Supino para Tríceps Inclinado Unilateral Pegada Martelo com Halter', 'https://static.exercisedb.dev/media/LL1UiTX.gif'),
    ('qCNVnaU', 'Panturrilha no Leg Press 45° na Máquina', 'https://static.exercisedb.dev/media/qCNVnaU.gif'),
    ('XPUDTt7', 'Flexão em V para Cobra (Ombros e Peito)', 'https://static.exercisedb.dev/media/XPUDTt7.gif'),
    ('kTbSH9h', 'Desenvolvimento Sentado com Barra', 'https://static.exercisedb.dev/media/kTbSH9h.gif'),
    ('903mzG8', 'Desenvolvimento no Smith', 'https://static.exercisedb.dev/media/903mzG8.gif'),
    ('PskORrA', 'Tríceps Pulley na Polia (Braços Estendidos)', 'https://static.exercisedb.dev/media/PskORrA.gif'),
    ('8urJS9b', 'Hiperextensão Lombar com Peso (na Bola Suíça)', 'https://static.exercisedb.dev/media/8urJS9b.gif'),
    ('FFRP97T', 'Abdominal Sapo', 'https://static.exercisedb.dev/media/FFRP97T.gif'),
    ('7gdLIXa', 'Supino Deitado Pegada Martelo com Halteres', 'https://static.exercisedb.dev/media/7gdLIXa.gif'),
    ('bQy2Eni', 'Tríceps Coice Unilateral com Halter', 'https://static.exercisedb.dev/media/bQy2Eni.gif'),
    ('Uto7l43', 'Alongamento Frontal Peitoral de Ombro', 'https://static.exercisedb.dev/media/Uto7l43.gif'),
    ('laVRfDf', 'Elevação Frontal em Pé Acima Cabeça com Halteres', 'https://static.exercisedb.dev/media/laVRfDf.gif'),
    ('uL9CsKm', 'Tornozelo Círculos', 'https://static.exercisedb.dev/media/uL9CsKm.gif'),
    ('0L2KwtI', 'Alongamento Quadril Dorsal no Rolo', 'https://static.exercisedb.dev/media/0L2KwtI.gif'),
    ('yaMIo4D', 'Remada Inclinada no Banco na Polia', 'https://static.exercisedb.dev/media/yaMIo4D.gif'),
    ('X3cqyXz', 'Remada Curvada na Máquina', 'https://static.exercisedb.dev/media/X3cqyXz.gif'),
    ('Kyd9Rz5', 'Desenvolvimento Militar em Pé Pegada Aberta com Barra', 'https://static.exercisedb.dev/media/Kyd9Rz5.gif'),
    ('jtFKbt5', 'Rosca Sentada com Barra W', 'https://static.exercisedb.dev/media/jtFKbt5.gif'),
    ('vrhHa6D', 'Barra Fixa Pegada Neutra no Gráviton', 'https://static.exercisedb.dev/media/vrhHa6D.gif'),
    ('nuBF9MO', 'Em V Suspenso', 'https://static.exercisedb.dev/media/nuBF9MO.gif'),
    ('bjqbauy', 'Contração em Pé Mão com Peso', 'https://static.exercisedb.dev/media/bjqbauy.gif'),
    ('NbVPDMW', 'Rosca Direta com Halteres', 'https://static.exercisedb.dev/media/NbVPDMW.gif'),
    ('DT14T9T', 'Pulldown com Braços Estendidos na Polia (Corda)', 'https://static.exercisedb.dev/media/DT14T9T.gif'),
    ('IGjKj1v', 'Remada Sentada Pegada Estreita na Máquina', 'https://static.exercisedb.dev/media/IGjKj1v.gif'),
    ('iPm26QU', 'Queda da Caixa com Aterrissagem Unilateral', 'https://static.exercisedb.dev/media/iPm26QU.gif'),
    ('en550rk', 'Tríceps Coice Sentado com Halteres', 'https://static.exercisedb.dev/media/en550rk.gif'),
    ('7Hg55JG', 'Arremesso com Halteres', 'https://static.exercisedb.dev/media/7Hg55JG.gif'),
    ('jvp6DiD', 'Cotovelo para Joelho', 'https://static.exercisedb.dev/media/jvp6DiD.gif'),
    ('myfUsKf', 'Crucifixo Invertido na Máquina', 'https://static.exercisedb.dev/media/myfUsKf.gif'),
    ('Nu7jqFE', 'Remada Reta Sentada Costas com Faixa Elástica', 'https://static.exercisedb.dev/media/Nu7jqFE.gif'),
    ('DFGXwZr', 'Maior Alongamento do Mundo', 'https://static.exercisedb.dev/media/DFGXwZr.gif'),
    ('jHAnWmT', 'Supino Inclinado na Máquina', 'https://static.exercisedb.dev/media/jHAnWmT.gif'),
    ('chfnQnM', 'Alongamento Costas Peitoral', 'https://static.exercisedb.dev/media/chfnQnM.gif'),
    ('G08RZcQ', 'Rosca Direta na Polia', 'https://static.exercisedb.dev/media/G08RZcQ.gif'),
    ('Gm2Uv1z', 'Extensão de Tríceps Deitado na Bola Suíça', 'https://static.exercisedb.dev/media/Gm2Uv1z.gif'),
    ('C0eCeEt', 'Elevação de Pernas com Rotação', 'https://static.exercisedb.dev/media/C0eCeEt.gif'),
    ('qatbkEd', 'Abdominal Lateral na Polia (no BOSU)', 'https://static.exercisedb.dev/media/qatbkEd.gif'),
    ('wigSg76', 'Flexão de Braços Palma', 'https://static.exercisedb.dev/media/wigSg76.gif'),
    ('slDvUAU', 'Rosca Martelo com Halteres', 'https://static.exercisedb.dev/media/slDvUAU.gif'),
    ('CbFSYC1', 'Barra Fixa Pronada Posterior', 'https://static.exercisedb.dev/media/CbFSYC1.gif'),
    ('sxY5Biu', 'Rosca Scott Unilateral com Halter', 'https://static.exercisedb.dev/media/sxY5Biu.gif'),
    ('py1HSzx', 'Avanço Lateral com Barra', 'https://static.exercisedb.dev/media/py1HSzx.gif'),
    ('W8KAlkI', 'Flexão de Braços com Bola Medicinal', 'https://static.exercisedb.dev/media/W8KAlkI.gif'),
    ('ykUOVze', 'Elevação de Panturrilha em Pé na Máquina', 'https://static.exercisedb.dev/media/ykUOVze.gif'),
    ('I4tibZG', 'Arremesso Alternado Suspenso com Kettlebell', 'https://static.exercisedb.dev/media/I4tibZG.gif'),
    ('EKXOMEh', 'Remada Posterior Deltoide com Halteres', 'https://static.exercisedb.dev/media/EKXOMEh.gif'),
    ('eYmsEPR', 'Rosca de Punho Invertida na Polia', 'https://static.exercisedb.dev/media/eYmsEPR.gif'),
    ('XU3ePuv', 'Abdominal em Pé na Polia (Corda)', 'https://static.exercisedb.dev/media/XU3ePuv.gif'),
    ('Kal9cQQ', 'Avançado Moinho com Kettlebell', 'https://static.exercisedb.dev/media/Kal9cQQ.gif'),
    ('xTjr103', 'Alongamento em Pé Posterior de Coxa Panturrilha com Alça', 'https://static.exercisedb.dev/media/xTjr103.gif'),
    ('CFN9P8G', 'Supino para Tríceps na Bola Suíça Francês com Barra W', 'https://static.exercisedb.dev/media/CFN9P8G.gif'),
    ('LNE3wfo', 'Na Plataforma Deslizamento Unilateral', 'https://static.exercisedb.dev/media/LNE3wfo.gif'),
    ('tTuZSDT', 'Puxada Frontal Unilateral Pegada Aberta na Máquina', 'https://static.exercisedb.dev/media/tTuZSDT.gif'),
    ('fgc9Xdl', 'Panturrilha Unilateral em Pé na Polia', 'https://static.exercisedb.dev/media/fgc9Xdl.gif'),
    ('RVwzP10', 'Puxada Frontal na Polia', 'https://static.exercisedb.dev/media/RVwzP10.gif'),
    ('bLyQokI', 'Ponte Londres', 'https://static.exercisedb.dev/media/bLyQokI.gif'),
    ('G8dXpNG', 'Remada Curvada Pegada Invertida com Barra W', 'https://static.exercisedb.dev/media/G8dXpNG.gif'),
    ('9JprnPh', 'Panturrilha Unilateral com Elástico', 'https://static.exercisedb.dev/media/9JprnPh.gif'),
    ('DKBwJrL', 'Remada com Rotação Unilateral Sentada com Elástico', 'https://static.exercisedb.dev/media/DKBwJrL.gif'),
    ('FSD6PGL', 'Pullover na Bola Suíça com Halteres', 'https://static.exercisedb.dev/media/FSD6PGL.gif'),
    ('enxnJcM', 'Abdominal Completo Parcial', 'https://static.exercisedb.dev/media/enxnJcM.gif'),
    ('qBcKorM', 'Agachamento em Quatro Apoios', 'https://static.exercisedb.dev/media/qBcKorM.gif'),
    ('xiHiJcA', 'Crucifixo Invertido na Máquina (Pegada Neutra)', 'https://static.exercisedb.dev/media/xiHiJcA.gif'),
    ('SHUMp5H', 'Supino para Tríceps Declinado Unilateral Pegada Martelo com Halter', 'https://static.exercisedb.dev/media/SHUMp5H.gif'),
    ('c3QQLPi', 'Impulso Posterior na Polia', 'https://static.exercisedb.dev/media/c3QQLPi.gif'),
    ('4Leypho', 'Esquiador com Barra', 'https://static.exercisedb.dev/media/4Leypho.gif'),
    ('KI1DjNN', 'Rosca de Punho Unilateral no Banco com Halter', 'https://static.exercisedb.dev/media/KI1DjNN.gif'),
    ('ns0SIbU', 'Supino Inclinado com Halteres', 'https://static.exercisedb.dev/media/ns0SIbU.gif'),
    ('SJqRxOt', 'Remada Sentada com Corda na Polia', 'https://static.exercisedb.dev/media/SJqRxOt.gif'),
    ('Gpn4ADc', 'Desenvolvimento Atrás da Nuca no Smith', 'https://static.exercisedb.dev/media/Gpn4ADc.gif'),
    ('qPEzJjA', 'Caminhada do Fazendeiro', 'https://static.exercisedb.dev/media/qPEzJjA.gif'),
    ('f7fnAIB', 'Agachamento na Polia (Corda)', 'https://static.exercisedb.dev/media/f7fnAIB.gif'),
    ('Tq6gbK6', 'Remada Baixa Coluna Neutra na Polia', 'https://static.exercisedb.dev/media/Tq6gbK6.gif'),
    ('vsVoPHt', 'Supino Declinado na Máquina', 'https://static.exercisedb.dev/media/vsVoPHt.gif'),
    ('dRTfGZT', 'Elevação Lateral na Máquina', 'https://static.exercisedb.dev/media/dRTfGZT.gif'),
    ('h1ezqSu', 'Prancha Ajoelhada Toque Ombro', 'https://static.exercisedb.dev/media/h1ezqSu.gif'),
    ('rQxwMxO', 'Flexão de Braços Parada de Mão', 'https://static.exercisedb.dev/media/rQxwMxO.gif'),
    ('gf3ZjB9', 'Agachamento Hack Base Fechada na Máquina', 'https://static.exercisedb.dev/media/gf3ZjB9.gif'),
    ('mu5Guxt', 'Elevação Posterior de Ombros com Halteres', 'https://static.exercisedb.dev/media/mu5Guxt.gif'),
    ('jeHtrlO', 'Arremesso de Peito com Bola Medicinal', 'https://static.exercisedb.dev/media/jeHtrlO.gif'),
    ('2Dk4xQV', 'Alongamento Balanço Sapo', 'https://static.exercisedb.dev/media/2Dk4xQV.gif'),
    ('QjE2DcA', 'Subida no Banco com Halteres (Step-Up)', 'https://static.exercisedb.dev/media/QjE2DcA.gif'),
    ('xDh0lJr', 'Desenvolvimento Atrás da Nuca em Pé', 'https://static.exercisedb.dev/media/xDh0lJr.gif'),
    ('50BETrz', 'Barra Fixa Pronada Pegada Estreita Bíceps', 'https://static.exercisedb.dev/media/50BETrz.gif'),
    ('B5xca8s', 'Mãos Entrelaçadas Circular Ponta dos Pés Toque', 'https://static.exercisedb.dev/media/B5xca8s.gif'),
    ('d1GgzTU', 'Barra Fixa em L', 'https://static.exercisedb.dev/media/d1GgzTU.gif'),
    ('7zdxRTl', 'Leg Press no Smith', 'https://static.exercisedb.dev/media/7zdxRTl.gif'),
    ('Nh3mvOO', 'Remada Pegada Invertida com Halteres', 'https://static.exercisedb.dev/media/Nh3mvOO.gif'),
    ('UIbGx6H', 'Supino Invertido com Halteres', 'https://static.exercisedb.dev/media/UIbGx6H.gif'),
    ('mym4hJo', 'Pronação Deitado com Halteres', 'https://static.exercisedb.dev/media/mym4hJo.gif'),
    ('KWdF2JI', 'Extensão de Tríceps Ajoelhada na Polia', 'https://static.exercisedb.dev/media/KWdF2JI.gif'),
    ('NL6YBwN', 'Crucifixo Declinado Unilateral com Halter', 'https://static.exercisedb.dev/media/NL6YBwN.gif'),
    ('BL3GHeY', 'Pernas Afastadas Prancha Avançada', 'https://static.exercisedb.dev/media/BL3GHeY.gif'),
    ('HPlPoQA', 'Rosca Martelo na Polia (Corda)', 'https://static.exercisedb.dev/media/HPlPoQA.gif'),
    ('SP3hUez', 'Chute Nado', 'https://static.exercisedb.dev/media/SP3hUez.gif'),
    ('zILLZ98', 'Rosca Bíceps no Smith', 'https://static.exercisedb.dev/media/zILLZ98.gif'),
    ('pH2x2jj', 'Crucifixo Unilateral (1 Perna) na Bola Suíça', 'https://static.exercisedb.dev/media/pH2x2jj.gif'),
    ('lJJ7Yq8', 'Crucifixo Deitado na Polia', 'https://static.exercisedb.dev/media/lJJ7Yq8.gif'),
    ('BLCvwr2', 'Rosca de Punho Invertida com Halteres', 'https://static.exercisedb.dev/media/BLCvwr2.gif'),
    ('bQHPBU3', 'Pullover Unilateral na Bola Suíça com Halter', 'https://static.exercisedb.dev/media/bQHPBU3.gif'),
    ('XaaRnRn', 'Flexão de Braços Inclinada Pegada Invertida', 'https://static.exercisedb.dev/media/XaaRnRn.gif'),
    ('6YUfHPL', 'Quadríceps', 'https://static.exercisedb.dev/media/6YUfHPL.gif'),
    ('L4ay0PW', 'Figura 8 com Kettlebell', 'https://static.exercisedb.dev/media/L4ay0PW.gif'),
    ('qAmNMJY', 'Rosca Alta com Halteres', 'https://static.exercisedb.dev/media/qAmNMJY.gif'),
    ('rbu5UUb', 'Abdominal Cruzado', 'https://static.exercisedb.dev/media/rbu5UUb.gif'),
    ('ZfyAGhK', 'Remada Posterior em Pé Deltoide na Polia (Corda)', 'https://static.exercisedb.dev/media/ZfyAGhK.gif'),
    ('XVDdcoj', 'Rotação Russa', 'https://static.exercisedb.dev/media/XVDdcoj.gif'),
    ('fprd84i', 'Desenvolvimento Antigravidade com Barra W', 'https://static.exercisedb.dev/media/fprd84i.gif'),
    ('SaDOwk7', 'Salto para Trás', 'https://static.exercisedb.dev/media/SaDOwk7.gif'),
    ('yWxMvB5', 'Agachamento com Desenvolvimento com Kettlebell', 'https://static.exercisedb.dev/media/yWxMvB5.gif'),
    ('za9Ni4z', 'Puxada no Suporte com Barra', 'https://static.exercisedb.dev/media/za9Ni4z.gif'),
    ('S93zLTG', 'Desenvolvimento Sentado com Faixa Elástica', 'https://static.exercisedb.dev/media/S93zLTG.gif'),
    ('fSrPP6B', 'Supino para Tríceps', 'https://static.exercisedb.dev/media/fSrPP6B.gif'),
    ('o5Jsk92', 'Crucifixo Unilateral no Banco com Halter', 'https://static.exercisedb.dev/media/o5Jsk92.gif'),
    ('NAkmgdx', 'Abdominal Completo Acima da Cabeça Braços', 'https://static.exercisedb.dev/media/NAkmgdx.gif'),
    ('05Cf2v8', 'Paralelas Extremo', 'https://static.exercisedb.dev/media/05Cf2v8.gif'),
    ('KwFGiEP', 'Elevação Lateral Posterior Unilateral Deitada com Halter', 'https://static.exercisedb.dev/media/KwFGiEP.gif'),
    ('O8o7q4d', 'Supino na Bola Suíça com Halteres', 'https://static.exercisedb.dev/media/O8o7q4d.gif'),
    ('Ie9UGty', 'Panturrilha no Leg Press Sentada na Máquina', 'https://static.exercisedb.dev/media/Ie9UGty.gif'),
    ('izMnLqz', 'Desenvolvimento Lateral Alternado com Halteres', 'https://static.exercisedb.dev/media/izMnLqz.gif'),
    ('u0cNiij', 'Ponte de Glúteo Baixa no Solo', 'https://static.exercisedb.dev/media/u0cNiij.gif')
) AS v(external_id, name_pt, gif_url)
WHERE e.external_id = v.external_id;
