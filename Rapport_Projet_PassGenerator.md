# Rapport de projet : PassGenerator

## Fiche de synthèse du projet

| Élément                  | Valeur                                                                                                                                                     |
| ------------------------ | ---------------------------------------------------------------------------------------------------------------------------------------------------------- |
| **Nom de l’application** | PassGenerator                                                                                                                                              |
| **Type**                 | Application hybride : bureau JavaFX, interface web React et API REST Java                                                                                  |
| **Utilisateurs & Rôles** | `Admin` (`id_role = 1`) et `User` (`id_role = 2`)                                                                                                          |
| **Fonctionnalités clés** | Inscription, authentification JWT (`access`/`refresh`), profil, génération de mots de passe, gestion des comptes externes, administration des utilisateurs |
| **Pile technique**       | Java 17, Javalin 6.3.0, JDBC/Oracle, React 19, TypeScript 6, Vite 8, Tailwind CSS 4, JavaFX 17.0.21, Maven                                                 |
| **Base de données**      | Oracle Database 23ai/Free ou XE                                                                                                                            |
| **Sécurité actuelle**    | Hachage BCrypt, chiffrement AES-256-GCM des comptes externes, JWT Bearer, séparation des rôles                                                             |
| **État actuel**          | Prototype fonctionnel local (authentification, RBAC, CRUD comptes/utilisateurs, interface responsive)                                                      |
| **Hypothèses à valider** | Déploiement distant, conformité réglementaire, volumétrie cible, stratégie de sauvegarde et SLA                                                            |
| **Diagrammes UML**       | Cas d’utilisation, classes et 3 diagrammes de séquences                                                                                                    |

---

## 1. Situation (Contexte actuel)

### 1.1 Environnement d’exploitation et architecture de démarrage

PassGenerator fonctionne en local autour de trois modules indépendants :

1. **Frontend (React / TypeScript / Vite)** : interface utilisateur (authentification, tableau de bord, gestion des comptes et panneau d’administration).
2. **Backend (Java / Javalin)** : serveur HTTP local sur le port `7000`, exposition de l’API REST/JSON, accès JDBC vers Oracle et distribution des fichiers React compilés (`frontend/dist`).
3. **Lanceur bureau (JavaFX)** : fenêtre native embarquant une `WebView` pointant vers `http://localhost:7000/`.

Séquence de démarrage :

1. Build frontend (`npm run build`) puis build backend (`mvn clean package`).
2. Démarrage du serveur Javalin sur le port `7000` depuis `backend/demo`.
3. Lancement de la fenêtre JavaFX et chargement de l’interface.
4. Connexion JDBC à Oracle Database sur `localhost:1521`.

Prérequis : JDK 17, Maven 3.8+, Node.js 20 LTS, npm, JavaFX SDK 17.0.21 et Oracle Database accessible localement.

### 1.2 Utilisateurs, rôles et périmètre

- **Utilisateur (`id_role = 2`)** : inscription, connexion, renouvellement de session (`refreshToken`), consultation du profil, génération locale de mots de passe forts, CRUD sur ses propres comptes externes, consultation de son compteur de comptes et déconnexion.
- **Administrateur (`id_role = 1`)** : hérite des droits utilisateur et gère l’ensemble des utilisateurs (consultation, modification, changement de rôle, réinitialisation de mot de passe, suppression en cascade avec leurs comptes et statistiques globales).

| Périmètre inclus                      | Périmètre exclu (actuel)                        |
| ------------------------------------- | ----------------------------------------------- |
| Authentification locale JWT & RBAC    | OAuth2/OIDC, SSO et MFA                         |
| CRUD comptes externes & utilisateurs  | Notifications e-mail / SMS                      |
| Génération locale de mots de passe    | Synchronisation cloud et partage d’espaces      |
| Chiffrement AES-256-GCM applicatif    | Import/export chiffré et révocation de sessions |
| API REST, Oracle JDBC et JavaFX       | Haute disponibilité, TLS natif et CI/CD public  |
| Interface responsive et config `.env` | Audit centralisé et sauvegardes automatisées    |

