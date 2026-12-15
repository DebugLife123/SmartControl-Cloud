-- Group is not a login and has no membership in any application writer role.
DO $$ BEGIN IF NOT EXISTS(SELECT FROM pg_roles WHERE rolname='scc_report_reader') THEN
 CREATE ROLE scc_report_reader NOLOGIN; END IF; END $$;
DO $$ BEGIN EXECUTE format('GRANT USAGE ON SCHEMA %I TO scc_report_reader', current_schema()); END $$;
GRANT SELECT ON authorized_quality TO scc_report_reader;
