# PassGenerator - Application de bureau (Desktop App)

Ce projet est une application de bureau (Desktop Application) composée de **trois modules indépendants** :

1. **Interface utilisateur (Frontend)** : application web basée sur React, TypeScript et Vite, construite statiquement et servie par le backend.
2. **Couche backend (Backend - Java)** : application Java basée sur Maven et Javalin comme serveur HTTP léger, servant les fichiers statiques du frontend et exposant des API REST/JSON, se connectant à la base de données Oracle via JDBC.
3. **Lanceur de bureau (Desktop Launcher - JavaFX)** : fenêtre de bureau independiente avec WebView qui charge l'interface depuis `http://localhost:7000/` (avec cache busting via timestamp).
4. **Base de données (Database)** : Oracle Database (stockage des utilisateurs et de leurs données).

## Structure du projet (Project Structure)

```
PassGenerator/
├── backend/                 # Couche backend (Java + Maven + Javalin uniquement)
│   └── demo/
│       ├── pom.xml          # Configuration Maven et dépendances (sans JavaFX)
│       ├── target/          # Fichiers de build générés (exclus de Git)
│       └── src/
│           ├── main/
│           │   └── java/y/
│           │       └── App.java   # Point d'entrée : serveur Javalin + serveur fichiers statiques
│           │       └── controllers/
│           │           ├── ApiController.java    # Enregistrement de toutes les routes API
│           │           └── HelloController.java  # Contrôleur pour /api/hello
│           └── test/
│               └── java/y/
│                   └── AppTest.java # Tests unitaires (JUnit)
├── desktop-launcher/        # Lanceur de bureau (JavaFX uniquement)
│   ├── pom.xml              # Configuration Maven avec dépendances JavaFX seulement
│   └── src/
│       └── main/
│           └── java/y/
│               └── DesktopLauncher.java # Fenêtre JavaFX WebView
├── frontend/                # Interface utilisateur (React + TypeScript + Vite)
│   ├── index.html           # Point d'entrée HTML
│   ├── package.json         # Dépendances des paquets (npm)
│   ├── vite.config.ts       # Configuration de l'outil de build Vite
│   ├── tsconfig*.json       # Configuration TypeScript
│   ├── eslint.config.js     # Configuration de l'analyse de code (ESLint)
│   ├── public/              # Fichiers statiques publics
│   ├── dist/                # Fichiers de build React (générés par `npm run build`)
│   └── src/
│       ├── main.tsx         # Point d'entrée React
│       ├── App.tsx          # Composant principal de l'application
│       ├── index.css        # Styles CSS généraux
│       ├── App.css          # Styles du composant App
│       └── assets/          # Fichiers statiques (images, icônes)
├── .gitignore               # Fichiers et dossiers exclus du suivi Git
├── fix.md                   # Historique des modifications apportées
└── README.md                # Ce fichier
```

---

## Prérequis système (System Prerequisites)

| Outil | Version requise | Usage |
|-------|----------------|-------|
| **JDK** | 17 (LTS) | Compilation et exécution du backend et du desktop launcher |
| **Maven** | 3.8+ | Construction du backend et du desktop launcher |
| **Node.js** | 20 LTS ou supérieur | Construction du frontend React |
| **npm** | Livré avec Node.js | Gestion des dépendances frontend |
| **JavaFX SDK** | 17.0.21 | Fenêtre de bureau (WebView) pour le desktop launcher uniquement |
| **Oracle Database** | Free 23ai ou XE | Base de données, port `1521` |

---

## Couche backend (Backend - Java)

La couche backend est implémentée en **Java 17** avec **Maven** et **Javalin**. Elle agit comme :

- Un serveur HTTP local sur le port `7000` exposant des API REST/JSON.
- Un serveur de fichiers statiques pour l'interface React construite (depuis `frontend/dist/`, chemin relatif `../../frontend/dist` depuis `backend/demo/`).
- Des en-têtes anti-cache (`Cache-Control: no-cache, no-store, must-revalidate`) pour éviter les problèmes de mise à jour de l'interface.
- Un client JDBC vers la base de données **Oracle** via le pilote `ojdbc11`.

> **Note :** Cette couche ne contient **pas** de code JavaFX. Elle est indépendante et peut être exécutée seule pour tester l'API.

### Plugin de build

- **maven-shade-plugin** (`3.5.1`) : crée un JAR gras (uber JAR) contenant le code du backend et toutes ses dépendances (Javalin, Jackson, ojdbc11, etc.) dans un seul fichier. Sans ce plugin, l'exécution de `java -cp ...jar y.App` échoue avec `ClassNotFoundException` pour `io.javalin.Javalin`.

### Bibliothèques Maven (backend/demo/pom.xml)