### 1.3 Contraintes et hypothèses

- **Contraintes** : dépendance directe à Oracle (`1521`), JDK 17 et JavaFX SDK externe, build statique `frontend/dist` à regénérer après chaque modification UI, absence de HTTPS en local, connexion JDBC unique (sans pool) et absence d’outil de migration SQL.
- **Hypothèses à valider (`[Hypothèse à valider]`)** : usage mono-machine ou démonstration académique, création initiale unique de l’administrateur, maintien d’Oracle à moyen terme, machine équipée d’au moins 16 Go de RAM, volumétrie inférieure à quelques milliers d’utilisateurs.

---

## 2. Complication (Problématique et défis)

### 2.1 Limites de la gestion manuelle

Avant PassGenerator, la conservation des identifiants dans des fichiers texte, tableurs ou la mémoire expose à des risques majeurs : protection non uniforme, réutilisation de mots de passe faibles, absence d’isolement par utilisateur, difficulté de mise à jour/suppression et absence de séparation entre administration et usage courant.

### 2.2 Lacunes opérationnelles et risques de sécurité

| Domaine               | Lacune identifiée                                                                                                                                       | Impact / Risque  |
| --------------------- | ------------------------------------------------------------------------------------------------------------------------------------------------------- | ---------------- |
| **Contrôle d’accès**  | Point d’audit critique sur la route racine `/api/admin` (à vérifier/verrouiller) et vérification du rôle uniquement via le claim JWT jusqu’à expiration | Élevé / Critique |
| **Sessions**          | Tokens stockés dans `localStorage` et absence de révocation/rotation des `refreshTokens`                                                                | Élevé            |
| **Protection API**    | HTTP non chiffré (hors loopback), absence de rate limiting, de verrouillage temporaire et de CORS explicite                                             | Élevé            |
| **Chiffrement**       | Clé AES-256 stockée en clair dans `.env`, absence de rotation et risque de perte définitive des secrets en cas de perte de clé                          | Critique         |
| **Base de données**   | Connexion JDBC unique sans pool ni timeouts, absence de migrations versionnées (Flyway/Liquibase) et de pagination                                      | Moyen            |
| **Qualité & Audit**   | Couverture de tests backend limitée (JUnit minimal), aucun test frontend automatisé, absence de journalisation d’audit structurée                       | Élevé            |
| **Gestion d’erreurs** | Risque de divulgation de traces techniques dans certaines réponses HTTP                                                                                 | Moyen            |

### 2.3 Performance, scalabilité et maintenabilité

- **Performance & scalabilité** : l’architecture est conçue pour un usage local mono-instance (port fixe `7000`, URL API en dur, pas de cache ni de pagination sur les listes d’utilisateurs/comptes). À forte charge, la contention sur la connexion JDBC unique devient un goulot d’étranglement.
- **Maintenabilité & UX** : les entités (`Users`, `Accounts`) mélangent modèle métier et requêtes JDBC, ce qui freine les tests unitaires. Côté UX, il manque un indicateur visuel de force de mot de passe, la pagination des tableaux, la protection contre les doubles soumissions et des messages d’erreur uniformisés.

---

## 3. Résolution (Solution proposée)

### 3.1 Concept et correspondance avec les défis

PassGenerator centralise la gestion des identifiants dans une architecture hybride où le **backend Javalin** agit comme unique point d’autorité (validation, authentification JWT, autorisation RBAC, chiffrement AES-256-GCM, persistance Oracle). Le **frontend React** assure l’ergonomie et la génération locale via l’API Web Crypto, tandis que **JavaFX** fournit l’enveloppe bureau sans duplication de code.

| Problème                       | Résolution implémentée            | Mécanisme                                             |
| ------------------------------ | --------------------------------- | ----------------------------------------------------- |
| Identifiants dispersés         | Coffre centralisé par utilisateur | CRUD Oracle filtré par `id_user`                      |
| Mots de passe faibles/exposés  | Générateur fort + chiffrement     | Web Crypto API + AES-256-GCM (`v1:<iv>:<ciphertext>`) |
| Mots de passe maîtres en clair | Hachage robuste                   | BCrypt (`jBCrypt`)                                    |
| Accès non différencié          | Séparation des rôles              | JWT (`token_type = access`) + `id_role`               |
| Déploiement local complexe     | Artefact JAR exécutable           | Build Vite + Maven Shade                              |

