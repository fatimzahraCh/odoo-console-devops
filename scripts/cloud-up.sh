#!/usr/bin/env bash
# Cree ou met a jour tout l'environnement : bash scripts/cloud-up.sh
source "$(dirname "${BASH_SOURCE[0]}")/cloud-env.sh"

etape "1/5 Preparation de l'abonnement"
for fournisseur in Microsoft.Compute Microsoft.Network Microsoft.Storage Microsoft.DevTestLab Microsoft.ManagedIdentity; do
  az provider register --namespace "$fournisseur" --wait
done
quota="$(az vm list-usage -l "$REGION" --query "[?name.value=='standardBasv2Family'].limit" -o tsv)"
if [[ "$quota" =~ ^[0-9]+$ ]] && ((quota < 4)); then
  erreur "quota Basv2 insuffisant dans $REGION ($quota coeurs, il en faut 4)"
fi

etape "2/5 Stockage de l'etat Terraform"
az group create -n "$GROUPE_ETAT" -l "$REGION" -o none
if ! az storage account show -g "$GROUPE_ETAT" -n "$COMPTE_ETAT" -o none 2>/dev/null; then
  az storage account create -g "$GROUPE_ETAT" -n "$COMPTE_ETAT" -l "$REGION" \
    --sku Standard_LRS --kind StorageV2 --min-tls-version TLS1_2 \
    --https-only true --allow-blob-public-access false -o none
fi
az storage account blob-service-properties update -g "$GROUPE_ETAT" -n "$COMPTE_ETAT" \
  --enable-versioning true -o none
cle_stockage="$(az storage account keys list -g "$GROUPE_ETAT" -n "$COMPTE_ETAT" --query '[0].value' -o tsv)"
AZURE_STORAGE_KEY="$cle_stockage" az storage container create -n tfstate \
  --account-name "$COMPTE_ETAT" -o none

etape "3/5 Infrastructure (Terraform)"
terraform_init
terraform -chdir="$TF_DIR" apply -input=false -auto-approve
ecrire_acces

etape "4/5 Demarrage de la machine"
az vm start -g "$(terraform -chdir="$TF_DIR" output -raw groupe_ressources)" \
  -n "$(terraform -chdir="$TF_DIR" output -raw nom_machine)" -o none

etape "5/5 Configuration (Ansible)"
cd "$ANSIBLE_DIR"
ansible-galaxy collection install -r requirements.yml
ANSIBLE_CONFIG="$ANSIBLE_DIR/ansible.cfg" ansible-playbook -i "$TRAVAIL/inventaire.ini" site.yml

etape "Termine"
echo "Adresse du cluster : $IP"
echo "Se connecter       : bash scripts/cloud-ssh.sh"
echo "Adresses et comptes : bash scripts/cloud-ssh.sh sudo deployer prod --acces"
echo "Tableaux de bord   : bash scripts/cloud-ssh.sh sudo monitoring acces"
echo "Economiser         : bash scripts/cloud-stop.sh"

etape "Variables a recopier dans GitHub (Settings > Secrets and variables > Actions > Variables)"
echo "AZURE_CLIENT_ID       $(terraform -chdir="$TF_DIR" output -raw azure_client_id)"
echo "AZURE_TENANT_ID       $(terraform -chdir="$TF_DIR" output -raw azure_tenant_id)"
echo "AZURE_SUBSCRIPTION_ID $(terraform -chdir="$TF_DIR" output -raw azure_subscription_id)"