| Bibliothèque | Raison du chargement |
|-------------|---------------------|
| **Javalin** (`io.javalin:javalin:6.3.0`) | Framework léger pour créer un serveur HTTP et des points de terminaison (endpoints) RESTful. |
| **Jackson Databind** (`com.fasterxml.jackson.core:jackson-databind:2.17.2`) | Conversion des objets Java vers JSON et inverse. |
| **SLF4J Simple** (`org.slf4j:slf4j-simple:2.0.16`) | Journalisation (logging) organisée des erreurs et opérations. |
| **Oracle JDBC Driver** (`com.oracle.database.jdbc:ojdbc11:23.5.0.24.07`) | Pilote officiel Oracle reliant `java.sql` à la base de données via JDBC. |
| **jBCrypt** (`org.mindrot:jbcrypt:0.4`) | Chiffrement des mots de passe avec BCrypt. |
| **Dotenv Java** (`io.github.cdimascio:dotenv-java:3.0.0`) | Chargement des variables d'environnement depuis `.env`. |

---

## Configuration des variables d'environnement (.env)

Le fichier `.env` doit être créé à la racine du module backend, au même niveau que `pom.xml` :

```
backend/demo/.env
```

### Contenu du fichier `.env`

```env
# --- Configuration base de données Oracle ---
DB_HOST=localhost
DB_PORT=1521
DB_SERVICE_NAME=FREEPDB1
# DB_SID=XE  # Décommentez si vous utilisez Oracle XE avec SID

# --- Identifiants de connexion ---
DB_USERNAME=votre_utilisateur
DB_PASSWORD=votre_mot_de_passe

# --- Configuration du serveur backend ---
SERVER_PORT=7000

# --- Configuration JWT (authentification) ---
JWT_SECRET=votre_cle_secrete_ici
JWT_EXPIRATION=60

# --- Chiffrement AES-256-GCM ---
Key=<cle_AES_256_encodee_en_Base64>
```

### Table des variables d'environnement

| Variable | Valeur par défaut | Description |
|----------|------------------|-------------|
| `DB_HOST` | `localhost` | Adresse du serveur Oracle |
| `DB_PORT` | `1521` | Port du listener Oracle |
| `DB_SERVICE_NAME` | `FREEPDB1` | Nom du service Oracle (pour Oracle Free 23ai) |
| `DB_SID` | `XE` | Identifiant SID (pour Oracle XE, optionnel) |
| `DB_USERNAME` | `votre_utilisateur` | Nom d'utilisateur de la base de données |
| `DB_PASSWORD` | `votre_mot_de_passe` | Mot de passe de la base de données |
| `SERVER_PORT` | `7000` | Port du serveur Javalin |
| `JWT_SECRET` | `votre_cle_secrete` | Clé secrète pour signer les tokens JWT |
| `JWT_EXPIRATION` | `60` | Durée de validité du token JWT en minutes |
| `Key` | aucune | Clé AES-256 de 32 octets encodée en Base64, utilisée par `AesGcmService` |

Générez une clé AES-256 aléatoire sous PowerShell et ajoutez le résultat à `backend/demo/.env` :

```powershell
[Convert]::ToBase64String([Security.Cryptography.RandomNumberGenerator]::GetBytes(32))
```

Le backend charge la clé depuis l'environnement ou `.env`. Exemple d'utilisation :

```java
AesGcmService aes = AesGcmService.fromEnvironment();
String payload = aes.encrypt("texte confidentiel");
String plaintext = aes.decrypt(payload);
```

### Comment générer une clé secrète JWT sur Windows

Utilisez l'une des méthodes suivantes dans PowerShell :

**Méthode 1 (caractères alphanumériques) :**
```powershell
-join ((48..57) + (65..90) + (97..122) | Get-Random -Count 32 | ForEach-Object { [char]$_ })
```

**Méthode 2 (si Python est installé) :**
```powershell
python -c "import secrets; print(secrets.token_urlsafe(32))"
```

Copiez la clé générée et collez-la à la place de `votre_cle_secrete_ici` dans le fichier `.env`.

> **Important :** Le fichier `.env` est exclu du suivi Git via `.gitignore`. Ne partagez jamais vos vraies informations de connexion ou votre clé secrète.

---

## Authentification JWT (JSON Web Token)

Le projet utilise **JJWT** (Java JSON Web Token) version `0.13.0` pour l'authentification stateless via tokens JWT.

### Dépendances Maven ajoutées

| Bibliothèque | Version | Rôle |
|-------------|---------|------|
| `io.jsonwebtoken:jjwt-api` | `0.13.0` | API principale pour créer et parser les tokens JWT |
| `io.jsonwebtoken:jjwt-impl` | `0.13.0` | Implémentation runtime de JJWT |
| `io.jsonwebtoken:jjwt-jackson` | `0.13.0` | Sérialisation/désérialisation JSON pour les claims JWT |

