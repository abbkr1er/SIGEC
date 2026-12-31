-- SIG-011: one durable SMTP delivery per event key and controlled test recipient.
ALTER TABLE notify.outbox
  ADD COLUMN institution_id uuid REFERENCES org.institution(id) ON DELETE RESTRICT,
  ADD COLUMN recipient_address text,
  ADD COLUMN sender_address text,
  ADD COLUMN message_subject text,
  ADD COLUMN message_body text,
  ADD COLUMN message_id text UNIQUE,
  ADD COLUMN lease_token uuid,
  ADD COLUMN accepted_at timestamptz,
  ADD COLUMN last_error_code text,
  ADD COLUMN alerted_at timestamptz;

ALTER TABLE notify.outbox ADD CONSTRAINT smtp_outbox_complete CHECK (
  recipient_address IS NULL OR
  (institution_id IS NOT NULL AND sender_address IS NOT NULL AND message_subject IS NOT NULL
    AND message_body IS NOT NULL AND message_id IS NOT NULL
    AND status IN ('PENDING','LEASED','RETRY','ACCEPTED_SMTP','ALERT'))
);
ALTER TABLE notify.outbox ADD CONSTRAINT smtp_lease_complete CHECK (
  recipient_address IS NULL OR status <> 'LEASED'
    OR (lease_until IS NOT NULL AND lease_token IS NOT NULL)
);
ALTER TABLE notify.outbox ADD CONSTRAINT smtp_accepted_at CHECK (
  recipient_address IS NULL OR status <> 'ACCEPTED_SMTP' OR accepted_at IS NOT NULL
);
ALTER TABLE notify.outbox ADD CONSTRAINT smtp_alerted_at CHECK (
  recipient_address IS NULL OR status <> 'ALERT' OR alerted_at IS NOT NULL
);

DO $$
BEGIN
  IF NOT EXISTS (SELECT 1 FROM pg_roles WHERE rolname = 'sigec_notify_worker') THEN
    EXECUTE 'CREATE ROLE sigec_notify_worker NOLOGIN';
  END IF;
END $$;
GRANT USAGE ON SCHEMA notify TO sigec_notify_worker;
GRANT USAGE ON SCHEMA security TO sigec_notify_worker;

CREATE FUNCTION security.smtp_outbox_institution(outbox_id uuid) RETURNS uuid
LANGUAGE sql STABLE SECURITY DEFINER SET search_path = pg_catalog AS $$
  SELECT institution_id FROM notify.outbox
  WHERE id = outbox_id AND recipient_address IS NOT NULL
$$;
REVOKE ALL ON FUNCTION security.smtp_outbox_institution(uuid) FROM PUBLIC;
GRANT EXECUTE ON FUNCTION security.smtp_outbox_institution(uuid) TO sigec_notify_worker;

ALTER TABLE notify.outbox ENABLE ROW LEVEL SECURITY;
CREATE POLICY smtp_outbox_institution ON notify.outbox TO sigec_runtime
  USING (institution_id = security.current_institution_id())
  WITH CHECK (institution_id = security.current_institution_id()
    AND recipient_address IS NOT NULL);
CREATE POLICY smtp_outbox_worker ON notify.outbox TO sigec_notify_worker
  USING (recipient_address IS NOT NULL)
  WITH CHECK (recipient_address IS NOT NULL);
GRANT SELECT, INSERT ON notify.outbox TO sigec_runtime;
GRANT SELECT ON notify.outbox TO sigec_notify_worker;
GRANT UPDATE (status, available_at, lease_until, lease_token, attempt_count,
  accepted_at, last_error_code, alerted_at) ON notify.outbox TO sigec_notify_worker;

-- Worker evidence is limited to its own outbox objects and remains append-only.
GRANT USAGE ON SCHEMA audit TO sigec_notify_worker;
GRANT INSERT ON audit.event, audit.detail TO sigec_notify_worker;
GRANT SELECT (id, institution_id, object_type, actor_identity) ON audit.event
  TO sigec_notify_worker;
CREATE POLICY audit_smtp_worker_write ON audit.event FOR INSERT TO sigec_notify_worker
  WITH CHECK (object_type = 'SMTP_OUTBOX' AND actor_kind = 'SERVICE'
    AND actor_identity = 'sigec-notify-worker'
    AND institution_id = security.smtp_outbox_institution(object_id));
CREATE POLICY audit_smtp_worker_read ON audit.event FOR SELECT TO sigec_notify_worker
  USING (object_type = 'SMTP_OUTBOX' AND actor_identity = 'sigec-notify-worker');
CREATE POLICY audit_smtp_worker_detail ON audit.detail FOR INSERT TO sigec_notify_worker
  WITH CHECK (EXISTS (SELECT 1 FROM audit.event e WHERE e.id = event_id
    AND e.object_type = 'SMTP_OUTBOX' AND e.actor_identity = 'sigec-notify-worker'));
