# Service AES-GCM : `AesGcmService.java`

## But général

La classe `AesGcmService` fournit un chiffrement authentifié pour les chaînes de
texte avec AES-256 en mode GCM. Elle charge une clé maître de 256 bits depuis la
variable d'environnement `Key` ou depuis le fichier `backend/demo/.env`, chiffre
les données en texte clair et déchiffre les données chiffrées tout en détectant
les clés incorrectes ou les données modifiées.

La classe contient :

- un constructeur ;
- `loadMasterKeyFromEnvironment()` ;
- `fromEnvironment()` ;
- `encrypt(String plainText)` ;
- `decrypt(String encryptedPayload)`.

## Constructeur : `AesGcmService(SecretKey masterKey)`

### Fonction

Crée un service AES-GCM à partir d'une clé maître. Cette clé doit être une clé AES
dont la valeur encodée contient exactement 32 octets, soit 256 bits.

### Explication du code

1. `if (masterKey == null || !"AES".equalsIgnoreCase(masterKey.getAlgorithm()))`
   vérifie qu'une clé a été fournie et qu'il s'agit d'une clé AES.
2. `byte[] encodedKey = masterKey.getEncoded();`
   récupère les octets bruts de la clé.
3. `if (encodedKey == null)` refuse les clés qui ne permettent pas d'obtenir leurs
   octets encodés.
4. `if (encodedKey.length != KEY_LENGTH_BYTES)` refuse les clés qui ne contiennent
   pas exactement 32 octets.
5. `byte[] keyCopy = encodedKey.clone();` copie la clé afin que le service ne
   dépende pas directement des octets modifiables détenus par l'appelant.
6. `new SecretKeySpec(keyCopy, "AES")` crée une clé AES standard pour l'API
   cryptographique Java.
7. Le bloc `finally` appelle `Arrays.fill(keyCopy, (byte) 0)`, qui remplace tous
   les octets de la copie temporaire par des zéros après la création de la clé.

## Méthode statique : `loadMasterKeyFromEnvironment()`

### Fonction

Lit la clé de 256 bits encodée en Base64 nommée `Key` dans l'environnement du
processus ou dans le fichier `.env` du projet, vérifie sa validité et la retourne
sous forme de `SecretKey` AES.

### Explication du code

1. `String encodedKey = System.getenv("Key");` recherche d'abord la clé dans
   les variables d'environnement du système.
2. Si la variable est absente ou vide,
   `Dotenv.configure().ignoreIfMissing().load().get("Key")` charge `Key` depuis
   `backend/demo/.env`. `ignoreIfMissing()` permet de continuer la recherche même
   si le fichier `.env` n'existe pas.
3. Si aucune source ne fournit une valeur non vide,
   `IllegalStateException("Key is not set ...")` indique que la configuration est
   incomplète.
4. `Base64.getDecoder().decode(encodedKey)` convertit le texte Base64 en octets.
5. `keyBytes.length != KEY_LENGTH_BYTES` vérifie que 32 octets exactement ont été
   décodés.
6. Si la taille est incorrecte, `Arrays.fill(keyBytes, (byte) 0)` efface le tableau
   d'octets avant de lever une `IllegalArgumentException`.
7. `new SecretKeySpec(keyBytes, "AES")` transforme les octets valides en clé AES.
8. Le bloc `finally` intérieur efface `keyBytes` après la création de la
   `SecretKey`.
9. Le bloc `catch (IllegalArgumentException e)` extérieur transforme une Base64
   invalide ou une longueur incorrecte en une erreur de configuration claire tout
   en conservant l'exception d'origine comme cause.

## Méthode statique : `fromEnvironment()`

### Fonction

Crée une instance complète de `AesGcmService` en chargeant sa clé maître depuis
l'environnement.

### Explication du code

1. `loadMasterKeyFromEnvironment()` obtient et valide la clé AES.
2. `new AesGcmService(...)` transmet cette clé au constructeur, qui effectue une
   nouvelle validation AES/longueur et conserve une copie de la clé.

## Méthode : `encrypt(String plainText)`

### Fonction

Chiffre une chaîne UTF-8 avec AES-256-GCM et retourne une donnée versionnée encodée
en Base64. Cette donnée contient le vecteur d'initialisation aléatoire ainsi que le
texte chiffré et la balise d'authentification GCM.

### Explication du code

1. `if (plainText == null)` refuse une entrée nulle.
2. `byte[] iv = new byte[IV_LENGTH_BYTES];` crée un vecteur d'initialisation de
   12 octets.
