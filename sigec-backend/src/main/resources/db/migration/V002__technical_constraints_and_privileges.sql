-- Technical guardrails only. Business authorization and institution isolation remain in later tickets.
ALTER TABLE ref.currency ADD CONSTRAINT currency_minor_units_nonnegative CHECK (minor_units >= 0);
ALTER TABLE doc.document_version ADD CONSTRAINT document_size_nonnegative CHECK (size_bytes >= 0);
ALTER TABLE notify.outbox ADD CONSTRAINT outbox_attempt_count_nonnegative CHECK (attempt_count >= 0);

-- V001 protects UPDATE/DELETE on these records. Include TRUNCATE and anchor links.
CREATE TRIGGER immutable_event_truncate BEFORE TRUNCATE ON audit.event
  FOR EACH STATEMENT EXECUTE FUNCTION audit.reject_mutation();
CREATE TRIGGER immutable_detail_truncate BEFORE TRUNCATE ON audit.detail
  FOR EACH STATEMENT EXECUTE FUNCTION audit.reject_mutation();
CREATE TRIGGER immutable_decision_truncate BEFORE TRUNCATE ON reg.decision
  FOR EACH STATEMENT EXECUTE FUNCTION audit.reject_mutation();
CREATE TRIGGER immutable_anchor_event BEFORE UPDATE OR DELETE ON audit.anchor_event
  FOR EACH ROW EXECUTE FUNCTION audit.reject_mutation();
CREATE TRIGGER immutable_anchor_event_truncate BEFORE TRUNCATE ON audit.anchor_event
  FOR EACH STATEMENT EXECUTE FUNCTION audit.reject_mutation();

-- The migration owner must have CREATEROLE. These roles have no login or ownership.
DO $$
BEGIN
  IF NOT EXISTS (SELECT 1 FROM pg_roles WHERE rolname = 'sigec_runtime') THEN
    EXECUTE 'CREATE ROLE sigec_runtime NOLOGIN';
  END IF;
  IF NOT EXISTS (SELECT 1 FROM pg_roles WHERE rolname = 'sigec_audit_reader') THEN
    EXECUTE 'CREATE ROLE sigec_audit_reader NOLOGIN';
  END IF;
END $$;

REVOKE ALL ON SCHEMA public FROM PUBLIC;
REVOKE ALL ON SCHEMA ref, org, access, reg, dom, transfer, rep, retro, fx,
  workflow, compliance, doc, audit, notify, integration, report FROM PUBLIC;

GRANT USAGE ON SCHEMA ref, org, access, reg, dom, transfer, rep, retro, fx,
  workflow, compliance, doc, notify, integration, report TO sigec_runtime;
GRANT SELECT ON ALL TABLES IN SCHEMA ref, org, access, reg, dom, transfer, rep,
  retro, fx, workflow, compliance, doc, notify, integration, report TO sigec_runtime;
GRANT INSERT, UPDATE ON ALL TABLES IN SCHEMA dom, transfer, rep,
  retro, workflow, compliance, doc TO sigec_runtime;
GRANT INSERT, UPDATE ON fx.request, fx.decision, fx.reservation TO sigec_runtime;
GRANT INSERT, UPDATE ON notify.outbox, notify.notification, notify.recipient,
  notify.attempt TO sigec_runtime;
GRANT INSERT, UPDATE ON integration.message, integration.reconciliation_batch,
  integration.reconciliation_line, integration.reconciliation_decision TO sigec_runtime;
GRANT INSERT, UPDATE ON report.execution, report.export TO sigec_runtime;

-- A separate service will own regulatory writes and approval transitions.
GRANT USAGE ON SCHEMA audit TO sigec_runtime, sigec_audit_reader;
GRANT INSERT ON audit.event, audit.detail TO sigec_runtime;
GRANT SELECT ON ALL TABLES IN SCHEMA audit TO sigec_audit_reader;
