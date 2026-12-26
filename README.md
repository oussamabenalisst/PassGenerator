# PassGenerator - Application de bureau (Desktop App)

PassGenerator est une application de bureau composée de **trois modules indépendants** pour gérer des utilisateurs et des comptes/mots de passe enregistrés.

1. **Interface utilisateur (Frontend)** : React + TypeScript + Vite, construite statiquement (`frontend/dist/`) et servie par le backend.
2. **Couche backend (Backend - Java)** : Java 17 + Maven + Javalin (port `7000`). Sert le frontend statique, expose une API REST/JSON, se connecte à Oracle via JDBC, gère l'authentification JWT et le chiffrement AES des mots de passe de comptes.
3. **Lanceur de bureau (Desktop Launcher - JavaFX)** : fenêtre JavaFX WebView qui charge `http://localhost:7000/`.
4. **Base de données (Database)** : Oracle Database (utilisateurs, rôles, comptes).

## Structure du projet

```
PassGenerator/
├── backend/                           # Backend Java + Maven + Javalin (sans JavaFX)
│   ├── database/
│   │   └── PassGenerator.sql          # Schéma Oracle (tables/rôles/utilisateurs/comptes)
│   └── demo/
│       ├── pom.xml                    # Dépendances Maven + maven-shade-plugin
│       ├── .env                       # Variables d'environnement locales (non versionné)
│       └── src/main/java/y/
│           ├── App.java               # Entrée : serveur Javalin, fichiers statiques, test DB
│           ├── controllers/
│           │   ├── ApiController.java     # Enregistrement des routes API
│           │   ├── Auth.java              # Register / Login / Refresh JWT
│           │   ├── UserActivities.java    # Profil + CRUD comptes utilisateur
│           │   └── AdminActivites.java    # Gestion admin utilisateurs + stats comptes
│           ├── classes/
│           │   ├── Role.java
│           │   ├── Users.java             # Modèle utilisateur (validation, BCrypt, JDBC)
│           │   └── Accounts.java          # Modèle comptes (JDBC, AES-GCM pour account_pass)
│           └── utils/
│               ├── DatabaseConnection.java # Connexion Oracle via .env/variables d'environnement
│               ├── JwtService.java        # Génération/validation tokens access + refresh
│               └── AesGcmService.java     # Chiffrement/déchiffrement AES-256-GCM
├── desktop-launcher/                  # Lanceur JavaFX (WebView uniquement)
│   ├── pom.xml
│   └── src/main/java/y/DesktopLauncher.java
├── frontend/                          # React + TypeScript + Vite + Tailwind CSS v4
│   ├── index.html
│   ├── package.json
│   ├── vite.config.ts                 # Vite + plugin @tailwindcss/vite
│   └── src/
│       ├── main.tsx
│       ├── App.tsx                    # État global, auth, appels API protégés, refresh JWT
│       ├── App.css                    # `@import "tailwindcss"` + base layout
│       ├── api.ts                     # API base + helper fetch
│       ├── types.ts                   # Types User/Account/Message
│       ├── ui.ts                      # Classes UI partagées
│       └── components/
│           ├── AuthPage.tsx           # Connexion / inscription
│           ├── DashboardPage.tsx      # Layout tableau de bord
│           ├── AdminPanel.tsx         # Stats + gestion utilisateurs (admin)
│           └── AccountsPanel.tsx      # CRUD comptes + générateur de mot de passe
├── AGENTS.md
├── fix.md
└── README.md
```

## Prérequis système

