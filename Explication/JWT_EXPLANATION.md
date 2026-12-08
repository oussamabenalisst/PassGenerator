# Explication du système JWT (JSON Web Token) dans le projet PassGenerator

Ce fichier explique le fonctionnement du système d'authentification utilisant JWT dans le backend, les fonctions importantes, la logique d'exécution, et la différence entre Access Token et Refresh Token avec des schémas simplifiés.

---

## 1. Qu'est-ce que le JWT ?

Le **JWT** (JSON Web Token) est un standard ouvert permettant de transmettre des informations de manière sécurisée entre deux parties sous forme d'objet JSON signé numériquement. Un token se compose de trois parties séparées par un point :

```
Header.Payload.Signature
```

| partie | contenu | rôle |
|--------|---------|------|
| **Header** | Type de l'algorithme et type du token | Détermine comment le token a été signé |
| **Payload** | données (Claims) telles que nom d'utilisateur, rôle, heure d'émission, heure d'expiration | Contient les informations à transmettre |
| **Signature** | Signature numérique utilisant une clé secrète | Garantit que le token n'a pas été altéré |

Exemple de forme d'un token :
```
eyJhbGciOiJIUzI1NiJ9.eyJzdWIiOiJhZG1pbiIsImlhdCI6MTY5OTk5OTk5OSwiZXhwIjoxNzAwMDAwMDAwfQ.signature
```

---

## 2. Fichier `JwtService.java` — fonctions importantes

Chemin : `backend/demo/src/main/java/y/utils/JwtService.java`

### Fonctions de création de token :

