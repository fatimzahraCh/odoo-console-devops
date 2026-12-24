#!/usr/bin/env bash
# Appele par GitHub Actions, apres connexion a Azure :
#   ci-deployer.sh <dev|recette|prod> <version> <commit>
#   ci-deployer.sh <dev|recette|prod> --retour
set -euo pipefail

ENVIRONNEMENT="$1"
shift
[[ "$ENVIRONNEMENT" =~ ^(dev|recette|prod)$ ]] || { echo "Environnement inconnu" >&2; exit 1; }
for argument in "$@"; do
  [[ "$argument" =~ ^[A-Za-z0-9._-]+$ ]] || { echo "Argument invalide" >&2; exit 1; }
done

MACHINE=(-g "${GROUPE_AZURE:-rg-odoo-console}" -n "${MACHINE_AZURE:-vm-odoo-console}")

echo "Demarrage de la machine si elle est arretee"
az vm start "${MACHINE[@]}" -o none

commande="for i in \$(seq 1 60); do k3s kubectl get --raw=/readyz >/dev/null 2>&1 && break; sleep 5; done; /usr/local/sbin/deployer $ENVIRONNEMENT $* 2>&1"
echo "Execution sur le cluster : deployer $ENVIRONNEMENT $*"
resultat="$(az vm run-command invoke "${MACHINE[@]}" --command-id RunShellScript \
  --scripts "$commande" --query 'value[0].message' -o tsv)"
printf '%s\n' "$resultat"

# Azure ne transmet pas le code de sortie : on cherche le message de fin
grep -q '^DEPLOIEMENT_REUSSI$' <<<"$resultat" || { echo "::error::Le deploiement a echoue"; exit 1; }

adresse="$(grep -oE 'https://[a-z0-9.-]+' <<<"$resultat" | tail -1 || true)"
[[ -z "${GITHUB_OUTPUT:-}" ]] || echo "adresse=$adresse" >>"$GITHUB_OUTPUT"
[[ -z "${GITHUB_STEP_SUMMARY:-}" ]] || echo "**$ENVIRONNEMENT** : \`$*\` en ligne sur $adresse" >>"$GITHUB_STEP_SUMMARY"
