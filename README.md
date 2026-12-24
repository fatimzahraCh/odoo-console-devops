# Odoo Console

Interface web de consultation d'**Odoo 19** en lecture seule.
Projet de Fin d'Année (PFA) - EMSI, 5e année Développement Digital et Systèmes d'Information (2026-2027).

> Vos données Odoo. Une interface simple.

## Équipe

- Fatim-Zahra Chitaoui
- Kawtar Amanarne
- Yousra Ethar

Encadrant : M. Hassan Boulachhoub (EMSI)

## Principe

Application web à 7 écrans (Connexion, Tableau de bord, Rapports de vente, CRM, Produits/Stock,
Radar de santé, Administration).
Chaque écran interroge l'API **JSON-2 d'Odoo 19 en lecture seule** via des fonctions prédéfinies.
Les résultats s'affichent sous forme de tableaux et de graphiques.

Garanties :
- aucune requête libre vers Odoo : seules les méthodes `search_read`, `search_count`,
  `read_group` et `fields_get` sont autorisées ;
- aucune modification dans Odoo (lecture seule) ;
- aucune dépendance à un modèle d'IA.

> L'assistant conversationnel (modèle IA local, chat, routeur d'intention) est hors périmètre
> de cette version ; il est conservé comme perspective.

## Écrans

| Écran | Route / page React | Contenu |
|---|---|---|
| Connexion | `/login` — `LoginPage.jsx` | Inscription / connexion (JWT) |
| Tableau de bord | `/dashboard` — `DashboardPage.jsx` | Ventes du mois, commandes, nouveaux clients, opportunités, pipeline, **comparaison de périodes** |
| Rapports de vente | `/sales` — `SalesPage.jsx` | CA par période, top produits, top clients, top vendeurs, équipes |
| CRM | `/crm` — `CrmPage.jsx` | Pipeline par étape, opportunités, **clients à risque** |
| Produits / Stock | `/products` — `ProductsPage.jsx` | Recherche par nom/référence, stock disponible, **stock faible** |
| Radar de santé | `/radar` — `RadarPage.jsx` | Score global, 4 axes (CRM, livraisons, clients, stock), alertes |
| Administration | `/admin` — `AdminPage.jsx` | Gestion des rôles et liaison des commerciaux à Odoo (ADMIN uniquement) |

## Rôles et droits

Les utilisateurs disposent de trois rôles :

- `ADMIN` : accès complet, gestion des utilisateurs, rôles et liens Odoo.
- `DIRECTION` : lecture de tous les rapports, alertes, comparaisons et données CRM.
- `COMMERCIAL` : accès aux données qui lui sont attribuées dans Odoo.

| Fonctionnalité | ADMIN | DIRECTION | COMMERCIAL |
|---|:---:|:---:|:---:|
| Tableau de bord | Oui | Oui | Oui, données propres |
| Ventes, commandes, produits | Oui | Oui | Oui, données propres |
| CRM et opportunités | Oui | Oui | Oui, données propres |
| Clients à risque et comparaisons | Oui | Oui | Oui, données propres |
| Classements vendeurs / équipes | Oui | Oui | Non |
| Radar et alertes | Oui | Oui | Non |
| Gestion des utilisateurs | Oui | Non | Non |

Le filtre `user_id = odooUserId` est imposé côté serveur pour les commerciaux sur les
commandes et opportunités Odoo. Un commercial sans lien Odoo reçoit des résultats vides avec
un message explicite.

## Technologies

- Java 21, Spring Boot (Maven)
- Spring Security + JWT
- Spring Data JPA / Hibernate, MySQL
- MapStruct (mapping DTO -> entité)
- Frontend **React JS** (JSX) avec Vite, React Router et Chart.js (`frontend/`)
- Odoo 19 (API JSON-2)

## Architecture

