#!/usr/bin/env bash
# Phase 12 — end-to-end smoke test.
# Usage: BASE_URL=http://localhost:8081 ./scripts/smoke-test.sh
# Works against either:
#   - local dev (Spring Boot at :8080):  BASE_URL=http://localhost:8080
#   - docker-compose (nginx at :8081):   BASE_URL=http://localhost:8081

set -euo pipefail
BASE_URL="${BASE_URL:-http://localhost:8081}"

pass=0; fail=0

log()  { echo -e "\n\033[1;36m▸ $*\033[0m"; }
ok()   { echo -e "  \033[32m✔\033[0m $1"; pass=$((pass+1)); }
bad()  { echo -e "  \033[31m✘\033[0m $1"; fail=$((fail+1)); }

require() {
  local expected=$1 got=$2 label=$3
  if [ "$got" = "$expected" ]; then ok "$label ($expected)"; else bad "$label (want $expected, got $got)"; fi
}

http() {
  # http METHOD path [token] [body]
  local method=$1 path=$2 token=${3:-} body=${4:-}
  local args=(-s -o /dev/null -w '%{http_code}' -X "$method" "$BASE_URL$path")
  [ -n "$token" ] && args+=(-H "Authorization: Bearer $token")
  [ -n "$body" ]  && args+=(-H 'Content-Type: application/json' -d "$body")
  curl "${args[@]}"
}

json() {
  # json METHOD path token body -> prints raw response body
  local method=$1 path=$2 token=${3:-} body=${4:-}
  local args=(-s -X "$method" "$BASE_URL$path")
  [ -n "$token" ] && args+=(-H "Authorization: Bearer $token")
  [ -n "$body" ]  && args+=(-H 'Content-Type: application/json' -d "$body")
  curl "${args[@]}"
}

login() {
  # login email password -> prints token
  local email=$1 pw=$2
  json POST /api/v1/auth/login "" "{\"email\":\"$email\",\"password\":\"$pw\"}" \
    | python -c "import sys,json;print(json.load(sys.stdin)['token'])"
}

register_customer() {
  # register_customer id name email -> creates customer row so openAccount succeeds
  local id=$1 name=$2 email=$3
  curl -s -o /dev/null -X POST "$BASE_URL/api/v1/auth/register" \
    -H 'Content-Type: application/json' \
    -d "{\"id\":\"$id\",\"name\":\"$name\",\"email\":\"$email\",\"password\":\"password123\"}"
}

# ═══════════════════════════════════════════════════════════════════════

log "1. Health"
require 200 "$(http GET /api/health)" "/api/health public"

log "2. Auth required"
require 401 "$(http GET /api/v1/accounts)"            "no auth -> 401"
require 401 "$(http GET /api/v1/accounts not-a-jwt)"  "bad token -> 401"

log "3. Seed users login"
ADMIN=$(login  admin@bank.local  admin123)
TELLER=$(login teller@bank.local teller123)
CUST=$(login   alice@mail.com    alice123)
[ -n "$ADMIN" ]  && ok "admin login"    || bad "admin login"
[ -n "$TELLER" ] && ok "teller login"   || bad "teller login"
[ -n "$CUST" ]   && ok "customer login" || bad "customer login"

log "4. RBAC matrix"
require 200 "$(http GET /api/v1/accounts $CUST)"                                        "customer read accounts"
require 403 "$(http POST /api/v1/transactions/deposit $CUST '{"accountNumber":"x","amount":1}')" "customer deposit denied"
require 403 "$(http DELETE /api/v1/accounts/x $CUST)"                                   "customer delete denied"
require 403 "$(http GET /api/v1/reports/totals-by-type $CUST)"                          "customer reports denied"
require 403 "$(http DELETE /api/v1/accounts/x $TELLER)"                                 "teller delete denied"
require 200 "$(http GET /api/v1/reports/totals-by-type $TELLER)"                        "teller reports allowed"

log "5. Full account lifecycle"
CID="SMOKE-$(date +%s)"
register_customer "$CID" "Smoke Test" "${CID}@test.local"
ACC=$(json POST /api/v1/accounts "$TELLER" \
  "{\"customer\":{\"id\":\"$CID\",\"name\":\"Smoke Test\",\"email\":\"$CID@test.local\"},\"accountType\":\"SAVINGS\",\"initialDeposit\":5000}" \
  | python -c "import sys,json;print(json.load(sys.stdin)['accountNumber'])")
[ -n "$ACC" ] && ok "created $ACC" || bad "create account"

require 200 "$(http GET "/api/v1/accounts/$ACC" $ADMIN)"                                "read created account"
require 200 "$(http POST /api/v1/transactions/deposit $TELLER "{\"accountNumber\":\"$ACC\",\"amount\":500}")" "deposit 500"
require 422 "$(http POST /api/v1/transactions/withdraw $TELLER "{\"accountNumber\":\"$ACC\",\"amount\":5000}")" "withdraw below min -> 422"
require 400 "$(http POST /api/v1/transactions/deposit $TELLER "{\"accountNumber\":\"$ACC\",\"amount\":-1}")" "negative amount -> 400"
require 400 "$(http DELETE "/api/v1/accounts/$ACC" $ADMIN)"                             "delete non-zero -> 400"

log "6. Transfer idempotency"
CID2="${CID}-B"
register_customer "$CID2" "Smoke B" "${CID2}@test.local"
ACC2=$(json POST /api/v1/accounts "$TELLER" \
  "{\"customer\":{\"id\":\"$CID2\",\"name\":\"Smoke B\",\"email\":\"$CID2@test.local\"},\"accountType\":\"SAVINGS\",\"initialDeposit\":3000}" \
  | python -c "import sys,json;print(json.load(sys.stdin)['accountNumber'])")
KEY="smoke-idem-$(date +%s)"
BODY="{\"fromAccount\":\"$ACC\",\"toAccount\":\"$ACC2\",\"amount\":200}"
STATUS1=$(curl -s -o /dev/null -w '%{http_code}' -X POST "$BASE_URL/api/v1/transactions/transfer" \
  -H "Authorization: Bearer $CUST" -H "Idempotency-Key: $KEY" \
  -H 'Content-Type: application/json' -d "$BODY")
require 200 "$STATUS1" "first transfer"
# Retry with same key
STATUS2=$(curl -s -o /dev/null -w '%{http_code}' -X POST "$BASE_URL/api/v1/transactions/transfer" \
  -H "Authorization: Bearer $CUST" -H "Idempotency-Key: $KEY" \
  -H 'Content-Type: application/json' -d "$BODY")
require 200 "$STATUS2" "retry with same key"
# Only one debit
BAL=$(json GET "/api/v1/accounts/$ACC" "$ADMIN" | python -c "import sys,json;print(json.load(sys.stdin)['balance'])")
if python -c "import sys; sys.exit(0 if abs($BAL - 5300.0) < 0.01 else 1)"; then
  ok "balance after idempotent retry = 5300.0"
else
  bad "balance = $BAL (expected 5300.0)"
fi

log "7. Frontend"
require 200 "$(http GET /index.html)"         "SPA index.html served"
require 200 "$(http GET /styles/tokens.css)"  "tokens.css served"
require 200 "$(http GET /api/bankApi.js)"     "bankApi.js served"

# ═══════════════════════════════════════════════════════════════════════
echo
echo "════════════════════════════════════════════"
printf "  PASS: %d    FAIL: %d\n" "$pass" "$fail"
echo "════════════════════════════════════════════"
[ "$fail" -eq 0 ] || exit 1
