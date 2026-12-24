#!/bin/bash
# Deploie l'application dans un environnement. A lancer en root sur le cluster.
#   deployer <dev|recette|prod> <version de l'image> [commit Git des manifestes]
#   deployer <env> --defaut <version>   garde la version en place, s'il y en a une
#   deployer <env> --retour             revient a la version precedente
#   deployer <env> --acces              affiche les adresses et les comptes
set -euo pipefail

export KUBECONFIG=/etc/rancher/k3s/k3s.yaml
export PATH="$PATH:/usr/local/bin"
source /etc/odoo-console/config

ENVIRONNEMENT="${1:-}"
ACTION="${2:-}"
MANIFESTES=/opt/odoo-console/deploy
SECRET=odoo-console-secrets

erreur() {
  echo "ERREUR : $1" >&2
  exit 1
}

[[ "$ENVIRONNEMENT" =~ ^(dev|recette|prod)$ ]] || erreur "environnement attendu : dev, recette ou prod"
[[ -n "$ACTION" ]] || erreur "version manquante"

# Un seul deploiement a la fois
exec 9>/run/lock/odoo-console.lock
flock -w 1800 9 || erreur "un autre deploiement est en cours"

k() { kubectl -n "$ENVIRONNEMENT" "$@"; }
hasard() { openssl rand -hex "$1"; }
lire_secret() { k get secret "$SECRET" -o "jsonpath={.data.$1}" | base64 -d; }
version_en_place() {
  k get deployment app -o 'jsonpath={.spec.template.spec.containers[0].image}' 2>/dev/null | sed 's/.*://'
}

attendre_app() {
  k rollout status deployment/app --timeout=600s || return 1
  if k get deployment planificateur >/dev/null 2>&1; then
    k rollout status deployment/planificateur --timeout=600s || return 1
  fi
}

tester_app() {
  local hote="$ENVIRONNEMENT.$DOMAINE"
  for _ in $(seq 1 30); do
    if curl -ksf -o /dev/null --max-time 5 --resolve "$hote:443:127.0.0.1" "https://$hote/"; then
      echo "L'application repond : https://$hote"
      return 0
    fi
    sleep 5
  done
  return 1
}

revenir() {
  k rollout undo deployment/app
  if k get deployment planificateur >/dev/null 2>&1; then
    k rollout undo deployment/planificateur || true
  fi
  attendre_app && tester_app
}

case "$ACTION" in
  --acces)
    echo "Application : https://$ENVIRONNEMENT.$DOMAINE"
    echo "  compte    : admin@example.com / $(lire_secret app-admin)"
    echo "Odoo        : https://odoo-$ENVIRONNEMENT.$DOMAINE"
    echo "  compte    : admin / $(lire_secret odoo-admin)"
    exit 0
    ;;
  --retour)
    debut=$SECONDS
    echo "Version actuelle : $(version_en_place)"
    revenir || erreur "le retour arriere a echoue"
    echo "Version retablie : $(version_en_place) en $((SECONDS - debut)) secondes"
    echo "DEPLOIEMENT_REUSSI"
    exit 0
    ;;
  --defaut)
    VERSION="$(version_en_place || true)"
    VERSION="${VERSION:-${3:?version par defaut manquante}}"
    COMMIT=""
    ;;
  *)
    VERSION="$ACTION"
    COMMIT="${3:-}"
    ;;
esac

[[ "$VERSION" =~ ^[A-Za-z0-9_][A-Za-z0-9._-]{0,127}$ ]] || erreur "version invalide"

if [[ -n "$COMMIT" ]]; then
  [[ "$COMMIT" =~ ^[0-9a-f]{40}$ ]] || erreur "commit invalide"
  SOURCES="$(mktemp -d)"
  trap 'rm -rf "$SOURCES"' EXIT
  git -C "$SOURCES" init -q
  git -C "$SOURCES" fetch -q --depth 1 "$DEPOT" "$COMMIT"
  git -C "$SOURCES" checkout -q FETCH_HEAD
  MANIFESTES="$SOURCES/deploy"
fi

echo "== $ENVIRONNEMENT : version $VERSION"
kubectl create namespace "$ENVIRONNEMENT" --dry-run=client -o yaml | kubectl apply -f -
kubectl label namespace "$ENVIRONNEMENT" --overwrite pod-security.kubernetes.io/enforce=baseline >/dev/null

# Les mots de passe sont tires au hasard une seule fois et ne quittent pas le cluster
if ! k get secret "$SECRET" >/dev/null 2>&1; then
  k create -f - <<SECRETS
apiVersion: v1
kind: Secret
metadata:
  name: $SECRET
stringData:
  mysql-root: "$(hasard 24)"
  mysql-app: "$(hasard 24)"
  postgres: "$(hasard 24)"
  odoo-api: "$(hasard 20)"
  odoo-admin: "$(hasard 10)"
  app-admin: "$(hasard 10)"
  jwt: "$(openssl rand -base64 48)"
SECRETS
fi

precedente="$(version_en_place || true)"
kubectl kustomize "$MANIFESTES/overlays/$ENVIRONNEMENT" |
  sed -e "s/__DOMAINE__/$DOMAINE/g" -e "s/__ENV__/$ENVIRONNEMENT/g" -e "s/__VERSION__/$VERSION/g" |
  kubectl apply -f -

echo "Demarrage des bases et d'Odoo (long la premiere fois)"
k rollout status statefulset/mysql --timeout=600s
k rollout status statefulset/odoo-db --timeout=600s
k rollout status deployment/odoo --timeout=1500s

echo "Demarrage de l'application"
if attendre_app && tester_app; then
  echo "DEPLOIEMENT_REUSSI"
  exit 0
fi

k get pods
k logs deployment/app --tail=40 || true
if [[ -n "$precedente" && "$precedente" != "$VERSION" ]]; then
  echo "Echec : retour automatique a la version $precedente"
  revenir || true
fi
erreur "le deploiement de $VERSION a echoue"
