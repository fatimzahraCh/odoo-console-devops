#!/bin/bash
# Prepare la base Odoo. Peut etre relance sans risque.
set -euo pipefail

export PGPASSWORD="$PASSWORD"
until pg_isready -q -h "$HOST" -U "$USER" -d postgres; do
  echo "En attente de PostgreSQL..."
  sleep 3
done

module_installe() {
  [[ "$(psql -h "$HOST" -U "$USER" -d "$BASE_ODOO" -tAc \
    "select count(*) from ir_module_module where name in ('sale_management','crm','stock') and state='installed'" 2>/dev/null)" == "3" ]]
}

if module_installe; then
  echo "Modules deja installes."
else
  echo "Premiere installation : $MODULES (plusieurs minutes)"
  /entrypoint.sh odoo -d "$BASE_ODOO" -i "$MODULES" --with-demo --stop-after-init --no-http
  module_installe
fi

echo "Verification des acces"
/entrypoint.sh odoo shell -d "$BASE_ODOO" --no-http </scripts/provisionner.py
psql -h "$HOST" -U "$USER" -d "$BASE_ODOO" -tAc \
  "select 1 from res_users_apikeys where name='odoo-console'" | grep -q 1
echo "Odoo est pret."
