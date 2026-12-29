#!/usr/bin/env bash

set -Eeuo pipefail
trap 'echo "seed aborted: line $LINENO: $BASH_COMMAND" >&2; exit 2' ERR

PG_CONTAINER="${PG_CONTAINER:-orderflow-postgres-primary-1}"
here="$(cd "$(dirname "$0")" && pwd)"

apply() {
    docker exec -i "$PG_CONTAINER" psql -U postgres -d "$1" -q -v ON_ERROR_STOP=1 < "$here/$2"
}

count() {
    docker exec -i "$PG_CONTAINER" psql -U postgres -d "$1" -q -At -v ON_ERROR_STOP=1 -c "$2"
}

apply payment_service payment.sql
apply product_service product.sql
apply order_service order.sql

echo "wallets:           $(count payment_service "SELECT count(*) FROM wallets WHERE id::text LIKE '0198a1b2-1000-%'")"
echo "products:          $(count product_service "SELECT count(*) FROM products WHERE id::text LIKE '0198a1b2-0000-7000-8000-0000000020%'")"
echo "product snapshots: $(count order_service "SELECT count(*) FROM product_snapshots WHERE id::text LIKE '0198a1b2-0000-7000-8000-0000000020%'")"
echo "flash product:     $(count product_service "SELECT count(*) FROM products WHERE id = '0198a1b2-0000-7000-8000-000000003001'") / snapshot $(count order_service "SELECT count(*) FROM product_snapshots WHERE id = '0198a1b2-0000-7000-8000-000000003001'")"
