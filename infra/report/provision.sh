#!/bin/sh
set -eu
umask 077
file=/credentials/report-password
if [ ! -s "$file" ]; then head -c 32 /dev/urandom | base64 > "$file.tmp"; mv "$file.tmp" "$file"; fi
REPORT_KEY=$(cat "$file"); export REPORT_KEY
psql -X -v ON_ERROR_STOP=1 <<'SQL'
\getenv secret REPORT_KEY
SELECT 'CREATE ROLE scc_report_reader NOLOGIN' WHERE NOT EXISTS(SELECT FROM pg_roles WHERE rolname='scc_report_reader') \gexec
SELECT 'CREATE ROLE scc_report_login LOGIN' WHERE NOT EXISTS(SELECT FROM pg_roles WHERE rolname='scc_report_login') \gexec
ALTER ROLE scc_report_login PASSWORD :'secret';
ALTER ROLE scc_report_login SET default_transaction_read_only=on;
GRANT scc_report_reader TO scc_report_login;
SQL
chown 10001 "$file"
