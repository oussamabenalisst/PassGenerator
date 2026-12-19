# Mécanisme Access Token / Refresh Token (Backend uniquement)

Ce document décrit le comportement actuel du backend du projet PassGenerator, sans logique frontend.

## Composants concernés

- `backend/demo/src/main/java/y/utils/JwtService.java`
  - Génère des JWT signés en HMAC (`JWT_SECRET`).
  - Claims ajoutés : `sub=username`, `id_user`, `id_role`, `username`, `token_type`.
  - `token_type` vaut `access` ou `refresh`.
  - Durée de vie : Access = `JWT_EXPIRATION` minutes, Refresh = `JWT_EXPIRATION * 24` minutes.
  - `getClaims(token)` vérifie la signature + l'expiration (`exp`) via jjwt ; en cas d'échec, une `JwtException` est levée.
- `backend/demo/src/main/java/y/controllers/Auth.java`
  - `RegisterUser` / `LoginUser` : renvoient `accessToken` + `refreshToken`.
  - `RefreshToken` : reçoit un refresh token et émet une nouvelle paire de tokens.
- `backend/demo/src/main/java/y/controllers/UserActivities.java`
  - Chaque endpoint protégé lit `Authorization: Bearer <token>`, le valide et refuse si `token_type` n'est pas `access`.
- `backend/demo/src/main/java/y/controllers/ApiController.java`
  - Enregistre les routes : `/api/auth/register`, `/api/auth/login`, `/api/auth/refresh` + routes `/api/user/*`.

## Principe

