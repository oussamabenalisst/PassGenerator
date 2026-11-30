# PassGenerator - Application de bureau (Desktop App)

Ce projet est une application de bureau (Desktop Application) composée de trois couches :

1. **Interface utilisateur (Frontend)** : application web basée sur React, TypeScript et Vite, affichée dans une fenêtre de bureau.
2. **Couche backend (Backend)** : application Java basée sur Maven et Javalin comme serveur HTTP léger, se connectant à la base de données Oracle via JDBC.
3. **Base de données (Database)** : Oracle Database (stockage des utilisateurs et de leurs données).

## Structure du projet (Project Structure)

```
PassGenerator/
├── backend/                 # Couche backend (Java + Maven)
│   └── demo/
│       ├── pom.xml          # Configuration Maven et bibliothèques externes
│       ├── target/          # Fichiers de build générés (exclus de Git)
│       └── src/
│           ├── main/
│           │   └── java/y/
│           │       └── App.java   # Point d'entrée du backend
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

## Couche backend (Backend - Java)

La couche backend est implémentée en **Java** avec **Maven** comme outil de gestion de projet et de build. Elle agit comme un serveur HTTP local fournissant des API à l'interface utilisateur, et communique avec la base de données Oracle via **JDBC**.

### Bibliothèques Maven (backend/demo/pom.xml)

| Bibliothèque | Raison du chargement |
|-------------|---------------------|
| **Javalin** (`io.javalin:javalin:6.3.0`) | Framework léger pour créer un serveur HTTP et des points de terminaison (endpoints) RESTful sans serveur d'applications lourd. Reçoit les requêtes du frontend et renvoie des réponses au format JSON. |
| **Jackson Databind** (`com.fasterxml.jackson.core:jackson-databind:2.17.2`) | Conversion des objets Java vers le format JSON et inverse (sérialisation/désérialisation) lors de l'échange de données entre le backend, le frontend et la base de données. |
| **SLF4J Simple** (`org.slf4j:slf4j-simple:2.0.16`) | Bibliothèque de journalisation (logging) pour enregistrer les erreurs et opérations de manière organisée, au lieu d'utiliser `System.out.print`. |
| **Oracle JDBC Driver** (`com.oracle.database.jdbc:ojdbc11:23.5.0.24.07`) | Pilote officiel de base de données Oracle qui relie l'interface `java.sql` à la base de données Oracle et permet d'exécuter des requêtes SQL via JDBC. |
| **jBCrypt** (`org.mindrot:jbcrypt:0.4`) | Bibliothèque pour chiffrer les mots de passe avec l'algorithme BCrypt avant de les enregistrer dans la base de données, assurant la sécurité des données des utilisateurs. |
| **Dotenv Java** (`io.github.cdimascio:dotenv-java:3.0.0`) | Chargement des variables d'environnement depuis un fichier `.env` (comme les informations de connexion à la base de données et les ports) pour éviter d'exposer les informations sensibles dans le code source. |

### Pourquoi ces bibliothèques ?

- **Javalin** : choix léger et rapide, adapté aux applications de bureau nécessitant un serveur HTTP local simple, sans la surcharge de frameworks volumineux comme Spring Boot.
- **Jackson** : indispensable pour l'échange de données au format JSON entre Java et l'interface React.
- **ojdbc11** : essentiel pour se connecter à la base de données Oracle et exécuter des opérations CRUD (création, lecture, mise à jour, suppression).
- **jBCrypt** : protège les mots de passe par hachage à sens unique, de sorte que les mots de passe en texte clair ne soient jamais stockés dans la base de données.
- **SLF4J** : fournit un journal clair des erreurs, facilitant le débogage et la surveillance.
- **Dotenv Java** : sépare la configuration du code et facilite le déploiement de l'application dans différents environnements sans modifier le code.

---

## Interface utilisateur (Frontend - React + TypeScript + Vite)

L'interface utilisateur est implémentée avec **React 19** et **TypeScript**, utilisant l'outil de build **Vite**. Elle est affichée dans une fenêtre de bureau via un moteur Chromium (comme JCEF ou JxBrowser, ou tout autre hôte de bureau).

### Bibliothèques chargées (frontend/package.json)

#### Dépendances runtime (dependencies)

| Bibliothèque | Raison du chargement |
|-------------|---------------------|
| **React** (`react: ^19.3.1`) | Bibliothèque pour construire des interfaces utilisateur avec des composants et un état (state) de manière déclarative. |
| **React DOM** (`react-dom: ^19.3.1`) | Lie React au DOM du navigateur pour afficher les composants dans la page web. |

#### Dépendances de développement (devDependencies)

| Bibliothèque | Raison du chargement |
|-------------|---------------------|
| **Vite** (`vite: ^8.4.0`) | Outil de build et serveur de développement rapide offrant le Hot Module Replacement (HMR) et un build optimisé pour la production. |
| **@vitejs/plugin-react** (`^6.3.0`) | Extension intégrant React à Vite, permettant le support JSX et le Fast Refresh. |
| **TypeScript** (`typescript: ~6.0.3`) | Ajoute le typage statique (static typing) à JavaScript pour détecter les erreurs tôt et améliorer la maintenabilité du code. |
| **@types/react** et **@types/react-dom** | Définitions de types TypeScript pour les bibliothèques React et React DOM. |
| **@types/node** | Définitions de types TypeScript pour l'environnement Node.js utilisé dans les scripts de build. |
| **ESLint** (`eslint: ^10.15.0`) + extensions | Outil d'analyse statique du code pour détecter les erreurs et imposer des styles d'écriture uniformes. |
| **typescript-eslint** | Intègre ESLint à TypeScript pour analyser le code écrit en TypeScript. |
| **@vitejs/devtools** | Outils de développement intégrés à Vite pour déboguer et surveiller l'application. |

### Pourquoi ces bibliothèques ?

- **React** : permet de construire une interface interactive avec des composants réutilisables, accélérant le développement de l'interface de bureau.
- **TypeScript** : réduit les erreurs à l'exécution grâce au vérification des types pendant le développement, surtout dans les applications de bureau manipulant des données complexes.
- **Vite** : offre une expérience de développement rapide avec rechargement à chaud (HMR) et un build optimisé pour la production.
- **ESLint + TypeScript-ESLint** : garantit la qualité du code et l'uniformité des styles d'écriture entre tous les développeurs.

---

## Comment exécuter (How to Run)

### Prérequis (Prerequisites)

- **JDK 17 ou supérieur** (pour le backend)
- **Maven** (pour construire le backend)
- **Node.js 20 LTS ou supérieur** et **npm** (pour le frontend)
- **Oracle Database** en cours d'exécution sur le port `1521`

### Exécuter le backend (Backend)

```bash
cd backend/demo
mvn clean package
java -jar target/demo-1.0-SNAPSHOT.jar
```

Ou directement avec Maven :
```bash
mvn exec:java
```

### Exécuter le frontend (Frontend)

```bash
cd frontend
npm install
npm run dev
```

Le serveur de développement démarrera sur le port par défaut de Vite (généralement `5173`).

---

## Technologies de bureau (Desktop App Technologies)

Ce projet est conçu comme une application de bureau, où l'interface frontend (React/Vite) est chargée dans une fenêtre de bureau via un moteur Chromium tel que :

- **JCEF** (Java Chromium Embedded Framework)
- **JxBrowser**

L'interface communique avec le backend via HTTP local (localhost) au format JSON, et le backend communique avec la base de données Oracle via JDBC.

---

## Résumé du flux de données

```
[Interface React dans une fenêtre de bureau]
         │ HTTP / JSON (fetch)
         ▼
[Serveur Javalin Java (backend)]
         │ JDBC / ojdbc11
         ▼
[Base de données Oracle]
```

---

## Notes

- Les dossiers `node_modules/` et `target/` sont exclus du suivi via `.gitignore`.
- Les informations de connexion à la base de données sont stockées dans un fichier `.env` et ne sont pas envoyées au dépôt de code.
- Pour un développement confortable, il est recommandé d'avoir au moins 16 Go de mémoire vive lors de l'exécution simultanée d'Oracle, de Java et de Node.js.
