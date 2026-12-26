#!/usr/bin/env bash
# Tutarlılık denetçisi (10 §3): yük ya da chaos koşusundan sonra servis DB'lerindeki değişmezleri kontrol eder.
# Önce yoldaki saga'ların bitmesini bekler, sonra K1–K4 (servis içi) ve S1–S2 (servisler arası) kurallarını koşar.
# Sorgular compose'daki primary'de, docker exec ile çalışır: psql kurulumu ve ayrı bir DB kullanıcısı gerekmez.
# Kullanım (repo kökünden, Git Bash): tools/consistency-checker/check.sh
# Çıkış kodu: 0 bütün kurallar tutuyor, 1 en az bir kural bozuk, 2 çalıştırılamadı.
set -Eeuo pipefail
trap 'echo "check aborted: line $LINENO: $BASH_COMMAND" >&2; exit 2' ERR

PG_CONTAINER="${PG_CONTAINER:-orderflow-postgres-primary-1}"
SETTLE_TIMEOUT="${SETTLE_TIMEOUT:-180}"         # sn; yoldaki saga'lar için en fazla bekleme
SETTLE_GRACE="${SETTLE_GRACE:-10}"              # sn; saga bittikten sonra rezervasyonun commit'i (order.completed) için
DEADLINE_GRACE="${DEADLINE_GRACE:-1 minute}"    # K3: deadline'ı bu kadar geçmiş saga takılmış sayılır
PENDING_MAX_AGE="${PENDING_MAX_AGE:-5 minutes}" # K4: bundan eski PENDING sipariş takılmış sayılır
SAMPLE="${SAMPLE:-5}"                           # bozuk kural başına gösterilen satır

here="$(cd "$(dirname "$0")" && pwd)"
work="$(mktemp -d)"
trap 'rm -rf "$work"' EXIT
failed=0

# query <db> <sql dosyası>: SQL stdin'den gider, Git Bash'te yol dönüşümü olmaz.
query() {
    docker exec -i "$PG_CONTAINER" psql -U postgres -d "$1" -q -At -F ' ' -v ON_ERROR_STOP=1 \
        -v deadline_grace="$DEADLINE_GRACE" -v pending_max_age="$PENDING_MAX_AGE" < "$here/sql/$2"
}

# report <kural> <açıklama> <bozuk satırların dosyası>
report() {
    local count
    count="$(grep -c . "$3" || true)"
    if [ "$count" -eq 0 ]; then
        printf '%-4s %-62s OK\n' "$1" "$2"
        return
    fi
    failed=$((failed + 1))
    printf '%-4s %-62s FAIL %d\n' "$1" "$2" "$count"
    head -n "$SAMPLE" "$3" | sed 's/^/       /'
}

# ids <ad> <db> <sql dosyası>: "<durum> <id>" satırlarını <ad>.<durum> dosyalarına, sıralı böler.
ids() {
    query "$2" "$3" | awk -v prefix="$work/$1" '{ print $2 > (prefix "." $1) }'
}

# only <a> <b>: a'da olup b'de olmayan id'ler ve tersi.
only() {
    LC_ALL=C comm -23 "$work/$1" "$work/$2" | sed "s/\$/  only $1/"
    LC_ALL=C comm -13 "$work/$1" "$work/$2" | sed "s/\$/  only $2/"
}

# both <a> <b>: ikisinde birden olan id'ler.
both() {
    LC_ALL=C comm -12 "$work/$1" "$work/$2"
}

if ! docker inspect -f '{{.State.Running}}' "$PG_CONTAINER" 2>/dev/null | grep -q true; then
    echo "postgres container '$PG_CONTAINER' is not running (compose --profile core up?)" >&2
    exit 2
fi

echo "orderflow consistency check · $(date '+%Y-%m-%d %H:%M:%S')"

# Durulma: yolda saga kalmayana ya da süre dolana kadar bekle.
waited=0
left="$(query orchestrator_service in-flight-sagas.sql)"
while [ "$left" -gt 0 ] && [ "$waited" -lt "$SETTLE_TIMEOUT" ]; do
    sleep 5
    waited=$((waited + 5))
    left="$(query orchestrator_service in-flight-sagas.sql)"
done
if [ "$left" -gt 0 ]; then
    echo "settle: $left saga(s) still in flight after ${waited}s, checking anyway"
else
    echo "settle: no saga in flight (waited ${waited}s), grace ${SETTLE_GRACE}s"
    sleep "$SETTLE_GRACE"
fi
echo

# Servis içi kurallar
query product_service k1-product-reserved.sql > "$work/k1"
report K1 "product.reserved = sum of RESERVED reservation lines" "$work/k1"
query payment_service k2-wallet-held.sql > "$work/k2"
report K2 "wallet.held = sum of AUTHORIZED payments" "$work/k2"
query orchestrator_service k3-unfinished-sagas.sql > "$work/k3"
report K3 "no stuck saga, none past deadline + $DEADLINE_GRACE" "$work/k3"
query order_service k4-pending-orders.sql > "$work/k4"
report K4 "no PENDING order older than $PENDING_MAX_AGE" "$work/k4"

# Servisler arası kurallar: id'ler her DB'den ayrı okunur, burada karşılaştırılır.
for file in saga.COMPLETED saga.CANCELLED order.COMPLETED order.CANCELLED \
            payment.CAPTURED payment.AUTHORIZED reservation.COMMITTED reservation.RESERVED; do
    : > "$work/$file"
done
ids saga orchestrator_service ids-sagas.sql
ids order order_service ids-orders.sql
ids payment payment_service ids-payments.sql
ids reservation product_service ids-reservations.sql
for file in "$work"/*.*; do
    LC_ALL=C sort -u -o "$file" "$file"
done
LC_ALL=C sort -u "$work/saga.COMPLETED" "$work/saga.CANCELLED" > "$work/saga.FINISHED"

only saga.COMPLETED order.COMPLETED > "$work/s1a"
report S1a "COMPLETED saga <=> COMPLETED order" "$work/s1a"
only saga.COMPLETED payment.CAPTURED > "$work/s1b"
report S1b "COMPLETED saga <=> CAPTURED payment" "$work/s1b"
only saga.COMPLETED reservation.COMMITTED > "$work/s1c"
report S1c "COMPLETED saga <=> COMMITTED reservation" "$work/s1c"
only saga.CANCELLED order.CANCELLED > "$work/s2a"
report S2a "CANCELLED saga <=> CANCELLED order" "$work/s2a"
both saga.FINISHED payment.AUTHORIZED > "$work/s2b"
report S2b "finished saga has no AUTHORIZED payment left" "$work/s2b"
both saga.FINISHED reservation.RESERVED > "$work/s2c"
report S2c "finished saga has no RESERVED reservation left" "$work/s2c"

echo
counts="sagas: $(grep -c . "$work/saga.COMPLETED" || true) completed, $(grep -c . "$work/saga.CANCELLED" || true) cancelled"
echo "$counts"
if [ "$failed" -eq 0 ]; then
    echo "result: all rules OK"
    exit 0
fi
echo "result: $failed rule(s) failed"
exit 1
