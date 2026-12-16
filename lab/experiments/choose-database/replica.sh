set -e
if [ ! -s "$PGDATA/PG_VERSION" ]; then
  chmod 700 "$PGDATA"
  until pg_basebackup -h primary -U postgres -D "$PGDATA" -R -X stream; do sleep 1; done
fi
exec postgres -c shared_buffers=1GB -c max_connections=300 -c hot_standby=on
