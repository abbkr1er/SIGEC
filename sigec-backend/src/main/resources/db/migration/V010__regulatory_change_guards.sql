-- SIG-021: a draft chooses its effective timezone explicitly; legacy NULL fails submission.
-- The IAM reader needs institution metadata for its country/scope check under V003 RLS.
CREATE POLICY identity_institution_read ON org.institution FOR SELECT TO sigec_identity_reader
  USING (true);

ALTER TABLE reg.rule_version ADD COLUMN effective_zone text;
ALTER TABLE reg.rule_version ADD CONSTRAINT rule_effective_zone_format
  CHECK (effective_zone IS NULL OR (length(effective_zone) BETWEEN 1 AND 64));

CREATE UNIQUE INDEX regulatory_activation_request_unique ON reg.activation (request_id);

CREATE FUNCTION reg.version_fingerprint(target_version uuid) RETURNS text
LANGUAGE sql STABLE SET search_path = pg_catalog AS $$
  SELECT encode(sha256(convert_to(jsonb_build_object(
    'rule', to_jsonb(r) - 'id' - 'created_at',
    'version', to_jsonb(v) - 'id' - 'created_at' - 'status' - 'digest',
    'parameters', COALESCE((SELECT jsonb_agg(to_jsonb(p) - 'id' - 'created_at' - 'version_id'
                            ORDER BY p.name, p.id) FROM reg.parameter p WHERE p.version_id=v.id), '[]'::jsonb),
    'conditions', COALESCE((SELECT jsonb_agg(to_jsonb(c) - 'id' - 'created_at' - 'version_id'
                            ORDER BY c.position, c.id) FROM reg.condition c WHERE c.version_id=v.id), '[]'::jsonb),
    'exemptions', COALESCE((SELECT jsonb_agg(to_jsonb(e) - 'id' - 'created_at' - 'version_id'
                            ORDER BY e.priority, e.id) FROM reg.exemption e WHERE e.version_id=v.id), '[]'::jsonb),
    'scopes', COALESCE((SELECT jsonb_agg(to_jsonb(s) - 'id' - 'created_at' - 'version_id'
                            ORDER BY s.id) FROM reg.rule_scope s WHERE s.version_id=v.id), '[]'::jsonb),
    'legal', COALESCE((SELECT jsonb_agg(jsonb_build_object(
                             'reference', to_jsonb(lr) - 'id' - 'created_at' - 'version_id' - 'text_id',
                             'text', to_jsonb(lt) - 'id' - 'created_at') ORDER BY lr.id)
                         FROM reg.legal_reference lr JOIN reg.legal_text lt ON lt.id=lr.text_id
                         WHERE lr.version_id=v.id), '[]'::jsonb)
  )::text, 'UTF8')), 'hex')
  FROM reg.rule_version v JOIN reg.rule r ON r.id=v.rule_id WHERE v.id=target_version
$$;
REVOKE ALL ON FUNCTION reg.version_fingerprint(uuid) FROM PUBLIC;

