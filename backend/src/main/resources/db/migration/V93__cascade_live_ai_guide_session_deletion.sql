SET @drop_live_guide_plan_fk = (
  SELECT IF(COUNT(*) > 0,
    'ALTER TABLE live_ai_guide_sessions DROP FOREIGN KEY fk_live_guide_plan',
    'SELECT 1')
  FROM information_schema.table_constraints
  WHERE constraint_schema = DATABASE()
    AND table_name = 'live_ai_guide_sessions'
    AND constraint_name = 'fk_live_guide_plan'
);
PREPARE drop_live_guide_plan_fk FROM @drop_live_guide_plan_fk;
EXECUTE drop_live_guide_plan_fk;
DEALLOCATE PREPARE drop_live_guide_plan_fk;

ALTER TABLE live_ai_guide_sessions
  ADD CONSTRAINT fk_live_guide_plan
    FOREIGN KEY (plan_id) REFERENCES light_plans(id) ON DELETE CASCADE;
