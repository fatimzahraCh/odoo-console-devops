#!/usr/bin/env bash
# Ouvre une session sur la machine, ou y execute une commande :
#   bash scripts/cloud-ssh.sh
#   bash scripts/cloud-ssh.sh sudo k3s kubectl get nodes
source "$(dirname "${BASH_SOURCE[0]}")/cloud-env.sh"

terraform_init >/dev/null
ecrire_acces
read -ra options <<<"$OPTIONS_SSH"
# Terminal interactif si possible, pour les questions posees par une commande
if [[ -t 0 && -t 1 ]]; then options+=(-t); fi
exec ssh -i "$TRAVAIL/cle_ssh" "${options[@]}" "$UTILISATEUR@$IP" "$@"
