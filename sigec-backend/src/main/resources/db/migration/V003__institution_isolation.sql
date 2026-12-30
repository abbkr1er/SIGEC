-- SIG-008: bank-scoped runtime isolation. Global and polymorphic tables are denied below.
CREATE SCHEMA security;
REVOKE ALL ON SCHEMA security FROM PUBLIC;
GRANT USAGE ON SCHEMA security TO sigec_runtime, sigec_audit_reader;

CREATE FUNCTION security.current_institution_id() RETURNS uuid
LANGUAGE sql STABLE AS $$
  SELECT NULLIF(current_setting('sigec.institution_id', true), '')::uuid
$$;
REVOKE ALL ON FUNCTION security.current_institution_id() FROM PUBLIC;
GRANT EXECUTE ON FUNCTION security.current_institution_id() TO sigec_runtime, sigec_audit_reader;

-- A simple FK to id cannot prove that a linked object belongs to the same bank.
ALTER TABLE dom.party ADD CONSTRAINT party_id_institution_unique UNIQUE (id, institution_id);
ALTER TABLE dom.domiciliation ADD CONSTRAINT domiciliation_id_institution_unique UNIQUE (id, institution_id);
ALTER TABLE dom.domiciliation ADD CONSTRAINT domiciliation_client_institution_fk
  FOREIGN KEY (client_id, institution_id) REFERENCES dom.party (id, institution_id);
ALTER TABLE transfer.transfer_request ADD CONSTRAINT transfer_sender_institution_fk
  FOREIGN KEY (sender_id, institution_id) REFERENCES dom.party (id, institution_id);
ALTER TABLE transfer.transfer_request ADD CONSTRAINT transfer_beneficiary_institution_fk
  FOREIGN KEY (beneficiary_id, institution_id) REFERENCES dom.party (id, institution_id);
ALTER TABLE transfer.transfer_request ADD CONSTRAINT transfer_domiciliation_institution_fk
  FOREIGN KEY (domiciliation_id, institution_id) REFERENCES dom.domiciliation (id, institution_id);

-- Remove V002's broad grants. Only explicitly scoped operational tables return below.
REVOKE ALL ON ALL TABLES IN SCHEMA org, access, reg, dom, transfer, rep, retro,
  fx, workflow, compliance, doc, notify, integration, report FROM sigec_runtime;
REVOKE SELECT ON audit.anchor, audit.anchor_event FROM sigec_audit_reader;