```
Frontend React (frontend/)
        |
        | fetch /api/** (JWT Bearer)
        v
Controller -> DTO -> Service (interface + Impl) -> Repository (JPA) -> Base de données
                         ^
                      Mapper (MapStruct : DTO <-> Entity)
```

- Le frontend React consomme uniquement l'API REST existante ; le backend et les règles d'accès
  restent inchangés.
- Les controllers ne manipulent jamais les entités, uniquement des DTOs.
- Les mots de passe sont hashés (BCrypt), l'authentification repose sur un token JWT.

## Configuration

Aucun secret n'est commité. Configuration via variables d'environnement
(voir `src/main/resources/application-example.properties`) ou `application-local.properties`
(ignoré par Git).

```properties
spring.datasource.username=${DB_USERNAME}
spring.datasource.password=${DB_PASSWORD}

# Clé secrète JWT (Base64, >= 256 bits)
jwt.secret=${JWT_SECRET}

# Odoo 19 (API JSON-2, lecture seule)
odoo.base-url=${ODOO_BASE_URL:http://localhost:8069}
odoo.database=${ODOO_DATABASE:odoo_pfa}
odoo.api-key=${ODOO_API_KEY}
odoo.connect-timeout-ms=${ODOO_CONNECT_TIMEOUT_MS:5000}
odoo.read-timeout-ms=${ODOO_READ_TIMEOUT_MS:15000}

# Alertes planifiées (radar de santé)
alerts.enabled=${ALERTS_ENABLED:true}
alerts.dormant.days=${ALERTS_DORMANT_DAYS:30}
alerts.dormant.threshold=${ALERTS_DORMANT_THRESHOLD:1}
alerts.late.threshold=${ALERTS_LATE_THRESHOLD:1}
alerts.retention-days=${ALERTS_RETENTION_DAYS:30}
alerts.evaluation-interval-ms=${ALERTS_INTERVAL_MS:3600000}
alerts.initial-delay-ms=${ALERTS_INITIAL_DELAY_MS:20000}

# Premier administrateur (les deux valeurs sont nécessaires)
app.bootstrap-admin.email=${APP_BOOTSTRAP_ADMIN_EMAIL:}
app.bootstrap-admin.password=${APP_BOOTSTRAP_ADMIN_PASSWORD:}
```

Exemple (PowerShell) avant de lancer :

```powershell
$env:DB_USERNAME="root"
$env:DB_PASSWORD="votre_mot_de_passe"
$env:JWT_SECRET="votre_cle_base64_secrete"
$env:ODOO_API_KEY="votre_cle_api_odoo"
$env:APP_BOOTSTRAP_ADMIN_EMAIL="admin@example.com"
$env:APP_BOOTSTRAP_ADMIN_PASSWORD="mot_de_passe_initial_fort"
```

Le premier administrateur est créé au démarrage uniquement si aucun utilisateur `ADMIN`
n'existe déjà. Les variables sont facultatives ; ne jamais inscrire les valeurs réelles dans
le dépôt.

## API (lecture seule, protégée par JWT)

Base : `/api/odoo`. Format de réponse commun : `{ title, columns, rows, chart }`.

