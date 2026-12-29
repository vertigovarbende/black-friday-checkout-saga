#!/usr/bin/env bash

set -Eeuo pipefail
trap 'echo "flash sale report aborted: line $LINENO: $BASH_COMMAND" >&2; exit 2' ERR

# Flash sale koşusunun özeti (flash-sale.js): ürünün son satışı, o satıştan beri verilen siparişler ve
# rezervasyonlar, Redis'teki kapının değeri. Kabul edilen adet satışın miktarını aşarsa çıkış kodu 1 (fazla satış).
PG_CONTAINER="${PG_CONTAINER:-orderflow-postgres-primary-1}"
REDIS_CONTAINER="${REDIS_CONTAINER:-orderflow-redis-1}"
PRODUCT_ID="${1:-0198a1b2-0000-7000-8000-000000003001}"
here="$(cd "$(dirname "$0")" && pwd)"

tz="$(date '+%:z')"
case "$tz" in
    -*) pgtz="UTC+${tz#-}" ;;
    *) pgtz="UTC-${tz#+}" ;;
esac

value() {
    docker exec -i -e PGTZ="$pgtz" "$PG_CONTAINER" psql -U postgres -d "$1" -q -At -F '|' -v ON_ERROR_STOP=1 -c "$2"
}

query() {
    docker exec -i -e PGTZ="$pgtz" "$PG_CONTAINER" psql -U postgres -d "$1" -q -v ON_ERROR_STOP=1 \
        -v product_id="$PRODUCT_ID" -v starts_ms="$starts_ms" -v order_ids="${order_ids:-}" < "$here/$2"
}

sale="$(value product_service "SELECT flash_sale_quantity, flash_sale_starts_at, flash_sale_ends_at,
    (extract(epoch FROM flash_sale_starts_at) * 1000)::bigint FROM products WHERE id = '$PRODUCT_ID'")"
IFS='|' read -r quantity starts_at ends_at starts_ms <<< "$sale"

if [[ -z "$quantity" ]]; then
    echo "product $PRODUCT_ID has no flash sale" >&2
    exit 2
fi

echo "flash sale: product=$PRODUCT_ID quantity=$quantity startsAt=$starts_at endsAt=$ends_at"

order_ids="$(value order_service "SELECT coalesce(string_agg(o.id::text, ','), '') FROM orders o JOIN order_lines l ON l.order_id = o.id
    WHERE l.product_id = '$PRODUCT_ID' AND o.placed_at >= to_timestamp($starts_ms / 1000.0)")"

query order_service flash-sale-orders.sql
query product_service flash-sale-reservations.sql

gate_key="orderflow:order:stock-gate:$PRODUCT_ID:$starts_ms"
gate="$(docker exec "$REDIS_CONTAINER" redis-cli --raw GET "$gate_key")"
echo "gate $gate_key = ${gate:-(none)}"

ordered="$(value order_service "SELECT coalesce(sum(l.quantity), 0) FROM orders o JOIN order_lines l ON l.order_id = o.id
    WHERE l.product_id = '$PRODUCT_ID' AND o.placed_at >= to_timestamp($starts_ms / 1000.0)")"

if (( ordered > quantity )); then
    echo "OVERSOLD: $ordered ordered > $quantity"
    exit 1
fi
echo "ordered $ordered of $quantity (OK: not oversold)"
