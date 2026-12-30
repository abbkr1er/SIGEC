-- SIGEC POC : DDL initial proposé, non exécuté sur PostgreSQL.

-- Flyway gère la transaction ; ne pas utiliser sur une base existante sans revue.

CREATE SCHEMA ref;

CREATE SCHEMA org;

CREATE SCHEMA access;

CREATE SCHEMA reg;

CREATE SCHEMA dom;

CREATE SCHEMA transfer;

CREATE SCHEMA rep;

CREATE SCHEMA retro;

CREATE SCHEMA fx;

CREATE SCHEMA workflow;

CREATE SCHEMA compliance;

CREATE SCHEMA doc;

CREATE SCHEMA audit;

CREATE SCHEMA notify;

CREATE SCHEMA integration;

CREATE SCHEMA report;

CREATE TABLE ref.country (
  id uuid PRIMARY KEY DEFAULT gen_random_uuid(),
  created_at timestamptz NOT NULL DEFAULT now(),
  code char(2) NOT NULL UNIQUE,
  name text NOT NULL,
  active boolean NOT NULL
);

CREATE TABLE ref.currency (
  id uuid PRIMARY KEY DEFAULT gen_random_uuid(),
  created_at timestamptz NOT NULL DEFAULT now(),
  code char(3) NOT NULL UNIQUE,
  name text NOT NULL,
  minor_units integer NOT NULL,
  active boolean NOT NULL
);

CREATE TABLE ref.exchange_rate (
  id uuid PRIMARY KEY DEFAULT gen_random_uuid(),
  created_at timestamptz NOT NULL DEFAULT now(),
  base_id uuid REFERENCES ref.currency(id) ON DELETE RESTRICT NOT NULL,
  quote_id uuid REFERENCES ref.currency(id) ON DELETE RESTRICT NOT NULL,
  reference_date date NOT NULL,
  rate numeric(30,12) NOT NULL CHECK (rate > 0),
  source text NOT NULL,
  status text NOT NULL,
  CHECK (base_id <> quote_id)
);

CREATE INDEX ON ref.exchange_rate (base_id);

CREATE INDEX ON ref.exchange_rate (quote_id);

CREATE TABLE ref.calendar (
  id uuid PRIMARY KEY DEFAULT gen_random_uuid(),
  created_at timestamptz NOT NULL DEFAULT now(),
  name text NOT NULL,
  timezone text NOT NULL,
  version integer NOT NULL CHECK (version > 0),
  effective_from date NOT NULL,
  effective_to date,
  CHECK (effective_to IS NULL OR effective_to > effective_from)
);

CREATE TABLE ref.calendar_day (
  id uuid PRIMARY KEY DEFAULT gen_random_uuid(),
  created_at timestamptz NOT NULL DEFAULT now(),
  calendar_id uuid REFERENCES ref.calendar(id) ON DELETE RESTRICT NOT NULL,
  day date NOT NULL,
  kind text NOT NULL,
  label text,
  UNIQUE (calendar_id,day)
);

CREATE INDEX ON ref.calendar_day (calendar_id);

CREATE TABLE org.institution (
  id uuid PRIMARY KEY DEFAULT gen_random_uuid(),
  created_at timestamptz NOT NULL DEFAULT now(),
  code text NOT NULL UNIQUE,
  name text NOT NULL,
  kind text NOT NULL,
  status text NOT NULL,
  country_id uuid REFERENCES ref.country(id) ON DELETE RESTRICT
);

CREATE INDEX ON org.institution (country_id);

CREATE TABLE org.branch (
  id uuid PRIMARY KEY DEFAULT gen_random_uuid(),
  created_at timestamptz NOT NULL DEFAULT now(),
  institution_id uuid REFERENCES org.institution(id) ON DELETE RESTRICT NOT NULL,
  code text NOT NULL,
  name text NOT NULL,
  status text NOT NULL,
  UNIQUE (institution_id,code)
);

CREATE INDEX ON org.branch (institution_id);

CREATE TABLE access.person (
  id uuid PRIMARY KEY DEFAULT gen_random_uuid(),
  created_at timestamptz NOT NULL DEFAULT now(),
  display_name text NOT NULL,
  status text NOT NULL
);

CREATE TABLE access.account (
  id uuid PRIMARY KEY DEFAULT gen_random_uuid(),
  created_at timestamptz NOT NULL DEFAULT now(),
  person_id uuid REFERENCES access.person(id) ON DELETE RESTRICT,
  issuer text NOT NULL,
  subject text NOT NULL,
  kind text NOT NULL,
  status text NOT NULL,
  UNIQUE (issuer,subject)
);

CREATE INDEX ON access.account (person_id);

CREATE TABLE access.role (
  id uuid PRIMARY KEY DEFAULT gen_random_uuid(),
  created_at timestamptz NOT NULL DEFAULT now(),
  code text NOT NULL UNIQUE,
  label text NOT NULL,
  status text NOT NULL
);

CREATE TABLE access.permission (
  id uuid PRIMARY KEY DEFAULT gen_random_uuid(),
  created_at timestamptz NOT NULL DEFAULT now(),
  code text NOT NULL UNIQUE,
  action text NOT NULL,
  resource text NOT NULL
);

CREATE TABLE access.role_permission (
  id uuid PRIMARY KEY DEFAULT gen_random_uuid(),
  created_at timestamptz NOT NULL DEFAULT now(),
  role_id uuid REFERENCES access.role(id) ON DELETE RESTRICT NOT NULL,
  permission_id uuid REFERENCES access.permission(id) ON DELETE RESTRICT NOT NULL,
  valid_from timestamptz NOT NULL,
  valid_to timestamptz,
  CHECK (valid_to IS NULL OR valid_to > valid_from)
);