### 3.2 Indicateurs de succès (KPIs) et comparaison Existant / Cible

| KPI                                       | Cible                                    | Statut                  |
| ----------------------------------------- | ---------------------------------------- | ----------------------- |
| Temps de démarrage complet                | ≤ 20 s en local                          | `[Hypothèse à valider]` |
| Latence CRUD / Connexion (P95)            | ≤ 300 ms / ≤ 500 ms                      | `[Hypothèse à valider]` |
| Expiration `accessToken` / `refreshToken` | 60 min / 24× l’access token              | Implémenté              |
| Chiffrement des comptes externes          | AES-256-GCM (IV 12 octets, tag 128 bits) | Implémenté              |
| Couverture des tests métier               | ≥ 80 %                                   | `[Hypothèse à valider]` |

| Aspect                       | État actuel (Existant)                   | État cible (Production)                           |
| ---------------------------- | ---------------------------------------- | ------------------------------------------------- |
| Authentification & Sessions  | JWT dans `localStorage`, sans révocation | Rotation/révocation serveur, MFA                  |
| Contrôle d’accès             | Vérification par claim JWT               | Vérification RBAC adossée à Oracle                |
| Persistance                  | Connexion JDBC unique, SQL manuel        | Pool HikariCP + Flyway/Liquibase                  |
| Sécurité transport & secrets | HTTP local + fichier `.env`              | HTTPS/TLS + gestionnaire de secrets (Vault/KMS)   |
| Qualité & Observabilité      | JUnit minimal, logs simples              | Tests unitaires/E2E, OpenAPI, métriques & alertes |

### 3.3 Diagramme de cas d’utilisation (UML)

```mermaid
flowchart LR
    User(("👤<br/>Utilisateur"))
    Admin(("👤<br/>Administrateur"))

    subgraph PassGenerator["PassGenerator"]
        UC_Reg["S'inscrire"]
        UC_Login["Se connecter"]
        UC_Refresh["Actualiser le token"]
        UC_Profile["Consulter son profil"]
        UC_Gen["Générer un mot de passe"]
        UC_Add["Ajouter un compte"]
        UC_Edit["Modifier un compte"]
        UC_Del["Supprimer un compte"]
        UC_List["Consulter ses comptes"]
        UC_Users["Gérer les utilisateurs"]
        UC_Stats["Consulter les statistiques"]
    end

    User --> UC_Reg
    User --> UC_Login
    User --> UC_Refresh
    User --> UC_Profile
    User --> UC_Gen
    User --> UC_Add
    User --> UC_Edit
    User --> UC_Del
    User --> UC_List

    Admin -->|"hérite"| User
    Admin --> UC_Users
    Admin --> UC_Stats
```

> **Note sur les permissions :** l’inscription et la connexion sont publiques. Toutes les opérations sur le profil et les comptes exigent un `accessToken` valide et sont strictement filtrées par `id_user`. Les opérations d’administration exigent en plus `id_role = 1`.

---

## 4. Méthodologie de mise en œuvre (Method)

### 4.1 Technologies et justifications

| Couche          | Stack retenue                                                               | Justification & compromis                                                                                                      |
| --------------- | --------------------------------------------------------------------------- | ------------------------------------------------------------------------------------------------------------------------------ |
| **Backend**     | Java 17, Javalin 6.3.0, Jackson 2.17.2, JJWT 0.13.0, jBCrypt, Dotenv, Maven | Léger et explicite (moins lourd que Spring Boot pour un prototype). Compromis : moins d’automatisation de sécurité par défaut. |
| **Frontend**    | React 19, TypeScript 6, Vite 8, Tailwind CSS 4, Web Crypto API              | Typage strict et build rapide (plus souple qu’Angular).                                                                        |
| **Bureau**      | JavaFX 17.0.21 (`WebView`)                                                  | Réutilise l’UI web sans dupliquer le code. Compromis : SDK externe requis et dépendance au backend démarré.                    |
| **Persistance** | Oracle Database + JDBC (`PreparedStatement`)                                | Intégrité relationnelle forte et apprentissage SQL direct (sans ORM Hibernate). Compromis : empreinte mémoire élevée.          |

