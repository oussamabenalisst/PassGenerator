# JWT dans PassGenerator

Ce document explique le fonctionnement des JSON Web Tokens (JWT) dans le backend de PassGenerator, en particulier le service `JwtService`, la connexion et la route du profil.

## 1. Qu'est-ce qu'un JWT ?

Un JWT est un jeton qui transporte des informations appelées *claims*. Sa forme habituelle comporte trois parties encodées en Base64URL et séparées par des points :

```text
header.payload.signature
```

- **Header** : indique le type du jeton et l'algorithme de signature.
- **Payload** : contient les claims, par exemple l'identifiant de l'utilisateur et les dates d'émission et d'expiration.
- **Signature** : permet au serveur de vérifier que le jeton a été signé avec la clé attendue et que son contenu n'a pas été modifié.

La signature ne chiffre pas le payload. Toute personne qui possède le jeton peut généralement en décoder le contenu. Il ne faut donc jamais y placer un mot de passe, une clé secrète ou une autre donnée confidentielle.

## 2. JWT dans le projet

Le code principal se trouve dans `backend/demo/src/main/java/y/utils/JwtService.java`.

### Claims générés

`generateAccessToken(Users user)` et `generateRefreshToken(Users user)` créent des jetons contenant :

| Claim | Signification |
|---|---|
| `sub` | Nom d'utilisateur, utilisé comme sujet du JWT |
| `id_user` | Identifiant de l'utilisateur |
| `id_role` | Identifiant du rôle |
| `username` | Nom d'utilisateur |
| `token_type` | `access` ou `refresh` |
| `iat` | Date d'émission |
| `exp` | Date d'expiration |

Les deux types de jeton sont signés avec la même clé configurée dans `JWT_SECRET`. Le type permet aux routes protégées de refuser un refresh token à la place d'un access token.

### Création et vérification

- `generateAccessToken(...)` crée un jeton d'accès.
- `generateRefreshToken(...)` crée un jeton de rafraîchissement.
- `getClaims(token)` vérifie la signature et l'expiration avant de retourner les claims. Un jeton mal signé, mal formé ou expiré provoque une exception JWT.
- `validateToken(token)` retourne `false` pour un jeton vide ou invalide. Cette méthode vérifie la validité cryptographique et temporelle, mais ne vérifie pas le type d'usage du jeton.

La signature est construite avec une clé HMAC via JJWT. La taille minimale de clé est imposée par la bibliothèque; pour HMAC-SHA-256, il faut au moins 32 octets.

## 3. Configuration

Le backend lit les variables suivantes depuis l'environnement ou le fichier `backend/demo/.env` :

```dotenv
JWT_SECRET=<secret aleatoire d'au moins 32 octets>
JWT_EXPIRATION=60
```

- `JWT_SECRET` est obligatoire. Le backend ne doit pas utiliser une clé secrète par défaut. Gardez cette valeur confidentielle et ne la versionnez pas dans Git.
- `JWT_EXPIRATION` est un nombre strictement positif de **minutes** pour l'access token. La valeur par défaut est `60`.
- Le refresh token a une durée de vie égale à 24 fois cette durée. Avec `JWT_EXPIRATION=60`, il expire après 24 heures.

Une clé absente ou trop courte empêche la création de la clé de signature. Une durée non numérique ou inférieure ou égale à zéro empêche la configuration de la durée de validité.

## 4. Flux d'authentification actuel

Les routes sont enregistrées dans `ApiController` :

| Méthode | Route | Fonction |
|---|---|---|
| `POST` | `/api/auth/register` | Enregistre un utilisateur et retourne les deux jetons si l'opération réussit |
| `POST` | `/api/auth/login` | Vérifie l'adresse e-mail et le mot de passe, puis retourne les deux jetons |
| `GET` | `/api/user/profile` | Retourne les informations du profil et les comptes de l'utilisateur authentifié |

Les réponses réussies de connexion et d'inscription contiennent `accessToken` et `refreshToken`.

### Appel de la route du profil

Le client envoie l'access token dans l'en-tête HTTP :

```http
Authorization: Bearer <accessToken>
```

Le traitement de `/api/user/profile` est le suivant :

1. Vérifier la présence de l'en-tête et du schéma `Bearer`.
2. Vérifier la signature et l'expiration en analysant le JWT.
3. Vérifier que `token_type` vaut `access`.
4. Vérifier que `id_user` est un identifiant numérique positif représentable par le backend.
5. Rechercher l'utilisateur en base de données à partir de cet identifiant.
6. Retourner les informations de profil et les comptes trouvés.

Un en-tête ou un jeton invalide, expiré ou de type `refresh` reçoit une réponse `401 Unauthorized`. Si l'identifiant est valide mais que l'utilisateur n'existe plus, la route retourne `404 Not Found`.

La base de données reste consultée pour charger le profil et les comptes. Le jeton porte l'identité signée, mais ne remplace donc pas cette lecture.

## 5. Access token et refresh token

| | Access token | Refresh token |
|---|---|---|
| Claim `token_type` | `access` | `refresh` |
| Durée | `JWT_EXPIRATION` minutes | 24 fois la durée de l'access token |
| Usage actuel | Accepté par la route du profil | Émis par le backend, mais ne doit pas être utilisé pour accéder au profil |

Le backend actuel émet un refresh token, mais ne fournit pas encore de route permettant de l'échanger contre un nouvel access token. Le renouvellement automatique décrit dans certains flux JWT n'est donc pas implémenté dans cette application.

## 6. Exemple d'utilisation

Connexion avec une adresse e-mail et un mot de passe :

```http
POST /api/auth/login
Content-Type: application/json

{
  "email": "utilisateur@example.com",
  "password": "<mot-de-passe>"
}
```

La réponse contient notamment :

```json
{
  "status": "success",
  "accessToken": "<JWT>",
  "refreshToken": "<JWT>"
}
```

Récupération du profil avec l'access token :

```http
GET /api/user/profile
Authorization: Bearer <accessToken>
```

Ne transmettez pas le refresh token à cette route. Côté client, protégez les jetons contre le vol; le stockage en mémoire ou un cookie `HttpOnly`, `Secure` et `SameSite` correctement configuré est généralement préférable à `localStorage` lorsque le contexte de l'application le permet.

## 7. Points de sécurité à retenir

- Le payload d'un JWT signé est lisible : la signature garantit son intégrité, pas sa confidentialité.
- Le serveur doit vérifier la signature et l'expiration avant d'utiliser les claims.
- Une route doit contrôler le type du jeton attendu; la seule vérification cryptographique ne distingue pas un access token d'un refresh token.
- `id_user` provenant du jeton est utilisé après vérification de la signature; les informations actuelles du compte sont relues en base de données.
- La clé secrète doit être forte, conservée hors du dépôt et identique sur les instances qui doivent vérifier les mêmes jetons.
- Un JWT reste utilisable jusqu'à son expiration, sauf si l'application ajoute un mécanisme de révocation ou vérifie un état côté serveur.