CREATE INDEX ON access.role_permission (role_id);

CREATE INDEX ON access.role_permission (permission_id);

CREATE TABLE access.scope (
  id uuid PRIMARY KEY DEFAULT gen_random_uuid(),
  created_at timestamptz NOT NULL DEFAULT now(),
  kind text NOT NULL,
  country_id uuid REFERENCES ref.country(id) ON DELETE RESTRICT,
  institution_id uuid REFERENCES org.institution(id) ON DELETE RESTRICT,
  mandate text
);

CREATE INDEX ON access.scope (country_id);

CREATE INDEX ON access.scope (institution_id);

CREATE TABLE access.grant_record (
  id uuid PRIMARY KEY DEFAULT gen_random_uuid(),
  created_at timestamptz NOT NULL DEFAULT now(),
  account_id uuid REFERENCES access.account(id) ON DELETE RESTRICT NOT NULL,
  role_id uuid REFERENCES access.role(id) ON DELETE RESTRICT NOT NULL,
  scope_id uuid REFERENCES access.scope(id) ON DELETE RESTRICT NOT NULL,
  valid_from timestamptz NOT NULL,
  valid_to timestamptz,
  status text NOT NULL,
  reason text NOT NULL,
  CHECK (valid_to IS NULL OR valid_to > valid_from)
);

CREATE INDEX ON access.grant_record (account_id);

CREATE INDEX ON access.grant_record (role_id);

CREATE INDEX ON access.grant_record (scope_id);

CREATE TABLE reg.legal_text (
  id uuid PRIMARY KEY DEFAULT gen_random_uuid(),
  created_at timestamptz NOT NULL DEFAULT now(),
  authority text NOT NULL,
  reference text NOT NULL,
  article text,
  published_on date,
  source text NOT NULL,
  digest char(64) NOT NULL
);

CREATE TABLE reg.rule (
  id uuid PRIMARY KEY DEFAULT gen_random_uuid(),
  created_at timestamptz NOT NULL DEFAULT now(),
  code text NOT NULL UNIQUE,
  family text NOT NULL,
  description text NOT NULL,
  result_type text NOT NULL
);

CREATE TABLE reg.rule_version (
  id uuid PRIMARY KEY DEFAULT gen_random_uuid(),
  created_at timestamptz NOT NULL DEFAULT now(),
  rule_id uuid REFERENCES reg.rule(id) ON DELETE RESTRICT NOT NULL,
  version integer NOT NULL CHECK (version > 0),
  status text NOT NULL,
  effective_from date NOT NULL,
  effective_to date,
  priority integer NOT NULL,
  digest char(64) NOT NULL,
  dsl jsonb NOT NULL,
  dsl_version text NOT NULL,
  UNIQUE (rule_id,version),
  CHECK (effective_to IS NULL OR effective_to > effective_from)
);

CREATE INDEX ON reg.rule_version (rule_id);

CREATE TABLE reg.legal_reference (
  id uuid PRIMARY KEY DEFAULT gen_random_uuid(),
  created_at timestamptz NOT NULL DEFAULT now(),
  version_id uuid REFERENCES reg.rule_version(id) ON DELETE RESTRICT NOT NULL,
  text_id uuid REFERENCES reg.legal_text(id) ON DELETE RESTRICT NOT NULL,
  article text NOT NULL,
  scope text,
  comment text
);

CREATE INDEX ON reg.legal_reference (version_id);

CREATE INDEX ON reg.legal_reference (text_id);

CREATE TABLE reg.parameter (
  id uuid PRIMARY KEY DEFAULT gen_random_uuid(),
  created_at timestamptz NOT NULL DEFAULT now(),
  version_id uuid REFERENCES reg.rule_version(id) ON DELETE RESTRICT NOT NULL,
  name text NOT NULL,
  kind text NOT NULL,
  unit text,
  value jsonb NOT NULL,
  UNIQUE (version_id,name)
);

CREATE INDEX ON reg.parameter (version_id);

CREATE TABLE reg.condition (
  id uuid PRIMARY KEY DEFAULT gen_random_uuid(),
  created_at timestamptz NOT NULL DEFAULT now(),
  version_id uuid REFERENCES reg.rule_version(id) ON DELETE RESTRICT NOT NULL,
  expression jsonb NOT NULL,
  position integer NOT NULL,
  group_code text
);

CREATE INDEX ON reg.condition (version_id);

CREATE TABLE reg.exemption (
  id uuid PRIMARY KEY DEFAULT gen_random_uuid(),
  created_at timestamptz NOT NULL DEFAULT now(),
  version_id uuid REFERENCES reg.rule_version(id) ON DELETE RESTRICT NOT NULL,
  expression jsonb NOT NULL,
  effect jsonb NOT NULL,
  priority integer NOT NULL
);

CREATE INDEX ON reg.exemption (version_id);

CREATE TABLE reg.rule_scope (
  id uuid PRIMARY KEY DEFAULT gen_random_uuid(),
  created_at timestamptz NOT NULL DEFAULT now(),
  version_id uuid REFERENCES reg.rule_version(id) ON DELETE RESTRICT NOT NULL,
  country_id uuid REFERENCES ref.country(id) ON DELETE RESTRICT,
  institution_id uuid REFERENCES org.institution(id) ON DELETE RESTRICT,
  institution_kind text,
  operation_kind text,
  currency_id uuid REFERENCES ref.currency(id) ON DELETE RESTRICT,
  category text
);

CREATE INDEX ON reg.rule_scope (version_id);