3. `SECURE_RANDOM.nextBytes(iv)` remplit le vecteur d'initialisation avec des octets
   aléatoires cryptographiquement sécurisés. Une nouvelle valeur IV doit être
   générée pour chaque chiffrement.
4. `Cipher.getInstance(TRANSFORMATION)` obtient une instance de chiffrement configurée
   avec `AES/GCM/NoPadding`. GCM garantit à la fois la confidentialité et l'intégrité.
5. `cipher.init(Cipher.ENCRYPT_MODE, masterKey, new GCMParameterSpec(TAG_LENGTH_BITS, iv))`
   initialise le chiffrement avec la clé maître, une balise d'authentification de
   128 bits et le vecteur d'initialisation généré.
6. `plainText.getBytes(StandardCharsets.UTF_8)` convertit la chaîne Java en octets
   avec un encodage UTF-8 explicite et indépendant de la plateforme.
7. `cipher.doFinal(...)` chiffre les octets et ajoute la balise d'authentification
   GCM. Le tableau résultant contient d'abord le texte chiffré, puis la balise.
8. La valeur retournée est
   `VERSION + ":" + Base64(iv) + ":" + Base64(texteChiffreEtBalise)`.
   `v1` identifie le format, le deuxième champ contient l'IV et le troisième champ
   contient le texte chiffré accompagné de la balise.
9. `GeneralSecurityException` intercepte les erreurs de configuration ou de chiffrement
   du composant cryptographique et les transforme en `IllegalStateException`.

## Méthode : `decrypt(String encryptedPayload)`

### Fonction

Valide et déchiffre une donnée produite par `encrypt()`. Elle vérifie également la
balise d'authentification GCM : toute modification de la donnée ou utilisation d'une
mauvaise clé entraîne l'échec du déchiffrement.

### Explication du code

1. `if (encryptedPayload == null)` refuse une entrée nulle.
2. `encryptedPayload.split(":", -1)` sépare la donnée en champs. La limite `-1`
   conserve les champs vides à la fin afin de détecter les données mal formées.
3. Le code vérifie qu'il existe exactement trois champs et que le premier vaut `v1`.
   Sinon, il lance une `IllegalArgumentException` concernant le format.
4. `Base64.getDecoder().decode(parts[1])` décode le vecteur d'initialisation.
5. `Base64.getDecoder().decode(parts[2])` décode le texte chiffré et la balise GCM.
6. Une Base64 invalide est interceptée et transformée en erreur
   `"Encrypted payload contains invalid Base64 data."`.
7. `iv.length != IV_LENGTH_BYTES` exige que l'IV contienne exactement 12 octets.
8. `ciphertextWithTag.length < TAG_LENGTH_BYTES` exige au moins 16 octets, car une
   balise GCM de 128 bits occupe 16 octets.
9. `Cipher.getInstance(TRANSFORMATION)` crée l'objet de chiffrement AES-GCM adapté.
10. `cipher.init(Cipher.DECRYPT_MODE, masterKey, new GCMParameterSpec(TAG_LENGTH_BITS, iv))`
    initialise le déchiffrement avec la clé maître stockée et l'IV contenu dans la
    donnée chiffrée.
11. `cipher.doFinal(ciphertextWithTag)` déchiffre les données et vérifie leur balise
    d'authentification. GCM vérifie la balise avant de retourner les octets du texte
    clair.
12. `new String(..., StandardCharsets.UTF_8)` reconvertit les octets en chaîne Java
    avec le même encodage UTF-8 que celui utilisé pendant le chiffrement.
13. `AEADBadTagException` signifie que l'authentification a échoué. Le code indique
    que la donnée a été modifiée ou que la clé utilisée est incorrecte.
14. Les autres exceptions `GeneralSecurityException` sont transformées en
    `IllegalStateException`, ce qui indique un problème interne de déchiffrement ou
    de configuration cryptographique.

## Constantes importantes

- `TRANSFORMATION` : sélectionne AES-GCM sans remplissage (`NoPadding`).
- `VERSION` : indique que le format de la donnée chiffrée est `v1`.
- `KEY_LENGTH_BYTES` : exige une clé de 32 octets, soit 256 bits.
- `IV_LENGTH_BYTES` : utilise un vecteur d'initialisation aléatoire de 12 octets.
- `TAG_LENGTH_BITS` et `TAG_LENGTH_BYTES` : utilisent une balise GCM de 128 bits,
  soit 16 octets.
- `SECURE_RANDOM` : fournit les vecteurs d'initialisation aléatoires sécurisés.