| Méthode | URL | Paramètres |
|---|---|---|
| GET | `/api/odoo/dashboard` | `period=week\|month\|year`, `from`, `to` |
| GET | `/api/odoo/sales/report` | `period=week\|month\|year`, `from`, `to` |
| GET | `/api/odoo/sales/top-products` | `limit` (1-50), `from`, `to` |
| GET | `/api/odoo/sales/top-customers` | `limit` (1-50), `from`, `to` |
| GET | `/api/odoo/sales/top-sellers` | `limit` (1-50), `from`, `to` |
| GET | `/api/odoo/sales/by-team` | `limit` (1-50), `from`, `to` |
| GET | `/api/odoo/sales/orders` | `limit` (1-50), `from`, `to` |
| GET | `/api/odoo/sales/orders/{id}/lines` | `id` |
| GET | `/api/odoo/sales/customers/{id}/orders` | `id`, `limit` (1-50) |
| GET | `/api/odoo/products/search` | `q`, `limit` (1-50) |
| GET | `/api/odoo/products/low-stock` | `limit` (1-50), `threshold` |
| GET | `/api/odoo/products/{id}/stock` | `id` |
| GET | `/api/odoo/crm/pipeline` | — |
| GET | `/api/odoo/crm/stages` | — |
| GET | `/api/odoo/crm/users` | — |
| GET | `/api/odoo/crm/opportunities` | `stage`, `user`, `limit` (1-50) |
| GET | `/api/odoo/crm/opportunities/{id}` | `id` |
| GET | `/api/odoo/customers/at-risk` | `days` (1-3650), `limit` (1-50) |
| GET | `/api/odoo/compare` | `metric=sales\|orders\|avg_basket\|new_customers`, `period=month\|quarter\|year`, `mode=previous\|last_year` |
| GET | `/api/odoo/opportunities/dormant` | `days` (1-3650), `limit` (1-50) |
| GET | `/api/odoo/deliveries/late` | `limit` (1-50) |

Alertes (protégées par JWT) :

| Méthode | URL | Paramètres |
|---|---|---|
| GET | `/api/alerts` | `unread=true\|false` |
| GET | `/api/alerts/unread-count` | — |
| POST | `/api/alerts/{id}/ack` | `id` |
| POST | `/api/alerts/evaluate` | — |

Administration (ADMIN uniquement) :

| Méthode | URL | Paramètres |
|---|---|---|
| GET | `/api/admin/users` | — |
| PUT | `/api/admin/users/{id}/role` | `{ "role": "ADMIN\|DIRECTION\|COMMERCIAL" }` |
| PUT | `/api/admin/users/{id}/odoo-user` | `{ "odooUserId": 123 }` |

Comptes (existants) : `POST /api/auth/register`, `POST /api/auth/login`,
`GET /api/account`, `PUT /api/account/profile`, `PUT /api/account/password`.

## Alertes planifiées

Un planificateur (`@Scheduled`) évalue périodiquement deux règles à partir d'Odoo :

- **Opportunités dormantes** : `crm.lead` sans activité depuis `alerts.dormant.days` jours ;
- **Livraisons en retard** : `sale.order` confirmées dont `commitment_date` est dépassée.

Les alertes sont persistées dans `app_alerts` (MySQL), déduplicées par type, puis affichées
dans le radar (`/radar`) avec un badge de compteur dans l'en-tête. Chaque alerte peut être
acquittée. L'évaluation peut aussi être déclenchée manuellement via `POST /api/alerts/evaluate`.
`alerts.enabled=false` désactive le planificateur (utilisé par les tests).

## Prérequis

- JDK (voir `pom.xml`)
- Node.js 20+ (testé avec Node 22) et npm
- MySQL (par exemple via XAMPP)
- Une instance Odoo 19 avec les modules installés : `sale` (Ventes), `crm` (CRM), `stock` (Stock)
  et une clé d'API.

## Lancer le projet

### Mode développement (frontend et backend séparés)

1. Démarrer MySQL.
2. Définir les variables d'environnement (`DB_USERNAME`, `DB_PASSWORD`, `JWT_SECRET`, `ODOO_API_KEY`).
3. Lancer le backend :

```bash
.\mvnw.cmd spring-boot:run      # Windows
./mvnw spring-boot:run          # Linux / macOS
```

4. Dans un second terminal, lancer le frontend Vite :

```bash
cd frontend
npm install
npm run dev
```

5. Ouvrir http://localhost:5173 — les appels `/api/**` sont redirigés vers le backend
   `http://localhost:8080` par le proxy Vite (aucune configuration CORS nécessaire).

### Mode production (servi par Spring Boot)

1. Construire le frontend React :