CREATE INDEX ON reg.rule_scope (country_id);

CREATE INDEX ON reg.rule_scope (institution_id);

CREATE INDEX ON reg.rule_scope (currency_id);

CREATE TABLE reg.change_request (
  id uuid PRIMARY KEY DEFAULT gen_random_uuid(),
  created_at timestamptz NOT NULL DEFAULT now(),
  version_id uuid REFERENCES reg.rule_version(id) ON DELETE RESTRICT NOT NULL,
  action text NOT NULL,
  status text NOT NULL,
  reason text NOT NULL,
  submitted_digest char(64) NOT NULL,
  effective_on date NOT NULL,
  maker_id uuid REFERENCES access.person(id) ON DELETE RESTRICT NOT NULL
);

CREATE INDEX ON reg.change_request (version_id);

CREATE INDEX ON reg.change_request (maker_id);

CREATE TABLE reg.simulation (
  id uuid PRIMARY KEY DEFAULT gen_random_uuid(),
  created_at timestamptz NOT NULL DEFAULT now(),
  request_id uuid REFERENCES reg.change_request(id) ON DELETE RESTRICT NOT NULL,
  context jsonb NOT NULL,
  result jsonb NOT NULL,
  tested_digest char(64) NOT NULL,
  status text NOT NULL
);

CREATE INDEX ON reg.simulation (request_id);

CREATE TABLE reg.decision (
  id uuid PRIMARY KEY DEFAULT gen_random_uuid(),
  created_at timestamptz NOT NULL DEFAULT now(),
  request_id uuid REFERENCES reg.change_request(id) ON DELETE RESTRICT NOT NULL UNIQUE,
  checker_id uuid REFERENCES access.person(id) ON DELETE RESTRICT NOT NULL,
  decision text NOT NULL,
  reason text NOT NULL,
  digest char(64) NOT NULL,
  decided_at timestamptz NOT NULL
);

CREATE INDEX ON reg.decision (checker_id);

CREATE TABLE reg.activation (
  id uuid PRIMARY KEY DEFAULT gen_random_uuid(),
  created_at timestamptz NOT NULL DEFAULT now(),
  request_id uuid REFERENCES reg.change_request(id) ON DELETE RESTRICT NOT NULL,
  scheduled_at timestamptz NOT NULL,
  activated_at timestamptz,
  status text NOT NULL,
  error text
);

CREATE INDEX ON reg.activation (request_id);

CREATE TABLE reg.execution (
  id uuid PRIMARY KEY DEFAULT gen_random_uuid(),
  created_at timestamptz NOT NULL DEFAULT now(),
  object_type text NOT NULL,
  object_id uuid NOT NULL,
  reference_date date NOT NULL,
  inputs jsonb NOT NULL,
  result jsonb NOT NULL,
  rounding text NOT NULL,
  engine_version text NOT NULL,
  correlation_id uuid NOT NULL
);

CREATE TABLE reg.executed_version (
  id uuid PRIMARY KEY DEFAULT gen_random_uuid(),
  created_at timestamptz NOT NULL DEFAULT now(),
  execution_id uuid REFERENCES reg.execution(id) ON DELETE RESTRICT NOT NULL,
  version_id uuid REFERENCES reg.rule_version(id) ON DELETE RESTRICT NOT NULL,
  position integer NOT NULL,
  result jsonb NOT NULL,
  digest char(64) NOT NULL,
  UNIQUE (execution_id,position)
);

CREATE INDEX ON reg.executed_version (execution_id);

CREATE INDEX ON reg.executed_version (version_id);

CREATE TABLE dom.party (
  id uuid PRIMARY KEY DEFAULT gen_random_uuid(),
  created_at timestamptz NOT NULL DEFAULT now(),
  institution_id uuid REFERENCES org.institution(id) ON DELETE RESTRICT NOT NULL,
  reference text NOT NULL,
  kind text NOT NULL,
  name text NOT NULL,
  country_id uuid REFERENCES ref.country(id) ON DELETE RESTRICT NOT NULL,
  UNIQUE (institution_id,reference)
);

CREATE INDEX ON dom.party (institution_id);

CREATE INDEX ON dom.party (country_id);

CREATE TABLE dom.domiciliation (
  id uuid PRIMARY KEY DEFAULT gen_random_uuid(),
  created_at timestamptz NOT NULL DEFAULT now(),
  institution_id uuid REFERENCES org.institution(id) ON DELETE RESTRICT NOT NULL,
  reference text NOT NULL,
  direction text NOT NULL,
  currency_id uuid REFERENCES ref.currency(id) ON DELETE RESTRICT NOT NULL,
  amount numeric(24,8) NOT NULL CHECK (amount >= 0),
  status text NOT NULL,
  client_id uuid REFERENCES dom.party(id) ON DELETE RESTRICT NOT NULL,
  lock_version integer NOT NULL,
  UNIQUE (institution_id,reference)
);

CREATE INDEX ON dom.domiciliation (institution_id);

CREATE INDEX ON dom.domiciliation (currency_id);

CREATE INDEX ON dom.domiciliation (client_id);

CREATE TABLE dom.domiciliation_version (
  id uuid PRIMARY KEY DEFAULT gen_random_uuid(),
  created_at timestamptz NOT NULL DEFAULT now(),
  domiciliation_id uuid REFERENCES dom.domiciliation(id) ON DELETE RESTRICT NOT NULL,
  version integer NOT NULL CHECK (version > 0),
  contract_ref text,
  invoice_ref text,
  amount numeric(24,8) NOT NULL CHECK (amount >= 0),
  due_date date,
  contract_date date,
  UNIQUE (domiciliation_id,version)
);

