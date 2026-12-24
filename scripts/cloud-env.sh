#!/usr/bin/env bash
# Fonctions communes. Ce fichier est charge par les autres scripts.
set -euo pipefail

RACINE="$(cd "$(dirname "${BASH_SOURCE[0]}")/.." && pwd)"
TRAVAIL="$RACINE/.cloud"
TF_DIR="$RACINE/infra/terraform"
export ANSIBLE_DIR="$RACINE/infra/ansible"
REGION="${REGION:-francecentral}"
GROUPE_ETAT="rg-odoo-console-tfstate"

etape() { printf '\n\033[1;36m== %s\033[0m\n' "$1"; }
erreur() {
  printf '\033[1;31mErreur : %s\033[0m\n' "$1" >&2
  exit 1
}

for outil in az terraform ansible-playbook curl ssh python3; do
  command -v "$outil" >/dev/null || erreur "$outil est introuvable. Utilisez Azure Cloud Shell (Bash)."
done

ARM_SUBSCRIPTION_ID="$(az account show --query id -o tsv)" || erreur "connectez-vous avec : az login"
export ARM_SUBSCRIPTION_ID
COMPTE_ETAT="tfstate$(printf '%s' "$ARM_SUBSCRIPTION_ID" | sha256sum | cut -c1-14)"

TF_VAR_ip_admin="$(curl -4 -fsS --max-time 15 https://api.ipify.org)" || erreur "adresse IP publique introuvable"
export TF_VAR_ip_admin
export TF_VAR_region="$REGION"

# Identite permanente du depot GitHub (noms et numeros), pour le deploiement automatique
DEPOT_GITHUB="${DEPOT_GITHUB:-fatimzahraCh/odoo-console-devops}"
TF_VAR_sujet_depot_github="$(curl -fsS --max-time 20 "https://api.github.com/repos/$DEPOT_GITHUB" |
  python3 -c 'import json,sys; d=json.load(sys.stdin); print("repo:%s@%d/%s@%d" % (d["owner"]["login"], d["owner"]["id"], d["name"], d["id"]))')" ||
  erreur "le depot GitHub $DEPOT_GITHUB est introuvable, reessayez dans quelques minutes"
export TF_VAR_sujet_depot_github
export TF_IN_AUTOMATION=1

umask 077
mkdir -p "$TRAVAIL"

terraform_init() {
  ARM_ACCESS_KEY="$(az storage account keys list -g "$GROUPE_ETAT" -n "$COMPTE_ETAT" --query '[0].value' -o tsv)"
  export ARM_ACCESS_KEY
  terraform -chdir="$TF_DIR" init -input=false -reconfigure \
    -backend-config="storage_account_name=$COMPTE_ETAT" \
    -backend-config="container_name=tfstate" \
    -backend-config="key=odoo-console.tfstate"
}

ecrire_acces() {
  IP="$(terraform -chdir="$TF_DIR" output -raw ip_publique)"
  UTILISATEUR="$(terraform -chdir="$TF_DIR" output -raw utilisateur_ssh)"
  rm -f "$TRAVAIL/cle_ssh"
  terraform -chdir="$TF_DIR" output -raw cle_privee_ssh >"$TRAVAIL/cle_ssh"
  OPTIONS_SSH="-o UserKnownHostsFile=$TRAVAIL/known_hosts -o StrictHostKeyChecking=accept-new -o IdentitiesOnly=yes"
  cat >"$TRAVAIL/inventaire.ini" <<INVENTAIRE
[cluster]
odoo-console ansible_host=$IP ansible_user=$UTILISATEUR ansible_ssh_private_key_file=$TRAVAIL/cle_ssh ansible_ssh_common_args='$OPTIONS_SSH'
INVENTAIRE
}
