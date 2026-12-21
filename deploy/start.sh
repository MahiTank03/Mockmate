#!/bin/sh
set -e
# The host tells us which port to listen on. Default 8000.
PORT="${PORT:-8000}"
sed -i "s/__PORT__/${PORT}/g" /etc/nginx/http.d/default.conf
mkdir -p /run/nginx
nginx
# The backend runs as the unprivileged user, and keeps this container alive.
exec su-exec app java -jar /app/app.jar