### Flux d'authentification

```
[Client] ── POST /api/login ──> [Backend]
   │                               │
   │        {"token": "eyJ..."}     │
   │<──────────────────────────────┘
   │
   │ ── GET /api/profile ──> [Backend]
   │   Authorization: Bearer eyJ...
   │                               │
   │        {"username": "admin"}   │
   │<──────────────────────────────┘
```

### Routes API disponibles

| Méthode | Route | Description | Authentification requise |
|---------|-------|-------------|-------------------------|
| `GET` | `/api/hello` | Test simple de l'API | Non |
| `POST` | `/api/login` | Connexion et génération d'un token JWT | Non |
| `GET` | `/api/profile` | Accès à un profil protégé (exemple) | Oui (Bearer Token) |

### Exemple d'utilisation

**1. Se connecter et obtenir un token :**
```powershell
curl -X POST http://localhost:7000/api/login `
  -H "Content-Type: application/json" `
  -d '{"username":"admin","password":"admin"}'
```

Réponse :
```json
{"token":"eyJhbGciOiJIUzI1NiJ9.eyJzdWIiOiJhZG1pbiIsImlhdCI6MTY5OTk5OTk5OSwiZXhwIjoxNzAwMDAwMDAwfQ.signature"}
```

**2. Accéder à une route protégée avec le token :**
```powershell
$token = "VOTRE_TOKEN_ICI"
curl -X GET http://localhost:7000/api/profile `
  -H "Authorization: Bearer $token"
```

Réponse :
```json
{"username":"admin","message":"Accès autorisé"}
```

### Sécurité

- Le token JWT est signé avec la clé `JWT_SECRET` définie dans le fichier `.env`.
- Le token expire après `JWT_EXPIRATION` minutes (défaut : 60 minutes).
- Le token doit être envoyé dans l'en-tête `Authorization` avec le préfixe `Bearer `.
- Le fichier `.env` contenant `JWT_SECRET` est exclu du suivi Git.

---

## Contrôleurs API (Backend Controllers)

Les routes de l'API backend sont organisées dans des classes contrôleurs séparées, similaire au système de routes (routes) de JavaScript/Express.js. Cela permet de maintenir le code propre et évolutif.

### Structure des contrôleurs

```
backend/demo/src/main/java/y/
├── App.java                          # Point d'entrée : serveur Javalin + serveur fichiers statiques
└── controllers/
    ├── ApiController.java            # Enregistrement de toutes les routes API
    └── HelloController.java          # Contrôleur pour /api/hello
```

### Bibliothèques liées aux contrôleurs

| Bibliothèque | Raison du chargement |
|-------------|---------------------|
| **Javalin** (`io.javalin:javalin:6.3.0`) | Fournit l'API pour définir les routes et les gestionnaires de requêtes HTTP (`app.get`, `ctx.json`, etc.). |

### Comment ajouter une nouvelle route API

1. Créer un nouveau contrôleur dans `y/controllers/` (ex: `UserController.java`).
2. Ajouter la méthode de gestion (ex: `getAll`).
3. Enregistrer la route dans `ApiController.java` :

```java
app.get("/api/users", UserController::getAll);
```

### Avantages

- **Séparation des responsabilités** : chaque contrôleur gère un domaine fonctionnel.
- **Maintenance facile** : ajouter une nouvelle route sans modifier `App.java`.
- **Lisibilité** : `App.java` reste concentré sur la configuration du serveur.

---

## Lanceur de bureau (Desktop Launcher - JavaFX)

Ce module contient **uniquement** du code JavaFX. Il ouvre une fenêtre de bureau avec un composant `WebView` qui charge l'application React servie par le backend sur `http://localhost:7000/`.

> **Note :** Ce module ne dépend pas du backend ni du frontend. Il peut être exécuté une fois que le backend est démarré.

### Bibliothèques Maven (desktop-launcher/pom.xml)

| Bibliothèque | Raison du chargement |
|-------------|---------------------|
| **JavaFX Controls** (`org.openjfx:javafx-controls:17.0.21`) | Interface graphique de bureau (fenêtre Stage, Scene). |
| **JavaFX Web** (`org.openjfx:javafx-web:17.0.21`) | Moteur WebView pour afficher le contenu web dans la fenêtre de bureau. |

---

## Interface utilisateur (Frontend - React + TypeScript + Vite)

L'interface utilisateur est implémentée avec **React 19** et **TypeScript**, utilisant l'outil de build **Vite**. Elle est construite statiquement (`npm run build`) et les fichiers sont servis par le backend Java.

### Bibliothèques chargées (frontend/package.json)

#### Dépendances runtime (dependencies)

