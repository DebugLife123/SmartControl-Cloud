#!/bin/sh
set -eu
umask 077
file=/credentials/report-password
if [ ! -s "$file" ]; then head -c 32 /dev/urandom | base64 > "$file.tmp"; mv "$file.tmp" "$file"; fi
# Both the unprivileged API and MySQL init hook mount only this credential volume.
chmod 0444 "$file"
