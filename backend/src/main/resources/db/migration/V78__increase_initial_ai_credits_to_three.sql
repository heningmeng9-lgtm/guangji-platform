-- Existing accounts were created with one free AI credit. Grant the missing
-- two credits once, while new accounts receive three in CreditService.
INSERT IGNORE INTO ai_credit_ledger(user_id,event_type,available_delta,reserved_delta,reference_key)
SELECT user_id,'INITIAL_BONUS',2,0,'free-upgrade-3'
FROM ai_credit_accounts a
WHERE NOT EXISTS (
  SELECT 1 FROM ai_credit_ledger l
  WHERE l.user_id=a.user_id
    AND l.event_type='INITIAL_GRANT'
    AND l.reference_key='demo-unlimited'
);

UPDATE ai_credit_accounts a
JOIN ai_credit_ledger l
  ON l.user_id=a.user_id
 AND l.event_type='INITIAL_BONUS'
 AND l.reference_key='free-upgrade-3'
SET a.available=a.available+l.available_delta;
