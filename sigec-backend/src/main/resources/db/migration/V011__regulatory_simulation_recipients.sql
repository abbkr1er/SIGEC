-- SIG-022: only controlled SMTP test addresses may be resolved from IAM accounts.
CREATE TABLE notify.regulatory_address (
  id uuid PRIMARY KEY DEFAULT gen_random_uuid(),
  account_id uuid REFERENCES access.account(id) ON DELETE RESTRICT NOT NULL,
  address text NOT NULL,
  status text NOT NULL CHECK (status IN ('ACTIVE','INACTIVE')),
  UNIQUE (account_id,address),
  CHECK (address ~ '^[A-Za-z0-9._+-]+@([A-Za-z0-9-]+[.])*example[.]test$')
);
REVOKE ALL ON notify.regulatory_address FROM PUBLIC;
GRANT SELECT (account_id,address,status) ON notify.regulatory_address TO sigec_regulatory_service;
ALTER TABLE notify.regulatory_address ENABLE ROW LEVEL SECURITY;
CREATE POLICY regulatory_address_read ON notify.regulatory_address FOR SELECT
  TO sigec_regulatory_service USING (status = 'ACTIVE');

GRANT USAGE ON SCHEMA access TO sigec_regulatory_service;
GRANT SELECT (id,person_id,kind,status) ON access.account TO sigec_regulatory_service;
GRANT SELECT (id,status) ON access.person TO sigec_regulatory_service;
GRANT SELECT (id,status) ON access.role TO sigec_regulatory_service;
GRANT SELECT (account_id,role_id,scope_id,valid_from,valid_to,status)
  ON access.grant_record TO sigec_regulatory_service;
GRANT SELECT (id,kind,country_id,institution_id) ON access.scope TO sigec_regulatory_service;
GRANT SELECT (id,kind,status,country_id) ON org.institution TO sigec_regulatory_service;
GRANT SELECT (id,event_type,channel,scope_id,status) ON notify.policy TO sigec_regulatory_service;
GRANT SELECT (policy_id,role_id,scope_id,recipient_type)
  ON notify.policy_recipient TO sigec_regulatory_service;

GRANT INSERT ON reg.simulation TO sigec_regulatory_service;
CREATE POLICY regulatory_simulation_audit_write ON audit.event FOR INSERT
  TO sigec_regulatory_service
  WITH CHECK (object_type = 'REG_SIMULATION' AND actor_kind = 'HUMAN');
CREATE POLICY regulatory_simulation_audit_read ON audit.event FOR SELECT
  TO sigec_regulatory_service USING (object_type = 'REG_SIMULATION');
CREATE POLICY regulatory_simulation_detail ON audit.detail FOR INSERT
  TO sigec_regulatory_service
  WITH CHECK (EXISTS (SELECT 1 FROM audit.event e WHERE e.id = event_id
    AND e.object_type = 'REG_SIMULATION'));