CREATE INDEX ON dom.domiciliation_version (domiciliation_id);

CREATE TABLE transfer.transfer_request (
  id uuid PRIMARY KEY DEFAULT gen_random_uuid(),
  created_at timestamptz NOT NULL DEFAULT now(),
  institution_id uuid REFERENCES org.institution(id) ON DELETE RESTRICT NOT NULL,
  reference text NOT NULL,
  domiciliation_id uuid REFERENCES dom.domiciliation(id) ON DELETE RESTRICT,
  sender_id uuid REFERENCES dom.party(id) ON DELETE RESTRICT NOT NULL,
  beneficiary_id uuid REFERENCES dom.party(id) ON DELETE RESTRICT NOT NULL,
  destination_id uuid REFERENCES ref.country(id) ON DELETE RESTRICT NOT NULL,
  currency_id uuid REFERENCES ref.currency(id) ON DELETE RESTRICT NOT NULL,
  amount numeric(24,8) NOT NULL CHECK (amount >= 0),
  reason text NOT NULL,
  status text NOT NULL,
  lock_version integer NOT NULL,
  UNIQUE (institution_id,reference)
);

CREATE INDEX ON transfer.transfer_request (institution_id);

CREATE INDEX ON transfer.transfer_request (domiciliation_id);

CREATE INDEX ON transfer.transfer_request (sender_id);

CREATE INDEX ON transfer.transfer_request (beneficiary_id);

CREATE INDEX ON transfer.transfer_request (destination_id);

CREATE INDEX ON transfer.transfer_request (currency_id);

CREATE TABLE transfer.execution (
  id uuid PRIMARY KEY DEFAULT gen_random_uuid(),
  created_at timestamptz NOT NULL DEFAULT now(),
  transfer_id uuid REFERENCES transfer.transfer_request(id) ON DELETE RESTRICT NOT NULL,
  external_ref text NOT NULL,
  amount numeric(24,8) NOT NULL CHECK (amount >= 0),
  currency_id uuid REFERENCES ref.currency(id) ON DELETE RESTRICT NOT NULL,
  value_date date NOT NULL,
  settlement_status text NOT NULL,
  UNIQUE (transfer_id,external_ref)
);

CREATE INDEX ON transfer.execution (transfer_id);

CREATE INDEX ON transfer.execution (currency_id);

CREATE TABLE rep.obligation (
  id uuid PRIMARY KEY DEFAULT gen_random_uuid(),
  created_at timestamptz NOT NULL DEFAULT now(),
  domiciliation_id uuid REFERENCES dom.domiciliation(id) ON DELETE RESTRICT NOT NULL,
  amount numeric(24,8) NOT NULL CHECK (amount >= 0),
  currency_id uuid REFERENCES ref.currency(id) ON DELETE RESTRICT NOT NULL,
  due_date date NOT NULL,
  status text NOT NULL,
  execution_id uuid REFERENCES reg.execution(id) ON DELETE RESTRICT NOT NULL,
  lock_version integer NOT NULL
);

CREATE INDEX ON rep.obligation (domiciliation_id);

CREATE INDEX ON rep.obligation (currency_id);

CREATE INDEX ON rep.obligation (execution_id);

CREATE TABLE rep.receipt (
  id uuid PRIMARY KEY DEFAULT gen_random_uuid(),
  created_at timestamptz NOT NULL DEFAULT now(),
  institution_id uuid REFERENCES org.institution(id) ON DELETE RESTRICT NOT NULL,
  external_ref text NOT NULL,
  value_date date NOT NULL,
  declared_on date NOT NULL,
  amount numeric(24,8) NOT NULL CHECK (amount >= 0),
  currency_id uuid REFERENCES ref.currency(id) ON DELETE RESTRICT NOT NULL,
  status text NOT NULL,
  UNIQUE (institution_id,external_ref)
);

CREATE INDEX ON rep.receipt (institution_id);

CREATE INDEX ON rep.receipt (currency_id);

CREATE TABLE rep.receipt_allocation (
  id uuid PRIMARY KEY DEFAULT gen_random_uuid(),
  created_at timestamptz NOT NULL DEFAULT now(),
  obligation_id uuid REFERENCES rep.obligation(id) ON DELETE RESTRICT NOT NULL,
  receipt_id uuid REFERENCES rep.receipt(id) ON DELETE RESTRICT NOT NULL UNIQUE,
  amount numeric(24,8) NOT NULL CHECK (amount >= 0),
  allocated_on date NOT NULL,
  status text NOT NULL
);

CREATE INDEX ON rep.receipt_allocation (obligation_id);

CREATE TABLE retro.obligation (
  id uuid PRIMARY KEY DEFAULT gen_random_uuid(),
  created_at timestamptz NOT NULL DEFAULT now(),
  receipt_allocation_id uuid REFERENCES rep.receipt_allocation(id) ON DELETE RESTRICT NOT NULL,
  eligible_amount numeric(24,8) NOT NULL CHECK (eligible_amount >= 0),
  amount numeric(24,8) NOT NULL CHECK (amount >= 0),
  currency_id uuid REFERENCES ref.currency(id) ON DELETE RESTRICT NOT NULL,
  due_date date NOT NULL,
  execution_id uuid REFERENCES reg.execution(id) ON DELETE RESTRICT NOT NULL,
  status text NOT NULL,
  lock_version integer NOT NULL
);

CREATE INDEX ON retro.obligation (receipt_allocation_id);

CREATE INDEX ON retro.obligation (currency_id);

CREATE INDEX ON retro.obligation (execution_id);

