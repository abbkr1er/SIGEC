-- SIG-014: separate IAM lookup from the bank-scoped business runtime.
DO $$
BEGIN
  IF NOT EXISTS (SELECT 1 FROM pg_roles WHERE rolname = 'sigec_identity_reader') THEN
    EXECUTE 'CREATE ROLE sigec_identity_reader NOLOGIN';
  END IF;
END $$;

REVOKE ALL ON SCHEMA access, org, ref FROM sigec_identity_reader;
GRANT USAGE ON SCHEMA access, org, ref TO sigec_identity_reader;
GRANT SELECT ON access.person, access.account, access.role, access.permission,
  access.role_permission, access.scope, access.grant_record,
  org.institution, ref.country TO sigec_identity_reader;
