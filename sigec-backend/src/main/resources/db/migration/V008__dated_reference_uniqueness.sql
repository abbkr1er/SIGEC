-- SIG-017: one active quote per directed pair and exact reference date.
-- Rejected/inactive quotes may be retained as historical records.
CREATE UNIQUE INDEX exchange_rate_active_pair_date ON ref.exchange_rate
  (base_id, quote_id, reference_date) WHERE status = 'ACTIVE';

-- A calendar is selected by its versioned row ID; names cannot reuse a version.
ALTER TABLE ref.calendar ADD CONSTRAINT calendar_name_version_unique UNIQUE (name, version);