CREATE TABLE retro.payment (
  id uuid PRIMARY KEY DEFAULT gen_random_uuid(),
  created_at timestamptz NOT NULL DEFAULT now(),
  institution_id uuid REFERENCES org.institution(id) ON DELETE RESTRICT NOT NULL,
  reference text NOT NULL,
  amount numeric(24,8) NOT NULL CHECK (amount >= 0),
  currency_id uuid REFERENCES ref.currency(id) ON DELETE RESTRICT NOT NULL,
  value_date date NOT NULL,
  settlement_status text NOT NULL,
  UNIQUE (institution_id,reference)
);

CREATE INDEX ON retro.payment (institution_id);

CREATE INDEX ON retro.payment (currency_id);

CREATE TABLE retro.payment_allocation (
  id uuid PRIMARY KEY DEFAULT gen_random_uuid(),
  created_at timestamptz NOT NULL DEFAULT now(),
  obligation_id uuid REFERENCES retro.obligation(id) ON DELETE RESTRICT NOT NULL,
  payment_id uuid REFERENCES retro.payment(id) ON DELETE RESTRICT NOT NULL,
  amount numeric(24,8) NOT NULL CHECK (amount >= 0),
  allocated_on date NOT NULL,
  status text NOT NULL
);

CREATE INDEX ON retro.payment_allocation (obligation_id);

CREATE INDEX ON retro.payment_allocation (payment_id);

CREATE TABLE fx.request (
  id uuid PRIMARY KEY DEFAULT gen_random_uuid(),
  created_at timestamptz NOT NULL DEFAULT now(),
  institution_id uuid REFERENCES org.institution(id) ON DELETE RESTRICT NOT NULL,
  reference text NOT NULL,
  currency_id uuid REFERENCES ref.currency(id) ON DELETE RESTRICT NOT NULL,
  amount numeric(24,8) NOT NULL CHECK (amount >= 0),
  reason text NOT NULL,
  due_date date,
  status text NOT NULL,
  lock_version integer NOT NULL,
  UNIQUE (institution_id,reference)
);

CREATE INDEX ON fx.request (institution_id);

CREATE INDEX ON fx.request (currency_id);

CREATE TABLE fx.decision (
  id uuid PRIMARY KEY DEFAULT gen_random_uuid(),
  created_at timestamptz NOT NULL DEFAULT now(),
  request_id uuid REFERENCES fx.request(id) ON DELETE RESTRICT NOT NULL,
  amount numeric(24,8) NOT NULL CHECK (amount >= 0),
  reason text NOT NULL,
  decided_at timestamptz NOT NULL,
  actor_id uuid REFERENCES access.person(id) ON DELETE RESTRICT NOT NULL,
  version integer NOT NULL CHECK (version > 0),
  status text NOT NULL,
  UNIQUE (request_id,version)
);

CREATE INDEX ON fx.decision (request_id);

CREATE INDEX ON fx.decision (actor_id);

CREATE TABLE fx.quota (
  id uuid PRIMARY KEY DEFAULT gen_random_uuid(),
  created_at timestamptz NOT NULL DEFAULT now(),
  scope_id uuid REFERENCES access.scope(id) ON DELETE RESTRICT NOT NULL,
  currency_id uuid REFERENCES ref.currency(id) ON DELETE RESTRICT NOT NULL,
  period_from date NOT NULL,
  period_to date NOT NULL,
  ceiling numeric(24,8) NOT NULL CHECK (ceiling >= 0),
  version_id uuid REFERENCES reg.rule_version(id) ON DELETE RESTRICT NOT NULL,
  CHECK (period_to IS NULL OR period_to > period_from)
);

CREATE INDEX ON fx.quota (scope_id);

CREATE INDEX ON fx.quota (currency_id);

CREATE INDEX ON fx.quota (version_id);

CREATE TABLE fx.reservation (
  id uuid PRIMARY KEY DEFAULT gen_random_uuid(),
  created_at timestamptz NOT NULL DEFAULT now(),
  decision_id uuid REFERENCES fx.decision(id) ON DELETE RESTRICT NOT NULL,
  quota_id uuid REFERENCES fx.quota(id) ON DELETE RESTRICT NOT NULL,
  amount numeric(24,8) NOT NULL CHECK (amount >= 0),
  status text NOT NULL
);

CREATE INDEX ON fx.reservation (decision_id);

CREATE INDEX ON fx.reservation (quota_id);

CREATE TABLE fx.confirmation (
  id uuid PRIMARY KEY DEFAULT gen_random_uuid(),
  created_at timestamptz NOT NULL DEFAULT now(),
  decision_id uuid REFERENCES fx.decision(id) ON DELETE RESTRICT NOT NULL,
  external_ref text NOT NULL,
  amount numeric(24,8) NOT NULL CHECK (amount >= 0),
  value_date date NOT NULL,
  status text NOT NULL,
  UNIQUE (decision_id,external_ref)
);

CREATE INDEX ON fx.confirmation (decision_id);

CREATE TABLE workflow.instance (
  id uuid PRIMARY KEY DEFAULT gen_random_uuid(),
  created_at timestamptz NOT NULL DEFAULT now(),
  object_type text NOT NULL,
  object_id uuid NOT NULL,
  circuit_version text NOT NULL,
  status text NOT NULL,
  institution_id uuid REFERENCES org.institution(id) ON DELETE RESTRICT NOT NULL
);

CREATE INDEX ON workflow.instance (institution_id);

