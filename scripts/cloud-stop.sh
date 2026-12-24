#!/usr/bin/env bash
# Arrete la machine sans rien effacer. Pour la relancer : bash scripts/cloud-up.sh
source "$(dirname "${BASH_SOURCE[0]}")/cloud-env.sh"

terraform_init >/dev/null
az vm deallocate -g "$(terraform -chdir="$TF_DIR" output -raw groupe_ressources)" \
  -n "$(terraform -chdir="$TF_DIR" output -raw nom_machine)" -o none
echo "Machine arretee : seuls les disques et l'adresse IP restent factures."
