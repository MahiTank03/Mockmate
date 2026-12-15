-- MM-033: a claim result must survive when its claim is replaced.
-- claim_status gets its own id, its own copy of the claim text, and a nullable claim_id.

ALTER TABLE claim_status DROP CONSTRAINT claim_status_pkey;
ALTER TABLE claim_status ADD COLUMN id UUID NOT NULL DEFAULT gen_random_uuid();
ALTER TABLE claim_status ADD PRIMARY KEY (id);
ALTER TABLE claim_status ADD CONSTRAINT claim_status_session_claim_key UNIQUE (session_id, claim_id);

ALTER TABLE claim_status ALTER COLUMN claim_id DROP NOT NULL;
ALTER TABLE claim_status DROP CONSTRAINT claim_status_claim_id_fkey;
ALTER TABLE claim_status ADD CONSTRAINT claim_status_claim_id_fkey
    FOREIGN KEY (claim_id) REFERENCES claims(id) ON DELETE SET NULL;

ALTER TABLE claim_status ADD COLUMN claim_text TEXT;
ALTER TABLE claim_status ADD COLUMN claim_kind TEXT;
ALTER TABLE claim_status ADD COLUMN project_name TEXT;

UPDATE claim_status cs
   SET claim_text = c.text, claim_kind = c.kind, project_name = c.project_name
  FROM claims c
 WHERE c.id = cs.claim_id;

ALTER TABLE claim_status ALTER COLUMN claim_text SET NOT NULL;

-- New rows copy the claim text by themselves, so the Java insert does not change.
CREATE FUNCTION claim_status_snapshot() RETURNS trigger AS $$
BEGIN
    IF NEW.claim_text IS NULL AND NEW.claim_id IS NOT NULL THEN
        SELECT c.text, c.kind, c.project_name
          INTO NEW.claim_text, NEW.claim_kind, NEW.project_name
          FROM claims c
         WHERE c.id = NEW.claim_id;
    END IF;
    RETURN NEW;
END;
$$ LANGUAGE plpgsql;

CREATE TRIGGER claim_status_snapshot_trg
    BEFORE INSERT ON claim_status
    FOR EACH ROW EXECUTE FUNCTION claim_status_snapshot();