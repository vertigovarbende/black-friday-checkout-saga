#!/usr/bin/env bash
# Tek bir siparişin servisler arası zaman çizelgesi (10 §2): her servisin outbox'a yazdığı ve inbox'ta işlediği
# event'ler, zamana göre sıralı. Outbox satırından sonraki inbox satırına kadar geçen süre yolculuktur
# (Debezium → Kafka → listener); inbox'tan aynı servisin outbox satırına kadar geçen süre servisin işi.
# Kullanım (repo kökünden, Git Bash): load-tests/k6/report/timeline.sh <orderId>
set -Eeuo pipefail
trap 'echo "timeline aborted: line $LINENO: $BASH_COMMAND" >&2; exit 2' ERR

PG_CONTAINER="${PG_CONTAINER:-orderflow-postgres-primary-1}"
here="$(cd "$(dirname "$0")" && pwd)"
order_id="${1:?usage: timeline.sh <orderId>}"
# Postgres'in POSIX saat dilimi işareti ters: +03:00 → UTC-03:00.
tz="$(date '+%:z')"
case "$tz" in
    -*) pgtz="UTC+${tz#-}" ;;
    *) pgtz="UTC-${tz#+}" ;;
esac

# query <servis> <sql dosyası>: satırlar "|" ile ayrılmış; saat yerel saat diliminde.
query() {
    docker exec -i -e PGTZ="$pgtz" "$PG_CONTAINER" psql -U postgres -d "${1//-/_}" -q -At -F '|' \
        -v ON_ERROR_STOP=1 -v order_id="$order_id" -v service="$1" < "$here/$2"
}

{
    for service in order-service orchestrator-service product-service payment-service; do
        query "$service" timeline-outbox.sql
        query "$service" timeline-inbox.sql
    done
    query notification-service timeline-inbox.sql
} | sort -t '|' -k1,1n | awk -F '|' '
    BEGIN { printf "%9s %8s  %-12s  %-21s %-6s %-26s %s\n", "+total ms", "+step", "time", "service", "kind", "event", "topic / consumer" }
    NR == 1 { first = $1; prev = $1 }
    { printf "%9d %8d  %-12s  %-21s %-6s %-26s %s\n", $1 - first, $1 - prev, $2, $3, $4, $5, $6; prev = $1 }
'