### 4.2 Architecture logicielle et Endpoints API

L’application suit une **architecture en couches modulaire** (`Présentation` → `Contrôleurs API` → `Sécurité JWT/AES` → `Entités Métier & JDBC` → `Oracle`), facilitant la lisibilité du projet. _Limite connue_ : les classes métier assurent encore directement la persistance JDBC.

| Méthode  | Endpoint                     | Rôle requis      | Contrôleur        |
| -------- | ---------------------------- | ---------------- | ----------------- |
| `POST`   | `/api/auth/register`         | Public           | `AuthController`  |
| `POST`   | `/api/auth/login`            | Public           | `AuthController`  |
| `POST`   | `/api/auth/refresh`          | `refreshToken`   | `AuthController`  |
| `GET`    | `/api/user/profile`          | `User` / `Admin` | `UserActivities`  |
| `GET`    | `/api/user/accounts`         | `User` / `Admin` | `UserActivities`  |
| `POST`   | `/api/user/accounts`         | `User` / `Admin` | `UserActivities`  |
| `PUT`    | `/api/user/accounts/{id}`    | `User` / `Admin` | `UserActivities`  |
| `DELETE` | `/api/user/accounts/{id}`    | `User` / `Admin` | `UserActivities`  |
| `GET`    | `/api/admin/users`           | `Admin`          | `AdminActivities` |
| `GET`    | `/api/admin/accounts/number` | `Admin`          | `AdminActivities` |
| `PUT`    | `/api/admin/users/{id}`      | `Admin`          | `AdminActivities` |
| `DELETE` | `/api/admin/users/{id}`      | `Admin`          | `AdminActivities` |

### 4.3 Diagramme de classes (UML)

```mermaid
classDiagram
    class Role {
        #int id_role
        #String role_name
        +Role(int id_role, String role_name)
        +int getId_role()
        +String getRole_name()
        +boolean exists()
    }

    class Users {
        #int id_user
        #String email
        #String phone
        #String username
        #String password
        #Date date_created
        +boolean save()
        +boolean update()
        +boolean delete()
        +Users getUserByEmail()
        +Users getUserById(int id)
        +List~Users~ getAllUsers()
        +boolean checkPassword(String password)
        +boolean isAdmin()
    }

    class Accounts {
        -int id_account
        -String account_type
        -String account_username
        -String account_pass
        -Date date_created
        -Date date_updated
        +List~Accounts~ getAllAccountsByUser()
        +Accounts getAccountById()
        +boolean save()
        +boolean update()
        +boolean deleteAccount()
    }

    class JwtService {
        -SecretKey SIGNING_KEY
        -long ACCESS_TOKEN_EXPIRATION_MINUTES
        +String generateAccessToken(Users user)
        +String generateRefreshToken(Users user)
        +boolean validateToken(String token)
        +Claims getClaims(String token)
    }

    class AesGcmService {
        -SecretKey masterKey
        -String TRANSFORMATION
        -int TAG_LENGTH_BITS
        +String encrypt(String plainText)
        +String decrypt(String encryptedPayload)
        +SecretKey loadMasterKeyFromEnvironment()
    }

    class DatabaseConnection {
        -String URL
        -String USER
        -String PASS
        -Connection connection
        +void init()
        +Connection getConnection()
        +boolean testConnection()
        +void close()
    }

    class ApiController {
        +void registerRoutes(Javalin app)
    }

    class AuthController {
        +void registerUser(Context ctx)
        +void loginUser(Context ctx)
        +void refreshToken(Context ctx)
    }

    class UserActivities {
        +void profile(Context ctx)
        +void getUserAccounts(Context ctx)
        +void addAccount(Context ctx)
        +void updateAccount(Context ctx)
        +void deleteAccount(Context ctx)
    }

    class AdminActivities {
        +void getUsers(Context ctx)
        +void getNumberAccounts(Context ctx)
        +void updateUser(Context ctx)
        +void deleteUser(Context ctx)
    }

    Role <|-- Users : hérite
    Users "1" *-- "0..*" Accounts : possède
    Users --> DatabaseConnection : utilise
    Accounts --> DatabaseConnection : utilise
    Accounts --> AesGcmService : chiffre
    AuthController --> JwtService : génère
    AuthController --> Users : authentifie
    UserActivities --> Users : autorise
    UserActivities --> Accounts : gère
    AdminActivities --> Users : administre
    AdminActivities --> Accounts : compte
    ApiController o-- AuthController : enregistre
    ApiController o-- UserActivities : enregistre
    ApiController o-- AdminActivities : enregistre
```

