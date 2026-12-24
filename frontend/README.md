# Odoo Console — Frontend React JS

Frontend de l'application **Odoo Console** (consultation d'Odoo 19 en lecture seule).
Construit avec **React JS (JSX)**, **Vite**, **React Router** et **Chart.js**.

## Développement

```bash
npm install
npm run dev
```

Le serveur Vite écoute sur `http://localhost:5173` et redirige les appels `/api/**`
vers le backend Spring Boot sur `http://localhost:8080` (voir `vite.config.js`).

## Production

```bash
npm install
npm run build
```

Le build est généré dans `../src/main/resources/static/` puis servi par Spring Boot
sur `http://localhost:8080`.

## Qualité

```bash
npm run lint
```

## Structure

- `src/api/` : client HTTP (JWT, gestion des erreurs) et fonctions d'appel API.
- `src/auth/` : routes protégées (`ProtectedRoute`, `RoleRoute`, `RootRedirect`).
- `src/context/` : `AuthContext` (session, profil, rôle) et `ThemeContext` (thème clair/sombre).
- `src/components/` : layout, tableaux, graphiques, modale, export CSV, KPI, comparaison.
- `src/pages/` : `LoginPage`, `DashboardPage`, `SalesPage`, `CrmPage`, `ProductsPage`,
  `RadarPage`, `AdminPage`.
- `src/styles/` : styles de l'application et de la page de connexion.
- `src/utils/` : formatage, export CSV, construction de query string, constantes.