CREATE FUNCTION reg.guard_version_change() RETURNS trigger LANGUAGE plpgsql AS $$
BEGIN
  IF TG_OP = 'DELETE' THEN
    RAISE EXCEPTION 'Regulatory versions cannot be deleted';
  END IF;
  IF OLD.status <> 'DRAFT' AND (to_jsonb(NEW) - 'status') IS DISTINCT FROM (to_jsonb(OLD) - 'status') THEN
    RAISE EXCEPTION 'Submitted regulatory content is immutable';
  END IF;
  IF OLD.status = NEW.status THEN
    RETURN NEW;
  END IF;
  IF OLD.status = 'DRAFT' AND NEW.status = 'SUBMITTED' THEN
    IF NEW.digest IS DISTINCT FROM reg.version_fingerprint(OLD.id)
        OR NEW.reference_date_kind IS NULL OR NEW.effective_zone IS NULL
        OR NOT EXISTS (SELECT 1 FROM reg.rule_scope WHERE version_id=OLD.id)
        OR NOT EXISTS (SELECT 1 FROM reg.legal_reference lr
            JOIN reg.legal_text lt ON lt.id=lr.text_id
            WHERE lr.version_id=OLD.id AND lt.published_on <= CURRENT_DATE)
        OR NOT EXISTS (SELECT 1 FROM reg.simulation s JOIN reg.change_request q ON q.id=s.request_id
            WHERE q.version_id=OLD.id AND s.status='PASS' AND s.tested_digest=NEW.digest) THEN
      RAISE EXCEPTION 'Submission content proof missing';
    END IF;
    IF NOT EXISTS (SELECT 1 FROM reg.change_request q WHERE q.version_id = OLD.id
        AND q.status = 'SUBMITTED' AND q.submitted_digest = NEW.digest) THEN
      RAISE EXCEPTION 'Submission proof missing';
    END IF;
  ELSIF OLD.status = 'SUBMITTED' AND NEW.status = 'APPROVED_SCHEDULED' THEN
    IF OLD.digest IS DISTINCT FROM reg.version_fingerprint(OLD.id) THEN
      RAISE EXCEPTION 'Approved content digest mismatch';
    END IF;
    IF NOT EXISTS (SELECT 1 FROM reg.change_request q JOIN reg.decision d ON d.request_id = q.id
        WHERE q.version_id = OLD.id AND q.status = 'APPROVED'
          AND q.submitted_digest = OLD.digest AND d.digest = OLD.digest
          AND d.decision = 'APPROVED') THEN
      RAISE EXCEPTION 'Approval proof missing';
    END IF;
  ELSIF OLD.status = 'SUBMITTED' AND NEW.status = 'REJECTED' THEN
    IF OLD.digest IS DISTINCT FROM reg.version_fingerprint(OLD.id) THEN
      RAISE EXCEPTION 'Rejected content digest mismatch';
    END IF;
    IF NOT EXISTS (SELECT 1 FROM reg.change_request q JOIN reg.decision d ON d.request_id = q.id
        WHERE q.version_id = OLD.id AND q.status = 'REJECTED'
          AND q.submitted_digest = OLD.digest AND d.digest = OLD.digest
          AND d.decision = 'REJECTED') THEN
      RAISE EXCEPTION 'Rejection proof missing';
    END IF;
  ELSIF OLD.status = 'APPROVED_SCHEDULED' AND NEW.status = 'ACTIVE' THEN
    IF OLD.digest IS DISTINCT FROM reg.version_fingerprint(OLD.id) THEN
      RAISE EXCEPTION 'Activated content digest mismatch';
    END IF;
    IF NOT EXISTS (SELECT 1 FROM reg.change_request q
        JOIN reg.decision d ON d.request_id = q.id
        JOIN reg.activation a ON a.request_id = q.id
        WHERE q.version_id = OLD.id AND q.status = 'APPROVED'
          AND d.decision = 'APPROVED' AND d.digest = OLD.digest
          AND a.status = 'ACTIVATED' AND a.activated_at IS NOT NULL) THEN
      RAISE EXCEPTION 'Activation proof missing';
    END IF;
  ELSE
    RAISE EXCEPTION 'Invalid regulatory version transition';
  END IF;
  RETURN NEW;
END $$;
CREATE TRIGGER guarded_rule_version BEFORE UPDATE OR DELETE ON reg.rule_version
  FOR EACH ROW EXECUTE FUNCTION reg.guard_version_change();

CREATE FUNCTION reg.guard_version_child() RETURNS trigger LANGUAGE plpgsql AS $$
DECLARE old_version uuid; new_version uuid; parent_status text;
BEGIN
  IF TG_OP <> 'INSERT' THEN
    old_version := OLD.version_id;
    SELECT status INTO parent_status FROM reg.rule_version WHERE id = old_version FOR UPDATE;
    IF parent_status IS DISTINCT FROM 'DRAFT' THEN
      RAISE EXCEPTION 'Submitted regulatory child is immutable';
    END IF;
  END IF;
  IF TG_OP <> 'DELETE' THEN
    new_version := NEW.version_id;
    SELECT status INTO parent_status FROM reg.rule_version WHERE id = new_version FOR UPDATE;
    IF parent_status IS DISTINCT FROM 'DRAFT' THEN
      RAISE EXCEPTION 'Regulatory child requires draft version';
    END IF;
  END IF;
  IF TG_OP = 'DELETE' THEN RETURN OLD; END IF;
  RETURN NEW;