```bash
cd frontend
npm install
npm run build
```

Le build est généré dans `src/main/resources/static/`.

2. Lancer le backend :

```bash
.\mvnw.cmd spring-boot:run      # Windows
./mvnw spring-boot:run          # Linux / macOS
```

3. Ouvrir http://localhost:8080

### Avec Docker (application, MySQL, Odoo 19 et PostgreSQL)

1. Copier `.env.example` en `.env` et remplir les valeurs (`.env` est ignoré par Git).
2. Créer la base Odoo avec les modules et des données de démonstration (une seule fois) :

```bash
docker compose run --rm odoo odoo -d odoo_pfa -i sale_management,crm,stock --with-demo --stop-after-init
```

3. Démarrer Odoo : `docker compose up -d odoo`, puis ouvrir http://localhost:8070
   (`admin` / `admin` : changer ce mot de passe), créer une clé d'API et la copier dans
   `ODOO_API_KEY` du fichier `.env`.
4. Démarrer le reste : `docker compose up -d --build`, puis ouvrir http://localhost:8080

| Service | Adresse |
|---|---|
| Application | http://localhost:8080 |
| Odoo | http://localhost:8070 |
| Santé | http://localhost:8081/actuator/health |
| Métriques Prometheus | http://localhost:8081/actuator/prometheus |

## Intégration continue

Le pipeline `.github/workflows/ci.yml` s'exécute à chaque push et pull request :

| Job | Contrôles | Exigence |
|---|---|---|
| Secrets | Gitleaks sur tout l'historique | Sécurité |
| Frontend | lint, audit npm, build | CI-02 |
| Backend | compilation, tests, couverture JaCoCo, SonarQube | CI-02, CI-03 |
| Image | build Docker, scan Trivy (échec si faille critique), publication sur GHCR | CI-04 |

L'image n'est publiée que depuis `main`, `develop` ou un tag `v*`.

SonarQube Cloud s'active avec le secret `SONAR_TOKEN` et les variables `SONAR_ORGANIZATION` et
`SONAR_PROJECT_KEY` du dépôt GitHub ; sans eux, l'étape est ignorée.

## Infrastructure Azure

Terraform crée le réseau, la machine et les disques ; Ansible installe K3s. À lancer dans
Azure Cloud Shell (Bash), où les outils sont déjà présents :

```bash
git clone -b develop https://github.com/fatimzahraCh/odoo-console-devops.git
cd odoo-console-devops
bash scripts/cloud-up.sh
```

| Commande | Effet |
|---|---|
| `bash scripts/cloud-up.sh` | Crée, met à jour ou redémarre tout l'environnement |
| `bash scripts/cloud-ssh.sh` | Ouvre une session sur la machine |
| `bash scripts/cloud-stop.sh` | Arrête la machine sans rien effacer |
| `bash scripts/cloud-down.sh` | Détruit tout, données comprises |

- **État Terraform :** dans un stockage Azure privé, versionné et verrouillé. Il contient la clé
  SSH générée : ne jamais le copier dans Git.
- **Accès :** SSH limité à l'adresse IP de la personne qui lance le script ; l'API Kubernetes
  n'est pas exposée sur Internet.
- **Coût :** la machine s'arrête automatiquement chaque jour à 23 h (heure du Maroc).

## Kubernetes

Trois environnements isolés (`dev`, `recette`, `prod`) dans le même cluster K3s. Chacun a ses
propres bases, ses mots de passe et ses règles réseau. Les manifestes sont dans `deploy/` :
`base/` contient ce qui est commun, `overlays/` ce qui change par environnement.

Sur le cluster, la commande `deployer` gère les versions :

```bash
bash scripts/cloud-ssh.sh sudo deployer recette main       # déployer une version
bash scripts/cloud-ssh.sh sudo deployer recette --retour   # revenir à la précédente
bash scripts/cloud-ssh.sh sudo deployer recette --acces    # adresses et comptes
```

