#!/usr/bin/env bash

set -Eeuo pipefail
trap 'echo "report aborted: line $LINENO: $BASH_COMMAND" >&2; exit 2' ERR

PG_CONTAINER="${PG_CONTAINER:-orderflow-postgres-primary-1}"
here="$(cd "$(dirname "$0")" && pwd)"
since="${1:-$(date '+%Y-%m-%d %H:%M:%S%z' -d '10 minutes ago')}"

# Saatler yerel saat diliminde; Postgres'in POSIX işareti ters: +03:00 → UTC-03:00.
tz="$(date '+%:z')"
case "$tz" in
    -*) pgtz="UTC+${tz#-}" ;;
    *) pgtz="UTC-${tz#+}" ;;
esac

# query <sql dosyası>
query() {
    docker exec -i -e PGTZ="$pgtz" "$PG_CONTAINER" psql -U postgres -d orchestrator_service -q -v ON_ERROR_STOP=1 \
        -v since="$since" < "$here/$1"
}

echo "sagas started since $since"
query saga-durations.sql
query saga-steps.sql
query saga-by-minute.sql
query cancellations.sql

# Kafka listener'larının başarısız denemeleri (06 §8): her deneme bir WARN; kod başına sayı.
docker_since="$(date -d "$since" '+%Y-%m-%dT%H:%M:%S%:z')"
echo "kafka retries since $docker_since (WARN 'Message processing failed', by code)"
for service in order product payment orchestrator notification feed; do
    counts="$(docker logs --since "$docker_since" "orderflow-$service-service-1" 2>&1 \
        | grep 'Message processing failed' | grep -o 'code=[A-Za-z0-9_]*' | sort | uniq -c | tr -s ' ' | tr '\n' ',' || true)"
    printf '  %-22s %s\n' "$service-service" "${counts:-none}"
done
