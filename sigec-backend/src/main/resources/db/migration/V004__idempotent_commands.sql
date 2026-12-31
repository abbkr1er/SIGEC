-- SIG-009: a reservation and its response commit with the business transaction.
CREATE TABLE workflow.idempotency_record (
  id uuid PRIMARY KEY DEFAULT gen_random_uuid(),
  created_at timestamptz NOT NULL DEFAULT now(),
  institution_id uuid NOT NULL REFERENCES org.institution(id) ON DELETE RESTRICT,
  client_key text NOT NULL CHECK (length(client_key) BETWEEN 1 AND 128),
  http_method text NOT NULL CHECK (http_method = 'POST'),
  target_path text NOT NULL CHECK (length(target_path) BETWEEN 1 AND 512),
  idempotency_key text NOT NULL CHECK (idempotency_key ~ '^[A-Za-z0-9._:-]{1,128}$'),
  request_digest char(64) NOT NULL CHECK (request_digest ~ '^[0-9a-f]{64}$'),
  response_status integer CHECK (response_status BETWEEN 200 AND 299),
  response_body jsonb,
  response_location text,
  response_etag text,
  completed boolean NOT NULL DEFAULT false,
  completed_at timestamptz,
  UNIQUE (client_key, institution_id, http_method, target_path, idempotency_key),
  CHECK (NOT completed OR (response_status IS NOT NULL AND response_body IS NOT NULL
    AND completed_at IS NOT NULL))
);

CREATE FUNCTION workflow.require_idempotency_completion() RETURNS trigger LANGUAGE plpgsql AS $$
BEGIN
  IF EXISTS (SELECT 1 FROM workflow.idempotency_record WHERE id = NEW.id AND NOT completed) THEN
    RAISE EXCEPTION 'Incomplete idempotency reservation';
  END IF;
  RETURN NULL;
END $$;
CREATE CONSTRAINT TRIGGER idempotency_must_complete
  AFTER INSERT OR UPDATE ON workflow.idempotency_record
  DEFERRABLE INITIALLY DEFERRED FOR EACH ROW
  EXECUTE FUNCTION workflow.require_idempotency_completion();

CREATE FUNCTION workflow.guard_idempotency_update() RETURNS trigger LANGUAGE plpgsql AS $$
BEGIN
  IF OLD.completed OR (NEW.id, NEW.institution_id, NEW.client_key, NEW.http_method,
      NEW.target_path, NEW.idempotency_key, NEW.request_digest)
      IS DISTINCT FROM (OLD.id, OLD.institution_id, OLD.client_key, OLD.http_method,
      OLD.target_path, OLD.idempotency_key, OLD.request_digest) THEN
    RAISE EXCEPTION 'Immutable idempotency result';
  END IF;
  RETURN NEW;
END $$;
CREATE TRIGGER idempotency_immutable_result BEFORE UPDATE ON workflow.idempotency_record
  FOR EACH ROW EXECUTE FUNCTION workflow.guard_idempotency_update();
CREATE TRIGGER idempotency_no_delete BEFORE DELETE ON workflow.idempotency_record
  FOR EACH ROW EXECUTE FUNCTION audit.reject_mutation();
CREATE TRIGGER idempotency_no_truncate BEFORE TRUNCATE ON workflow.idempotency_record
  FOR EACH STATEMENT EXECUTE FUNCTION audit.reject_mutation();

ALTER TABLE workflow.idempotency_record ENABLE ROW LEVEL SECURITY;
CREATE POLICY idempotency_institution ON workflow.idempotency_record TO sigec_runtime
  USING (institution_id = security.current_institution_id())
  WITH CHECK (institution_id = security.current_institution_id());
GRANT SELECT, INSERT, UPDATE ON workflow.idempotency_record TO sigec_runtime;