- **Secrets :** tirés au hasard dans le cluster au premier déploiement, jamais dans Git.
- **Réseau :** tout est interdit par défaut, seuls les flux utiles sont ouverts.
- **HTTPS :** certificats Let's Encrypt obtenus et renouvelés par cert-manager.
- **Charge :** en production, 2 à 4 copies de l'application selon le processeur utilisé (HPA).

## Déploiement continu

| Événement | Environnement | Validation |
|---|---|---|
| Push sur `develop` | `dev` | Automatique |
| Fusion dans `main` | `recette` | Automatique |
| Après la recette | `prod` | Manuelle, dans GitHub (environnement `prod`) |

GitHub Actions se connecte à Azure sans mot de passe enregistré (OIDC). Son rôle Azure permet
seulement de démarrer la machine du cluster et d'y lancer une commande. Chaque déploiement
utilise l'image du commit (`sha-xxxxxxx`), déjà testée et scannée.

**Retour arrière :** onglet *Actions* > *Retour arriere* > *Run workflow*, ou sur le cluster
`sudo deployer prod --retour`. Si une nouvelle version ne démarre pas, la précédente est rétablie
automatiquement.

## Supervision

| Outil | Rôle |
|---|---|
| Prometheus | Métriques de l'application, des conteneurs et de la machine |
| Blackbox | Vérifie toutes les 15 secondes que les services répondent |
| Loki et Alloy | Journaux de tous les pods, conservés 7 jours |
| Grafana | Tableaux de bord (application et cluster) |
| Alertmanager | Envoi des alertes par e-mail |

Alertes : application arrêtée, Odoo arrêté, redémarrages en boucle, trop d'erreurs, réponses
lentes (cible 300 ms), mémoire saturée, disque presque plein.

```bash
bash scripts/cloud-ssh.sh sudo monitoring acces     # adresse et compte Grafana
bash scripts/cloud-ssh.sh sudo monitoring email     # compte Gmail d'envoi (mot de passe d'application)
bash scripts/cloud-ssh.sh sudo monitoring tester    # provoque 3 pannes hors production, puis répare
```

## Tests

Backend :

```bash
.\mvnw.cmd clean test           # Windows
./mvnw clean test               # Linux / macOS
```

Couverture : lancer `verify` au lieu de `test`, puis ouvrir `target/site/jacoco/index.html`.

Frontend :

```bash
cd frontend
npm run lint
npm run build
```

Tests backend : `OdooJson2ClientTest` (client HTTP + mapping d'erreurs), `OdooQueryServiceImplTest`
(validation, mapping des rapports et filtrage commercial), `AlertServiceImplTest`,
`UserServiceImplTest`, `JwtServiceTest`, `RoleAccessTest`, `AdminUserServiceImplTest`,
`BootstrapAdminRunnerTest` et `OdooassistantApplicationTests` (contexte).

## Structure du projet

```
odooassistantVR/
├── frontend/                               # application React JS (Vite)
│   ├── src/
│   │   ├── api/                            # client fetch, API Odoo/Auth/Alertes/Admin
│   │   ├── auth/                           # routes protégées et contrôle de rôle
│   │   ├── components/                     # layout, tableaux, graphiques, modales...
│   │   ├── context/                        # AuthContext, ThemeContext
│   │   ├── pages/                          # Login, Dashboard, Sales, CRM, Products, Radar, Admin
│   │   ├── styles/                         # styles de l'application et de la connexion
│   │   └── utils/                          # formatage, export CSV, query string
│   ├── package.json
│   └── vite.config.js
├── src/main/java/ma/emsi/odooassistant/    # code Java (controllers, services, odoo...)
├── src/main/resources/
│   ├── static/                             # build React généré par `npm run build`
│   ├── application.properties
│   └── application-example.properties
└── pom.xml
```

## Licence

Projet académique - EMSI.
