#!/usr/bin/env bash
# Detruit tout l'environnement, donnees comprises : bash scripts/cloud-down.sh
# Sans question (demonstration destruction puis recreation) : ajouter --oui
source "$(dirname "${BASH_SOURCE[0]}")/cloud-env.sh"

if [[ "${1:-}" != "--oui" ]]; then
  read -r -p "Tout sera efface, bases de donnees comprises. Tapez DETRUIRE pour confirmer : " reponse
  [[ "$reponse" == "DETRUIRE" ]] || erreur "annule"
fi

terraform_init
terraform -chdir="$TF_DIR" destroy -input=false -auto-approve
rm -rf "$TRAVAIL"
echo "Environnement detruit. L'etat Terraform (quelques Ko) est conserve dans $GROUPE_ETAT."