| fonction | description |
|---------|-------------|
| `generateAccessToken(Users user)` | Crée un token d'accès de courte durée contenant les données de l'utilisateur (nom d'utilisateur, identifiant, rôle) |
| `generateRefreshToken(Users user)` | Crée un token de rafraîchissement de longue durée utilisé pour obtenir un nouvel Access Token sans se reconnecter |

### Fonctions de vérification et d'extraction :

| fonction | description |
|---------|-------------|
| `validateToken(String token)` | Vérifie que le token est valide, non expiré, et signé avec la même clé secrète |
| `extractUsername(String token)` | Extrait le nom d'utilisateur depuis le token |
| `extractIdRole(String token)` | Extrait le rôle de l'utilisateur depuis le token |

---

## 3. Logique d'exécution (Workflow)

### Lors de la connexion (`/api/login`) :

```text
[ Le client envoie nom d'utilisateur et mot de passe ]
              │
              ▼
[ Le backend vérifie la validité des données dans la base de données ]
              │
              ├─ Si les données sont correctes ► Création d'un Access Token et d'un Refresh Token
              │
              ▼
[ Renvoi des deux tokens au client au format JSON ]
              │
              ▼
[ Le client stocke les tokens (par exemple dans LocalStorage ou un HttpOnly Cookie) ]
```

### Lors de l'accès à une route protégée (par exemple `/api/profile`) :

```text
[ Le client envoie une requête avec l'en-tête Authorization: Bearer <token> ]
              │
              ▼
[ Le backend extrait le token de l'en-tête ]
              │
              ▼
[ Appel de validateToken(token) pour vérifier sa validité ]
              │
              ├─ Si le token est valide ► Extraction des données et autorisation d'accès
              │
              └─ Si le token est invalide ou expiré ► Rejet de la requête avec le code 401 Unauthorized
```

---

## 4. Différence entre Access Token et Refresh Token

| caractéristique | Access Token | Refresh Token |
|----------------|-------------|---------------|
| **Durée** | Courte (par exemple 60 minutes) | Longue (plusieurs jours ou semaines) |
| **But** | Accès aux routes protégées de l'API | Obtenir un nouvel Access Token quand celui-ci expire |
| **Stockage** | Mémoire du navigateur ou cookie de courte durée | Cookie sécurisé ou base de données côté serveur |
| **Envoi** | Envoyé avec chaque requête API | Envoyé uniquement pour demander un nouveau token |

### Relation entre les deux :

```text
[ Connexion ]
      │
      ▼
[ Création Access Token + Refresh Token ]
      │
      ├─ L'Access Token est utilisé pour chaque requête API jusqu'à son expiration
      │
      └─ Le Refresh Token est stocké en sécurité et utilisé uniquement lorsque l'Access Token expire
            │
            ▼
      [ Nouvelle requête avec le Refresh Token ]
            │
            ▼
      [ Le backend vérifie le Refresh Token ]
            │
            ├─ Valide ► Émission d'un nouvel Access Token
            │
            └─ Invalide ou expiré ► Forcer l'utilisateur à se reconnecter
```

### Schéma de chronologie :

```text
Temps ►
─────────────────────────────────────────────────────────────────────────────────►

Connexion ──► [Access Token : valide 60 min] ──► [expiré]
                            │                           │
                            │                           ▼
                            │              [Utilisation du Refresh Token pour obtenir un nouvel Access Token]
                            │                           │
                            ▼                           ▼
[Chaque requête API porte l'Access Token]     [Renouvellement de session sans reconnexion]
```

---

## 5. Avantages de cette méthode (pourquoi utiliser le JWT ?)

| avantage | explication |
|----------|-------------|
| **Sans état (Stateless)** | Le backend n'a pas besoin de stocker les sessions en mémoire ou en base de données. Toutes les informations sont dans le token lui-même. |
| **Évolutif (Scalable)** | Le backend peut être déployé sur plusieurs serveurs sans avoir à partager l'état des sessions entre eux. |
| **Signature numérique sécurisée** | Toute modification des données du token entraîne un échec de la vérification de la signature. |
| **Réduction des requêtes vers la base de données** | À chaque requête, le backend extrait les données de l'utilisateur directement depuis le token au lieu d'interroger la base de données. |
| **Prise en charge de plusieurs clients** | Le même token peut fonctionner avec l'interface web (React), l'application de bureau (JavaFX) et les applications mobiles. |

---

## 6. Structure des fichiers liés

```
backend/demo/src/main/java/y/
├── utils/
│   ├── DatabaseConnection.java   # Connexion à la base de données
│   └── JwtService.java           # Création et vérification du token
├── controllers/
│   ├── ApiController.java        # Enregistrement de toutes les routes API dont /api/login et /api/profile
│   └── AuthController.java       # Logique de connexion et récupération du profil
└── classes/
    └── Users.java                # Modèle utilisateur et fonctions d'enregistrement et de recherche
```

---

## 7. Exemple d'utilisation du token dans l'interface utilisateur (Frontend)

Après la connexion, le navigateur stocke le token et l'envoie avec chaque requête :

```javascript
// Connexion et récupération du token
const response = await fetch('http://localhost:7000/api/login', {
  method: 'POST',
  headers: { 'Content-Type': 'application/json' },
  body: JSON.stringify({ username: 'admin', password: 'password' })
});
const data = await response.json();
localStorage.setItem('token', data.token);

// Accès à une route protégée
const profile = await fetch('http://localhost:7000/api/profile', {
  headers: { 'Authorization': 'Bearer ' + localStorage.getItem('token') }
});
```

---

## 8. Résumé du flux des données

```
[ Client ] ── requête login ──> [ Backend ]
      │                         │
      │          vérifie username/password dans la DB
      │                         │
      │        <── renvoie Access Token + Refresh Token
      │
      │── requête avec Bearer Token ──> [ Backend ]
      │                         │
      │         vérifie validateToken(token)
      │                         │
      │         <── renvoie les données protégées
```

---

> **Remarque :** Le fichier `backend/demo/.env` doit contenir les variables suivantes pour que le JWT fonctionne correctement :
> - `JWT_SECRET` — Clé secrète pour signer le token (préférablement 32 caractères ou plus)
> - `JWT_EXPIRATION` — Durée de validité de l'Access Token en minutes (par défaut 60)
