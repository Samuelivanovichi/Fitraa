-- Remove orphaned shared workouts whose source split was already deleted
DELETE FROM shared_workouts
WHERE source_split_id IS NULL;

-- Ensure deleting a workout split automatically removes its shared entries
ALTER TABLE shared_workouts
    DROP CONSTRAINT IF EXISTS fk_shared_workouts_source_split;

ALTER TABLE shared_workouts
    ADD CONSTRAINT fk_shared_workouts_source_split
    FOREIGN KEY (source_split_id) REFERENCES workout_splits (id) ON DELETE CASCADE;

-- Clean up any previously orphaned uncompleted standard training logs left behind by deleted splits
DELETE FROM training_logs
WHERE workout_split_id IS NULL
  AND status IN ('PLANNED', 'REST')
  AND session_mode = 'STANDARD';