### 4.4 Diagrammes de séquences (UML)

#### a) Authentification et génération de tokens

```mermaid
sequenceDiagram
    actor Utilisateur
    participant React as Interface React
    participant Auth as AuthController
    participant Users as Users
    participant Jwt as JwtService
    participant Oracle as Oracle Database

    Utilisateur->>React: Saisit email et mot de passe
    React->>Auth: POST /api/auth/login
    Auth->>Users: getUserByEmail(email)
    Users->>Oracle: SELECT FROM users WHERE email = ?
    Oracle-->>Users: Enregistrement ou null

    alt Identifiants invalides
        Auth-->>React: 401 Unauthorized
        React-->>Utilisateur: Affiche une erreur générique
    else Mot de passe valide (BCrypt)
        Users-->>Auth: true
        Auth->>Jwt: generateAccessToken / generateRefreshToken
        Jwt-->>Auth: accessToken, refreshToken
        Auth-->>React: 200 OK (tokens)
        React-->>Utilisateur: Accès au tableau de bord
    end
```

#### b) Ajout chiffré d’un compte externe

```mermaid
sequenceDiagram
    actor Utilisateur
    participant React as Interface React
    participant API as UserActivities
    participant Jwt as JwtService
    participant Accounts as Accounts
    participant AES as AesGcmService
    participant Oracle as Oracle Database

    Utilisateur->>React: Soumet un nouveau compte externe
    React->>API: POST /api/user/accounts (Bearer token)
    API->>Jwt: getClaims(token)

    alt Token invalide ou expiré
        API-->>React: 401 Unauthorized
        React-->>Utilisateur: Redirige vers la connexion
    else Token valide
        Jwt-->>API: Claims (id_user, id_role)
        API->>Accounts: save(account_pass)
        Accounts->>AES: encrypt(account_pass)
        AES-->>Accounts: v1:iv:ciphertext
        Accounts->>Oracle: INSERT INTO accounts (id_user, ...)
        Oracle-->>Accounts: id_account
        API-->>React: 201 Created
        React-->>Utilisateur: Liste des comptes actualisée
    end
```

#### c) Suppression administrative et contrôle d’autorisation

```mermaid
sequenceDiagram
    actor Admin as Administrateur
    participant React as Interface React
    participant API as AdminActivities
    participant Jwt as JwtService
    participant Users as Users
    participant Oracle as Oracle Database

    Admin->>React: Demande la suppression d'un utilisateur
    React->>API: DELETE /api/admin/users/{id} (Bearer token)
    API->>Jwt: getClaims(token)

    alt Token absent ou invalide
        API-->>React: 401 Unauthorized
    else Rôle différent de Admin (id_role != 1)
        API-->>React: 403 Forbidden
    else Rôle Admin confirmé
        API->>Users: getUserById(id)
        Users->>Oracle: SELECT FROM users WHERE id_user = ?
        alt Utilisateur introuvable
            API-->>React: 404 Not Found
        else Utilisateur existant
            API->>Users: delete()
            Users->>Oracle: DELETE accounts puis users (transaction)
            Oracle-->>Users: COMMIT
            API-->>React: 200 OK
            React-->>Admin: Liste des utilisateurs mise à jour
        end
    end
```

