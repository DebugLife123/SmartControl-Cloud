#!/bin/sh
set -eu
secret=$(cat /credentials/report-password)
case "$secret" in *[!A-Za-z0-9+/=]*|'') exit 1;; esac
MYSQL_PWD="$MYSQL_ROOT_PASSWORD" mysql -uroot <<SQL
CREATE USER IF NOT EXISTS 'scc_report_login'@'%' IDENTIFIED BY '$secret';
ALTER USER 'scc_report_login'@'%' IDENTIFIED BY '$secret';
GRANT SELECT ON smartcontrol.authorized_quality TO 'scc_report_login'@'%';
SQL