DO $$
DECLARE item record;
BEGIN
  FOR item IN SELECT * FROM (VALUES
    ('org.institution', 'id = security.current_institution_id()', false),
    ('org.branch', 'institution_id = security.current_institution_id()', false),
    ('dom.party', 'institution_id = security.current_institution_id()', true),
    ('dom.domiciliation', 'institution_id = security.current_institution_id()', true),
    ('dom.domiciliation_version', 'EXISTS (SELECT 1 FROM dom.domiciliation p WHERE p.id = domiciliation_id AND p.institution_id = security.current_institution_id())', true),
    ('transfer.transfer_request', 'institution_id = security.current_institution_id()', true),
    ('transfer.execution', 'EXISTS (SELECT 1 FROM transfer.transfer_request p WHERE p.id = transfer_id AND p.institution_id = security.current_institution_id())', true),
    ('rep.obligation', 'EXISTS (SELECT 1 FROM dom.domiciliation p WHERE p.id = domiciliation_id AND p.institution_id = security.current_institution_id())', true),
    ('rep.receipt', 'institution_id = security.current_institution_id()', true),
    ('rep.receipt_allocation', 'EXISTS (SELECT 1 FROM rep.receipt r JOIN rep.obligation o ON o.id = obligation_id JOIN dom.domiciliation d ON d.id = o.domiciliation_id WHERE r.id = receipt_id AND r.institution_id = d.institution_id AND r.institution_id = security.current_institution_id())', true),
    ('retro.obligation', 'EXISTS (SELECT 1 FROM rep.receipt_allocation p WHERE p.id = receipt_allocation_id)', true),
    ('retro.payment', 'institution_id = security.current_institution_id()', true),
    ('retro.payment_allocation', 'EXISTS (SELECT 1 FROM retro.payment p JOIN retro.obligation o ON o.id = obligation_id JOIN rep.receipt_allocation ra ON ra.id = o.receipt_allocation_id JOIN rep.receipt r ON r.id = ra.receipt_id WHERE p.id = payment_id AND p.institution_id = r.institution_id AND p.institution_id = security.current_institution_id())', true),
    ('fx.request', 'institution_id = security.current_institution_id()', true),
    ('fx.decision', 'EXISTS (SELECT 1 FROM fx.request p WHERE p.id = request_id AND p.institution_id = security.current_institution_id())', true),
    ('fx.confirmation', 'EXISTS (SELECT 1 FROM fx.decision d JOIN fx.request r ON r.id = d.request_id WHERE d.id = decision_id AND r.institution_id = security.current_institution_id())', false),
    ('workflow.instance', 'institution_id = security.current_institution_id()', true),
    ('workflow.task', 'EXISTS (SELECT 1 FROM workflow.instance p WHERE p.id = instance_id AND p.institution_id = security.current_institution_id())', true),
    ('workflow.decision', 'EXISTS (SELECT 1 FROM workflow.task p WHERE p.id = task_id)', true),
    ('compliance.control', 'institution_id = security.current_institution_id()', true),
    ('compliance.alert', 'EXISTS (SELECT 1 FROM compliance.control p WHERE p.id = control_id AND p.institution_id = security.current_institution_id())', true),
    ('compliance.alert_history', 'EXISTS (SELECT 1 FROM compliance.alert p WHERE p.id = alert_id)', true),
    ('doc.document', 'institution_id = security.current_institution_id()', true),
    ('doc.document_version', 'EXISTS (SELECT 1 FROM doc.document p WHERE p.id = document_id AND p.institution_id = security.current_institution_id())', true),
    ('doc.document_link', 'EXISTS (SELECT 1 FROM doc.document_version p WHERE p.id = version_id)', true)
  ) AS t(relation_name, predicate, writable) LOOP
    EXECUTE format('ALTER TABLE %s ENABLE ROW LEVEL SECURITY', item.relation_name);
    EXECUTE format('CREATE POLICY institution_scope ON %s TO sigec_runtime USING (%s) WITH CHECK (%s)',
      item.relation_name, item.predicate, item.predicate);
    EXECUTE format('GRANT SELECT ON %s TO sigec_runtime', item.relation_name);
    IF item.writable THEN
      EXECUTE format('GRANT INSERT, UPDATE ON %s TO sigec_runtime', item.relation_name);
    END IF;
  END LOOP;
END $$;

-- Audit events are readable only inside the same verified bank context.
ALTER TABLE audit.event ENABLE ROW LEVEL SECURITY;
CREATE POLICY audit_bank_read ON audit.event FOR SELECT TO sigec_audit_reader
  USING (institution_id = security.current_institution_id());
CREATE POLICY audit_bank_write ON audit.event FOR INSERT TO sigec_runtime
  WITH CHECK (institution_id = security.current_institution_id());
CREATE POLICY audit_bank_runtime_read ON audit.event FOR SELECT TO sigec_runtime
  USING (institution_id = security.current_institution_id());
GRANT SELECT (id, institution_id) ON audit.event TO sigec_runtime;
ALTER TABLE audit.detail ENABLE ROW LEVEL SECURITY;
CREATE POLICY audit_detail_read ON audit.detail FOR SELECT TO sigec_audit_reader
  USING (EXISTS (SELECT 1 FROM audit.event p WHERE p.id = event_id));
CREATE POLICY audit_detail_write ON audit.detail FOR INSERT TO sigec_runtime
  WITH CHECK (EXISTS (SELECT 1 FROM audit.event p WHERE p.id = event_id
    AND p.institution_id = security.current_institution_id()));