### 4.5 Étapes de développement

1. **Analyse et base de données** : conception des tables `roles`, `users` et `accounts`, contraintes d’unicité, clés étrangères et indexation (`users.email`, `accounts.id_user`).
2. **Logique métier et sécurité** : hachage BCrypt, génération/validation JWT, chiffrement AES-256-GCM, filtrage strict par `id_user` et transactions pour la suppression en cascade.
3. **Interface utilisateur** : écrans React responsive, formulaires contrôlés, générateur local Web Crypto, gestion du rafraîchissement des tokens et confirmations d’actions.
4. **Tests et documentation** : validation unitaire (JUnit), tests d’intégration/API (isolation horizontale et verticale, erreurs Oracle/AES), lint ESLint et documentation OpenAPI.

---

## 5. Couverture exhaustive & Gouvernance

### 5.1 Sécurité, confidentialité et conformité OWASP

- **Secrets & chiffrement** : séparation stricte entre mots de passe maîtres (BCrypt), secrets stockés (AES-256-GCM), clé AES et secret JWT (actuellement dans `.env` hors Git ; cible : Vault/KMS avec rotation).
- **Mitigations OWASP prioritaires** :
  - _Contrôle d’accès & authentification_ : vérifier le rôle en base à chaque requête sensible, ajouter rate limiting, verrouillage temporaire et rotation/révocation des `refreshTokens`.
  - _Transport & en-têtes_ : imposer HTTPS/TLS 1.2+, CORS explicite et Content Security Policy (CSP) hors usage local.
  - _Validation & audit_ : conserver `PreparedStatement`, centraliser la validation JSON, masquer les exceptions internes et journaliser les événements critiques (connexions, échecs, changements de rôle, suppressions) sans jamais logger de secrets.

### 5.2 Déploiement, sauvegarde et observabilité

- **Environnement actuel** : exécution locale (`JavaFX` → `HTTP 7000 Javalin` → `JDBC 1521 Oracle`, config `.env`).
- **Architecture cible** : `Client` → `Reverse Proxy HTTPS` → `Javalin` (connecté à un gestionnaire de secrets) → `Oracle HA` avec sauvegardes chiffrées, logs centralisés, métriques et alertes.
- **Sauvegarde & observabilité** : sauvegardes Oracle chiffrées et séparées de la clé AES avec tests de restauration périodiques (`[Hypothèse à valider]` : RPO ≤ 24 h, RTO ≤ 4 h). Suivi des latences (P95/P99), taux d’erreur HTTP, erreurs AES/JWT et disponibilité Oracle.

### 5.3 Feuille de route (Roadmap)

| Horizon                    | Actions prioritaires                                                                                                                                                                                                                |
| -------------------------- | ----------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------- |
| **Court terme (0–1 mois)** | Auditer/verrouiller `/api/admin`, centraliser la gestion des exceptions, activer HTTPS via proxy, ajouter rate limiting, révoquer les `refreshTokens`, vérifier le rôle depuis Oracle, ajouter la pagination et des tests frontend. |
| **Moyen terme (1–3 mois)** | Découpler `Controller / Service / Repository`, intégrer HikariCP et Flyway/Liquibase, publier la spécification OpenAPI, ajouter l’audit logging, Docker, un pipeline CI/CD et la rotation des clés AES.                             |
| **Long terme (3–12 mois)** | MFA/SSO, synchronisation multi-appareils, coffres partagés, haute disponibilité Oracle et audits de sécurité réguliers (SAST/DAST).                                                                                                 |

### 5.4 Conclusion

PassGenerator constitue un **prototype académique et démonstratif solide**, illustrant une architecture hybride (JavaFX, React, Javalin, Oracle) sécurisée par BCrypt, JWT et AES-256-GCM. Toutefois, avant toute mise en production exposée, il est indispensable de finaliser le verrouillage de `/api/admin`, le passage à HTTPS, la révocation des sessions, la gestion externe des secrets, le pooling JDBC et l’automatisation des tests et migrations.
