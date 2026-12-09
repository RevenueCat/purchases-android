SELECT COUNT(*) FROM events
WHERE event_type = 'rule_delivered' AND name = ? AND app_session_id = ? AND timestamp_ms <= ?;
