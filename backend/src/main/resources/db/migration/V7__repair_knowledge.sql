CREATE EXTENSION IF NOT EXISTS vector WITH SCHEMA public;
ALTER TABLE device ADD COLUMN model_code text NOT NULL DEFAULT 'UNREGISTERED';
UPDATE device SET model_code = CASE code WHEN 'A01' THEN 'SC-A' WHEN 'B01' THEN 'SC-B' END WHERE code IN ('A01','B01');
CREATE TABLE manual_chunk (
    manual_id text NOT NULL, version text NOT NULL, section text NOT NULL, title text NOT NULL,
    model_code text NOT NULL, alarm_code text NOT NULL, body text NOT NULL,
    embedding_model text NOT NULL, embedding public.vector(512) NOT NULL,
    PRIMARY KEY(manual_id, version, section)
);
CREATE INDEX manual_scope ON manual_chunk(model_code, alarm_code, embedding_model);
