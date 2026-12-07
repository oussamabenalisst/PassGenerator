# Fonctionnement des fonctions de connexion à la base de données — PassGenerator

Ce fichier explique chaque fonction de la classe `y.utils.DatabaseConnection` et comment la connexion à la base de données Oracle fonctionne lors du démarrage du backend.

## Emplacement de la classe

`backend/demo/src/main/java/y/utils/DatabaseConnection.java`

## Champs statiques de la classe

```java
private static final Dotenv dotenv = Dotenv.configure().ignoreIfMissing().load();
private static final String URL = "jdbc:oracle:thin:@" + ...;
private static final String USER = dotenv.get("DB_USERNAME", "");
private static final String PASS = dotenv.get("DB_PASSWORD", "");
private static Connection connection;
```

- `dotenv` : lit le fichier `backend/demo/.env` et récupère les variables d'environnement (`DB_HOST`, `DB_PORT`, `DB_SERVICE_NAME`, `DB_USERNAME`, `DB_PASSWORD`).
- `URL` : lien de connexion JDBC vers la base de données Oracle au format `jdbc:oracle:thin:@host:port/service`.
- `USER` et `PASS` : nom d'utilisateur et mot de passe provenant de `.env`.
- `connection` : variable statique qui conserve la connexion ouverte pendant toute la durée de vie du backend.

---

## Fonctions et leur fonctionnement

### 1. `init()` — Initialisation et ouverture de la connexion au démarrage

```java
public static void init() {
    try {
        connection = DriverManager.getConnection(URL, USER, PASS);
        System.out.println("Database connection established and kept open.");
    } catch (SQLException e) {
        System.err.println("Database connection failed: " + e.getMessage());
        connection = null;
    }
}
```

**Ce qu'elle fait :**

- Ouvre une connexion unique et permanente vers Oracle en utilisant `DriverManager.getConnection`.
- Si la connexion réussit, le message `Database connection established and kept open.` est affiché dans la console.
- Si la connexion échoue, le message d'erreur est affiché dans la console et `connection` est réglé à `null`.

**Quand elle est appelée :** Une seule fois au démarrage du backend dans `App.java`, après l'enregistrement des routes API.

---

### 2. `getConnection()` — Retourner la connexion ouverte

```java
public static Connection getConnection() {
    if (connection == null) {
        try { init(); } catch (Exception e) { ... }
    }
    if (connection != null) {
        try {
            if (connection.isClosed()) { init(); }
        } catch (SQLException e) { init(); }
    }
    return connection;
}
```

**Ce qu'elle fait :**

- Si la connexion est `null` (non encore ouverte), elle appelle `init()` pour l'ouvrir.
- Si la connexion existe mais est fermée (`isClosed()`), elle appelle `init()` pour la rouvrir.
- Retourne l'objet `Connection` ouvert pour permettre l'exécution de requêtes SQL (insérer des données, récupérer des données, etc.).

**Quand elle est appelée :** Dans n'importe quelle partie du backend qui a besoin d'interagir avec la base de données.

---

### 3. `testConnection()` — Tester l'état de la connexion

```java
public static boolean testConnection() {
    try {
        getConnection();
        return connection != null && !connection.isClosed();
    } catch (Exception e) {
        System.err.println("Database connection error: " + e.getMessage());
        return false;
    }
}
```

**Ce qu'elle fait :**

- Appelle `getConnection()` pour s'assurer qu'une connexion est ouverte.
- Retourne `true` si la connexion existe et n'est pas fermée.
- Retourne `false` si la connexion est manquante ou fermée, avec affichage de la raison de l'erreur dans la console.

**Quand elle est appelée :** Lors de l'appel à l'API `GET /api/db/test` pour vérifier l'état de la connexion.

---

### 4. `close()` — Fermer la connexion

```java
public static void close() {
    if (connection != null) {
        try { connection.close(); } catch (SQLException ignored) {}
        connection = null;
    }
}
```

**Ce qu'elle fait :**

- Ferme la connexion ouverte actuellement si elle existe.
- Règle `connection` à `null` après la fermeture.

**Quand elle est appelée :** Lors de l'arrêt du backend ou pour couper la connexion manuellement.

---

## Déroulement du démarrage du backend (schéma de flux)

```text
[ Démarrage du backend : java -cp ... y.App ]
                  │
                  ▼
[ App.main() démarre Javalin sur le port 7000 ]
                  │
                  ▼
[ ApiController.registerRoutes(app) ]
                  │
                  ▼
[ DatabaseConnection.init() ]  ← Ouverture de la connexion permanente avec Oracle
                  │
                  ├─ Succès → console : "Database connection established and kept open."
                  │
                  └─ Échec → console : "Database connection failed: ..."
                  │
                  ▼
[ System.out.println("Database connection: connected / error") ]
                  │
                  ▼
[ Le serveur est prêt à recevoir des requêtes sur http://localhost:7000 ]
```

## Schéma d'utilisation de la connexion dans une requête API

```text
[ Requête du client (Frontend / Desktop Launcher) ]
                  │
                  ▼
[ Contrôleur API (ex: DatabaseController) ]
                  │
                  ▼
[ DatabaseConnection.getConnection() ]
                  │
                  ├─ Si la connexion est null ou fermée → appel de init() pour l'ouvrir à nouveau
                  │
                  ▼
[ Exécution d'une requête SQL avec l'objet Connection retourné ]
                  │
                  ▼
[ Retour du résultat au client sous forme de JSON ]
                  │
                  ▼
[ La connexion reste ouverte pour les requêtes suivantes ]
```

## Schéma de test du parcours `GET /api/db/test`

```text
[ curl http://localhost:7000/api/db/test ]
                  │
                  ▼
[ DatabaseController.testConnection(ctx) ]
                  │
                  ▼
[ DatabaseConnection.testConnection() ]
                  │
                  ├─ getConnection() réussi et non fermé
                  │      │
                  │      ▼
                  │   ctx.json({"status":"connected","message":"..."})
                  │
                  └─ Échec ou connexion fermée
                         │
                         ▼
                    ctx.status(500).json({"status":"error","message":"..."})
```

---

## Explication générale

Lorsque le backend est démarré (`y.App`), une connexion unique et permanente est ouverte avec la base de données Oracle via JDBC et est conservée dans une variable statique (`static Connection`) pendant toute la durée de vie du serveur. Cela signifie que le backend n'ouvre pas une nouvelle connexion pour chaque requête, mais réutilise la même connexion ouverte, ce qui accélère les performances et permet un traitement continu de la base de données (insérer des données, récupérer des données, les mettre à jour, etc.).

Si la connexion est coupée pour une raison quelconque, la fonction `getConnection()` le détecte automatiquement et rouvre la connexion via `init()`. Il est possible de vérifier l'état de la connexion à tout moment via le parcours `GET /api/db/test` qui retourne `{"status":"connected"}` ou `{"status":"error"}`.

Le fichier `backend/demo/.env` doit exister et contenir des informations de connexion valides pour la base de données Oracle pour que la connexion réussisse.
