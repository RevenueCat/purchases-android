CREATE INDEX IF NOT EXISTS events_by_type_name_session_and_time
ON events (event_type, name, app_session_id, timestamp_ms);
