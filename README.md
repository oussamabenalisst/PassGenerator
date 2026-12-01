# PassGenerator - Application de bureau (Desktop App)

Ce projet est une application de bureau (Desktop Application) composée de trois couches :

1. **Interface utilisateur (Frontend)** : application web basée sur React, TypeScript et Vite, construite statiquement et servie par le backend.
2. **Couche backend (Backend)** : application Java basée sur Maven, Javalin (serveur HTTP léger) et JavaFX (fenêtre de bureau avec WebView), se connectant à la base de données Oracle via JDBC.
3. **Base de données (Database)** : Oracle Database (stockage des utilisateurs et de leurs données).

## Structure du projet (Project Structure)

```
PassGenerator/
├── backend/                 # Couche backend (Java + Maven)
│   └── demo/
│       ├── pom.xml          # Configuration Maven, dépendances et plugin Shade (JAR gras)
│       ├── target/          # Fichiers de build générés (exclus de Git)
│       └── src/
│           ├── main/
│           │   └── java/y/
│           │       └── App.java   # Point d'entrée : JavaFX + Javalin + serveur de fichiers statiques
│           └── test/
│               └── java/y/
│                   └── AppTest.java # Tests unitaires (JUnit)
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
└── README.md                # Ce fichier
```

---

## Prérequis système (System Prerequisites)

| Outil | Version requise | Usage |
|-------|----------------|-------|
| **JDK** | 17 (LTS) | Compilation et exécution du backend Java |
| **Maven** | 3.8+ | Construction du backend et création du JAR |
| **Node.js** | 20 LTS ou supérieur | Construction du frontend React |
| **npm** | Livré avec Node.js | Gestion des dépendances frontend |
| **JavaFX SDK** | 17.0.21 | Fenêtre de bureau (WebView) pour l'application desktop |
| **Oracle Database** | Free 23ai ou XE | Base de données, port `1521` |

---

## Couche backend (Backend - Java)

La couche backend est implémentée en **Java 17** avec **Maven**. Elle agit comme :

- Un serveur HTTP local via **Javalin** (port `7000`) exposant des API REST/JSON.
- Un serveur de fichiers statiques pour l'interface React construite.
- Une fenêtre de bureau via **JavaFX WebView** qui charge l'interface sur `http://localhost:7000/`.
- Un client JDBC vers la base de données **Oracle** via le pilote `ojdbc11`.

### Bibliothèques Maven (backend/demo/pom.xml)

| Bibliothèque | Raison du chargement |
|-------------|---------------------|
| **Javalin** (`io.javalin:javalin:6.3.0`) | Framework léger pour créer un serveur HTTP et des points de terminaison (endpoints) RESTful. Reçoit les requêtes du frontend et renvoie des réponses JSON. |
| **Jackson Databind** (`com.fasterxml.jackson.core:jackson-databind:2.17.2`) | Conversion des objets Java vers JSON et inverse (sérialisation/désérialisation). |
| **SLF4J Simple** (`org.slf4j:slf4j-simple:2.0.16`) | Journalisation (logging) organisée des erreurs et opérations. |
| **Oracle JDBC Driver** (`com.oracle.database.jdbc:ojdbc11:23.5.0.24.07`) | Pilote officiel Oracle reliant `java.sql` à la base de données via JDBC. |
| **jBCrypt** (`org.mindrot:jbcrypt:0.4`) | Chiffrement des mots de passe avec BCrypt avant enregistrement en base. |
| **Dotenv Java** (`io.github.cdimascio:dotenv-java:3.0.0`) | Chargement des variables d'environnement depuis `.env` (informations de connexion, ports). |
| **JavaFX Web** (`org.openjfx:javafx-web:17.0.21`) | Moteur WebView pour afficher l'interface web dans une fenêtre de bureau desktop. |

### Plugin de build

- **maven-shade-plugin** (`3.5.1`) : crée un JAR gras (uber JAR) contenant le code du projet et toutes ses dépendances, facilitant l'exécution avec `java -cp`.

---

## Interface utilisateur (Frontend - React + TypeScript + Vite)

L'interface utilisateur est implémentée avec **React 19** et **TypeScript**, utilisant l'outil de build **Vite**. Elle est construite statiquement (`npm run build`) et servie par le backend Java via JavaFX WebView.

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

### Étape 2 : Installer JavaFX SDK

Puisque OpenJDK 17 n'inclut pas JavaFX, téléchargez **JavaFX SDK 17.0.21** depuis :
https://gluonhq.com/products/javafx/

Extrayez-le dans un dossier, par exemple : `C:\javafx-sdk-17.0.21`

### Étape 3 : Construire et exécuter le backend (Java)

```powershell
cd C:\xampp\htdocs\prg\PassGenerator\backend\demo
mvn clean package
```

Puis exécutez l'application de bureau :

```powershell
java --module-path "C:\javafx-sdk-17.0.21\lib" --add-modules javafx.controls,javafx.web -cp target/user-records-backend-1.0-SNAPSHOT.jar y.App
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

## Notes

- Les dossiers `node_modules/`, `target/` et `dist/` sont exclus du suivi Git via `.gitignore`.
- Les informations de connexion à la base de données sont stockées dans un fichier `.env` et ne sont pas envoyées au dépôt de code.
- Pour un développement confortable, il est recommandé d'avoir au moins 16 Go de mémoire vive lors de l'exécution simultanée d'Oracle, de Java et de Node.js.
- Le fichier JAR généré se nomme `user-records-backend-1.0-SNAPSHOT.jar` (selon l'`artifactId` défini dans `pom.xml`).