END $$;
CREATE TRIGGER guarded_rule_parameter BEFORE INSERT OR UPDATE OR DELETE ON reg.parameter
  FOR EACH ROW EXECUTE FUNCTION reg.guard_version_child();
CREATE TRIGGER guarded_rule_condition BEFORE INSERT OR UPDATE OR DELETE ON reg.condition
  FOR EACH ROW EXECUTE FUNCTION reg.guard_version_child();
CREATE TRIGGER guarded_rule_exemption BEFORE INSERT OR UPDATE OR DELETE ON reg.exemption
  FOR EACH ROW EXECUTE FUNCTION reg.guard_version_child();
CREATE TRIGGER guarded_rule_scope BEFORE INSERT OR UPDATE OR DELETE ON reg.rule_scope
  FOR EACH ROW EXECUTE FUNCTION reg.guard_version_child();
CREATE TRIGGER guarded_rule_legal_reference BEFORE INSERT OR UPDATE OR DELETE ON reg.legal_reference
  FOR EACH ROW EXECUTE FUNCTION reg.guard_version_child();

CREATE FUNCTION reg.guard_rule_metadata() RETURNS trigger LANGUAGE plpgsql AS $$
BEGIN
  PERFORM 1 FROM reg.rule_version WHERE rule_id = OLD.id FOR UPDATE;
  IF EXISTS (SELECT 1 FROM reg.rule_version WHERE rule_id = OLD.id AND status <> 'DRAFT') THEN
    RAISE EXCEPTION 'Published rule metadata is immutable';
  END IF;
  IF TG_OP = 'DELETE' THEN RETURN OLD; END IF;
  RETURN NEW;
END $$;
CREATE TRIGGER guarded_rule_metadata BEFORE UPDATE OR DELETE ON reg.rule
  FOR EACH ROW EXECUTE FUNCTION reg.guard_rule_metadata();

CREATE FUNCTION reg.guard_legal_text() RETURNS trigger LANGUAGE plpgsql AS $$
BEGIN
  PERFORM 1 FROM reg.legal_reference lr JOIN reg.rule_version v ON v.id = lr.version_id
    WHERE lr.text_id = OLD.id FOR UPDATE OF v;
  IF EXISTS (SELECT 1 FROM reg.legal_reference lr
      JOIN reg.rule_version v ON v.id = lr.version_id
      WHERE lr.text_id = OLD.id AND v.status <> 'DRAFT') THEN
    RAISE EXCEPTION 'Published legal text is immutable';
  END IF;
  IF TG_OP = 'DELETE' THEN RETURN OLD; END IF;
  RETURN NEW;
END $$;
CREATE TRIGGER guarded_legal_text BEFORE UPDATE OR DELETE ON reg.legal_text
  FOR EACH ROW EXECUTE FUNCTION reg.guard_legal_text();

CREATE FUNCTION reg.guard_simulation_change() RETURNS trigger LANGUAGE plpgsql AS $$
DECLARE request_status text;
BEGIN
  IF TG_OP <> 'INSERT' THEN
    SELECT status INTO request_status FROM reg.change_request WHERE id=OLD.request_id FOR UPDATE;
    IF request_status IS DISTINCT FROM 'DRAFT' THEN
      RAISE EXCEPTION 'Submitted simulation is immutable';
    END IF;
  END IF;
  IF TG_OP <> 'DELETE' THEN
    SELECT status INTO request_status FROM reg.change_request WHERE id=NEW.request_id FOR UPDATE;
    IF request_status IS DISTINCT FROM 'DRAFT' THEN
      RAISE EXCEPTION 'Simulation requires draft request';
    END IF;
  END IF;
  IF TG_OP = 'DELETE' THEN RETURN OLD; END IF;
  RETURN NEW;
END $$;
CREATE TRIGGER guarded_simulation BEFORE INSERT OR UPDATE OR DELETE ON reg.simulation
  FOR EACH ROW EXECUTE FUNCTION reg.guard_simulation_change();