- **Access Token** : envoyé avec chaque requête protégée. Courte durée de vie. Le backend ne lui fait confiance qu'après validation.
- **Refresh Token** : ne donne pas accès aux ressources. Son seul rôle est d'appeler `/api/auth/refresh` pour obtenir une nouvelle paire de tokens.
- **Le backend ne fait pas de refresh automatique**. Quand l'access token expire, le backend rejette la requête avec `401`. C'est le client (consommateur de l'API) qui décide d'appeler le refresh puis de rejouer la requête.

## Pourquoi le backend ne peut pas « rafraîchir automatiquement » pendant une requête protégée ?

1. La requête protégée ne transporte que l'access token (header `Authorization`).
2. Le refresh token n'est pas présent dans cette requête, et le backend ne le stocke pas en base (JWT stateless).
3. Le code distingue les types : les endpoints protégés acceptent uniquement `token_type=access` ; un refresh token envoyé à la place est refusé.
4. Le seul résultat possible côté endpoint protégé, quand l'access token est expiré, est donc : `401 Unauthorized`.

## Séquence 1 : requête protégée avec un Access Token expiré

```mermaid
sequenceDiagram
    autonumber
    participant C as Client API
    participant U as UserActivities (/api/user/*)
    participant J as JwtService

    C->>U: GET /api/user/profile\nAuthorization: Bearer <access_expire>
    U->>U: Extraction du token Bearer
    U->>J: getClaims(token)
    J-->>U: JwtException (expiré/signature invalide)
    U-->>C: 401 {"status":"error","message":"Unauthorized"}

    Note over C,U: Le backend ne renouvelle rien ; il rejette seulement la requête.
    Note over C: Le client décide d'appeler /api/auth/refresh
```

## Séquence 2 : refresh puis nouvelle tentative

```mermaid
sequenceDiagram
    autonumber
    participant C as Client API
    participant A as Auth (/api/auth/refresh)
    participant J as JwtService
    participant DB as Users/DB
    participant U as UserActivities (/api/user/*)

    C->>A: POST /api/auth/refresh\n{"refreshToken":"<refresh_valide>"}
    A->>J: getClaims(refreshToken)
    J-->>A: Claims OK (signature + exp valides)
    A->>A: Vérifie token_type == "refresh"
    A->>DB: getUserById(id_user)
    DB-->>A: User
    A->>J: generateAccessToken(user)
    A->>J: generateRefreshToken(user)
    A-->>C: 200 {"status":"success",\n"accessToken":"<nouvel_access>",\n"refreshToken":"<nouveau_refresh>"}

    C->>U: GET /api/user/profile\nAuthorization: Bearer <nouvel_access>
    U->>J: getClaims(nouvel_access)
    J-->>U: Claims OK
    U->>U: Vérifie token_type == "access"
    U-->>C: 200 données profil
```

## Séquence 3 : échec du refresh

```mermaid
sequenceDiagram
    autonumber
    participant C as Client API
    participant A as Auth (/api/auth/refresh)
    participant J as JwtService

    alt refreshToken manquant
        C->>A: POST /api/auth/refresh {}
        A-->>C: 400 {"message":"refreshToken is required"}
    else refreshToken expiré/signature invalide
        C->>A: POST /api/auth/refresh {"refreshToken":"<invalide>"}
        A->>J: getClaims(refreshToken)
        J-->>A: JwtException / IllegalArgumentException
        A-->>C: 401 {"message":"Invalid or expired refresh token"}
    else token_type n'est pas refresh
        C->>A: POST /api/auth/refresh {"refreshToken":"<access_token>"}
        A->>J: getClaims(token)
        J-->>A: Claims OK
        A->>A: token_type != "refresh"
        A-->>C: 401 {"message":"Invalid token type"}
    else utilisateur introuvable
        C->>A: POST /api/auth/refresh {"refreshToken":"<refresh_valide>"}
        A->>J: getClaims(refreshToken)
        J-->>A: Claims OK
        A->>A: utilisateur introuvable
        A-->>C: 401 {"message":"User not found"}
    end

    Note over C: En cas de 401 sur le refresh, le client doit terminer la session et demander une nouvelle connexion.
```

## Diagramme d'état (vue backend)

```mermaid
stateDiagram-v2
    [*] --> SansAuth: Aucun token
    SansAuth --> Authentifie: login/register réussi\n(émission access + refresh)

    Authentifie --> RequeteAutorisee: requête protégée + access valide
    RequeteAutorisee --> Authentifie: 200 OK

    Authentifie --> AccessExpire: requête protégée + access expiré/invalide
    AccessExpire --> Authentifie: client appelle /refresh\n+ refresh valide\n(nouvelle paire émise)
    AccessExpire --> SansAuth: refresh expiré/invalide/refusé

    Authentifie --> SansAuth: fin de session côté client
```

## Ce qui se passe dans le code (requête protégée)

Exemple : `GET /api/user/profile`

1. `UserActivities.profile` vérifie la présence de `Authorization: Bearer ...`.
2. Il appelle `JwtService.getClaims(token)`.
   - jjwt vérifie la signature (`JWT_SECRET`) et l'expiration (`exp`).
   - Si le token est expiré : une exception (sous-type de `JwtException`) est levée.
3. Le code capture `JwtException` et renvoie `401 Unauthorized`.
4. Si le token est décodé mais que `token_type != access`, il renvoie `401`.
5. Si l'access token est valide : il extrait `id_user` et renvoie les données utilisateur.

**Point clé :** l'étape (3) signifie « rejeter la requête », pas « effectuer un refresh ».

## Contrat de l'endpoint de refresh (actuel)

- **URL :** `POST /api/auth/refresh`
- **Body :**
  ```json
  { "refreshToken": "<jwt-refresh-token>" }
  ```
- **Succès 200 :**
  ```json
  {
    "status": "success",
    "message": "Token refreshed successfully",
    "accessToken": "<new-access>",
    "refreshToken": "<new-refresh>"
  }
  ```
- **Erreurs :**
  - `400` si `refreshToken` est manquant.
  - `401` si le token est expiré/invalide, si son type n'est pas `refresh`, ou si l'utilisateur n'existe pas.
  - `500` en cas d'erreur inattendue.

## Notes sur le comportement actuel

- L'endpoint de refresh applique une **rotation** : un nouveau refresh token est renvoyé à chaque refresh (le client doit remplacer l'ancien).
- La validation est stateless : il n'y a pas de table de sessions/blacklist pour les refresh tokens dans le code actuel ; tout refresh token signé et non expiré reste accepté jusqu'à son expiration.
- `JwtService.validateToken()` existe mais n'est pas utilisée par les routes ; les routes utilisent directement `getClaims()`.
