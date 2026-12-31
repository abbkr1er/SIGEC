-- SIG-015: the IAM reader may inspect only the request identity needed for SoD.
GRANT USAGE ON SCHEMA reg TO sigec_identity_reader;
GRANT SELECT (id, maker_id, status) ON reg.change_request TO sigec_identity_reader;

-- The author captured at submission must not be replaced before a decision.
CREATE FUNCTION reg.reject_maker_change() RETURNS trigger LANGUAGE plpgsql AS $$
BEGIN
  IF OLD.maker_id IS DISTINCT FROM NEW.maker_id THEN
    RAISE EXCEPTION 'Regulatory maker is immutable';
  END IF;
  RETURN NEW;
END $$;
CREATE TRIGGER immutable_request_maker BEFORE UPDATE ON reg.change_request
  FOR EACH ROW EXECUTE FUNCTION reg.reject_maker_change();
