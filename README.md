# Exigences de création du projet (Java + JDBC + Oracle + Nest.js)
- premier version (demo) / sujet /  authentification 

Ce document présente les prérequis essentiels, les packages standards intégrés, les bibliothèques externes ainsi que l'architecture recommandée pour développer une application combinant **Java (JDBC)** pour l'accès direct à la base de données **Oracle**, et **Nest.js** en tant que couche de services/API (BFF) communiquant avec l'interface utilisateur via **Chromium**.

## 1\. Prérequis système (System Prerequisites)

* **Système d'exploitation :** Windows 10/11, Linux ou macOS.
* **Mémoire vive (RAM) :** **8 Go** minimum recommandés (de préférence **16 Go** pour exécuter simultanément Oracle, Java, Node/Nest.js et Chromium confortablement durant le développement).
* **Java Development Kit (JDK) :** Version **JDK 21 (LTS)** ou **JDK 17 (LTS)**.
* **Node.js \& npm :** Version **Node.js 20 LTS** ou plus récente (pour exécuter le framework **Nest.js**).
* **Outil de gestion de projet Java :** **Maven** ou **Gradle**.
* **Système de contrôle de version :** **Git**.

## 2\. Couche base de données (Database Layer — Oracle)

* **Serveur de base de données :**

  * **Oracle Database Free (23ai)** ou **Oracle Database Express Edition (XE)** pour le développement local.
* **Outils d'administration et de requêtage :**

  * **Oracle SQL Developer** ou **DBeaver** (pour créer les tables telles que `EMPLOYEES`, gérer les utilisateurs et tester les requêtes SQL).
* **Informations de connexion requises :**

  * Hôte et port : `localhost:1521`
  * Nom du service ou identifiant : `Service Name` (ex. `FREEPDB1`) ou `SID` (ex. `XE`).
  * Identifiants de connexion : `Username` et `Password`.

## 3\. Couche d'accès aux données (Data Access Layer — Java + JDBC)

### A. Packages standards intégrés à Java (JDK Built-in Packages — aucune installation externe requise)

* **`java.sql` :** Package fondamental de JDBC ; fournit les interfaces et classes principales pour la connexion et l'exécution des requêtes (`Connection`, `DriverManager`, `PreparedStatement`, `CallableStatement`, `ResultSet`, `SQLException`).
* **`javax.sql` :** Extension standard de JDBC pour la gestion des sources de données et des pools de connexions (`DataSource`, `RowSet`, `ConnectionPoolDataSource`).
* **`java.math` :** Fournit la classe `BigDecimal` pour manipuler avec précision les montants financiers et les salaires dans les colonnes `NUMBER` d'Oracle sans erreurs d'arrondi.
* **`java.time` :** Fournit `LocalDate`, `LocalDateTime` et `OffsetDateTime` pour une gestion moderne des dates et heures (`DATE`, `TIMESTAMP`) sous Oracle.
* **`com.sun.net.httpserver` :** Serveur HTTP léger intégré au JDK permettant de créer des points de terminaison (endpoints) locaux sans framework lourd.

### B. Bibliothèques externes requises en Java (`pom.xml` / `build.gradle`)

* **`ojdbc11` (`com.oracle.database.jdbc:ojdbc11`) :** Pilote (Driver) officiel d'Oracle permettant de relier les interfaces `java.sql` à la base de données Oracle.
* **`jackson-databind` (`com.fasterxml.jackson.core:jackson-databind`) :** Permet de convertir des objets Java (tels que `Employee`) en `JSON` et inversement.
* **`jackson-datatype-jsr310` (`com.fasterxml.jackson.datatype:jackson-datatype-jsr310`) :** Assure la prise en charge fluide de la sérialisation des types `java.time` (`LocalDate`, `LocalDateTime`) en `JSON`.
* **`HikariCP` (`com.zaxxer:HikariCP`)** *(optionnel — recommandé pour les projets plus importants)* : Gestion performante du pool de connexions (`Connection Pooling`) au-dessus de `javax.sql.DataSource`.
* **`SLF4J` (`org.slf4j:slf4j-api`)** *(optionnel)* : Pour la journalisation propre des erreurs et opérations (`Logging`) à la place de `System.out` et `printStackTrace`.

### C. Architecture logicielle recommandée (POO / OOP)

* `Model / Entity` : Classes représentant les tables (ex. `Employee`).
* `Repository Interface` : Interfaces définissant les opérations (`findAll`, `findById`, `save`, `update`, `delete`).
* `OracleRepository Implementation` : Classes exécutant les requêtes `java.sql` à l'aide de `PreparedStatement` et `try-with-resources`.

## 4\. Couche services et API (API / Gateway Layer — Nest.js)

**Nest.js** agit comme un intermédiaire structuré entre l'interface utilisateur et le service Java, en assurant le routage et la validation des données.

* **Packages principaux de Nest.js :**

  * `@nestjs/core`, `@nestjs/common` et `@nestjs/platform-express` (installés automatiquement via **Nest CLI**).
  * `reflect-metadata` et `rxjs`.
* **Bibliothèques de communication et de validation :**

  * **`@nestjs/axios` et `axios`** *(ou l'API `fetch` intégrée à Node.js 20+)* : Pour envoyer des requêtes HTTP depuis Nest.js vers le service Java local.
  * **`class-validator` et `class-transformer` :** Pour valider les données entrantes depuis l'interface (`DTO Validation`) avant de les transmettre à Java.
  * **`@nestjs/config` :** Pour gérer les variables d'environnement (`.env`) telles que les numéros de ports (`Ports`).

## 5\. Couche interface utilisateur et fenêtre Desktop (Frontend \& Chromium)

* **Technologies Frontend :**

  * **HTML5 / CSS3 / JavaScript (ou TypeScript)** pour concevoir les écrans, tableaux et formulaires (ou utilisation de **React / Vite**).
* **Moteur de rendu Desktop (Chromium Host) :**

  * **JCEF (Java Chromium Embedded Framework)** ou **JxBrowser** pour intégrer l'interface web directement dans une fenêtre d'application de bureau.
* **Outils de débogage et de développement :**

  * **Chromium DevTools** pour inspecter les requêtes réseau (`Network`) et vérifier l'intégrité des échanges `JSON`.

## 6\. Flux des données entre les couches (Architecture Flow)

```text
\[Interface utilisateur dans Chromium]
          │  (HTTP / JSON - fetch)
          ▼
\[Serveur Nest.js (Controllers \& Services)]
          │  (Local HTTP / JSON)
          ▼
\[Application Java (Modèles POO + java.sql / javax.sql)]
          │  (Pilote JDBC - ojdbc11)
          ▼
\[Base de données Oracle]
```

## 7\. Liste de vérification rapide avant de démarrer (Checklist)

* \[ ] Installer **JDK 21** et vérifier le fonctionnement via la commande `java -version`.
* \[ ] Installer **Node.js** et **Nest CLI**, puis vérifier via `nest --version`.
* \[ ] Démarrer **Oracle Database** et s'assurer que le *Listener* est actif sur le port `1521`.
* \[ ] Créer une table de test dans Oracle (ex. `EMPLOYEES`) et tester la connexion avec `java.sql` et `ojdbc11`.
* \[ ] Connecter un premier point de terminaison (`GET /employees`) depuis Oracle $\\rightarrow$ Java $\\rightarrow$ Nest.js $\\rightarrow$ Interface.

