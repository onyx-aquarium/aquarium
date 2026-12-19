#!/usr/bin/env bash
# Login lockout: can a stranger keep the owner out without knowing the password?
# Needs `docker compose up -d db server web`. Test account only: owner / Owner-pass-2026.
set -u
URL=https://127.0.0.1:8443
HASH='{bcrypt}$2a$10$QyQyfGImrqmiWu4Wj7NtcupHBpRbN.1fU6rtL17AMo8hTn7kDvyo.'
docker compose exec -T db psql -U aquarium -d aquarium -qc \
  "insert into accounts values ('owner','$HASH',true) on conflict (username) do update set password_hash=excluded.password_hash" >/dev/null
JARS=$(mktemp -d)
# One login attempt from its own browser session; prints the HTTP status.
try() { local jar=$JARS/$RANDOM$RANDOM
  local csrf=$(curl -sk -c "$jar" "$URL/api/session" | sed -E 's/.*"csrf":"([^"]+)".*/\1/')
  curl -sk -b "$jar" -H "X-CSRF-TOKEN: $csrf" -o /dev/null -w '%{http_code}' \
    --data-urlencode "username=$1" --data-urlencode "password=$2" "$URL/api/login"; }
# The limiter counts in fixed one-minute windows: start each scenario right after a reset.
fresh() { echo "… жду новое окно лимитера"; sleep 61; }
stamp() { date -u +%H:%M:%S; }

echo "== 0. Владелец входит с верным паролем"
fresh; echo "$(stamp) owner/верный → $(try owner Owner-pass-2026)"

echo "== 1. Чужой вводит 8 мусорных паролей к имени owner"
fresh
for i in $(seq 1 8); do echo -n "$(try owner wrong-$i) "; done; echo
echo "$(stamp) owner/верный → $(try owner Owner-pass-2026)"
sleep 20; echo "$(stamp) через 20 с owner/верный → $(try owner Owner-pass-2026)"

echo "== 2. Чужой шлёт 60 попыток с выдуманными именами"
fresh
codes=$(for i in $(seq 1 60); do try "nobody$i" x; echo; done | sort | uniq -c | tr '\n' ' ')
echo "ответы на 60 попыток: $codes"
echo "$(stamp) owner/верный → $(try owner Owner-pass-2026)"
rm -rf "$JARS"