| Outil | Version requise | Usage |
|-------|----------------|-------|
| **JDK** | 17 (LTS) | Compilation/exécution backend et desktop launcher |
| **Maven** | 3.8+ | Build backend / desktop launcher |
| **Node.js** | 20 LTS ou supérieur | Build frontend |
| **npm** | Livré avec Node.js | Dépendances frontend |
| **JavaFX SDK** | 17.0.21 | WebView desktop launcher (OpenJDK 17 n'inclut pas JavaFX) |
| **Oracle Database** | Free 23ai ou XE | Base de données (port `1521`) |

## Backend (Java)

Le backend :
- démarre un serveur HTTP Javalin sur `SERVER_PORT` (par défaut `7000`) ;
- sert les fichiers statiques du frontend depuis `../../frontend/dist` (relatif à `backend/demo/`) ;
- expose des endpoints REST/JSON sous `/api/...` ;
- teste la connexion Oracle au démarrage (`DatabaseConnection.testConnection()`).

### Dépendances Maven principales (`backend/demo/pom.xml`)

| Bibliothèque | Raison |
|-------------|--------|
| `io.javalin:javalin:6.3.0` | Serveur HTTP / routing REST |
| `com.fasterxml.jackson.core:jackson-databind:2.17.2` | JSON |
| `org.slf4j:slf4j-simple:2.0.16` | Logging |
| `com.oracle.database.jdbc:ojdbc11:23.5.0.24.07` | JDBC Oracle |
| `org.mindrot:jbcrypt:0.4` | Hash des mots de passe utilisateur (BCrypt) |
| `io.github.cdimascio:dotenv-java:3.0.0` | Chargement `.env` |
| `io.jsonwebtoken:jjwt-api/impl/jackson:0.13.0` | JWT access/refresh |
| `junit:junit:4.13.2` (test) | Tests unitaires |

Le build utilise `maven-shade-plugin` pour produire un JAR exécutable avec dépendances.

## Configuration `.env`

Créer `backend/demo/.env` (non versionné) :

```env
# --- Oracle ---
DB_HOST=localhost
DB_PORT=1521
DB_SERVICE_NAME=XEPDB1
# DB_SID=XE   # alternative si connexion par SID

# --- Identifiants DB ---
DB_USERNAME=votre_utilisateur
DB_PASSWORD=votre_mot_de_passe

# --- Serveur ---
SERVER_PORT=7000

# --- JWT ---
JWT_SECRET=votre_cle_secrete_ici
JWT_EXPIRATION=60

# --- AES-256-GCM (chiffrement des mots de passe de comptes) ---
Key=<cle_AES_256_encodee_en_Base64>
```

Notes :
- `DB_SERVICE_NAME` doit correspondre au service Oracle réel (ex. `XEPDB1`, `FREEPDB1` selon l'installation).
- `Key` est une clé AES-256 (32 octets) encodée en Base64, utilisée par `AesGcmService`.
- Ne commitez jamais `.env`.

Générer une clé AES-256 (PowerShell) :

```powershell
[Convert]::ToBase64String([Security.Cryptography.RandomNumberGenerator]::GetBytes(32))
```

Générer un `JWT_SECRET` (PowerShell) :

```powershell
-join ((48..57) + (65..90) + (97..122) | Get-Random -Count 32 | ForEach-Object { [char]$_ })
```

## Authentification JWT

- Le login/register renvoie un `accessToken` et un `refreshToken`.
- Les routes protégées attendent `Authorization: Bearer <accessToken>`.
- Le frontend stocke les tokens (`localStorage`) et tente un refresh automatique sur réponse `401` via `POST /api/auth/refresh`, puis rejoue la requête.
- Les routes admin exigent un utilisateur authentifié avec rôle admin.

## API (routes actuelles)

| Méthode | Route | Description | Auth |
|---------|-------|-------------|------|
| `GET` | `/api/admin` | Endpoint utilitaire de création admin (implémentation actuelle) | Selon contrôleur |
| `POST` | `/api/auth/register` | Inscription utilisateur | Non |
| `POST` | `/api/auth/login` | Connexion, retourne access/refresh tokens | Non |
| `POST` | `/api/auth/refresh` | Renouvellement des tokens | Refresh token |
| `GET` | `/api/user/profile` | Profil utilisateur + comptes | Bearer |
| `GET` | `/api/user/accounts` | Liste des comptes de l'utilisateur | Bearer |
| `GET` | `/api/user/accounts/{id}` | Détail d'un compte | Bearer |
| `POST` | `/api/user/accounts` | Ajouter un compte | Bearer |
| `PUT` | `/api/user/accounts/{id}` | Modifier un compte | Bearer |
| `DELETE` | `/api/user/accounts/{id}` | Supprimer un compte | Bearer |
| `GET` | `/api/admin/users` | Liste des utilisateurs (admin) | Bearer admin |
| `GET` | `/api/admin/accounts/number` | Statistique nombre de comptes (admin) | Bearer admin |
| `PUT` | `/api/admin/users/{id}` | Modifier un utilisateur (admin) | Bearer admin |
| `DELETE` | `/api/admin/users/{id}` | Supprimer un utilisateur (admin) | Bearer admin |

> Les contrats exacts (champs JSON) suivent les contrôleurs `Auth`, `UserActivities` et `AdminActivites`.

## Frontend (React + TypeScript + Vite)

Fonctionnalités actuelles :
- connexion / inscription ;
- tableau de bord responsive (mobile/desktop) ;
- gestion des comptes personnels (ajout, édition, suppression avec confirmation, affichage/masquage du mot de passe) ;
- générateur de mot de passe (longueur 10 à 255, lettres/chiffres/symboles, génération côté client) ;
- panneau admin (stats + gestion utilisateurs) visible selon le rôle ;
- gestion JWT access/refresh côté client (refresh automatique sur 401 puis rejeu de la requête).

### Dépendances frontend notables (`frontend/package.json`)

- `react`, `react-dom`
- `tailwindcss` + `@tailwindcss/vite` (Tailwind CSS v4 via plugin Vite, pas de `tailwind.config.js` requis)
- `vite`, `typescript`, `eslint` et plugins associés

## Desktop Launcher (JavaFX)

Le lanceur (`desktop-launcher`) ouvre une fenêtre JavaFX WebView vers `http://localhost:7000/`. Il dépend uniquement de JavaFX (`javafx-controls`, `javafx-web`) et suppose que le backend est déjà lancé.

## Comment exécuter

### 1. Base de données
- Démarrer Oracle.
- Exécuter le script SQL `backend/database/PassGenerator.sql` (SQL Developer / DBeaver / SQL*Plus).
- Vérifier le service (`DB_SERVICE_NAME`) et les identifiants dans `backend/demo/.env`.

### 2. Frontend (build)
```powershell
cd frontend
npm install
npm run build
```

### 3. Backend
```powershell
cd backend/demo
mvn clean package
java -cp target/user-records-backend-1.0-SNAPSHOT.jar y.App
```

### 4. Desktop Launcher (optionnel, après démarrage backend)
```powershell
cd desktop-launcher
mvn clean package
java --module-path "C:\javafx-sdk-17.0.21\lib" --add-modules javafx.controls,javafx.web -cp target/desktop-launcher-1.0-SNAPSHOT.jar y.DesktopLauncher
```

> Adapter le chemin `--module-path` vers le dossier `lib` du JavaFX SDK.

## Ordre recommandé

1. Build frontend (`frontend/dist` doit exister).
2. Build backend.
3. Lancer backend.
4. Lancer desktop launcher.

Si `frontend/dist` est absent, le backend ne peut pas servir l'interface construite.

## Notes

- `node_modules/`, `target/`, `dist/` et `.env` doivent rester hors Git (voir `.gitignore`).
- Les mots de passe des comptes enregistrés sont chiffrés côté backend (AES-256-GCM) avant stockage ; les mots de passe utilisateurs sont hashés avec BCrypt.
- Après modification du frontend, relancer `npm run build` pour que le backend serve la nouvelle version.
- Aucune CI configurée dans le dépôt.