CREATE TABLE workflow.task (
  id uuid PRIMARY KEY DEFAULT gen_random_uuid(),
  created_at timestamptz NOT NULL DEFAULT now(),
  instance_id uuid REFERENCES workflow.instance(id) ON DELETE RESTRICT NOT NULL,
  step text NOT NULL,
  role_id uuid REFERENCES access.role(id) ON DELETE RESTRICT NOT NULL,
  assignee_id uuid REFERENCES access.account(id) ON DELETE RESTRICT,
  status text NOT NULL,
  due_at timestamptz
);

CREATE INDEX ON workflow.task (instance_id);

CREATE INDEX ON workflow.task (role_id);

CREATE INDEX ON workflow.task (assignee_id);

CREATE TABLE workflow.decision (
  id uuid PRIMARY KEY DEFAULT gen_random_uuid(),
  created_at timestamptz NOT NULL DEFAULT now(),
  task_id uuid REFERENCES workflow.task(id) ON DELETE RESTRICT NOT NULL,
  actor_id uuid REFERENCES access.person(id) ON DELETE RESTRICT NOT NULL,
  decided_at timestamptz NOT NULL,
  previous_state text NOT NULL,
  next_state text NOT NULL,
  reason text NOT NULL
);

CREATE INDEX ON workflow.decision (task_id);

CREATE INDEX ON workflow.decision (actor_id);

CREATE TABLE compliance.control (
  id uuid PRIMARY KEY DEFAULT gen_random_uuid(),
  created_at timestamptz NOT NULL DEFAULT now(),
  object_type text NOT NULL,
  object_id uuid NOT NULL,
  institution_id uuid REFERENCES org.institution(id) ON DELETE RESTRICT NOT NULL,
  result jsonb NOT NULL,
  execution_id uuid REFERENCES reg.execution(id) ON DELETE RESTRICT NOT NULL
);

CREATE INDEX ON compliance.control (institution_id);

CREATE INDEX ON compliance.control (execution_id);

CREATE TABLE compliance.alert (
  id uuid PRIMARY KEY DEFAULT gen_random_uuid(),
  created_at timestamptz NOT NULL DEFAULT now(),
  control_id uuid REFERENCES compliance.control(id) ON DELETE RESTRICT NOT NULL,
  kind text NOT NULL,
  severity text NOT NULL,
  status text NOT NULL,
  owner_id uuid REFERENCES access.account(id) ON DELETE RESTRICT,
  dedup_key text NOT NULL
);

CREATE INDEX ON compliance.alert (control_id);

CREATE INDEX ON compliance.alert (owner_id);

CREATE TABLE compliance.alert_history (
  id uuid PRIMARY KEY DEFAULT gen_random_uuid(),
  created_at timestamptz NOT NULL DEFAULT now(),
  alert_id uuid REFERENCES compliance.alert(id) ON DELETE RESTRICT NOT NULL,
  action text NOT NULL,
  actor_id uuid REFERENCES access.account(id) ON DELETE RESTRICT NOT NULL,
  reason text NOT NULL
);

CREATE INDEX ON compliance.alert_history (alert_id);

CREATE INDEX ON compliance.alert_history (actor_id);

CREATE TABLE doc.document (
  id uuid PRIMARY KEY DEFAULT gen_random_uuid(),
  created_at timestamptz NOT NULL DEFAULT now(),
  kind text NOT NULL,
  institution_id uuid REFERENCES org.institution(id) ON DELETE RESTRICT NOT NULL,
  classification text NOT NULL,
  status text NOT NULL
);

CREATE INDEX ON doc.document (institution_id);

CREATE TABLE doc.document_version (
  id uuid PRIMARY KEY DEFAULT gen_random_uuid(),
  created_at timestamptz NOT NULL DEFAULT now(),
  document_id uuid REFERENCES doc.document(id) ON DELETE RESTRICT NOT NULL,
  version integer NOT NULL CHECK (version > 0),
  digest char(64) NOT NULL,
  size_bytes bigint NOT NULL,
  mime text NOT NULL,
  storage_key text NOT NULL,
  scan_status text NOT NULL,
  UNIQUE (document_id,version)
);

CREATE INDEX ON doc.document_version (document_id);

CREATE TABLE doc.document_link (
  id uuid PRIMARY KEY DEFAULT gen_random_uuid(),
  created_at timestamptz NOT NULL DEFAULT now(),
  version_id uuid REFERENCES doc.document_version(id) ON DELETE RESTRICT NOT NULL,
  object_type text NOT NULL,
  object_id uuid NOT NULL,
  object_version text NOT NULL,
  purpose text NOT NULL
);

CREATE INDEX ON doc.document_link (version_id);

CREATE TABLE audit.anchor (
  id uuid PRIMARY KEY DEFAULT gen_random_uuid(),
  created_at timestamptz NOT NULL DEFAULT now(),
  period_from timestamptz NOT NULL,
  period_to timestamptz NOT NULL,
  digest char(64) NOT NULL,
  location text NOT NULL,
  verification_status text NOT NULL,
  CHECK (period_to IS NULL OR period_to > period_from)
);

CREATE TABLE audit.event (
  id uuid PRIMARY KEY DEFAULT gen_random_uuid(),
  created_at timestamptz NOT NULL DEFAULT now(),
  actor_id uuid REFERENCES access.account(id) ON DELETE RESTRICT,
  actor_identity text NOT NULL,
  actor_kind text NOT NULL,
  role_snapshot jsonb NOT NULL,
  institution_id uuid REFERENCES org.institution(id) ON DELETE RESTRICT,
  action text NOT NULL,
  object_type text NOT NULL,
  object_id uuid NOT NULL,
  object_version text,
  result text NOT NULL,
  channel text NOT NULL,
  reason text,
  correlation_id uuid NOT NULL,
  ticket text
);