CREATE FUNCTION reg.guard_request_change() RETURNS trigger LANGUAGE plpgsql AS $$
BEGIN
  IF TG_OP = 'DELETE' THEN
    RAISE EXCEPTION 'Regulatory requests cannot be deleted';
  END IF;
  IF OLD.status <> 'DRAFT' AND (to_jsonb(NEW) - 'status') IS DISTINCT FROM (to_jsonb(OLD) - 'status') THEN
    RAISE EXCEPTION 'Submitted request is immutable';
  END IF;
  IF OLD.status <> NEW.status AND NOT (
      OLD.status = 'DRAFT' AND NEW.status = 'SUBMITTED' OR
      OLD.status = 'SUBMITTED' AND NEW.status IN ('APPROVED','REJECTED')) THEN
    RAISE EXCEPTION 'Invalid request transition';
  END IF;
  RETURN NEW;
END $$;
CREATE TRIGGER guarded_change_request BEFORE UPDATE OR DELETE ON reg.change_request
  FOR EACH ROW EXECUTE FUNCTION reg.guard_request_change();

CREATE FUNCTION reg.guard_activation_change() RETURNS trigger LANGUAGE plpgsql AS $$
BEGIN
  IF TG_OP = 'DELETE' OR OLD.status = 'ACTIVATED' THEN
    RAISE EXCEPTION 'Completed activation is immutable';
  END IF;
  IF NEW.status = 'ACTIVATED' AND (OLD.status <> 'PENDING'
      OR NEW.activated_at IS NULL OR NEW.activated_at < OLD.scheduled_at
      OR NEW.request_id IS DISTINCT FROM OLD.request_id
      OR NEW.scheduled_at IS DISTINCT FROM OLD.scheduled_at) THEN
    RAISE EXCEPTION 'Invalid activation';
  END IF;
  RETURN NEW;
END $$;
CREATE TRIGGER guarded_activation BEFORE UPDATE OR DELETE ON reg.activation
  FOR EACH ROW EXECUTE FUNCTION reg.guard_activation_change();

DO $$ BEGIN
  IF NOT EXISTS (SELECT 1 FROM pg_roles WHERE rolname = 'sigec_regulatory_service') THEN
    EXECUTE 'CREATE ROLE sigec_regulatory_service NOLOGIN';
  END IF;
END $$;
GRANT USAGE ON SCHEMA reg, audit, notify, org TO sigec_regulatory_service;
GRANT EXECUTE ON FUNCTION reg.version_fingerprint(uuid) TO sigec_regulatory_service;
GRANT SELECT (id, country_id) ON org.institution TO sigec_regulatory_service;
CREATE POLICY regulatory_institution_read ON org.institution FOR SELECT TO sigec_regulatory_service
  USING (true);
GRANT SELECT ON reg.rule, reg.rule_version, reg.rule_scope, reg.parameter, reg.condition,
  reg.exemption, reg.legal_reference, reg.legal_text, reg.change_request, reg.simulation,
  reg.decision, reg.activation TO sigec_regulatory_service;
GRANT UPDATE (status, digest) ON reg.rule_version TO sigec_regulatory_service;
GRANT UPDATE (status, submitted_digest, effective_on, reason) ON reg.change_request TO sigec_regulatory_service;
GRANT INSERT ON reg.decision, reg.activation TO sigec_regulatory_service;
GRANT UPDATE (status, activated_at) ON reg.activation TO sigec_regulatory_service;
GRANT INSERT ON audit.event, audit.detail, notify.outbox TO sigec_regulatory_service;
GRANT SELECT (id, object_type) ON audit.event TO sigec_regulatory_service;

CREATE POLICY regulatory_audit_write ON audit.event FOR INSERT TO sigec_regulatory_service
  WITH CHECK (object_type = 'REG_RULE_VERSION' AND actor_kind IN ('HUMAN','SERVICE'));
CREATE POLICY regulatory_audit_read ON audit.event FOR SELECT TO sigec_regulatory_service
  USING (object_type = 'REG_RULE_VERSION');
CREATE POLICY regulatory_audit_detail ON audit.detail FOR INSERT TO sigec_regulatory_service
  WITH CHECK (EXISTS (SELECT 1 FROM audit.event e WHERE e.id = event_id
    AND e.object_type = 'REG_RULE_VERSION'));
CREATE POLICY regulatory_outbox_write ON notify.outbox FOR INSERT TO sigec_regulatory_service
  WITH CHECK (event_type IN ('REG_SUBMITTED','REG_APPROVED','REG_REJECTED','REG_ACTIVATED')
    AND recipient_address IS NOT NULL);
