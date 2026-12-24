#!/bin/bash
# Gere la supervision. A lancer en root sur le cluster.
#   monitoring installer   installe ou met a jour
#   monitoring email       enregistre le compte Gmail qui envoie les alertes
#   monitoring acces       affiche l'adresse et le compte de Grafana
#   monitoring alertes     liste les alertes en cours
#   monitoring tester      provoque 3 pannes en recette et dev, puis repare
set -euo pipefail

export KUBECONFIG=/etc/rancher/k3s/k3s.yaml
export PATH="$PATH:/usr/local/bin"
source /etc/odoo-console/config

k() { kubectl -n monitoring "$@"; }
erreur() {
  echo "ERREUR : $1" >&2
  exit 1
}

interroger() { k exec prometheus-0 -c prometheus -- promtool query instant http://localhost:9090 "$1"; }

installer() {
  kubectl create namespace monitoring --dry-run=client -o yaml | kubectl apply -f -
  # node-exporter lit les compteurs de la machine : il lui faut ce niveau
  kubectl label namespace monitoring --overwrite pod-security.kubernetes.io/enforce=privileged >/dev/null

  if ! k get secret grafana-admin >/dev/null 2>&1; then
    k create secret generic grafana-admin --from-file=mot-de-passe=<(openssl rand -hex 10 | tr -d '\n')
  fi
  if ! k get secret alertes-email >/dev/null 2>&1; then
    k create secret generic alertes-email --from-literal=expediteur=a-configurer@example.com \
      --from-literal=destinataire=a-configurer@example.com --from-literal=mot-de-passe=a-configurer
  fi

  kubectl kustomize /opt/odoo-console/deploy/monitoring | sed "s/__DOMAINE__/$DOMAINE/g" | kubectl apply -f -
  for charge in statefulset/prometheus statefulset/loki deployment/alertmanager deployment/grafana \
    deployment/alloy deployment/kube-state-metrics deployment/blackbox daemonset/node-exporter; do
    k rollout status "$charge" --timeout=600s
  done
  echo "MONITORING_PRET"
}

configurer_email() {
  local expediteur destinataire passe
  local motif='^[A-Za-z0-9._%+-]+@[A-Za-z0-9.-]+\.[A-Za-z]{2,}$'
  read -r -p "Adresse Gmail qui envoie les alertes : " expediteur
  [[ "$expediteur" =~ $motif ]] || erreur "adresse invalide"
  read -r -p "Adresse qui les recoit (Entree = la meme) : " destinataire
  destinataire="${destinataire:-$expediteur}"
  [[ "$destinataire" =~ $motif ]] || erreur "adresse invalide"
  read -r -s -p "Mot de passe d'application Google, 16 lettres (rien ne s'affiche) : " passe
  echo
  passe="${passe//[[:space:]]/}"
  [[ "$passe" =~ ^[A-Za-z]{16}$ ]] || erreur "il faut les 16 lettres du mot de passe d'application, pas votre mot de passe habituel"

  # Le mot de passe passe par un tube : il n'apparait ni dans les processus ni sur le disque
  k create secret generic alertes-email --dry-run=client -o yaml \
    --from-literal=expediteur="$expediteur" --from-literal=destinataire="$destinataire" \
    --from-file=mot-de-passe=<(printf '%s' "$passe") | k apply -f - 2>/dev/null
  k rollout restart deployment/alertmanager
  k rollout status deployment/alertmanager --timeout=120s

  echo "Envoi d'un message de test"
  k exec deployment/alertmanager -c alertmanager -- amtool alert add alertname=MessageDeTest env=cluster gravite=information \
    --annotation=titre="Message de test" --annotation=description="Les alertes par e-mail fonctionnent." \
    --alertmanager.url=http://localhost:9093
  sleep 40
  if k logs deployment/alertmanager -c alertmanager --since=60s | grep -iE 'notify.*(fail|error)|err=.*(auth|smtp)' | tail -2 | grep .; then
    erreur "l'envoi a echoue : verifiez l'adresse et le mot de passe d'application"
  fi
  echo "E-mail envoye a $destinataire (regardez aussi les indesirables)"
}

attendre_alerte() {
  local alerte="$1" env="$2" debut=$SECONDS
  while ((SECONDS - debut < 420)); do
    if interroger "ALERTS{alertname=\"$alerte\", env=\"$env\", alertstate=\"firing\"}" | grep -q "$alerte"; then
      echo "ALERTE $alerte ($env) declenchee en $((SECONDS - debut)) secondes"
      # Laisse le temps a l'e-mail de partir
      sleep 45
      return 0
    fi
    sleep 5
  done
  echo "ECHEC : $alerte ($env) ne s'est pas declenchee"
  return 1
}

reparer() {
  kubectl -n recette scale deployment/app deployment/odoo --replicas=1 >/dev/null
  kubectl -n dev delete pod panne-de-test --ignore-not-found --wait=false >/dev/null
}

tester() {
  local resultat=0
  trap reparer EXIT
  trap 'exit 1' HUP INT TERM

  echo "== 1/3 Arret de l'application en recette"
  kubectl -n recette scale deployment/app --replicas=0
  attendre_alerte ApplicationArretee recette || resultat=1
  kubectl -n recette scale deployment/app --replicas=1

  echo "== 2/3 Arret d'Odoo en recette"
  kubectl -n recette scale deployment/odoo --replicas=0
  attendre_alerte OdooArrete recette || resultat=1
  kubectl -n recette scale deployment/odoo --replicas=1

  echo "== 3/3 Conteneur defectueux en dev"
  kubectl -n dev delete pod panne-de-test --ignore-not-found
  kubectl -n dev run panne-de-test --image=busybox:1.37 --restart=Always -- sh -c 'exit 1'
  attendre_alerte RedemarragesEnBoucle dev || resultat=1

  echo "== Reparation"
  reparer
  kubectl -n recette rollout status deployment/odoo --timeout=600s
  kubectl -n recette rollout status deployment/app --timeout=600s
  ((resultat == 0)) && echo "TROIS_ALERTES_TESTEES"
  return "$resultat"
}

case "${1:-}" in
  installer) installer ;;
  email) configurer_email ;;
  tester) tester ;;
  alertes) interroger 'ALERTS{alertstate="firing"}' ;;
  acces)
    echo "Grafana : https://grafana.$DOMAINE"
    echo "  compte : admin / $(k get secret grafana-admin -o 'jsonpath={.data.mot-de-passe}' | base64 -d)"
    ;;
  *) erreur "commande attendue : installer, email, acces, alertes ou tester" ;;
esac
