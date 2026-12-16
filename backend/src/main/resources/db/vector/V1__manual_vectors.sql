CREATE EXTENSION IF NOT EXISTS vector WITH SCHEMA public;
CREATE TABLE manual_chunk (
    manual_id text NOT NULL, version text NOT NULL, section text NOT NULL, title text NOT NULL,
    model_code text NOT NULL, alarm_code text NOT NULL, body text NOT NULL,
    embedding_model text NOT NULL, embedding public.vector NOT NULL,
    PRIMARY KEY (manual_id, version, section)
);
CREATE INDEX manual_scope ON manual_chunk(model_code, alarm_code, embedding_model);
