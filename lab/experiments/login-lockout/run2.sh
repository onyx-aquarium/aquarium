#!/usr/bin/env bash
# Repeat of run.sh after the fix (LoginLimit): the owner logs in from the host, the stranger from
# inside the web container, so nginx sees two different addresses, as with two real people.
# Test account only: owner / Owner-pass-2026.
set -u
HASH='{bcrypt}$2a$10$QyQyfGImrqmiWu4Wj7NtcupHBpRbN.1fU6rtL17AMo8hTn7kDvyo.'
docker compose exec -T db psql -U aquarium -d aquarium -qc \
  "insert into accounts values ('owner','$HASH',true) on conflict (username) do update set password_hash=excluded.password_hash" >/dev/null
docker compose restart server >/dev/null && sleep 1
until docker compose ps server | grep -q healthy; do sleep 1; done
# try <who> <name> <password> → "status" or "status/Retry-After"
try() { local who=$1; shift
  local script='j=$(mktemp); c=$(curl -sk -c $j $URL/api/session | sed -E "s/.*\"csrf\":\"([^\"]+)\".*/\1/");
    curl -sk -b $j -H "X-CSRF-TOKEN: $c" -o /dev/null -D - --data-urlencode "username=$1" --data-urlencode "password=$2" $URL/api/login |
    awk "/^HTTP/{s=\$2} tolower(\$1)==\"retry-after:\"{r=\"/\"\$2} END{printf s r}" | tr -d "\r"; rm -f $j'
  if [ "$who" = owner ]; then URL=https://127.0.0.1:8443 bash -c "$script" _ "$@"
  else docker compose exec -T -e URL=https://127.0.0.1:443 web sh -c "$script" _ "$@"; fi; }
stamp() { date -u +%H:%M:%S; }

echo "== 1. Чужой вводит 8 мусорных паролей к имени owner"
for i in $(seq 1 8); do echo -n "$(try stranger owner wrong-$i) "; done; echo
echo "$(stamp) owner/верный со своего адреса → $(try owner owner Owner-pass-2026)"

echo "== 2. Чужой шлёт 60 попыток с выдуманными именами"
codes=$(for i in $(seq 1 60); do try stranger "nobody$i" x; echo; done | sed 's#/.*##' | sort | uniq -c | tr '\n' ' ')
echo "ответы чужому: $codes"
echo "$(stamp) owner/верный со своего адреса → $(try owner owner Owner-pass-2026)"

echo "== 3. Чужой продолжает подбирать пароль owner, выжидая паузы"
docker compose restart server >/dev/null && sleep 1; until docker compose ps server | grep -q healthy; do sleep 1; done
for i in $(seq 1 9); do r=$(try stranger owner guess-$i); echo -n "$r "
  case $r in 429/*) w=${r#429/}; sleep "$w"; echo -n "(ждал ${w} с) ";; esac; done; echo
echo "$(stamp) owner/верный со своего адреса → $(try owner owner Owner-pass-2026)"
