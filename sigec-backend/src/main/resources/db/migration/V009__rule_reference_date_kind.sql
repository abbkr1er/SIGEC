-- SIG-020: no default date basis may be inferred for an existing rule.
ALTER TABLE reg.rule_version ADD COLUMN reference_date_kind text;
ALTER TABLE reg.rule_version ADD CONSTRAINT rule_reference_date_kind_valid
  CHECK (reference_date_kind IN ('CONTRACT', 'RECEIPT', 'VALUE', 'DECISION'));

COMMENT ON COLUMN reg.rule_version.reference_date_kind IS
  'Approved business date basis. NULL legacy rows fail closed until explicitly reviewed.';
