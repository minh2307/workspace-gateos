#!/usr/bin/env bash
set -euo pipefail

ROOT="$(cd "$(dirname "${BASH_SOURCE[0]}")/../.." && pwd)"
cd "$ROOT"
set -a
# shellcheck disable=SC1091
source .env
set +a

BASE_URL="${BASE_URL:-http://localhost:8080/api/v1}"
EVIDENCE="$ROOT/target/e2e-evidence/authorization"
PASSWORD='E2e-Only-Password-2026!'
mkdir -p "$EVIDENCE"
rm -f "$EVIDENCE"/*.txt "$EVIDENCE/summary.tsv"
printf 'case\tmethod\turl\tactor\towner_or_park\texpected\tactual\tresult\tevidence\n' > "$EVIDENCE/summary.tsv"

dbq() {
  docker compose exec -T mysql mysql -uroot -p"$SPRING_DATASOURCE_PASSWORD" -N -B smartpark_db -e "$1" 2>/dev/null
}

login() {
  local username="$1" file body status token
  file="$EVIDENCE/login-${username}.txt"
  body="$(mktemp)"
  status="$(curl -sS -o "$body" -w '%{http_code}' -H 'Content-Type: application/json' \
    -d "{\"username\":\"$username\",\"password\":\"$PASSWORD\",\"deviceId\":\"e2e\"}" "$BASE_URL/auth/login")"
  token="$(jq -r '.data.accessToken // empty' "$body")"
  {
    printf 'POST %s/auth/login\nActor: %s\nAuthorization: none\nExpected: 200\nActual: %s\nResponse: ' "$BASE_URL" "$username" "$status"
    jq -c 'if .data then .data.accessToken="***REDACTED***" | .data.refreshToken="***REDACTED***" else . end' "$body"
  } > "$file"
  rm -f "$body"
  [[ "$status" == 200 && -n "$token" ]] || { printf 'Login failed: %s (%s)\n' "$username" "$status" >&2; exit 1; }
  printf '%s' "$token"
}

case_no=0
failures=0
run_case() {
  local name="$1" method="$2" path="$3" actor="$4" token="$5" scope="$6" expected="$7" data="${8:-}"
  local body status result file safe_name
  case_no=$((case_no + 1))
  safe_name="$(printf '%03d-%s' "$case_no" "$name" | tr ' /' '--')"
  file="$EVIDENCE/$safe_name.txt"
  body="$(mktemp)"
  local -a curl_args=(-sS -o "$body" -w '%{http_code}' -X "$method")
  [[ -n "$token" ]] && curl_args+=(-H "Authorization: Bearer $token")
  if [[ -n "$data" ]]; then curl_args+=(-H 'Content-Type: application/json' -d "$data"); fi
  status="$(curl "${curl_args[@]}" "$BASE_URL$path")"
  result=PASS
  if ! [[ "$status" =~ ^($expected)$ ]]; then result=FAIL; failures=$((failures + 1)); fi
  {
    printf '%s %s%s\nActor: %s\nResource owner/Park: %s\nAuthorization: Bearer ***REDACTED***\nExpected: %s\nActual: %s\nResult: %s\nResponse: ' \
      "$method" "$BASE_URL" "$path" "$actor" "$scope" "$expected" "$status" "$result"
    jq -c . "$body" 2>/dev/null || tr '\n' ' ' < "$body"
    printf '\n'
  } > "$file"
  printf '%s\t%s\t%s\t%s\t%s\t%s\t%s\t%s\t%s\n' "$name" "$method" "$path" "$actor" "$scope" "$expected" "$status" "$result" "$(basename "$file")" >> "$EVIDENCE/summary.tsv"
  rm -f "$body"
}

CUSTOMER_A="$(login e2e-customer-a)"
CUSTOMER_B="$(login e2e-customer-b)"
EMPLOYEE_A="$(login e2e-employee-a)"
EMPLOYEE_B="$(login e2e-employee-b)"
ADMIN="$(login e2e-admin)"

customer_a_id="$(dbq "SELECT id FROM customers WHERE full_name='E2E Customer A'")"
customer_b_id="$(dbq "SELECT id FROM customers WHERE full_name='E2E Customer B'")"
booking_a="$(dbq "SELECT id FROM bookings WHERE booking_code='E2E-BOOKING-A'")"
booking_b="$(dbq "SELECT id FROM bookings WHERE booking_code='E2E-BOOKING-B'")"
payment_a="$(dbq "SELECT p.id FROM payments p JOIN orders o ON o.id=p.order_id WHERE o.order_code='E2E-ORDER-A' ORDER BY p.id LIMIT 1")"
payment_b="$(dbq "SELECT p.id FROM payments p JOIN orders o ON o.id=p.order_id WHERE o.order_code='E2E-ORDER-B' ORDER BY p.id LIMIT 1")"
membership_a="$(dbq "SELECT id FROM memberships WHERE membership_code='E2E-MEMBER-A'")"
membership_b="$(dbq "SELECT id FROM memberships WHERE membership_code='E2E-MEMBER-B'")"
tier="$(dbq "SELECT id FROM membership_tiers WHERE code='E2E'")"
cart_a_item="$(dbq "SELECT ci.id FROM cart_items ci JOIN carts c ON c.id=ci.cart_id JOIN users u ON u.id=c.user_id WHERE u.username='e2e-customer-a'")"
cart_b_item="$(dbq "SELECT ci.id FROM cart_items ci JOIN carts c ON c.id=ci.cart_id JOIN users u ON u.id=c.user_id WHERE u.username='e2e-customer-b'")"
park_a="$(dbq "SELECT id FROM parks WHERE code='E2E-PARK-A'")"
zone_a="$(dbq "SELECT id FROM zones WHERE code='E2E-ZONE-A'")"
zone_b="$(dbq "SELECT id FROM zones WHERE code='E2E-ZONE-B'")"
ride_a="$(dbq "SELECT id FROM rides WHERE code='E2E-RIDE-A'")"
ride_b="$(dbq "SELECT id FROM rides WHERE code='E2E-RIDE-B'")"
incident_a="$(dbq "SELECT i.id FROM incidents i JOIN zones z ON z.id=i.zone_id WHERE z.code='E2E-ZONE-A'")"
incident_b="$(dbq "SELECT i.id FROM incidents i JOIN zones z ON z.id=i.zone_id WHERE z.code='E2E-ZONE-B'")"
maintenance_a="$(dbq "SELECT m.id FROM ride_maintenances m JOIN rides r ON r.id=m.ride_id WHERE r.code='E2E-RIDE-A'")"
maintenance_b="$(dbq "SELECT m.id FROM ride_maintenances m JOIN rides r ON r.id=m.ride_id WHERE r.code='E2E-RIDE-B'")"
feedback_a="$(dbq "SELECT id FROM feedbacks WHERE content='E2E Feedback A'")"
feedback_b="$(dbq "SELECT id FROM feedbacks WHERE content='E2E Feedback B'")"

run_case bad-token GET /customers/me bad-token invalid 'authentication' 401
run_case no-token-cart GET /cart anonymous '' 'Customer A cart' 401
run_case order-own GET /orders/code/E2E-ORDER-A customer-a "$CUSTOMER_A" 'Customer A' 200
run_case order-cross GET /orders/code/E2E-ORDER-B customer-a "$CUSTOMER_A" 'Customer B' 404
run_case ticket-own GET /tickets/code/E2E-TICKET-A customer-a "$CUSTOMER_A" 'Customer A / Park A' 200
run_case ticket-cross GET /tickets/code/E2E-TICKET-B customer-a "$CUSTOMER_A" 'Customer B / Park B' 404
run_case payment-own GET "/payments/$payment_a" customer-a "$CUSTOMER_A" 'Customer A' 200
run_case payment-cross GET "/payments/$payment_b" customer-a "$CUSTOMER_A" 'Customer B' 404
run_case payment-create-own POST /payments/create customer-a "$CUSTOMER_A" 'Order A' 200 '{"orderCode":"E2E-ORDER-A","paymentMethodCode":"PAYOS"}'
run_case payment-create-cross POST /payments/create customer-a "$CUSTOMER_A" 'Order B' 404 '{"orderCode":"E2E-ORDER-B","paymentMethodCode":"PAYOS"}'
run_case refund-cross POST "/payments/$payment_b/refunds?reason=E2E-cross" customer-a "$CUSTOMER_A" 'Customer B' 404
run_case refund-own POST "/payments/$payment_a/refunds?reason=E2E-own" customer-a "$CUSTOMER_A" 'Customer A' 200
refund_id="$(dbq "SELECT id FROM refunds WHERE payment_id=$payment_a ORDER BY id DESC LIMIT 1")"
run_case refund-customer-approve POST "/payments/refunds/$refund_id/approve" customer-a "$CUSTOMER_A" 'Customer A refund' 403
run_case refund-admin-approve POST "/payments/refunds/$refund_id/approve" admin "$ADMIN" 'Customer A refund' 200
run_case booking-own GET "/bookings/$booking_a" customer-a "$CUSTOMER_A" 'Customer A' 200
run_case booking-cross GET "/bookings/$booking_b" customer-a "$CUSTOMER_A" 'Customer B' 404
run_case booking-cross-cancel PUT /bookings/E2E-BOOKING-B/cancel customer-a "$CUSTOMER_A" 'Customer B' 404
run_case booking-admin GET "/bookings/$booking_b" admin "$ADMIN" 'Customer B' 200
run_case booking-list-customer GET /bookings customer-a "$CUSTOMER_A" 'global admin list' 403
run_case booking-confirm-customer POST /bookings/E2E-BOOKING-A/confirm customer-a "$CUSTOMER_A" 'admin mutation' 403
run_case membership-own GET "/memberships/$membership_a" customer-a "$CUSTOMER_A" 'Customer A' 200
run_case membership-cross GET "/memberships/$membership_b" customer-a "$CUSTOMER_A" 'Customer B' 404
run_case membership-history-cross GET "/memberships/$membership_b/history" customer-a "$CUSTOMER_A" 'Customer B' 404
run_case membership-tier-customer PATCH "/memberships/$membership_a/tier?tierId=$tier" customer-a "$CUSTOMER_A" 'admin mutation' 403
run_case membership-tier-admin PATCH "/memberships/$membership_a/tier?tierId=$tier" admin "$ADMIN" 'Customer A' 200
run_case cart-own-update PUT "/cart/items/$cart_a_item" customer-a "$CUSTOMER_A" 'Customer A' 200 '{"quantity":2}'
run_case cart-cross-update PUT "/cart/items/$cart_b_item" customer-a "$CUSTOMER_A" 'Customer B' 404 '{"quantity":2}'
run_case cart-cross-delete DELETE "/cart/items/$cart_b_item" customer-a "$CUSTOMER_A" 'Customer B' 404
run_case cart-employee GET /cart employee-a "$EMPLOYEE_A" 'Customer cart' 403
run_case cart-admin GET /cart admin "$ADMIN" 'Customer cart' 403
run_case feedback-spoof POST /feedbacks customer-a "$CUSTOMER_A" 'body customerId ignored; Customer A' 200 '{"customerId":'"$customer_b_id"',"category":"OTHER","content":"E2E Spoof Probe","rating":5}'
spoof_owner="$(dbq "SELECT customer_id FROM feedbacks WHERE content='E2E Spoof Probe'")"
[[ "$spoof_owner" == "$customer_a_id" ]] || { printf 'Feedback spoof owner mismatch\n' >&2; failures=$((failures + 1)); }
run_case feedback-cross-update PUT "/feedbacks/$feedback_b" customer-a "$CUSTOMER_A" 'Customer B' 404 '{"category":"OTHER","content":"cross","rating":1}'
run_case feedback-cross-delete DELETE "/feedbacks/$feedback_b" customer-a "$CUSTOMER_A" 'Customer B' 404
run_case feedback-admin-list-customer GET /feedbacks customer-a "$CUSTOMER_A" 'admin list' 403
run_case feedback-admin-resolve PATCH "/feedbacks/$feedback_a/status?status=RESOLVED" admin "$ADMIN" 'Customer A' 200
run_case profile-me GET /customers/me customer-a "$CUSTOMER_A" 'Customer A' 200
run_case profile-update-me PUT /customers/me customer-a "$CUSTOMER_A" 'Customer A' 200 '{"fullName":"E2E Customer A Updated","phone":"0900010001"}'
run_case profile-cross GET "/customers/$customer_b_id" customer-a "$CUSTOMER_A" 'Customer B' 403
run_case profile-admin GET "/customers/$customer_b_id" admin "$ADMIN" 'Customer B' 200
run_case profile-employee GET "/customers/$customer_b_id" employee-a "$EMPLOYEE_A" 'admin endpoint' 403

run_case employee-ticket-own GET /tickets/code/E2E-TICKET-A employee-a "$EMPLOYEE_A" 'Park A' 200
run_case employee-ticket-cross GET /tickets/code/E2E-TICKET-B employee-a "$EMPLOYEE_A" 'Park B' 404
run_case employee-checkin-cross POST /tickets/check-in/E2E-TICKET-B employee-a "$EMPLOYEE_A" 'Park B' '403|404'
run_case employee-b-checkin POST /tickets/check-in/E2E-TICKET-B employee-b "$EMPLOYEE_B" 'Park B' 200
run_case employee-ride-own GET "/rides/$ride_a" employee-a "$EMPLOYEE_A" 'Park A' 200
run_case employee-ride-cross GET "/rides/$ride_b" employee-a "$EMPLOYEE_A" 'Park B' 404
run_case employee-incident-own GET "/incidents/$incident_a" employee-a "$EMPLOYEE_A" 'Park A' 200
run_case employee-incident-cross GET "/incidents/$incident_b" employee-a "$EMPLOYEE_A" 'Park B' 404
run_case employee-maintenance-own GET "/maintenance/$maintenance_a" employee-a "$EMPLOYEE_A" 'Park A' 200
run_case employee-maintenance-cross GET "/maintenance/$maintenance_b" employee-a "$EMPLOYEE_A" 'Park B' 404
run_case employee-maintenance-create-own POST /maintenance employee-a "$EMPLOYEE_A" 'Park A' 200 '{"rideId":'"$ride_a"',"startTime":"2030-01-01T09:00:00","endTime":"2030-01-01T10:00:00","reason":"E2E own"}'
run_case employee-maintenance-create-cross POST /maintenance employee-a "$EMPLOYEE_A" 'Park B' '403|404' '{"rideId":'"$ride_b"',"startTime":"2030-01-01T09:00:00","endTime":"2030-01-01T10:00:00","reason":"E2E cross"}'
run_case employee-maintenance-update-cross PATCH "/maintenance/$maintenance_b" employee-a "$EMPLOYEE_A" 'Park B' 404 '{"status":"IN_PROGRESS","reason":"cross"}'
run_case customer-maintenance GET /maintenance customer-a "$CUSTOMER_A" 'employee/admin API' 403
run_case employee-zone-list GET /employee/zones employee-a "$EMPLOYEE_A" 'only Park A' 200
run_case employee-zone-cross GET "/employee/zones/$zone_b" employee-a "$EMPLOYEE_A" 'Park B' 404
run_case customer-public-zone GET "/parks/$park_a/zones" customer-a "$CUSTOMER_A" 'Park A public data' 200
run_case customer-zone-create POST "/parks/$park_a/zones" customer-a "$CUSTOMER_A" 'admin mutation' 403 '{"code":"DENIED","name":"Denied","maxCapacity":10,"status":"ACTIVE"}'
run_case admin-zone-create POST "/parks/$park_a/zones" admin "$ADMIN" 'Park A' 200 '{"code":"E2E-ZONE-ADMIN","name":"Admin Zone","maxCapacity":10,"status":"ACTIVE"}'

run_case admin-order-a GET /orders/code/E2E-ORDER-A admin "$ADMIN" 'Customer A' 200
run_case admin-order-b GET /orders/code/E2E-ORDER-B admin "$ADMIN" 'Customer B' 200
run_case admin-ticket-a GET /tickets/code/E2E-TICKET-A admin "$ADMIN" 'Park A' 200
run_case admin-ticket-b GET /tickets/code/E2E-TICKET-B admin "$ADMIN" 'Park B' 200
run_case admin-maintenance-a GET "/maintenance/$maintenance_a" admin "$ADMIN" 'Park A' 200
run_case admin-maintenance-b GET "/maintenance/$maintenance_b" admin "$ADMIN" 'Park B' 200
run_case customer-admin-list GET /customers customer-a "$CUSTOMER_A" 'admin API' 403
run_case employee-admin-list GET /customers employee-a "$EMPLOYEE_A" 'admin API' 403

printf 'Total: %d\nFailures: %d\n' "$case_no" "$failures" | tee "$EVIDENCE/result.txt"
[[ "$failures" -eq 0 ]]