| Bibliothèque | Raison du chargement |
|-------------|---------------------|
| **React** (`react: ^19.3.1`) | Bibliothèque pour construire des interfaces utilisateur avec des composants et un état (state) déclaratifs. |
| **React DOM** (`react-dom: ^19.3.1`) | Lie React au DOM pour afficher les composants dans la page web. |

#### Dépendances de développement (devDependencies)

| Bibliothèque | Raison du chargement |
|-------------|---------------------|
| **Vite** (`vite: ^8.4.0`) | Outil de build rapide et serveur de développement (HMR, build optimisé production). |
| **@vitejs/plugin-react** (`^6.3.0`) | Intégration React avec Vite (support JSX, Fast Refresh). |
| **TypeScript** (`typescript: ~6.0.3`) | Typage statique pour détecter les erreurs tôt et améliorer la maintenabilité. |
| **@types/react**, **@types/react-dom** | Définitions de types TypeScript pour React. |
| **@types/node** | Définitions de types TypeScript pour Node.js. |
| **ESLint** + extensions | Analyse statique du code, détection d'erreurs et styles uniformes. |
| **typescript-eslint** | Intégration ESLint avec TypeScript. |
| **@vitejs/devtools** | Outils de développement intégrés à Vite. |

---

## Comment exécuter le projet (How to Run)

### Étape 1 : Construire le frontend (React)

```powershell
cd C:\xampp\htdocs\prg\PassGenerator\frontend
npm install
npm run build
```

Cela génère les fichiers statiques dans `frontend/dist/`, lesquels seront servis par le backend Java.

### Étape 2 : Construire et exécuter le backend (Java)

```powershell
cd C:\xampp\htdocs\prg\PassGenerator\backend\demo
mvn clean package
java -cp target/user-records-backend-1.0-SNAPSHOT.jar y.App
```

Le backend démarre sur `http://localhost:7000/`.

### Étape 3 : Installer JavaFX SDK et exécuter le Desktop Launcher

Puisque OpenJDK 17 n'inclut pas JavaFX, téléchargez **JavaFX SDK 17.0.21** depuis :
https://gluonhq.com/products/javafx/

Extrayez-le dans un dossier, par exemple : `C:\javafx-sdk-17.0.21`

Puis exécutez le lanceur de bureau :

```powershell
cd C:\xampp\htdocs\prg\PassGenerator\desktop-launcher
mvn clean package
java --module-path "C:\javafx-sdk-17.0.21\lib" --add-modules javafx.controls,javafx.web -cp target/desktop-launcher-1.0-SNAPSHOT.jar y.DesktopLauncher
```

> Remplacez `"C:\javafx-sdk-17.0.21\lib"` par le chemin réel vers le dossier `lib` de votre JavaFX SDK.

### Résultat attendu

Une fenêtre de bureau JavaFX s'ouvre, affichant l'application React servie par Javalin sur `http://localhost:7000/`.

---

## Flux de données (Architecture Flow)

```
[Fenêtre de bureau JavaFX - WebView]
         │ HTTP / JSON (fetch)
         ▼
[Serveur Javalin Java (port 7000)]
         │  Sert les fichiers statiques de frontend/dist/
         ▼
[Application React (interface utilisateur)]
         │
         │ Appels API REST / JSON
         ▼
[Serveur Javalin Java (endpoints)]
         │ JDBC / ojdbc11
         ▼
[Base de données Oracle (port 1521)]
```

---

## Avantages de l'architecture séparée

| Avantage | Description |
|----------|-------------|
| **Indépendance** | Chaque module peut être développé, testé et déployé séparément. |
| **Maintenance facile** | Une modification sur le frontend n'affecte pas le backend, et vice-versa. |
| **Test de l'API isolé** | Le backend peut être testé avec Postman/curl sans lancer l'interface de bureau. |
| **Réutilisation** | Le backend peut servir d'autres interfaces (web mobile, application console, etc.). |

---

## Notes

- Les dossiers `node_modules/`, `target/` et `dist/` sont exclus du suivi Git via `.gitignore`.
- Les informations de connexion à la base de données sont stockées dans un fichier `.env` et ne sont pas envoyées au dépôt de code.
- Pour un développement confortable, il est recommandé d'avoir au moins 16 Go de mémoire vive lors de l'exécution simultanée d'Oracle, de Java et de Node.js.
- Le fichier JAR du backend se nomme `user-records-backend-1.0-SNAPSHOT.jar`.
- Le fichier JAR du desktop launcher se nomme `desktop-launcher-1.0-SNAPSHOT.jar`.
- **Important :** Après toute modification du code React dans `frontend/src/`, vous devez relancer `npm run build` dans le dossier `frontend/` pour que les changements soient pris en compte par le backend (qui sert les fichiers depuis `frontend/dist/`).