CREATE INDEX ON audit.event (actor_id);

CREATE INDEX ON audit.event (institution_id);

CREATE TABLE audit.detail (
  id uuid PRIMARY KEY DEFAULT gen_random_uuid(),
  created_at timestamptz NOT NULL DEFAULT now(),
  event_id uuid REFERENCES audit.event(id) ON DELETE RESTRICT NOT NULL,
  field_name text NOT NULL,
  before_value jsonb,
  after_value jsonb,
  value_type text NOT NULL,
  version_ref text
);

CREATE INDEX ON audit.detail (event_id);

CREATE TABLE notify.policy (
  id uuid PRIMARY KEY DEFAULT gen_random_uuid(),
  created_at timestamptz NOT NULL DEFAULT now(),
  event_type text NOT NULL,
  channel text NOT NULL,
  scope_id uuid REFERENCES access.scope(id) ON DELETE RESTRICT,
  version integer NOT NULL CHECK (version > 0),
  status text NOT NULL
);

CREATE INDEX ON notify.policy (scope_id);

CREATE TABLE notify.template (
  id uuid PRIMARY KEY DEFAULT gen_random_uuid(),
  created_at timestamptz NOT NULL DEFAULT now(),
  code text NOT NULL,
  version integer NOT NULL CHECK (version > 0),
  language text NOT NULL,
  subject text NOT NULL,
  body text NOT NULL,
  UNIQUE (code,version,language)
);

CREATE TABLE notify.policy_recipient (
  id uuid PRIMARY KEY DEFAULT gen_random_uuid(),
  created_at timestamptz NOT NULL DEFAULT now(),
  policy_id uuid REFERENCES notify.policy(id) ON DELETE RESTRICT NOT NULL,
  role_id uuid REFERENCES access.role(id) ON DELETE RESTRICT,
  group_code text,
  scope_id uuid REFERENCES access.scope(id) ON DELETE RESTRICT,
  recipient_type text NOT NULL
);

CREATE INDEX ON notify.policy_recipient (policy_id);

CREATE INDEX ON notify.policy_recipient (role_id);

CREATE INDEX ON notify.policy_recipient (scope_id);

CREATE TABLE notify.outbox (
  id uuid PRIMARY KEY DEFAULT gen_random_uuid(),
  created_at timestamptz NOT NULL DEFAULT now(),
  event_key text NOT NULL UNIQUE,
  event_type text NOT NULL,
  object_type text NOT NULL,
  object_id uuid NOT NULL,
  correlation_id uuid NOT NULL,
  payload jsonb NOT NULL,
  status text NOT NULL,
  available_at timestamptz NOT NULL,
  lease_until timestamptz,
  attempt_count integer NOT NULL
);

CREATE TABLE notify.notification (
  id uuid PRIMARY KEY DEFAULT gen_random_uuid(),
  created_at timestamptz NOT NULL DEFAULT now(),
  outbox_id uuid REFERENCES notify.outbox(id) ON DELETE RESTRICT NOT NULL,
  template_id uuid REFERENCES notify.template(id) ON DELETE RESTRICT NOT NULL,
  logical_key text NOT NULL UNIQUE,
  channel text NOT NULL,
  status text NOT NULL,
  message_id text NOT NULL
);

CREATE INDEX ON notify.notification (outbox_id);

CREATE INDEX ON notify.notification (template_id);

CREATE TABLE notify.recipient (
  id uuid PRIMARY KEY DEFAULT gen_random_uuid(),
  created_at timestamptz NOT NULL DEFAULT now(),
  notification_id uuid REFERENCES notify.notification(id) ON DELETE RESTRICT NOT NULL,
  account_id uuid REFERENCES access.account(id) ON DELETE RESTRICT,
  address text NOT NULL,
  recipient_type text NOT NULL,
  status text NOT NULL
);

CREATE INDEX ON notify.recipient (notification_id);

CREATE INDEX ON notify.recipient (account_id);

CREATE TABLE notify.attempt (
  id uuid PRIMARY KEY DEFAULT gen_random_uuid(),
  created_at timestamptz NOT NULL DEFAULT now(),
  recipient_id uuid REFERENCES notify.recipient(id) ON DELETE RESTRICT NOT NULL,
  attempt_no integer NOT NULL CHECK (attempt_no > 0),
  result text NOT NULL,
  error text,
  next_attempt_at timestamptz,
  UNIQUE (recipient_id,attempt_no)
);

CREATE INDEX ON notify.attempt (recipient_id);

CREATE TABLE integration.external_system (
  id uuid PRIMARY KEY DEFAULT gen_random_uuid(),
  created_at timestamptz NOT NULL DEFAULT now(),
  code text NOT NULL UNIQUE,
  kind text NOT NULL,
  status text NOT NULL,
  scope_id uuid REFERENCES access.scope(id) ON DELETE RESTRICT
);

CREATE INDEX ON integration.external_system (scope_id);

CREATE TABLE integration.message (
  id uuid PRIMARY KEY DEFAULT gen_random_uuid(),
  created_at timestamptz NOT NULL DEFAULT now(),
  system_id uuid REFERENCES integration.external_system(id) ON DELETE RESTRICT NOT NULL,
  direction text NOT NULL,
  idempotency_key text NOT NULL,
  digest char(64) NOT NULL,
  external_ref text,
  correlation_id uuid NOT NULL,
  status text NOT NULL,
  UNIQUE (system_id,direction,idempotency_key)
);

CREATE INDEX ON integration.message (system_id);

CREATE TABLE integration.reconciliation_batch (
  id uuid PRIMARY KEY DEFAULT gen_random_uuid(),
  created_at timestamptz NOT NULL DEFAULT now(),
  system_id uuid REFERENCES integration.external_system(id) ON DELETE RESTRICT NOT NULL,
  period_from date NOT NULL,
  period_to date NOT NULL,
  status text NOT NULL,
  CHECK (period_to IS NULL OR period_to > period_from)
);

CREATE INDEX ON integration.reconciliation_batch (system_id);

CREATE TABLE integration.reconciliation_line (
  id uuid PRIMARY KEY DEFAULT gen_random_uuid(),
  created_at timestamptz NOT NULL DEFAULT now(),
  batch_id uuid REFERENCES integration.reconciliation_batch(id) ON DELETE RESTRICT NOT NULL,
  message_id uuid REFERENCES integration.message(id) ON DELETE RESTRICT,
  internal_ref text,
  external_ref text,
  amount numeric(24,8) NOT NULL CHECK (amount >= 0),
  currency_id uuid REFERENCES ref.currency(id) ON DELETE RESTRICT NOT NULL,
  difference numeric(24,8) NOT NULL,
  status text NOT NULL
);

CREATE INDEX ON integration.reconciliation_line (batch_id);

CREATE INDEX ON integration.reconciliation_line (message_id);

CREATE INDEX ON integration.reconciliation_line (currency_id);

CREATE TABLE integration.reconciliation_decision (
  id uuid PRIMARY KEY DEFAULT gen_random_uuid(),
  created_at timestamptz NOT NULL DEFAULT now(),
  line_id uuid REFERENCES integration.reconciliation_line(id) ON DELETE RESTRICT NOT NULL,
  actor_id uuid REFERENCES access.person(id) ON DELETE RESTRICT NOT NULL,
  reason text NOT NULL,
  result text NOT NULL
);

CREATE INDEX ON integration.reconciliation_decision (line_id);

CREATE INDEX ON integration.reconciliation_decision (actor_id);

CREATE TABLE report.definition (
  id uuid PRIMARY KEY DEFAULT gen_random_uuid(),
  created_at timestamptz NOT NULL DEFAULT now(),
  code text NOT NULL,
  version integer NOT NULL CHECK (version > 0),
  filters jsonb NOT NULL,
  format text NOT NULL,
  frequency text,
  scope_id uuid REFERENCES access.scope(id) ON DELETE RESTRICT NOT NULL,
  UNIQUE (code,version)
);

CREATE INDEX ON report.definition (scope_id);

CREATE TABLE report.execution (
  id uuid PRIMARY KEY DEFAULT gen_random_uuid(),
  created_at timestamptz NOT NULL DEFAULT now(),
  definition_id uuid REFERENCES report.definition(id) ON DELETE RESTRICT NOT NULL,
  period_from date NOT NULL,
  period_to date NOT NULL,
  reference_date date NOT NULL,
  filters jsonb NOT NULL,
  actor_id uuid REFERENCES access.account(id) ON DELETE RESTRICT NOT NULL,
  status text NOT NULL,
  rate_snapshot jsonb NOT NULL,
  CHECK (period_to IS NULL OR period_to > period_from)
);

CREATE INDEX ON report.execution (definition_id);

CREATE INDEX ON report.execution (actor_id);

CREATE TABLE report.export (
  id uuid PRIMARY KEY DEFAULT gen_random_uuid(),
  created_at timestamptz NOT NULL DEFAULT now(),
  execution_id uuid REFERENCES report.execution(id) ON DELETE RESTRICT NOT NULL,
  format text NOT NULL,
  digest char(64) NOT NULL,
  storage_key text NOT NULL,
  expires_at timestamptz
);

CREATE INDEX ON report.export (execution_id);

CREATE INDEX ON audit.event (object_type, object_id, created_at);

CREATE INDEX ON notify.outbox (status, available_at);

CREATE INDEX ON dom.domiciliation (institution_id, status);

CREATE INDEX ON reg.rule_version (rule_id, effective_from, effective_to);

CREATE FUNCTION reg.check_decision() RETURNS trigger LANGUAGE plpgsql AS $$
DECLARE req reg.change_request%ROWTYPE;
BEGIN
 SELECT * INTO STRICT req FROM reg.change_request WHERE id=NEW.request_id FOR UPDATE;
 IF req.maker_id=NEW.checker_id OR req.submitted_digest<>NEW.digest OR req.status<>'SUBMITTED' THEN
  RAISE EXCEPTION 'Invalid regulatory approval';
 END IF;
 RETURN NEW;
END $$;
CREATE TRIGGER check_decision BEFORE INSERT ON reg.decision FOR EACH ROW EXECUTE FUNCTION reg.check_decision();

CREATE FUNCTION audit.reject_mutation() RETURNS trigger LANGUAGE plpgsql AS $$
BEGIN RAISE EXCEPTION 'Append-only record'; END $$;
CREATE TRIGGER immutable_event BEFORE UPDATE OR DELETE ON audit.event FOR EACH ROW EXECUTE FUNCTION audit.reject_mutation();
CREATE TRIGGER immutable_detail BEFORE UPDATE OR DELETE ON audit.detail FOR EACH ROW EXECUTE FUNCTION audit.reject_mutation();
CREATE TRIGGER immutable_decision BEFORE UPDATE OR DELETE ON reg.decision FOR EACH ROW EXECUTE FUNCTION audit.reject_mutation();

CREATE TABLE audit.anchor_event (anchor_id uuid NOT NULL REFERENCES audit.anchor(id), event_id uuid PRIMARY KEY REFERENCES audit.event(id));
