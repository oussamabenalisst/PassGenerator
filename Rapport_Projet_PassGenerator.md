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

```drawio
<mxfile>
  <diagram id="derQCPa8f8nCIxmLFmQI" name="Page-1">
    <mxGraphModel dx="3746" dy="1936" grid="1" gridSize="10" guides="1" tooltips="0" connect="1" arrows="1" fold="1" page="1" pageScale="1" pageWidth="850" pageHeight="1100" math="0" shadow="0">
      <root>
        <mxCell id="0" />
        <mxCell id="1" parent="0" />
        <UserObject label="" mermaidData="{&#xa;  &quot;data&quot;: &quot;flowchart LR\r\n    User[\&quot;🧍&lt;br/&gt;Utilisateur\&quot;]\r\n    Admin[\&quot;🧍&lt;br/&gt;Administrateur\&quot;]\r\n\r\n    subgraph PassGenerator[\&quot;PassGenerator\&quot;]\r\n        subgraph Public[\&quot;Accès public\&quot;]\r\n            UC_Register[\&quot;S&#39;inscrire\&quot;]\r\n            UC_Login[\&quot;Se connecter\&quot;]\r\n        end\r\n\r\n        subgraph Session[\&quot;Session et tableau de bord\&quot;]\r\n            UC_Refresh[\&quot;Renouveler la session (refresh token)\&quot;]\r\n            UC_Profile[\&quot;Consulter le profil / tableau de bord\&quot;]\r\n            UC_Reload[\&quot;Actualiser les données\&quot;]\r\n            UC_Logout[\&quot;Se déconnecter\&quot;]\r\n        end\r\n\r\n        subgraph Comptes[\&quot;Comptes personnels\&quot;]\r\n            UC_List[\&quot;Consulter ses comptes enregistrés\&quot;]\r\n            UC_Gen[\&quot;Générer un mot de passe\&quot;]\r\n            UC_Add[\&quot;Ajouter un compte\&quot;]\r\n            UC_Detail[\&quot;Consulter le détail d&#39;un compte\&quot;]\r\n            UC_Edit[\&quot;Modifier un compte\&quot;]\r\n            UC_Toggle[\&quot;Afficher / masquer le mot de passe\&quot;]\r\n            UC_Delete[\&quot;Supprimer un compte\&quot;]\r\n            UC_ConfirmDelete[\&quot;Confirmer / annuler la suppression\&quot;]\r\n        end\r\n\r\n        subgraph Administration[\&quot;Administration\&quot;]\r\n            UC_Users[\&quot;Consulter la liste des utilisateurs\&quot;]\r\n            UC_Stats[\&quot;Consulter les statistiques\&quot;]\r\n            UC_EditUser[\&quot;Modifier un utilisateur\&quot;]\r\n            UC_Role[\&quot;Changer le rôle d&#39;un utilisateur\&quot;]\r\n            UC_ResetPwd[\&quot;Réinitialiser le mot de passe utilisateur\&quot;]\r\n            UC_DeleteUser[\&quot;Supprimer un utilisateur\&quot;]\r\n            UC_ConfirmDeleteUser[\&quot;Confirmer / annuler la suppression\&quot;]\r\n        end\r\n    end\r\n\r\n    User --&gt; UC_Register\r\n    User --&gt; UC_Login\r\n    User --&gt; UC_Refresh\r\n    User --&gt; UC_Profile\r\n    User --&gt; UC_Reload\r\n    User --&gt; UC_Logout\r\n    User --&gt; UC_List\r\n    User --&gt; UC_Gen\r\n    User --&gt; UC_Add\r\n    User --&gt; UC_Edit\r\n    User --&gt; UC_Toggle\r\n    User --&gt; UC_Delete\r\n\r\n    Admin --&gt;|\&quot;hérite\&quot;| User\r\n    Admin --&gt; UC_Users\r\n    Admin --&gt; UC_Stats\r\n    Admin --&gt; UC_EditUser\r\n    Admin --&gt; UC_DeleteUser\r\n\r\n    UC_Profile -.-&gt;|\&quot;inclut\&quot;| UC_List\r\n    UC_Edit -.-&gt;|\&quot;inclut\&quot;| UC_Detail\r\n    UC_Delete -.-&gt;|\&quot;inclut\&quot;| UC_ConfirmDelete\r\n    UC_EditUser -.-&gt;|\&quot;inclut\&quot;| UC_Role\r\n    UC_EditUser -.-&gt;|\&quot;inclut\&quot;| UC_ResetPwd\r\n    UC_DeleteUser -.-&gt;|\&quot;inclut\&quot;| UC_ConfirmDeleteUser\r\n\r\n    classDef actor fill:none,stroke:none,color:inherit,font-size:16px;\r\n    class User,Admin actor;&quot;,&#xa;  &quot;config&quot;: null&#xa;}" id="53">
          <mxCell connectable="0" parent="1" style="group;transparentBounds=1;editIcon=1;lockedGroup=0;groupPadding=10;rounded=1;roundedPerimeter=1;" vertex="1">
            <mxGeometry as="geometry" />
          </mxCell>
        </UserObject>
        <UserObject label="PassGenerator" mermaidId="n:PassGenerator" mermaidBaseStyle="html=1;whiteSpace=wrap;strokeWidth=1;verticalAlign=top;fillColor=light-dark(#ffffde,#1f2020);strokeColor=light-dark(#aaaa33,#cccccc);fontColor=light-dark(#333333,#cccccc);fontFamily=Trebuchet MS,Verdana,Arial,sans-serif;fontSize=16;" mermaidBaseValue="PassGenerator" id="2">
          <mxCell parent="53" style="html=1;whiteSpace=wrap;strokeWidth=1;verticalAlign=top;fillColor=light-dark(#ffffde,#1f2020);strokeColor=light-dark(#aaaa33,#cccccc);fontColor=light-dark(#333333,#cccccc);fontFamily=Trebuchet MS,Verdana,Arial,sans-serif;fontSize=16;rounded=1;roundedPerimeter=1;" vertex="1">
            <mxGeometry height="1899" width="923" x="435" y="10" as="geometry" />
          </mxCell>
        </UserObject>
        <UserObject label="Accès public" mermaidId="n:Public" mermaidBaseStyle="html=1;whiteSpace=wrap;strokeWidth=1;verticalAlign=top;fillColor=light-dark(#ffffde,#1f2020);strokeColor=light-dark(#aaaa33,#cccccc);fontColor=light-dark(#333333,#cccccc);fontFamily=Trebuchet MS,Verdana,Arial,sans-serif;fontSize=16;" mermaidBaseValue="Accès public" id="3">
          <mxCell parent="2" style="html=1;whiteSpace=wrap;strokeWidth=1;verticalAlign=top;fillColor=light-dark(#ffffde,#1f2020);strokeColor=light-dark(#aaaa33,#cccccc);fontColor=light-dark(#333333,#cccccc);fontFamily=Trebuchet MS,Verdana,Arial,sans-serif;fontSize=16;rounded=1;roundedPerimeter=1;" vertex="1">
            <mxGeometry height="228" width="223" x="121" y="1646" as="geometry" />
          </mxCell>
        </UserObject>
        <UserObject label="S&#39;inscrire" mermaidId="n:UC_Register" mermaidBaseStyle="html=1;whiteSpace=wrap;strokeWidth=1;fillColor=light-dark(#ECECFF,#1f2020);strokeColor=light-dark(#9370DB,#cccccc);fontColor=light-dark(#333333,#cccccc);fontFamily=Trebuchet MS,Verdana,Arial,sans-serif;fontSize=16;" mermaidBaseValue="S&#39;inscrire" id="4">
          <mxCell parent="3" style="html=1;whiteSpace=wrap;strokeWidth=1;fillColor=light-dark(#ECECFF,#1f2020);strokeColor=light-dark(#9370DB,#cccccc);fontColor=light-dark(#333333,#cccccc);fontFamily=Trebuchet MS,Verdana,Arial,sans-serif;fontSize=16;rounded=1;roundedPerimeter=1;" vertex="1">
            <mxGeometry height="54" width="124" x="50" y="149" as="geometry" />
          </mxCell>
        </UserObject>
        <UserObject label="Se connecter" mermaidId="n:UC_Login" mermaidBaseStyle="html=1;whiteSpace=wrap;strokeWidth=1;fillColor=light-dark(#ECECFF,#1f2020);strokeColor=light-dark(#9370DB,#cccccc);fontColor=light-dark(#333333,#cccccc);fontFamily=Trebuchet MS,Verdana,Arial,sans-serif;fontSize=16;" mermaidBaseValue="Se connecter" id="5">
          <mxCell parent="3" style="html=1;whiteSpace=wrap;strokeWidth=1;fillColor=light-dark(#ECECFF,#1f2020);strokeColor=light-dark(#9370DB,#cccccc);fontColor=light-dark(#333333,#cccccc);fontFamily=Trebuchet MS,Verdana,Arial,sans-serif;fontSize=16;rounded=1;roundedPerimeter=1;" vertex="1">
            <mxGeometry height="54" width="153" x="35" y="45" as="geometry" />
          </mxCell>
        </UserObject>
        <UserObject label="Session et tableau de bord" mermaidId="n:Session" mermaidBaseStyle="html=1;whiteSpace=wrap;strokeWidth=1;verticalAlign=top;fillColor=light-dark(#ffffde,#1f2020);strokeColor=light-dark(#aaaa33,#cccccc);fontColor=light-dark(#333333,#cccccc);fontFamily=Trebuchet MS,Verdana,Arial,sans-serif;fontSize=16;" mermaidBaseValue="Session et tableau de bord" id="6">
          <mxCell parent="2" style="html=1;whiteSpace=wrap;strokeWidth=1;verticalAlign=top;fillColor=light-dark(#ffffde,#1f2020);strokeColor=light-dark(#aaaa33,#cccccc);fontColor=light-dark(#333333,#cccccc);fontFamily=Trebuchet MS,Verdana,Arial,sans-serif;fontSize=16;rounded=1;roundedPerimeter=1;" vertex="1">
            <mxGeometry height="436" width="395" x="35" y="1190" as="geometry" />
          </mxCell>
        </UserObject>
        <UserObject label="Renouveler la session (refresh token)" mermaidId="n:UC_Refresh" mermaidBaseStyle="html=1;whiteSpace=wrap;strokeWidth=1;fillColor=light-dark(#ECECFF,#1f2020);strokeColor=light-dark(#9370DB,#cccccc);fontColor=light-dark(#333333,#cccccc);fontFamily=Trebuchet MS,Verdana,Arial,sans-serif;fontSize=16;" mermaidBaseValue="Renouveler la session (refresh token)" id="7">
          <mxCell parent="6" style="html=1;whiteSpace=wrap;strokeWidth=1;fillColor=light-dark(#ECECFF,#1f2020);strokeColor=light-dark(#9370DB,#cccccc);fontColor=light-dark(#333333,#cccccc);fontFamily=Trebuchet MS,Verdana,Arial,sans-serif;fontSize=16;rounded=1;roundedPerimeter=1;" vertex="1">
            <mxGeometry height="54" width="325" x="35" y="357" as="geometry" />
          </mxCell>
        </UserObject>
        <UserObject label="Consulter le profil / tableau de bord" mermaidId="n:UC_Profile" mermaidBaseStyle="html=1;whiteSpace=wrap;strokeWidth=1;fillColor=light-dark(#ECECFF,#1f2020);strokeColor=light-dark(#9370DB,#cccccc);fontColor=light-dark(#333333,#cccccc);fontFamily=Trebuchet MS,Verdana,Arial,sans-serif;fontSize=16;" mermaidBaseValue="Consulter le profil / tableau de bord" id="8">
          <mxCell parent="6" style="html=1;whiteSpace=wrap;strokeWidth=1;fillColor=light-dark(#ECECFF,#1f2020);strokeColor=light-dark(#9370DB,#cccccc);fontColor=light-dark(#333333,#cccccc);fontFamily=Trebuchet MS,Verdana,Arial,sans-serif;fontSize=16;rounded=1;roundedPerimeter=1;" vertex="1">
            <mxGeometry height="54" width="322" x="37" y="253" as="geometry" />
          </mxCell>
        </UserObject>
        <UserObject label="Actualiser les données" mermaidId="n:UC_Reload" mermaidBaseStyle="html=1;whiteSpace=wrap;strokeWidth=1;fillColor=light-dark(#ECECFF,#1f2020);strokeColor=light-dark(#9370DB,#cccccc);fontColor=light-dark(#333333,#cccccc);fontFamily=Trebuchet MS,Verdana,Arial,sans-serif;fontSize=16;" mermaidBaseValue="Actualiser les données" id="9">
          <mxCell parent="6" style="html=1;whiteSpace=wrap;strokeWidth=1;fillColor=light-dark(#ECECFF,#1f2020);strokeColor=light-dark(#9370DB,#cccccc);fontColor=light-dark(#333333,#cccccc);fontFamily=Trebuchet MS,Verdana,Arial,sans-serif;fontSize=16;rounded=1;roundedPerimeter=1;" vertex="1">
            <mxGeometry height="54" width="220" x="88" y="149" as="geometry" />
          </mxCell>
        </UserObject>
        <UserObject label="Se déconnecter" mermaidId="n:UC_Logout" mermaidBaseStyle="html=1;whiteSpace=wrap;strokeWidth=1;fillColor=light-dark(#ECECFF,#1f2020);strokeColor=light-dark(#9370DB,#cccccc);fontColor=light-dark(#333333,#cccccc);fontFamily=Trebuchet MS,Verdana,Arial,sans-serif;fontSize=16;" mermaidBaseValue="Se déconnecter" id="10">
          <mxCell parent="6" style="html=1;whiteSpace=wrap;strokeWidth=1;fillColor=light-dark(#ECECFF,#1f2020);strokeColor=light-dark(#9370DB,#cccccc);fontColor=light-dark(#333333,#cccccc);fontFamily=Trebuchet MS,Verdana,Arial,sans-serif;fontSize=16;rounded=1;roundedPerimeter=1;" vertex="1">
            <mxGeometry height="54" width="171" x="112" y="45" as="geometry" />
          </mxCell>
        </UserObject>
        <UserObject label="Comptes personnels" mermaidId="n:Comptes" mermaidBaseStyle="html=1;whiteSpace=wrap;strokeWidth=1;verticalAlign=top;fillColor=light-dark(#ffffde,#1f2020);strokeColor=light-dark(#aaaa33,#cccccc);fontColor=light-dark(#333333,#cccccc);fontFamily=Trebuchet MS,Verdana,Arial,sans-serif;fontSize=16;" mermaidBaseValue="Comptes personnels" id="11">
          <mxCell parent="2" style="html=1;whiteSpace=wrap;strokeWidth=1;verticalAlign=top;fillColor=light-dark(#ffffde,#1f2020);strokeColor=light-dark(#aaaa33,#cccccc);fontColor=light-dark(#333333,#cccccc);fontFamily=Trebuchet MS,Verdana,Arial,sans-serif;fontSize=16;rounded=1;roundedPerimeter=1;" vertex="1">
            <mxGeometry height="617" width="831" x="41" y="553" as="geometry" />
          </mxCell>
        </UserObject>
        <UserObject label="Consulter ses comptes enregistrés" mermaidId="n:UC_List" mermaidBaseStyle="html=1;whiteSpace=wrap;strokeWidth=1;fillColor=light-dark(#ECECFF,#1f2020);strokeColor=light-dark(#9370DB,#cccccc);fontColor=light-dark(#333333,#cccccc);fontFamily=Trebuchet MS,Verdana,Arial,sans-serif;fontSize=16;" mermaidBaseValue="Consulter ses comptes enregistrés" id="12">
          <mxCell parent="11" style="html=1;whiteSpace=wrap;strokeWidth=1;fillColor=light-dark(#ECECFF,#1f2020);strokeColor=light-dark(#9370DB,#cccccc);fontColor=light-dark(#333333,#cccccc);fontFamily=Trebuchet MS,Verdana,Arial,sans-serif;fontSize=16;rounded=1;roundedPerimeter=1;" vertex="1">
            <mxGeometry height="54" width="304" x="489" y="538" as="geometry" />
          </mxCell>
        </UserObject>
        <UserObject label="Générer un mot de passe" mermaidId="n:UC_Gen" mermaidBaseStyle="html=1;whiteSpace=wrap;strokeWidth=1;fillColor=light-dark(#ECECFF,#1f2020);strokeColor=light-dark(#9370DB,#cccccc);fontColor=light-dark(#333333,#cccccc);fontFamily=Trebuchet MS,Verdana,Arial,sans-serif;fontSize=16;" mermaidBaseValue="Générer un mot de passe" id="13">
          <mxCell parent="11" style="html=1;whiteSpace=wrap;strokeWidth=1;fillColor=light-dark(#ECECFF,#1f2020);strokeColor=light-dark(#9370DB,#cccccc);fontColor=light-dark(#333333,#cccccc);fontFamily=Trebuchet MS,Verdana,Arial,sans-serif;fontSize=16;rounded=1;roundedPerimeter=1;" vertex="1">
            <mxGeometry height="54" width="240" x="72" y="461" as="geometry" />
          </mxCell>
        </UserObject>
        <UserObject label="Ajouter un compte" mermaidId="n:UC_Add" mermaidBaseStyle="html=1;whiteSpace=wrap;strokeWidth=1;fillColor=light-dark(#ECECFF,#1f2020);strokeColor=light-dark(#9370DB,#cccccc);fontColor=light-dark(#333333,#cccccc);fontFamily=Trebuchet MS,Verdana,Arial,sans-serif;fontSize=16;" mermaidBaseValue="Ajouter un compte" id="14">
          <mxCell parent="11" style="html=1;whiteSpace=wrap;strokeWidth=1;fillColor=light-dark(#ECECFF,#1f2020);strokeColor=light-dark(#9370DB,#cccccc);fontColor=light-dark(#333333,#cccccc);fontFamily=Trebuchet MS,Verdana,Arial,sans-serif;fontSize=16;rounded=1;roundedPerimeter=1;" vertex="1">
            <mxGeometry height="54" width="195" x="94" y="357" as="geometry" />
          </mxCell>
        </UserObject>
        <UserObject label="Consulter le détail d&#39;un compte" mermaidId="n:UC_Detail" mermaidBaseStyle="html=1;whiteSpace=wrap;strokeWidth=1;fillColor=light-dark(#ECECFF,#1f2020);strokeColor=light-dark(#9370DB,#cccccc);fontColor=light-dark(#333333,#cccccc);fontFamily=Trebuchet MS,Verdana,Arial,sans-serif;fontSize=16;" mermaidBaseValue="Consulter le détail d&#39;un compte" id="15">
          <mxCell parent="11" style="html=1;whiteSpace=wrap;strokeWidth=1;fillColor=light-dark(#ECECFF,#1f2020);strokeColor=light-dark(#9370DB,#cccccc);fontColor=light-dark(#333333,#cccccc);fontFamily=Trebuchet MS,Verdana,Arial,sans-serif;fontSize=16;rounded=1;roundedPerimeter=1;" vertex="1">
            <mxGeometry height="54" width="285" x="499" y="253" as="geometry" />
          </mxCell>
        </UserObject>
        <UserObject label="Modifier un compte" mermaidId="n:UC_Edit" mermaidBaseStyle="html=1;whiteSpace=wrap;strokeWidth=1;fillColor=light-dark(#ECECFF,#1f2020);strokeColor=light-dark(#9370DB,#cccccc);fontColor=light-dark(#333333,#cccccc);fontFamily=Trebuchet MS,Verdana,Arial,sans-serif;fontSize=16;" mermaidBaseValue="Modifier un compte" id="16">
          <mxCell parent="11" style="html=1;whiteSpace=wrap;strokeWidth=1;fillColor=light-dark(#ECECFF,#1f2020);strokeColor=light-dark(#9370DB,#cccccc);fontColor=light-dark(#333333,#cccccc);fontFamily=Trebuchet MS,Verdana,Arial,sans-serif;fontSize=16;rounded=1;roundedPerimeter=1;" vertex="1">
            <mxGeometry height="54" width="200" x="92" y="253" as="geometry" />
          </mxCell>
        </UserObject>
        <UserObject label="Afficher / masquer le mot de passe" mermaidId="n:UC_Toggle" mermaidBaseStyle="html=1;whiteSpace=wrap;strokeWidth=1;fillColor=light-dark(#ECECFF,#1f2020);strokeColor=light-dark(#9370DB,#cccccc);fontColor=light-dark(#333333,#cccccc);fontFamily=Trebuchet MS,Verdana,Arial,sans-serif;fontSize=16;" mermaidBaseValue="Afficher / masquer le mot de passe" id="17">
          <mxCell parent="11" style="html=1;whiteSpace=wrap;strokeWidth=1;fillColor=light-dark(#ECECFF,#1f2020);strokeColor=light-dark(#9370DB,#cccccc);fontColor=light-dark(#333333,#cccccc);fontFamily=Trebuchet MS,Verdana,Arial,sans-serif;fontSize=16;rounded=1;roundedPerimeter=1;" vertex="1">
            <mxGeometry height="54" width="314" x="35" y="149" as="geometry" />
          </mxCell>
        </UserObject>
        <UserObject label="Supprimer un compte" mermaidId="n:UC_Delete" mermaidBaseStyle="html=1;whiteSpace=wrap;strokeWidth=1;fillColor=light-dark(#ECECFF,#1f2020);strokeColor=light-dark(#9370DB,#cccccc);fontColor=light-dark(#333333,#cccccc);fontFamily=Trebuchet MS,Verdana,Arial,sans-serif;fontSize=16;" mermaidBaseValue="Supprimer un compte" id="18">
          <mxCell parent="11" style="html=1;whiteSpace=wrap;strokeWidth=1;fillColor=light-dark(#ECECFF,#1f2020);strokeColor=light-dark(#9370DB,#cccccc);fontColor=light-dark(#333333,#cccccc);fontFamily=Trebuchet MS,Verdana,Arial,sans-serif;fontSize=16;rounded=1;roundedPerimeter=1;" vertex="1">
            <mxGeometry height="54" width="214" x="85" y="45" as="geometry" />
          </mxCell>
        </UserObject>
        <UserObject label="Confirmer / annuler la suppression" mermaidId="n:UC_ConfirmDelete" mermaidBaseStyle="html=1;whiteSpace=wrap;strokeWidth=1;fillColor=light-dark(#ECECFF,#1f2020);strokeColor=light-dark(#9370DB,#cccccc);fontColor=light-dark(#333333,#cccccc);fontFamily=Trebuchet MS,Verdana,Arial,sans-serif;fontSize=16;" mermaidBaseValue="Confirmer / annuler la suppression" id="19">
          <mxCell parent="11" style="html=1;whiteSpace=wrap;strokeWidth=1;fillColor=light-dark(#ECECFF,#1f2020);strokeColor=light-dark(#9370DB,#cccccc);fontColor=light-dark(#333333,#cccccc);fontFamily=Trebuchet MS,Verdana,Arial,sans-serif;fontSize=16;rounded=1;roundedPerimeter=1;" vertex="1">
            <mxGeometry height="54" width="310" x="486" y="45" as="geometry" />
          </mxCell>
        </UserObject>
        <UserObject label="&amp;lt;&amp;lt;include&amp;gt;&amp;gt;" mermaidId="e:UC_Edit-&gt;UC_Detail#0" mermaidBaseStyle="curved=1;dashed=1;dashPattern=2 3;fixDash=1;startArrow=none;endArrow=block;endSize=7;strokeColor=light-dark(#333333,#cccccc);html=1;fontSize=16;labelBackgroundColor=light-dark(#E8E8E88D,#2a2a2a8D);fontFamily=Trebuchet MS,Verdana,Arial,sans-serif;fontColor=light-dark(#333333,#cccccc);exitX=1;exitY=0.5;entryX=0;entryY=0.5;" mermaidBaseValue="inclut" id="48">
          <mxCell edge="1" parent="11" source="16" style="curved=1;dashed=1;dashPattern=2 3;fixDash=1;startArrow=none;endArrow=open;endSize=7;strokeColor=light-dark(#333333,#cccccc);html=1;fontSize=16;labelBackgroundColor=light-dark(#E8E8E88D,#2a2a2a8D);fontFamily=Trebuchet MS,Verdana,Arial,sans-serif;fontColor=light-dark(#333333,#cccccc);exitX=1;exitY=0.5;entryX=0;entryY=0.5;endFill=0;rounded=1;" target="15">
            <mxGeometry relative="1" as="geometry">
              <Array as="points" />
            </mxGeometry>
          </mxCell>
        </UserObject>
        <UserObject label="&amp;lt;&amp;lt;include&amp;gt;&amp;gt;" mermaidId="e:UC_Delete-&gt;UC_ConfirmDelete#0" mermaidBaseStyle="curved=1;dashed=1;dashPattern=2 3;fixDash=1;startArrow=none;endArrow=block;endSize=7;strokeColor=light-dark(#333333,#cccccc);html=1;fontSize=16;labelBackgroundColor=light-dark(#E8E8E88D,#2a2a2a8D);fontFamily=Trebuchet MS,Verdana,Arial,sans-serif;fontColor=light-dark(#333333,#cccccc);exitX=1;exitY=0.5;entryX=0;entryY=0.5;" mermaidBaseValue="inclut" id="49">
          <mxCell edge="1" parent="11" source="18" style="curved=1;dashed=1;dashPattern=2 3;fixDash=1;startArrow=none;endArrow=open;endSize=7;strokeColor=light-dark(#333333,#cccccc);html=1;fontSize=16;labelBackgroundColor=light-dark(#E8E8E88D,#2a2a2a8D);fontFamily=Trebuchet MS,Verdana,Arial,sans-serif;fontColor=light-dark(#333333,#cccccc);exitX=1;exitY=0.5;entryX=0;entryY=0.5;endFill=0;rounded=1;" target="19">
            <mxGeometry relative="1" as="geometry">
              <Array as="points" />
            </mxGeometry>
          </mxCell>
        </UserObject>
        <UserObject label="Administration" mermaidId="n:Administration" mermaidBaseStyle="html=1;whiteSpace=wrap;strokeWidth=1;verticalAlign=top;fillColor=light-dark(#ffffde,#1f2020);strokeColor=light-dark(#aaaa33,#cccccc);fontColor=light-dark(#333333,#cccccc);fontFamily=Trebuchet MS,Verdana,Arial,sans-serif;fontSize=16;" mermaidBaseValue="Administration" id="20">
          <mxCell parent="2" style="html=1;whiteSpace=wrap;strokeWidth=1;verticalAlign=top;fillColor=light-dark(#ffffde,#1f2020);strokeColor=light-dark(#aaaa33,#cccccc);fontColor=light-dark(#333333,#cccccc);fontFamily=Trebuchet MS,Verdana,Arial,sans-serif;fontSize=16;rounded=1;roundedPerimeter=1;" vertex="1">
            <mxGeometry height="488" width="838" x="50" y="45" as="geometry" />
          </mxCell>
        </UserObject>
        <UserObject label="Consulter la liste des utilisateurs" mermaidId="n:UC_Users" mermaidBaseStyle="html=1;whiteSpace=wrap;strokeWidth=1;fillColor=light-dark(#ECECFF,#1f2020);strokeColor=light-dark(#9370DB,#cccccc);fontColor=light-dark(#333333,#cccccc);fontFamily=Trebuchet MS,Verdana,Arial,sans-serif;fontSize=16;" mermaidBaseValue="Consulter la liste des utilisateurs" id="21">
          <mxCell parent="20" style="html=1;whiteSpace=wrap;strokeWidth=1;fillColor=light-dark(#ECECFF,#1f2020);strokeColor=light-dark(#9370DB,#cccccc);fontColor=light-dark(#333333,#cccccc);fontFamily=Trebuchet MS,Verdana,Arial,sans-serif;fontSize=16;rounded=1;roundedPerimeter=1;" vertex="1">
            <mxGeometry height="54" width="296" x="35" y="409" as="geometry" />
          </mxCell>
        </UserObject>
        <UserObject label="Consulter les statistiques" mermaidId="n:UC_Stats" mermaidBaseStyle="html=1;whiteSpace=wrap;strokeWidth=1;fillColor=light-dark(#ECECFF,#1f2020);strokeColor=light-dark(#9370DB,#cccccc);fontColor=light-dark(#333333,#cccccc);fontFamily=Trebuchet MS,Verdana,Arial,sans-serif;fontSize=16;" mermaidBaseValue="Consulter les statistiques" id="22">
          <mxCell parent="20" style="html=1;whiteSpace=wrap;strokeWidth=1;fillColor=light-dark(#ECECFF,#1f2020);strokeColor=light-dark(#9370DB,#cccccc);fontColor=light-dark(#333333,#cccccc);fontFamily=Trebuchet MS,Verdana,Arial,sans-serif;fontSize=16;rounded=1;roundedPerimeter=1;" vertex="1">
            <mxGeometry height="54" width="240" x="63" y="305" as="geometry" />
          </mxCell>
        </UserObject>
        <UserObject label="Modifier un utilisateur" mermaidId="n:UC_EditUser" mermaidBaseStyle="html=1;whiteSpace=wrap;strokeWidth=1;fillColor=light-dark(#ECECFF,#1f2020);strokeColor=light-dark(#9370DB,#cccccc);fontColor=light-dark(#333333,#cccccc);fontFamily=Trebuchet MS,Verdana,Arial,sans-serif;fontSize=16;" mermaidBaseValue="Modifier un utilisateur" id="23">
          <mxCell parent="20" style="html=1;whiteSpace=wrap;strokeWidth=1;fillColor=light-dark(#ECECFF,#1f2020);strokeColor=light-dark(#9370DB,#cccccc);fontColor=light-dark(#333333,#cccccc);fontFamily=Trebuchet MS,Verdana,Arial,sans-serif;fontSize=16;rounded=1;roundedPerimeter=1;" vertex="1">
            <mxGeometry height="54" width="220" x="73" y="201" as="geometry" />
          </mxCell>
        </UserObject>
        <UserObject label="Changer le rôle d&#39;un utilisateur" mermaidId="n:UC_Role" mermaidBaseStyle="html=1;whiteSpace=wrap;strokeWidth=1;fillColor=light-dark(#ECECFF,#1f2020);strokeColor=light-dark(#9370DB,#cccccc);fontColor=light-dark(#333333,#cccccc);fontFamily=Trebuchet MS,Verdana,Arial,sans-serif;fontSize=16;" mermaidBaseValue="Changer le rôle d&#39;un utilisateur" id="24">
          <mxCell parent="20" style="html=1;whiteSpace=wrap;strokeWidth=1;fillColor=light-dark(#ECECFF,#1f2020);strokeColor=light-dark(#9370DB,#cccccc);fontColor=light-dark(#333333,#cccccc);fontFamily=Trebuchet MS,Verdana,Arial,sans-serif;fontSize=16;rounded=1;roundedPerimeter=1;" vertex="1">
            <mxGeometry height="54" width="282" x="491" y="305" as="geometry" />
          </mxCell><mxfile>
  <diagram id="bDOe3ACjtcKtt1VTJ3-O" name="Page-1">
    <mxGraphModel dx="2090" dy="1807" grid="1" gridSize="10" guides="1" tooltips="0" connect="1" arrows="1" fold="1" page="1" pageScale="1" pageWidth="850" pageHeight="1100" math="0" shadow="0">
      <root>
        <mxCell id="0" />
        <mxCell id="1" parent="0" />
        <UserObject label="" mermaidData="{&#xa;  &quot;data&quot;: &quot;classDiagram\r\n    class Role {\r\n        #int id_role\r\n        #String role_name\r\n        +Role(int id_role, String role_name)\r\n        +int getId_role()\r\n        +String getRole_name()\r\n        +boolean exists()\r\n    }\r\n\r\n    class Users {\r\n        #int id_user\r\n        #String email\r\n        #String phone\r\n        #String username\r\n        #String password\r\n        #Date date_created\r\n        +boolean save()\r\n        +boolean update()\r\n        +boolean delete()\r\n        +Users getUserByEmail()\r\n        +Users getUserById(int id)\r\n        +List~Users~ getAllUsers()\r\n        +boolean checkPassword(String password)\r\n        +boolean isAdmin()\r\n    }\r\n\r\n    class Accounts {\r\n        -int id_account\r\n        -String account_type\r\n        -String account_username\r\n        -String account_pass\r\n        -Date date_created\r\n        -Date date_updated\r\n        +List~Accounts~ getAllAccountsByUser()\r\n        +Accounts getAccountById()\r\n        +boolean save()\r\n        +boolean update()\r\n        +boolean deleteAccount()\r\n    }\r\n\r\n    class JwtService {\r\n        -SecretKey SIGNING_KEY\r\n        -long ACCESS_TOKEN_EXPIRATION_MINUTES\r\n        +String generateAccessToken(Users user)\r\n        +String generateRefreshToken(Users user)\r\n        +boolean validateToken(String token)\r\n        +Claims getClaims(String token)\r\n    }\r\n\r\n    class AesGcmService {\r\n        -SecretKey masterKey\r\n        -String TRANSFORMATION\r\n        -int TAG_LENGTH_BITS\r\n        +String encrypt(String plainText)\r\n        +String decrypt(String encryptedPayload)\r\n        +SecretKey loadMasterKeyFromEnvironment()\r\n    }\r\n\r\n    class DatabaseConnection {\r\n        -String URL\r\n        -String USER\r\n        -String PASS\r\n        -Connection connection\r\n        +void init()\r\n        +Connection getConnection()\r\n        +boolean testConnection()\r\n        +void close()\r\n    }\r\n\r\n    class ApiController {\r\n        +void registerRoutes(Javalin app)\r\n    }\r\n\r\n    class AuthController {\r\n        +void registerUser(Context ctx)\r\n        +void loginUser(Context ctx)\r\n        +void refreshToken(Context ctx)\r\n    }\r\n\r\n    class UserActivities {\r\n        +void profile(Context ctx)\r\n        +void getUserAccounts(Context ctx)\r\n        +void addAccount(Context ctx)\r\n        +void updateAccount(Context ctx)\r\n        +void deleteAccount(Context ctx)\r\n    }\r\n\r\n    class AdminActivities {\r\n        +void getUsers(Context ctx)\r\n        +void getNumberAccounts(Context ctx)\r\n        +void updateUser(Context ctx)\r\n        +void deleteUser(Context ctx)\r\n    }\r\n\r\n    Role &lt;|-- Users : hérite\r\n    Users \&quot;1\&quot; *-- \&quot;0..*\&quot; Accounts : possède\r\n    Users --&gt; DatabaseConnection : utilise\r\n    Accounts --&gt; DatabaseConnection : utilise\r\n    Accounts --&gt; AesGcmService : chiffre\r\n    AuthController --&gt; JwtService : génère\r\n    AuthController --&gt; Users : authentifie\r\n    UserActivities --&gt; Users : autorise\r\n    UserActivities --&gt; Accounts : gère\r\n    AdminActivities --&gt; Users : administre\r\n    AdminActivities --&gt; Accounts : compte\r\n    ApiController o-- AuthController : enregistre\r\n    ApiController o-- UserActivities : enregistre\r\n    ApiController o-- AdminActivities : enregistre&quot;,&#xa;  &quot;config&quot;: null&#xa;}" id="102">
          <mxCell connectable="0" parent="1" style="group;transparentBounds=1;editIcon=1;lockedGroup=0;groupPadding=10;" vertex="1">
            <mxGeometry as="geometry" />
          </mxCell>
        </UserObject>
        <UserObject label="&lt;b&gt;Role&lt;/b&gt;" mermaidId="n:Role" mermaidBaseStyle="swimlane;html=1;fontStyle=1;fontSize=16;align=center;verticalAlign=middle;horizontal=1;childLayout=stackLayout;startSize=48;horizontalStack=0;resizeParent=1;resizeParentMax=0;resizeLast=0;collapsible=0;marginTop=12;marginBottom=12;stackSpacing=0;swimlaneFillColor=light-dark(#ECECFF,#1f2020);whiteSpace=wrap;fillColor=light-dark(#ECECFF,#1f2020);strokeColor=light-dark(#9370DB,#cccccc);fontColor=light-dark(#333333,#cccccc);fontFamily=Trebuchet MS,Verdana,Arial,sans-serif;" mermaidBaseValue="&lt;b&gt;Role&lt;/b&gt;" id="2">
          <mxCell parent="102" style="swimlane;html=1;fontStyle=1;fontSize=16;align=center;verticalAlign=middle;horizontal=1;childLayout=stackLayout;startSize=48;horizontalStack=0;resizeParent=1;resizeParentMax=0;resizeLast=0;collapsible=0;marginTop=12;marginBottom=12;stackSpacing=0;swimlaneFillColor=light-dark(#ECECFF,#1f2020);whiteSpace=wrap;fillColor=light-dark(#ECECFF,#1f2020);strokeColor=light-dark(#9370DB,#cccccc);fontColor=light-dark(#333333,#cccccc);fontFamily=Trebuchet MS,Verdana,Arial,sans-serif;" vertex="1">
            <mxGeometry height="240" width="298" x="10" y="204" as="geometry" />
          </mxCell>
        </UserObject>
        <mxCell id="3" parent="2" style="text;fontSize=16;strokeColor=none;fillColor=none;align=left;verticalAlign=middle;spacingLeft=10;spacingRight=12;spacingBottom=2;overflow=hidden;rotatable=0;points=[[0,0.5],[1,0.5]];portConstraint=eastwest;fontFamily=Trebuchet MS,Verdana,Arial,sans-serif;fontColor=light-dark(#333333,#cccccc);" value="#int id_role" vertex="1">
          <mxGeometry height="24" width="298" y="60" as="geometry" />
        </mxCell>
        <mxCell id="4" parent="2" style="text;fontSize=16;strokeColor=none;fillColor=none;align=left;verticalAlign=middle;spacingLeft=10;spacingRight=12;spacingBottom=2;overflow=hidden;rotatable=0;points=[[0,0.5],[1,0.5]];portConstraint=eastwest;fontFamily=Trebuchet MS,Verdana,Arial,sans-serif;fontColor=light-dark(#333333,#cccccc);" value="#String role_name" vertex="1">
          <mxGeometry height="24" width="298" y="84" as="geometry" />
        </mxCell>
        <mxCell id="5" parent="2" style="line;strokeWidth=1;fillColor=none;spacingLeft=3;spacingRight=3;rotatable=0;points=[];strokeColor=inherit;" vertex="1">
          <mxGeometry height="24" width="298" y="108" as="geometry" />
        </mxCell>
        <mxCell id="6" parent="2" style="text;fontSize=16;strokeColor=none;fillColor=none;align=left;verticalAlign=middle;spacingLeft=10;spacingRight=12;spacingBottom=2;overflow=hidden;rotatable=0;points=[[0,0.5],[1,0.5]];portConstraint=eastwest;fontFamily=Trebuchet MS,Verdana,Arial,sans-serif;fontColor=light-dark(#333333,#cccccc);" value="+Role(int id_role, String role_name)" vertex="1">
          <mxGeometry height="24" width="298" y="132" as="geometry" />
        </mxCell>
        <mxCell id="7" parent="2" style="text;fontSize=16;strokeColor=none;fillColor=none;align=left;verticalAlign=middle;spacingLeft=10;spacingRight=12;spacingBottom=2;overflow=hidden;rotatable=0;points=[[0,0.5],[1,0.5]];portConstraint=eastwest;fontFamily=Trebuchet MS,Verdana,Arial,sans-serif;fontColor=light-dark(#333333,#cccccc);" value="+int getId_role()" vertex="1">
          <mxGeometry height="24" width="298" y="156" as="geometry" />
        </mxCell>
        <mxCell id="8" parent="2" style="text;fontSize=16;strokeColor=none;fillColor=none;align=left;verticalAlign=middle;spacingLeft=10;spacingRight=12;spacingBottom=2;overflow=hidden;rotatable=0;points=[[0,0.5],[1,0.5]];portConstraint=eastwest;fontFamily=Trebuchet MS,Verdana,Arial,sans-serif;fontColor=light-dark(#333333,#cccccc);" value="+String getRole_name()" vertex="1">
          <mxGeometry height="24" width="298" y="180" as="geometry" />
        </mxCell>
        <mxCell id="9" parent="2" style="text;fontSize=16;strokeColor=none;fillColor=none;align=left;verticalAlign=middle;spacingLeft=10;spacingRight=12;spacingBottom=2;overflow=hidden;rotatable=0;points=[[0,0.5],[1,0.5]];portConstraint=eastwest;fontFamily=Trebuchet MS,Verdana,Arial,sans-serif;fontColor=light-dark(#333333,#cccccc);" value="+boolean exists()" vertex="1">
          <mxGeometry height="24" width="298" y="204" as="geometry" />
        </mxCell>
        <UserObject label="&lt;b&gt;Users&lt;/b&gt;" mermaidId="n:Users" mermaidBaseStyle="swimlane;html=1;fontStyle=1;fontSize=16;align=center;verticalAlign=middle;horizontal=1;childLayout=stackLayout;startSize=48;horizontalStack=0;resizeParent=1;resizeParentMax=0;resizeLast=0;collapsible=0;marginTop=12;marginBottom=12;stackSpacing=0;swimlaneFillColor=light-dark(#ECECFF,#1f2020);whiteSpace=wrap;fillColor=light-dark(#ECECFF,#1f2020);strokeColor=light-dark(#9370DB,#cccccc);fontColor=light-dark(#333333,#cccccc);fontFamily=Trebuchet MS,Verdana,Arial,sans-serif;" mermaidBaseValue="&lt;b&gt;Users&lt;/b&gt;" id="10">
          <mxCell parent="102" style="swimlane;html=1;fontStyle=1;fontSize=16;align=center;verticalAlign=middle;horizontal=1;childLayout=stackLayout;startSize=48;horizontalStack=0;resizeParent=1;resizeParentMax=0;resizeLast=0;collapsible=0;marginTop=12;marginBottom=12;stackSpacing=0;swimlaneFillColor=light-dark(#ECECFF,#1f2020);whiteSpace=wrap;fillColor=light-dark(#ECECFF,#1f2020);strokeColor=light-dark(#9370DB,#cccccc);fontColor=light-dark(#333333,#cccccc);fontFamily=Trebuchet MS,Verdana,Arial,sans-serif;" vertex="1">
            <mxGeometry height="432" width="343" x="158" y="518" as="geometry" />
          </mxCell>
        </UserObject>
        <mxCell id="11" parent="10" style="text;fontSize=16;strokeColor=none;fillColor=none;align=left;verticalAlign=middle;spacingLeft=10;spacingRight=12;spacingBottom=2;overflow=hidden;rotatable=0;points=[[0,0.5],[1,0.5]];portConstraint=eastwest;fontFamily=Trebuchet MS,Verdana,Arial,sans-serif;fontColor=light-dark(#333333,#cccccc);" value="#int id_user" vertex="1">
          <mxGeometry height="24" width="343" y="60" as="geometry" />
        </mxCell>
        <mxCell id="12" parent="10" style="text;fontSize=16;strokeColor=none;fillColor=none;align=left;verticalAlign=middle;spacingLeft=10;spacingRight=12;spacingBottom=2;overflow=hidden;rotatable=0;points=[[0,0.5],[1,0.5]];portConstraint=eastwest;fontFamily=Trebuchet MS,Verdana,Arial,sans-serif;fontColor=light-dark(#333333,#cccccc);" value="#String email" vertex="1">
          <mxGeometry height="24" width="343" y="84" as="geometry" />
        </mxCell>
        <mxCell id="13" parent="10" style="text;fontSize=16;strokeColor=none;fillColor=none;align=left;verticalAlign=middle;spacingLeft=10;spacingRight=12;spacingBottom=2;overflow=hidden;rotatable=0;points=[[0,0.5],[1,0.5]];portConstraint=eastwest;fontFamily=Trebuchet MS,Verdana,Arial,sans-serif;fontColor=light-dark(#333333,#cccccc);" value="#String phone" vertex="1">
          <mxGeometry height="24" width="343" y="108" as="geometry" />
        </mxCell>
        <mxCell id="14" parent="10" style="text;fontSize=16;strokeColor=none;fillColor=none;align=left;verticalAlign=middle;spacingLeft=10;spacingRight=12;spacingBottom=2;overflow=hidden;rotatable=0;points=[[0,0.5],[1,0.5]];portConstraint=eastwest;fontFamily=Trebuchet MS,Verdana,Arial,sans-serif;fontColor=light-dark(#333333,#cccccc);" value="#String username" vertex="1">
          <mxGeometry height="24" width="343" y="132" as="geometry" />
        </mxCell>
        <mxCell id="15" parent="10" style="text;fontSize=16;strokeColor=none;fillColor=none;align=left;verticalAlign=middle;spacingLeft=10;spacingRight=12;spacingBottom=2;overflow=hidden;rotatable=0;points=[[0,0.5],[1,0.5]];portConstraint=eastwest;fontFamily=Trebuchet MS,Verdana,Arial,sans-serif;fontColor=light-dark(#333333,#cccccc);" value="#String password" vertex="1">
          <mxGeometry height="24" width="343" y="156" as="geometry" />
        </mxCell>
        <mxCell id="16" parent="10" style="text;fontSize=16;strokeColor=none;fillColor=none;align=left;verticalAlign=middle;spacingLeft=10;spacingRight=12;spacingBottom=2;overflow=hidden;rotatable=0;points=[[0,0.5],[1,0.5]];portConstraint=eastwest;fontFamily=Trebuchet MS,Verdana,Arial,sans-serif;fontColor=light-dark(#333333,#cccccc);" value="#Date date_created" vertex="1">
          <mxGeometry height="24" width="343" y="180" as="geometry" />
        </mxCell>
        <mxCell id="17" parent="10" style="line;strokeWidth=1;fillColor=none;spacingLeft=3;spacingRight=3;rotatable=0;points=[];strokeColor=inherit;" vertex="1">
          <mxGeometry height="24" width="343" y="204" as="geometry" />
        </mxCell>
        <mxCell id="18" parent="10" style="text;fontSize=16;strokeColor=none;fillColor=none;align=left;verticalAlign=middle;spacingLeft=10;spacingRight=12;spacingBottom=2;overflow=hidden;rotatable=0;points=[[0,0.5],[1,0.5]];portConstraint=eastwest;fontFamily=Trebuchet MS,Verdana,Arial,sans-serif;fontColor=light-dark(#333333,#cccccc);" value="+boolean save()" vertex="1">
          <mxGeometry height="24" width="343" y="228" as="geometry" />
        </mxCell>
        <mxCell id="19" parent="10" style="text;fontSize=16;strokeColor=none;fillColor=none;align=left;verticalAlign=middle;spacingLeft=10;spacingRight=12;spacingBottom=2;overflow=hidden;rotatable=0;points=[[0,0.5],[1,0.5]];portConstraint=eastwest;fontFamily=Trebuchet MS,Verdana,Arial,sans-serif;fontColor=light-dark(#333333,#cccccc);" value="+boolean update()" vertex="1">
          <mxGeometry height="24" width="343" y="252" as="geometry" />
        </mxCell>
        <mxCell id="20" parent="10" style="text;fontSize=16;strokeColor=none;fillColor=none;align=left;verticalAlign=middle;spacingLeft=10;spacingRight=12;spacingBottom=2;overflow=hidden;rotatable=0;points=[[0,0.5],[1,0.5]];portConstraint=eastwest;fontFamily=Trebuchet MS,Verdana,Arial,sans-serif;fontColor=light-dark(#333333,#cccccc);" value="+boolean delete()" vertex="1">
          <mxGeometry height="24" width="343" y="276" as="geometry" />
        </mxCell>
        <mxCell id="21" parent="10" style="text;fontSize=16;strokeColor=none;fillColor=none;align=left;verticalAlign=middle;spacingLeft=10;spacingRight=12;spacingBottom=2;overflow=hidden;rotatable=0;points=[[0,0.5],[1,0.5]];portConstraint=eastwest;fontFamily=Trebuchet MS,Verdana,Arial,sans-serif;fontColor=light-dark(#333333,#cccccc);" value="+Users getUserByEmail()" vertex="1">
          <mxGeometry height="24" width="343" y="300" as="geometry" />
        </mxCell>
        <mxCell id="22" parent="10" style="text;fontSize=16;strokeColor=none;fillColor=none;align=left;verticalAlign=middle;spacingLeft=10;spacingRight=12;spacingBottom=2;overflow=hidden;rotatable=0;points=[[0,0.5],[1,0.5]];portConstraint=eastwest;fontFamily=Trebuchet MS,Verdana,Arial,sans-serif;fontColor=light-dark(#333333,#cccccc);" value="+Users getUserById(int id)" vertex="1">
          <mxGeometry height="24" width="343" y="324" as="geometry" />
        </mxCell>
        <mxCell id="23" parent="10" style="text;fontSize=16;strokeColor=none;fillColor=none;align=left;verticalAlign=middle;spacingLeft=10;spacingRight=12;spacingBottom=2;overflow=hidden;rotatable=0;points=[[0,0.5],[1,0.5]];portConstraint=eastwest;fontFamily=Trebuchet MS,Verdana,Arial,sans-serif;fontColor=light-dark(#333333,#cccccc);" value="+List&lt;Users&gt; getAllUsers()" vertex="1">
          <mxGeometry height="24" width="343" y="348" as="geometry" />
        </mxCell>
        <mxCell id="24" parent="10" style="text;fontSize=16;strokeColor=none;fillColor=none;align=left;verticalAlign=middle;spacingLeft=10;spacingRight=12;spacingBottom=2;overflow=hidden;rotatable=0;points=[[0,0.5],[1,0.5]];portConstraint=eastwest;fontFamily=Trebuchet MS,Verdana,Arial,sans-serif;fontColor=light-dark(#333333,#cccccc);" value="+boolean checkPassword(String password)" vertex="1">
          <mxGeometry height="24" width="343" y="372" as="geometry" />
        </mxCell>
        <mxCell id="25" parent="10" style="text;fontSize=16;strokeColor=none;fillColor=none;align=left;verticalAlign=middle;spacingLeft=10;spacingRight=12;spacingBottom=2;overflow=hidden;rotatable=0;points=[[0,0.5],[1,0.5]];portConstraint=eastwest;fontFamily=Trebuchet MS,Verdana,Arial,sans-serif;fontColor=light-dark(#333333,#cccccc);" value="+boolean isAdmin()" vertex="1">
          <mxGeometry height="24" width="343" y="396" as="geometry" />
        </mxCell>
        <UserObject label="&lt;b&gt;Accounts&lt;/b&gt;" mermaidId="n:Accounts" mermaidBaseStyle="swimlane;html=1;fontStyle=1;fontSize=16;align=center;verticalAlign=middle;horizontal=1;childLayout=stackLayout;startSize=48;horizontalStack=0;resizeParent=1;resizeParentMax=0;resizeLast=0;collapsible=0;marginTop=12;marginBottom=12;stackSpacing=0;swimlaneFillColor=light-dark(#ECECFF,#1f2020);whiteSpace=wrap;fillColor=light-dark(#ECECFF,#1f2020);strokeColor=light-dark(#9370DB,#cccccc);fontColor=light-dark(#333333,#cccccc);fontFamily=Trebuchet MS,Verdana,Arial,sans-serif;" mermaidBaseValue="&lt;b&gt;Accounts&lt;/b&gt;" id="26">
          <mxCell parent="102" style="swimlane;html=1;fontStyle=1;fontSize=16;align=center;verticalAlign=middle;horizontal=1;childLayout=stackLayout;startSize=48;horizontalStack=0;resizeParent=1;resizeParentMax=0;resizeLast=0;collapsible=0;marginTop=12;marginBottom=12;stackSpacing=0;swimlaneFillColor=light-dark(#ECECFF,#1f2020);whiteSpace=wrap;fillColor=light-dark(#ECECFF,#1f2020);strokeColor=light-dark(#9370DB,#cccccc);fontColor=light-dark(#333333,#cccccc);fontFamily=Trebuchet MS,Verdana,Arial,sans-serif;" vertex="1">
            <mxGeometry height="360" width="342" x="1134" y="1024" as="geometry" />
          </mxCell>
        </UserObject>
        <mxCell id="27" parent="26" style="text;fontSize=16;strokeColor=none;fillColor=none;align=left;verticalAlign=middle;spacingLeft=10;spacingRight=12;spacingBottom=2;overflow=hidden;rotatable=0;points=[[0,0.5],[1,0.5]];portConstraint=eastwest;fontFamily=Trebuchet MS,Verdana,Arial,sans-serif;fontColor=light-dark(#333333,#cccccc);" value="-int id_account" vertex="1">
          <mxGeometry height="24" width="342" y="60" as="geometry" />
        </mxCell>
        <mxCell id="28" parent="26" style="text;fontSize=16;strokeColor=none;fillColor=none;align=left;verticalAlign=middle;spacingLeft=10;spacingRight=12;spacingBottom=2;overflow=hidden;rotatable=0;points=[[0,0.5],[1,0.5]];portConstraint=eastwest;fontFamily=Trebuchet MS,Verdana,Arial,sans-serif;fontColor=light-dark(#333333,#cccccc);" value="-String account_type" vertex="1">
          <mxGeometry height="24" width="342" y="84" as="geometry" />
        </mxCell>
        <mxCell id="29" parent="26" style="text;fontSize=16;strokeColor=none;fillColor=none;align=left;verticalAlign=middle;spacingLeft=10;spacingRight=12;spacingBottom=2;overflow=hidden;rotatable=0;points=[[0,0.5],[1,0.5]];portConstraint=eastwest;fontFamily=Trebuchet MS,Verdana,Arial,sans-serif;fontColor=light-dark(#333333,#cccccc);" value="-String account_username" vertex="1">
          <mxGeometry height="24" width="342" y="108" as="geometry" />
        </mxCell>
        <mxCell id="30" parent="26" style="text;fontSize=16;strokeColor=none;fillColor=none;align=left;verticalAlign=middle;spacingLeft=10;spacingRight=12;spacingBottom=2;overflow=hidden;rotatable=0;points=[[0,0.5],[1,0.5]];portConstraint=eastwest;fontFamily=Trebuchet MS,Verdana,Arial,sans-serif;fontColor=light-dark(#333333,#cccccc);" value="-String account_pass" vertex="1">
          <mxGeometry height="24" width="342" y="132" as="geometry" />
        </mxCell>
        <mxCell id="31" parent="26" style="text;fontSize=16;strokeColor=none;fillColor=none;align=left;verticalAlign=middle;spacingLeft=10;spacingRight=12;spacingBottom=2;overflow=hidden;rotatable=0;points=[[0,0.5],[1,0.5]];portConstraint=eastwest;fontFamily=Trebuchet MS,Verdana,Arial,sans-serif;fontColor=light-dark(#333333,#cccccc);" value="-Date date_created" vertex="1">
          <mxGeometry height="24" width="342" y="156" as="geometry" />
        </mxCell>
        <mxCell id="32" parent="26" style="text;fontSize=16;strokeColor=none;fillColor=none;align=left;verticalAlign=middle;spacingLeft=10;spacingRight=12;spacingBottom=2;overflow=hidden;rotatable=0;points=[[0,0.5],[1,0.5]];portConstraint=eastwest;fontFamily=Trebuchet MS,Verdana,Arial,sans-serif;fontColor=light-dark(#333333,#cccccc);" value="-Date date_updated" vertex="1">
          <mxGeometry height="24" width="342" y="180" as="geometry" />
        </mxCell>
        <mxCell id="33" parent="26" style="line;strokeWidth=1;fillColor=none;spacingLeft=3;spacingRight=3;rotatable=0;points=[];strokeColor=inherit;" vertex="1">
          <mxGeometry height="24" width="342" y="204" as="geometry" />
        </mxCell>
        <mxCell id="34" parent="26" style="text;fontSize=16;strokeColor=none;fillColor=none;align=left;verticalAlign=middle;spacingLeft=10;spacingRight=12;spacingBottom=2;overflow=hidden;rotatable=0;points=[[0,0.5],[1,0.5]];portConstraint=eastwest;fontFamily=Trebuchet MS,Verdana,Arial,sans-serif;fontColor=light-dark(#333333,#cccccc);" value="+List&lt;Accounts&gt; getAllAccountsByUser()" vertex="1">
          <mxGeometry height="24" width="342" y="228" as="geometry" />
        </mxCell>
        <mxCell id="35" parent="26" style="text;fontSize=16;strokeColor=none;fillColor=none;align=left;verticalAlign=middle;spacingLeft=10;spacingRight=12;spacingBottom=2;overflow=hidden;rotatable=0;points=[[0,0.5],[1,0.5]];portConstraint=eastwest;fontFamily=Trebuchet MS,Verdana,Arial,sans-serif;fontColor=light-dark(#333333,#cccccc);" value="+Accounts getAccountById()" vertex="1">
          <mxGeometry height="24" width="342" y="252" as="geometry" />
        </mxCell>
        <mxCell id="36" parent="26" style="text;fontSize=16;strokeColor=none;fillColor=none;align=left;verticalAlign=middle;spacingLeft=10;spacingRight=12;spacingBottom=2;overflow=hidden;rotatable=0;points=[[0,0.5],[1,0.5]];portConstraint=eastwest;fontFamily=Trebuchet MS,Verdana,Arial,sans-serif;fontColor=light-dark(#333333,#cccccc);" value="+boolean save()" vertex="1">
          <mxGeometry height="24" width="342" y="276" as="geometry" />
        </mxCell>
        <mxCell id="37" parent="26" style="text;fontSize=16;strokeColor=none;fillColor=none;align=left;verticalAlign=middle;spacingLeft=10;spacingRight=12;spacingBottom=2;overflow=hidden;rotatable=0;points=[[0,0.5],[1,0.5]];portConstraint=eastwest;fontFamily=Trebuchet MS,Verdana,Arial,sans-serif;fontColor=light-dark(#333333,#cccccc);" value="+boolean update()" vertex="1">
          <mxGeometry height="24" width="342" y="300" as="geometry" />
        </mxCell>
        <mxCell id="38" parent="26" style="text;fontSize=16;strokeColor=none;fillColor=none;align=left;verticalAlign=middle;spacingLeft=10;spacingRight=12;spacingBottom=2;overflow=hidden;rotatable=0;points=[[0,0.5],[1,0.5]];portConstraint=eastwest;fontFamily=Trebuchet MS,Verdana,Arial,sans-serif;fontColor=light-dark(#333333,#cccccc);" value="+boolean deleteAccount()" vertex="1">
          <mxGeometry height="24" width="342" y="324" as="geometry" />
        </mxCell>
        <UserObject label="&lt;b&gt;JwtService&lt;/b&gt;" mermaidId="n:JwtService" mermaidBaseStyle="swimlane;html=1;fontStyle=1;fontSize=16;align=center;verticalAlign=middle;horizontal=1;childLayout=stackLayout;startSize=48;horizontalStack=0;resizeParent=1;resizeParentMax=0;resizeLast=0;collapsible=0;marginTop=12;marginBottom=12;stackSpacing=0;swimlaneFillColor=light-dark(#ECECFF,#1f2020);whiteSpace=wrap;fillColor=light-dark(#ECECFF,#1f2020);strokeColor=light-dark(#9370DB,#cccccc);fontColor=light-dark(#333333,#cccccc);fontFamily=Trebuchet MS,Verdana,Arial,sans-serif;" mermaidBaseValue="&lt;b&gt;JwtService&lt;/b&gt;" id="39">
          <mxCell parent="102" style="swimlane;html=1;fontStyle=1;fontSize=16;align=center;verticalAlign=middle;horizontal=1;childLayout=stackLayout;startSize=48;horizontalStack=0;resizeParent=1;resizeParentMax=0;resizeLast=0;collapsible=0;marginTop=12;marginBottom=12;stackSpacing=0;swimlaneFillColor=light-dark(#ECECFF,#1f2020);whiteSpace=wrap;fillColor=light-dark(#ECECFF,#1f2020);strokeColor=light-dark(#9370DB,#cccccc);fontColor=light-dark(#333333,#cccccc);fontFamily=Trebuchet MS,Verdana,Arial,sans-serif;" vertex="1">
            <mxGeometry height="240" width="373" x="862" y="614" as="geometry" />
          </mxCell>
        </UserObject>
        <mxCell id="40" parent="39" style="text;fontSize=16;strokeColor=none;fillColor=none;align=left;verticalAlign=middle;spacingLeft=10;spacingRight=12;spacingBottom=2;overflow=hidden;rotatable=0;points=[[0,0.5],[1,0.5]];portConstraint=eastwest;fontFamily=Trebuchet MS,Verdana,Arial,sans-serif;fontColor=light-dark(#333333,#cccccc);" value="-SecretKey SIGNING_KEY" vertex="1">
          <mxGeometry height="24" width="373" y="60" as="geometry" />
        </mxCell>
        <mxCell id="41" parent="39" style="text;fontSize=16;strokeColor=none;fillColor=none;align=left;verticalAlign=middle;spacingLeft=10;spacingRight=12;spacingBottom=2;overflow=hidden;rotatable=0;points=[[0,0.5],[1,0.5]];portConstraint=eastwest;fontFamily=Trebuchet MS,Verdana,Arial,sans-serif;fontColor=light-dark(#333333,#cccccc);" value="-long ACCESS_TOKEN_EXPIRATION_MINUTES" vertex="1">
          <mxGeometry height="24" width="373" y="84" as="geometry" />
        </mxCell>
        <mxCell id="42" parent="39" style="line;strokeWidth=1;fillColor=none;spacingLeft=3;spacingRight=3;rotatable=0;points=[];strokeColor=inherit;" vertex="1">
          <mxGeometry height="24" width="373" y="108" as="geometry" />
        </mxCell>
        <mxCell id="43" parent="39" style="text;fontSize=16;strokeColor=none;fillColor=none;align=left;verticalAlign=middle;spacingLeft=10;spacingRight=12;spacingBottom=2;overflow=hidden;rotatable=0;points=[[0,0.5],[1,0.5]];portConstraint=eastwest;fontFamily=Trebuchet MS,Verdana,Arial,sans-serif;fontColor=light-dark(#333333,#cccccc);" value="+String generateAccessToken(Users user)" vertex="1">
          <mxGeometry height="24" width="373" y="132" as="geometry" />
        </mxCell>
        <mxCell id="44" parent="39" style="text;fontSize=16;strokeColor=none;fillColor=none;align=left;verticalAlign=middle;spacingLeft=10;spacingRight=12;spacingBottom=2;overflow=hidden;rotatable=0;points=[[0,0.5],[1,0.5]];portConstraint=eastwest;fontFamily=Trebuchet MS,Verdana,Arial,sans-serif;fontColor=light-dark(#333333,#cccccc);" value="+String generateRefreshToken(Users user)" vertex="1">
          <mxGeometry height="24" width="373" y="156" as="geometry" />
        </mxCell>
        <mxCell id="45" parent="39" style="text;fontSize=16;strokeColor=none;fillColor=none;align=left;verticalAlign=middle;spacingLeft=10;spacingRight=12;spacingBottom=2;overflow=hidden;rotatable=0;points=[[0,0.5],[1,0.5]];portConstraint=eastwest;fontFamily=Trebuchet MS,Verdana,Arial,sans-serif;fontColor=light-dark(#333333,#cccccc);" value="+boolean validateToken(String token)" vertex="1">
          <mxGeometry height="24" width="373" y="180" as="geometry" />
        </mxCell>
        <mxCell id="46" parent="39" style="text;fontSize=16;strokeColor=none;fillColor=none;align=left;verticalAlign=middle;spacingLeft=10;spacingRight=12;spacingBottom=2;overflow=hidden;rotatable=0;points=[[0,0.5],[1,0.5]];portConstraint=eastwest;fontFamily=Trebuchet MS,Verdana,Arial,sans-serif;fontColor=light-dark(#333333,#cccccc);" value="+Claims getClaims(String token)" vertex="1">
          <mxGeometry height="24" width="373" y="204" as="geometry" />
        </mxCell>
        <UserObject label="&lt;b&gt;AesGcmService&lt;/b&gt;" mermaidId="n:AesGcmService" mermaidBaseStyle="swimlane;html=1;fontStyle=1;fontSize=16;align=center;verticalAlign=middle;horizontal=1;childLayout=stackLayout;startSize=48;horizontalStack=0;resizeParent=1;resizeParentMax=0;resizeLast=0;collapsible=0;marginTop=12;marginBottom=12;stackSpacing=0;swimlaneFillColor=light-dark(#ECECFF,#1f2020);whiteSpace=wrap;fillColor=light-dark(#ECECFF,#1f2020);strokeColor=light-dark(#9370DB,#cccccc);fontColor=light-dark(#333333,#cccccc);fontFamily=Trebuchet MS,Verdana,Arial,sans-serif;" mermaidBaseValue="&lt;b&gt;AesGcmService&lt;/b&gt;" id="47">
          <mxCell parent="102" style="swimlane;html=1;fontStyle=1;fontSize=16;align=center;verticalAlign=middle;horizontal=1;childLayout=stackLayout;startSize=48;horizontalStack=0;resizeParent=1;resizeParentMax=0;resizeLast=0;collapsible=0;marginTop=12;marginBottom=12;stackSpacing=0;swimlaneFillColor=light-dark(#ECECFF,#1f2020);whiteSpace=wrap;fillColor=light-dark(#ECECFF,#1f2020);strokeColor=light-dark(#9370DB,#cccccc);fontColor=light-dark(#333333,#cccccc);fontFamily=Trebuchet MS,Verdana,Arial,sans-serif;" vertex="1">
            <mxGeometry height="240" width="404" x="1103" y="1482" as="geometry" />
          </mxCell>
        </UserObject>
        <mxCell id="48" parent="47" style="text;fontSize=16;strokeColor=none;fillColor=none;align=left;verticalAlign=middle;spacingLeft=10;spacingRight=12;spacingBottom=2;overflow=hidden;rotatable=0;points=[[0,0.5],[1,0.5]];portConstraint=eastwest;fontFamily=Trebuchet MS,Verdana,Arial,sans-serif;fontColor=light-dark(#333333,#cccccc);" value="-SecretKey masterKey" vertex="1">
          <mxGeometry height="24" width="404" y="60" as="geometry" />
        </mxCell>
        <mxCell id="49" parent="47" style="text;fontSize=16;strokeColor=none;fillColor=none;align=left;verticalAlign=middle;spacingLeft=10;spacingRight=12;spacingBottom=2;overflow=hidden;rotatable=0;points=[[0,0.5],[1,0.5]];portConstraint=eastwest;fontFamily=Trebuchet MS,Verdana,Arial,sans-serif;fontColor=light-dark(#333333,#cccccc);" value="-String TRANSFORMATION" vertex="1">
          <mxGeometry height="24" width="404" y="84" as="geometry" />
        </mxCell>
        <mxCell id="50" parent="47" style="text;fontSize=16;strokeColor=none;fillColor=none;align=left;verticalAlign=middle;spacingLeft=10;spacingRight=12;spacingBottom=2;overflow=hidden;rotatable=0;points=[[0,0.5],[1,0.5]];portConstraint=eastwest;fontFamily=Trebuchet MS,Verdana,Arial,sans-serif;fontColor=light-dark(#333333,#cccccc);" value="-int TAG_LENGTH_BITS" vertex="1">
          <mxGeometry height="24" width="404" y="108" as="geometry" />
        </mxCell>
        <mxCell id="51" parent="47" style="line;strokeWidth=1;fillColor=none;spacingLeft=3;spacingRight=3;rotatable=0;points=[];strokeColor=inherit;" vertex="1">
          <mxGeometry height="24" width="404" y="132" as="geometry" />
        </mxCell>
        <mxCell id="52" parent="47" style="text;fontSize=16;strokeColor=none;fillColor=none;align=left;verticalAlign=middle;spacingLeft=10;spacingRight=12;spacingBottom=2;overflow=hidden;rotatable=0;points=[[0,0.5],[1,0.5]];portConstraint=eastwest;fontFamily=Trebuchet MS,Verdana,Arial,sans-serif;fontColor=light-dark(#333333,#cccccc);" value="+String encrypt(String plainText)" vertex="1">
          <mxGeometry height="24" width="404" y="156" as="geometry" />
        </mxCell>
        <mxCell id="53" parent="47" style="text;fontSize=16;strokeColor=none;fillColor=none;align=left;verticalAlign=middle;spacingLeft=10;spacingRight=12;spacingBottom=2;overflow=hidden;rotatable=0;points=[[0,0.5],[1,0.5]];portConstraint=eastwest;fontFamily=Trebuchet MS,Verdana,Arial,sans-serif;fontColor=light-dark(#333333,#cccccc);" value="+String decrypt(String encryptedPayload)" vertex="1">
          <mxGeometry height="24" width="404" y="180" as="geometry" />
        </mxCell>
        <mxCell id="54" parent="47" style="text;fontSize=16;strokeColor=none;fillColor=none;align=left;verticalAlign=middle;spacingLeft=10;spacingRight=12;spacingBottom=2;overflow=hidden;rotatable=0;points=[[0,0.5],[1,0.5]];portConstraint=eastwest;fontFamily=Trebuchet MS,Verdana,Arial,sans-serif;fontColor=light-dark(#333333,#cccccc);" value="+SecretKey loadMasterKeyFromEnvironment()" vertex="1">
          <mxGeometry height="24" width="404" y="204" as="geometry" />
        </mxCell>
        <UserObject label="&lt;b&gt;DatabaseConnection&lt;/b&gt;" mermaidId="n:DatabaseConnection" mermaidBaseStyle="swimlane;html=1;fontStyle=1;fontSize=16;align=center;verticalAlign=middle;horizontal=1;childLayout=stackLayout;startSize=48;horizontalStack=0;resizeParent=1;resizeParentMax=0;resizeLast=0;collapsible=0;marginTop=12;marginBottom=12;stackSpacing=0;swimlaneFillColor=light-dark(#ECECFF,#1f2020);whiteSpace=wrap;fillColor=light-dark(#ECECFF,#1f2020);strokeColor=light-dark(#9370DB,#cccccc);fontColor=light-dark(#333333,#cccccc);fontFamily=Trebuchet MS,Verdana,Arial,sans-serif;" mermaidBaseValue="&lt;b&gt;DatabaseConnection&lt;/b&gt;" id="55">
          <mxCell parent="102" style="swimlane;html=1;fontStyle=1;fontSize=16;align=center;verticalAlign=middle;horizontal=1;childLayout=stackLayout;startSize=48;horizontalStack=0;resizeParent=1;resizeParentMax=0;resizeLast=0;collapsible=0;marginTop=12;marginBottom=12;stackSpacing=0;swimlaneFillColor=light-dark(#ECECFF,#1f2020);whiteSpace=wrap;fillColor=light-dark(#ECECFF,#1f2020);strokeColor=light-dark(#9370DB,#cccccc);fontColor=light-dark(#333333,#cccccc);fontFamily=Trebuchet MS,Verdana,Arial,sans-serif;" vertex="1">
            <mxGeometry height="288" width="306" x="170" y="1458" as="geometry" />
          </mxCell>
        </UserObject>
        <mxCell id="56" parent="55" style="text;fontSize=16;strokeColor=none;fillColor=none;align=left;verticalAlign=middle;spacingLeft=10;spacingRight=12;spacingBottom=2;overflow=hidden;rotatable=0;points=[[0,0.5],[1,0.5]];portConstraint=eastwest;fontFamily=Trebuchet MS,Verdana,Arial,sans-serif;fontColor=light-dark(#333333,#cccccc);" value="-String URL" vertex="1">
          <mxGeometry height="24" width="306" y="60" as="geometry" />
        </mxCell>
        <mxCell id="57" parent="55" style="text;fontSize=16;strokeColor=none;fillColor=none;align=left;verticalAlign=middle;spacingLeft=10;spacingRight=12;spacingBottom=2;overflow=hidden;rotatable=0;points=[[0,0.5],[1,0.5]];portConstraint=eastwest;fontFamily=Trebuchet MS,Verdana,Arial,sans-serif;fontColor=light-dark(#333333,#cccccc);" value="-String USER" vertex="1">
          <mxGeometry height="24" width="306" y="84" as="geometry" />
        </mxCell>
        <mxCell id="58" parent="55" style="text;fontSize=16;strokeColor=none;fillColor=none;align=left;verticalAlign=middle;spacingLeft=10;spacingRight=12;spacingBottom=2;overflow=hidden;rotatable=0;points=[[0,0.5],[1,0.5]];portConstraint=eastwest;fontFamily=Trebuchet MS,Verdana,Arial,sans-serif;fontColor=light-dark(#333333,#cccccc);" value="-String PASS" vertex="1">
          <mxGeometry height="24" width="306" y="108" as="geometry" />
        </mxCell>
        <mxCell id="59" parent="55" style="text;fontSize=16;strokeColor=none;fillColor=none;align=left;verticalAlign=middle;spacingLeft=10;spacingRight=12;spacingBottom=2;overflow=hidden;rotatable=0;points=[[0,0.5],[1,0.5]];portConstraint=eastwest;fontFamily=Trebuchet MS,Verdana,Arial,sans-serif;fontColor=light-dark(#333333,#cccccc);" value="-Connection connection" vertex="1">
          <mxGeometry height="24" width="306" y="132" as="geometry" />
        </mxCell>
        <mxCell id="60" parent="55" style="line;strokeWidth=1;fillColor=none;spacingLeft=3;spacingRight=3;rotatable=0;points=[];strokeColor=inherit;" vertex="1">
          <mxGeometry height="24" width="306" y="156" as="geometry" />
        </mxCell>
        <mxCell id="61" parent="55" style="text;fontSize=16;strokeColor=none;fillColor=none;align=left;verticalAlign=middle;spacingLeft=10;spacingRight=12;spacingBottom=2;overflow=hidden;rotatable=0;points=[[0,0.5],[1,0.5]];portConstraint=eastwest;fontFamily=Trebuchet MS,Verdana,Arial,sans-serif;fontColor=light-dark(#333333,#cccccc);" value="+void init()" vertex="1">
          <mxGeometry height="24" width="306" y="180" as="geometry" />
        </mxCell>
        <mxCell id="62" parent="55" style="text;fontSize=16;strokeColor=none;fillColor=none;align=left;verticalAlign=middle;spacingLeft=10;spacingRight=12;spacingBottom=2;overflow=hidden;rotatable=0;points=[[0,0.5],[1,0.5]];portConstraint=eastwest;fontFamily=Trebuchet MS,Verdana,Arial,sans-serif;fontColor=light-dark(#333333,#cccccc);" value="+Connection getConnection()" vertex="1">
          <mxGeometry height="24" width="306" y="204" as="geometry" />
        </mxCell>
        <mxCell id="63" parent="55" style="text;fontSize=16;strokeColor=none;fillColor=none;align=left;verticalAlign=middle;spacingLeft=10;spacingRight=12;spacingBottom=2;overflow=hidden;rotatable=0;points=[[0,0.5],[1,0.5]];portConstraint=eastwest;fontFamily=Trebuchet MS,Verdana,Arial,sans-serif;fontColor=light-dark(#333333,#cccccc);" value="+boolean testConnection()" vertex="1">
          <mxGeometry height="24" width="306" y="228" as="geometry" />
        </mxCell>
        <mxCell id="64" parent="55" style="text;fontSize=16;strokeColor=none;fillColor=none;align=left;verticalAlign=middle;spacingLeft=10;spacingRight=12;spacingBottom=2;overflow=hidden;rotatable=0;points=[[0,0.5],[1,0.5]];portConstraint=eastwest;fontFamily=Trebuchet MS,Verdana,Arial,sans-serif;fontColor=light-dark(#333333,#cccccc);" value="+void close()" vertex="1">
          <mxGeometry height="24" width="306" y="252" as="geometry" />
        </mxCell>
        <UserObject label="&lt;b&gt;ApiController&lt;/b&gt;" mermaidId="n:ApiController" mermaidBaseStyle="swimlane;html=1;fontStyle=1;fontSize=16;align=center;verticalAlign=middle;horizontal=1;childLayout=stackLayout;startSize=48;horizontalStack=0;resizeParent=1;resizeParentMax=0;resizeLast=0;collapsible=0;marginTop=12;marginBottom=12;stackSpacing=0;swimlaneFillColor=light-dark(#ECECFF,#1f2020);whiteSpace=wrap;fillColor=light-dark(#ECECFF,#1f2020);strokeColor=light-dark(#9370DB,#cccccc);fontColor=light-dark(#333333,#cccccc);fontFamily=Trebuchet MS,Verdana,Arial,sans-serif;" mermaidBaseValue="&lt;b&gt;ApiController&lt;/b&gt;" id="65">
          <mxCell parent="102" style="swimlane;html=1;fontStyle=1;fontSize=16;align=center;verticalAlign=middle;horizontal=1;childLayout=stackLayout;startSize=48;horizontalStack=0;resizeParent=1;resizeParentMax=0;resizeLast=0;collapsible=0;marginTop=12;marginBottom=12;stackSpacing=0;swimlaneFillColor=light-dark(#ECECFF,#1f2020);whiteSpace=wrap;fillColor=light-dark(#ECECFF,#1f2020);strokeColor=light-dark(#9370DB,#cccccc);fontColor=light-dark(#333333,#cccccc);fontFamily=Trebuchet MS,Verdana,Arial,sans-serif;" vertex="1">
            <mxGeometry height="120" width="311" x="838" y="10" as="geometry" />
          </mxCell>
        </UserObject>
        <mxCell id="66" parent="65" style="line;strokeWidth=1;fillColor=none;spacingLeft=3;spacingRight=3;rotatable=0;points=[];strokeColor=inherit;" vertex="1">
          <mxGeometry height="24" width="311" y="60" as="geometry" />
        </mxCell>
        <mxCell id="67" parent="65" style="text;fontSize=16;strokeColor=none;fillColor=none;align=left;verticalAlign=middle;spacingLeft=10;spacingRight=12;spacingBottom=2;overflow=hidden;rotatable=0;points=[[0,0.5],[1,0.5]];portConstraint=eastwest;fontFamily=Trebuchet MS,Verdana,Arial,sans-serif;fontColor=light-dark(#333333,#cccccc);" value="+void registerRoutes(Javalin app)" vertex="1">
          <mxGeometry height="24" width="311" y="84" as="geometry" />
        </mxCell>
        <UserObject label="&lt;b&gt;AuthController&lt;/b&gt;" mermaidId="n:AuthController" mermaidBaseStyle="swimlane;html=1;fontStyle=1;fontSize=16;align=center;verticalAlign=middle;horizontal=1;childLayout=stackLayout;startSize=48;horizontalStack=0;resizeParent=1;resizeParentMax=0;resizeLast=0;collapsible=0;marginTop=12;marginBottom=12;stackSpacing=0;swimlaneFillColor=light-dark(#ECECFF,#1f2020);whiteSpace=wrap;fillColor=light-dark(#ECECFF,#1f2020);strokeColor=light-dark(#9370DB,#cccccc);fontColor=light-dark(#333333,#cccccc);fontFamily=Trebuchet MS,Verdana,Arial,sans-serif;" mermaidBaseValue="&lt;b&gt;AuthController&lt;/b&gt;" id="68">
          <mxCell parent="102" style="swimlane;html=1;fontStyle=1;fontSize=16;align=center;verticalAlign=middle;horizontal=1;childLayout=stackLayout;startSize=48;horizontalStack=0;resizeParent=1;resizeParentMax=0;resizeLast=0;collapsible=0;marginTop=12;marginBottom=12;stackSpacing=0;swimlaneFillColor=light-dark(#ECECFF,#1f2020);whiteSpace=wrap;fillColor=light-dark(#ECECFF,#1f2020);strokeColor=light-dark(#9370DB,#cccccc);fontColor=light-dark(#333333,#cccccc);fontFamily=Trebuchet MS,Verdana,Arial,sans-serif;" vertex="1">
            <mxGeometry height="168" width="308" x="470" y="240" as="geometry" />
          </mxCell>
        </UserObject>
        <mxCell id="69" parent="68" style="line;strokeWidth=1;fillColor=none;spacingLeft=3;spacingRight=3;rotatable=0;points=[];strokeColor=inherit;" vertex="1">
          <mxGeometry height="24" width="308" y="60" as="geometry" />
        </mxCell>
        <mxCell id="70" parent="68" style="text;fontSize=16;strokeColor=none;fillColor=none;align=left;verticalAlign=middle;spacingLeft=10;spacingRight=12;spacingBottom=2;overflow=hidden;rotatable=0;points=[[0,0.5],[1,0.5]];portConstraint=eastwest;fontFamily=Trebuchet MS,Verdana,Arial,sans-serif;fontColor=light-dark(#333333,#cccccc);" value="+void registerUser(Context ctx)" vertex="1">
          <mxGeometry height="24" width="308" y="84" as="geometry" />
        </mxCell>
        <mxCell id="71" parent="68" style="text;fontSize=16;strokeColor=none;fillColor=none;align=left;verticalAlign=middle;spacingLeft=10;spacingRight=12;spacingBottom=2;overflow=hidden;rotatable=0;points=[[0,0.5],[1,0.5]];portConstraint=eastwest;fontFamily=Trebuchet MS,Verdana,Arial,sans-serif;fontColor=light-dark(#333333,#cccccc);" value="+void loginUser(Context ctx)" vertex="1">
          <mxGeometry height="24" width="308" y="108" as="geometry" />
        </mxCell>
        <mxCell id="72" parent="68" style="text;fontSize=16;strokeColor=none;fillColor=none;align=left;verticalAlign=middle;spacingLeft=10;spacingRight=12;spacingBottom=2;overflow=hidden;rotatable=0;points=[[0,0.5],[1,0.5]];portConstraint=eastwest;fontFamily=Trebuchet MS,Verdana,Arial,sans-serif;fontColor=light-dark(#333333,#cccccc);" value="+void refreshToken(Context ctx)" vertex="1">
          <mxGeometry height="24" width="308" y="132" as="geometry" />
        </mxCell>
        <UserObject label="&lt;b&gt;UserActivities&lt;/b&gt;" mermaidId="n:UserActivities" mermaidBaseStyle="swimlane;html=1;fontStyle=1;fontSize=16;align=center;verticalAlign=middle;horizontal=1;childLayout=stackLayout;startSize=48;horizontalStack=0;resizeParent=1;resizeParentMax=0;resizeLast=0;collapsible=0;marginTop=12;marginBottom=12;stackSpacing=0;swimlaneFillColor=light-dark(#ECECFF,#1f2020);whiteSpace=wrap;fillColor=light-dark(#ECECFF,#1f2020);strokeColor=light-dark(#9370DB,#cccccc);fontColor=light-dark(#333333,#cccccc);fontFamily=Trebuchet MS,Verdana,Arial,sans-serif;" mermaidBaseValue="&lt;b&gt;UserActivities&lt;/b&gt;" id="73">
          <mxCell parent="102" style="swimlane;html=1;fontStyle=1;fontSize=16;align=center;verticalAlign=middle;horizontal=1;childLayout=stackLayout;startSize=48;horizontalStack=0;resizeParent=1;resizeParentMax=0;resizeLast=0;collapsible=0;marginTop=12;marginBottom=12;stackSpacing=0;swimlaneFillColor=light-dark(#ECECFF,#1f2020);whiteSpace=wrap;fillColor=light-dark(#ECECFF,#1f2020);strokeColor=light-dark(#9370DB,#cccccc);fontColor=light-dark(#333333,#cccccc);fontFamily=Trebuchet MS,Verdana,Arial,sans-serif;" vertex="1">
            <mxGeometry height="216" width="331" x="828" y="216" as="geometry" />
          </mxCell>
        </UserObject>
        <mxCell id="74" parent="73" style="line;strokeWidth=1;fillColor=none;spacingLeft=3;spacingRight=3;rotatable=0;points=[];strokeColor=inherit;" vertex="1">
          <mxGeometry height="24" width="331" y="60" as="geometry" />
        </mxCell>
        <mxCell id="75" parent="73" style="text;fontSize=16;strokeColor=none;fillColor=none;align=left;verticalAlign=middle;spacingLeft=10;spacingRight=12;spacingBottom=2;overflow=hidden;rotatable=0;points=[[0,0.5],[1,0.5]];portConstraint=eastwest;fontFamily=Trebuchet MS,Verdana,Arial,sans-serif;fontColor=light-dark(#333333,#cccccc);" value="+void profile(Context ctx)" vertex="1">
          <mxGeometry height="24" width="331" y="84" as="geometry" />
        </mxCell>
        <mxCell id="76" parent="73" style="text;fontSize=16;strokeColor=none;fillColor=none;align=left;verticalAlign=middle;spacingLeft=10;spacingRight=12;spacingBottom=2;overflow=hidden;rotatable=0;points=[[0,0.5],[1,0.5]];portConstraint=eastwest;fontFamily=Trebuchet MS,Verdana,Arial,sans-serif;fontColor=light-dark(#333333,#cccccc);" value="+void getUserAccounts(Context ctx)" vertex="1">
          <mxGeometry height="24" width="331" y="108" as="geometry" />
        </mxCell>
        <mxCell id="77" parent="73" style="text;fontSize=16;strokeColor=none;fillColor=none;align=left;verticalAlign=middle;spacingLeft=10;spacingRight=12;spacingBottom=2;overflow=hidden;rotatable=0;points=[[0,0.5],[1,0.5]];portConstraint=eastwest;fontFamily=Trebuchet MS,Verdana,Arial,sans-serif;fontColor=light-dark(#333333,#cccccc);" value="+void addAccount(Context ctx)" vertex="1">
          <mxGeometry height="24" width="331" y="132" as="geometry" />
        </mxCell>
        <mxCell id="78" parent="73" style="text;fontSize=16;strokeColor=none;fillColor=none;align=left;verticalAlign=middle;spacingLeft=10;spacingRight=12;spacingBottom=2;overflow=hidden;rotatable=0;points=[[0,0.5],[1,0.5]];portConstraint=eastwest;fontFamily=Trebuchet MS,Verdana,Arial,sans-serif;fontColor=light-dark(#333333,#cccccc);" value="+void updateAccount(Context ctx)" vertex="1">
          <mxGeometry height="24" width="331" y="156" as="geometry" />
        </mxCell>
        <mxCell id="79" parent="73" style="text;fontSize=16;strokeColor=none;fillColor=none;align=left;verticalAlign=middle;spacingLeft=10;spacingRight=12;spacingBottom=2;overflow=hidden;rotatable=0;points=[[0,0.5],[1,0.5]];portConstraint=eastwest;fontFamily=Trebuchet MS,Verdana,Arial,sans-serif;fontColor=light-dark(#333333,#cccccc);" value="+void deleteAccount(Context ctx)" vertex="1">
          <mxGeometry height="24" width="331" y="180" as="geometry" />
        </mxCell>
        <UserObject label="&lt;b&gt;AdminActivities&lt;/b&gt;" mermaidId="n:AdminActivities" mermaidBaseStyle="swimlane;html=1;fontStyle=1;fontSize=16;align=center;verticalAlign=middle;horizontal=1;childLayout=stackLayout;startSize=48;horizontalStack=0;resizeParent=1;resizeParentMax=0;resizeLast=0;collapsible=0;marginTop=12;marginBottom=12;stackSpacing=0;swimlaneFillColor=light-dark(#ECECFF,#1f2020);whiteSpace=wrap;fillColor=light-dark(#ECECFF,#1f2020);strokeColor=light-dark(#9370DB,#cccccc);fontColor=light-dark(#333333,#cccccc);fontFamily=Trebuchet MS,Verdana,Arial,sans-serif;" mermaidBaseValue="&lt;b&gt;AdminActivities&lt;/b&gt;" id="80">
          <mxCell parent="102" style="swimlane;html=1;fontStyle=1;fontSize=16;align=center;verticalAlign=middle;horizontal=1;childLayout=stackLayout;startSize=48;horizontalStack=0;resizeParent=1;resizeParentMax=0;resizeLast=0;collapsible=0;marginTop=12;marginBottom=12;stackSpacing=0;swimlaneFillColor=light-dark(#ECECFF,#1f2020);whiteSpace=wrap;fillColor=light-dark(#ECECFF,#1f2020);strokeColor=light-dark(#9370DB,#cccccc);fontColor=light-dark(#333333,#cccccc);fontFamily=Trebuchet MS,Verdana,Arial,sans-serif;" vertex="1">
            <mxGeometry height="192" width="362" x="1209" y="228" as="geometry" />
          </mxCell>
        </UserObject>
        <mxCell id="81" parent="80" style="line;strokeWidth=1;fillColor=none;spacingLeft=3;spacingRight=3;rotatable=0;points=[];strokeColor=inherit;" vertex="1">
          <mxGeometry height="24" width="362" y="60" as="geometry" />
        </mxCell>
        <mxCell id="82" parent="80" style="text;fontSize=16;strokeColor=none;fillColor=none;align=left;verticalAlign=middle;spacingLeft=10;spacingRight=12;spacingBottom=2;overflow=hidden;rotatable=0;points=[[0,0.5],[1,0.5]];portConstraint=eastwest;fontFamily=Trebuchet MS,Verdana,Arial,sans-serif;fontColor=light-dark(#333333,#cccccc);" value="+void getUsers(Context ctx)" vertex="1">
          <mxGeometry height="24" width="362" y="84" as="geometry" />
        </mxCell>
        <mxCell id="83" parent="80" style="text;fontSize=16;strokeColor=none;fillColor=none;align=left;verticalAlign=middle;spacingLeft=10;spacingRight=12;spacingBottom=2;overflow=hidden;rotatable=0;points=[[0,0.5],[1,0.5]];portConstraint=eastwest;fontFamily=Trebuchet MS,Verdana,Arial,sans-serif;fontColor=light-dark(#333333,#cccccc);" value="+void getNumberAccounts(Context ctx)" vertex="1">
          <mxGeometry height="24" width="362" y="108" as="geometry" />
        </mxCell>
        <mxCell id="84" parent="80" style="text;fontSize=16;strokeColor=none;fillColor=none;align=left;verticalAlign=middle;spacingLeft=10;spacingRight=12;spacingBottom=2;overflow=hidden;rotatable=0;points=[[0,0.5],[1,0.5]];portConstraint=eastwest;fontFamily=Trebuchet MS,Verdana,Arial,sans-serif;fontColor=light-dark(#333333,#cccccc);" value="+void updateUser(Context ctx)" vertex="1">
          <mxGeometry height="24" width="362" y="132" as="geometry" />
        </mxCell>
        <mxCell id="85" parent="80" style="text;fontSize=16;strokeColor=none;fillColor=none;align=left;verticalAlign=middle;spacingLeft=10;spacingRight=12;spacingBottom=2;overflow=hidden;rotatable=0;points=[[0,0.5],[1,0.5]];portConstraint=eastwest;fontFamily=Trebuchet MS,Verdana,Arial,sans-serif;fontColor=light-dark(#333333,#cccccc);" value="+void deleteUser(Context ctx)" vertex="1">
          <mxGeometry height="24" width="362" y="156" as="geometry" />
        </mxCell>
        <UserObject label="hérite" mermaidId="e:Role-&gt;Users#0" mermaidBaseStyle="curved=1;startArrow=mermaidExtension;startSize=17;startFill=0;endArrow=none;strokeColor=light-dark(#333333,#cccccc);html=1;fontSize=16;labelBackgroundColor=light-dark(#ECECFF,#1f2020);fontFamily=Trebuchet MS,Verdana,Arial,sans-serif;fontColor=light-dark(#333333,#cccccc);exitX=0.5;exitY=1;entryX=0.08;entryY=0;" mermaidBaseValue="hérite" id="86">
          <mxCell edge="1" parent="102" source="2" style="curved=1;startArrow=mermaidExtension;startSize=17;startFill=0;endArrow=none;strokeColor=light-dark(#333333,#cccccc);html=1;fontSize=16;labelBackgroundColor=light-dark(#ECECFF,#1f2020);fontFamily=Trebuchet MS,Verdana,Arial,sans-serif;fontColor=light-dark(#333333,#cccccc);exitX=0.5;exitY=1;entryX=0.08;entryY=0;" target="10">
            <mxGeometry relative="1" as="geometry">
              <Array as="points">
                <mxPoint x="159" y="481" />
              </Array>
            </mxGeometry>
          </mxCell>
        </UserObject>
        <UserObject label="possède" mermaidId="e:Users-&gt;Accounts#0" mermaidBaseStyle="curved=1;startArrow=mermaidDiamond;startSize=17;startFill=1;endArrow=none;strokeColor=light-dark(#333333,#cccccc);html=1;fontSize=16;labelBackgroundColor=light-dark(#ECECFF,#1f2020);fontFamily=Trebuchet MS,Verdana,Arial,sans-serif;fontColor=light-dark(#333333,#cccccc);exitX=0.71;exitY=1;entryX=0;entryY=0.38;" mermaidBaseValue="possède" id="87">
          <mxCell edge="1" parent="102" source="10" style="curved=1;startArrow=mermaidDiamond;startSize=17;startFill=1;endArrow=none;strokeColor=light-dark(#333333,#cccccc);html=1;fontSize=16;labelBackgroundColor=light-dark(#ECECFF,#1f2020);fontFamily=Trebuchet MS,Verdana,Arial,sans-serif;fontColor=light-dark(#333333,#cccccc);exitX=0.71;exitY=1;entryX=0;entryY=0.38;" target="26">
            <mxGeometry relative="1" as="geometry">
              <Array as="points">
                <mxPoint x="414" y="987" />
              </Array>
            </mxGeometry>
          </mxCell>
        </UserObject>
        <mxCell id="88" parent="87" style="edgeLabel;resizable=0;labelBackgroundColor=none;fontSize=11;spacing=8;align=left;verticalAlign=top;" value="1" vertex="1">
          <mxGeometry relative="1" x="-1" as="geometry" />
        </mxCell>
        <mxCell id="89" parent="87" style="edgeLabel;resizable=0;labelBackgroundColor=none;fontSize=11;spacing=8;align=right;verticalAlign=bottom;" value="0..*" vertex="1">
          <mxGeometry relative="1" x="1" as="geometry" />
        </mxCell>
        <UserObject label="utilise" mermaidId="e:Users-&gt;DatabaseConnection#0" mermaidBaseStyle="curved=1;startArrow=none;endArrow=classic;endSize=9;strokeColor=light-dark(#333333,#cccccc);html=1;fontSize=16;labelBackgroundColor=light-dark(#ECECFF,#1f2020);fontFamily=Trebuchet MS,Verdana,Arial,sans-serif;fontColor=light-dark(#333333,#cccccc);exitX=0.38;exitY=1;entryX=0.39;entryY=0;" mermaidBaseValue="utilise" id="90">
          <mxCell edge="1" parent="102" source="10" style="curved=1;startArrow=none;endArrow=classic;endSize=9;strokeColor=light-dark(#333333,#cccccc);html=1;fontSize=16;labelBackgroundColor=light-dark(#ECECFF,#1f2020);fontFamily=Trebuchet MS,Verdana,Arial,sans-serif;fontColor=light-dark(#333333,#cccccc);exitX=0.38;exitY=1;entryX=0.39;entryY=0;" target="55">
            <mxGeometry relative="1" as="geometry">
              <Array as="points">
                <mxPoint x="281" y="987" />
                <mxPoint x="281" y="1204" />
                <mxPoint x="281" y="1421" />
              </Array>
            </mxGeometry>
          </mxCell>
        </UserObject>
        <UserObject label="utilise" mermaidId="e:Accounts-&gt;DatabaseConnection#0" mermaidBaseStyle="curved=1;startArrow=none;endArrow=classic;endSize=9;strokeColor=light-dark(#333333,#cccccc);html=1;fontSize=16;labelBackgroundColor=light-dark(#ECECFF,#1f2020);fontFamily=Trebuchet MS,Verdana,Arial,sans-serif;fontColor=light-dark(#333333,#cccccc);exitX=0;exitY=0.61;entryX=0.73;entryY=0;" mermaidBaseValue="utilise" id="91">
          <mxCell edge="1" parent="102" source="26" style="curved=1;startArrow=none;endArrow=classic;endSize=9;strokeColor=light-dark(#333333,#cccccc);html=1;fontSize=16;labelBackgroundColor=light-dark(#ECECFF,#1f2020);fontFamily=Trebuchet MS,Verdana,Arial,sans-serif;fontColor=light-dark(#333333,#cccccc);exitX=0;exitY=0.61;entryX=0.73;entryY=0;" target="55">
            <mxGeometry relative="1" as="geometry">
              <Array as="points">
                <mxPoint x="410" y="1421" />
              </Array>
            </mxGeometry>
          </mxCell>
        </UserObject>
        <UserObject label="chiffre" mermaidId="e:Accounts-&gt;AesGcmService#0" mermaidBaseStyle="curved=1;startArrow=none;endArrow=classic;endSize=9;strokeColor=light-dark(#333333,#cccccc);html=1;fontSize=16;labelBackgroundColor=light-dark(#ECECFF,#1f2020);fontFamily=Trebuchet MS,Verdana,Arial,sans-serif;fontColor=light-dark(#333333,#cccccc);exitX=0.5;exitY=1;entryX=0.5;entryY=0;" mermaidBaseValue="chiffre" id="92">
          <mxCell edge="1" parent="102" source="26" style="curved=1;startArrow=none;endArrow=classic;endSize=9;strokeColor=light-dark(#333333,#cccccc);html=1;fontSize=16;labelBackgroundColor=light-dark(#ECECFF,#1f2020);fontFamily=Trebuchet MS,Verdana,Arial,sans-serif;fontColor=light-dark(#333333,#cccccc);exitX=0.5;exitY=1;entryX=0.5;entryY=0;" target="47">
            <mxGeometry relative="1" as="geometry">
              <Array as="points" />
            </mxGeometry>
          </mxCell>
        </UserObject>
        <UserObject label="génère" mermaidId="e:AuthController-&gt;JwtService#0" mermaidBaseStyle="curved=1;startArrow=none;endArrow=classic;endSize=9;strokeColor=light-dark(#333333,#cccccc);html=1;fontSize=16;labelBackgroundColor=light-dark(#ECECFF,#1f2020);fontFamily=Trebuchet MS,Verdana,Arial,sans-serif;fontColor=light-dark(#333333,#cccccc);exitX=1;exitY=0.84;entryX=0.5;entryY=0;" mermaidBaseValue="génère" id="93">
          <mxCell edge="1" parent="102" source="68" style="curved=1;startArrow=none;endArrow=classic;endSize=9;strokeColor=light-dark(#333333,#cccccc);html=1;fontSize=16;labelBackgroundColor=light-dark(#ECECFF,#1f2020);fontFamily=Trebuchet MS,Verdana,Arial,sans-serif;fontColor=light-dark(#333333,#cccccc);exitX=1;exitY=0.84;entryX=0.5;entryY=0;" target="39">
            <mxGeometry relative="1" as="geometry">
              <Array as="points">
                <mxPoint x="1048" y="481" />
              </Array>
            </mxGeometry>
          </mxCell>
        </UserObject>
        <UserObject label="authentifie" mermaidId="e:AuthController-&gt;Users#0" mermaidBaseStyle="curved=1;startArrow=none;endArrow=classic;endSize=9;strokeColor=light-dark(#333333,#cccccc);html=1;fontSize=16;labelBackgroundColor=light-dark(#ECECFF,#1f2020);fontFamily=Trebuchet MS,Verdana,Arial,sans-serif;fontColor=light-dark(#333333,#cccccc);exitX=0.07;exitY=1;entryX=0.62;entryY=0;" mermaidBaseValue="authentifie" id="94">
          <mxCell edge="1" parent="102" source="68" style="curved=1;startArrow=none;endArrow=classic;endSize=9;strokeColor=light-dark(#333333,#cccccc);html=1;fontSize=16;labelBackgroundColor=light-dark(#ECECFF,#1f2020);fontFamily=Trebuchet MS,Verdana,Arial,sans-serif;fontColor=light-dark(#333333,#cccccc);exitX=0.07;exitY=1;entryX=0.62;entryY=0;" target="10">
            <mxGeometry relative="1" as="geometry">
              <Array as="points">
                <mxPoint x="376" y="481" />
              </Array>
            </mxGeometry>
          </mxCell>
        </UserObject>
        <UserObject label="autorise" mermaidId="e:UserActivities-&gt;Users#0" mermaidBaseStyle="curved=1;startArrow=none;endArrow=classic;endSize=9;strokeColor=light-dark(#333333,#cccccc);html=1;fontSize=16;labelBackgroundColor=light-dark(#ECECFF,#1f2020);fontFamily=Trebuchet MS,Verdana,Arial,sans-serif;fontColor=light-dark(#333333,#cccccc);exitX=0;exitY=0.81;entryX=1;entryY=0.14;" mermaidBaseValue="autorise" id="95">
          <mxCell edge="1" parent="102" source="73" style="curved=1;startArrow=none;endArrow=classic;endSize=9;strokeColor=light-dark(#333333,#cccccc);html=1;fontSize=16;labelBackgroundColor=light-dark(#ECECFF,#1f2020);fontFamily=Trebuchet MS,Verdana,Arial,sans-serif;fontColor=light-dark(#333333,#cccccc);exitX=0;exitY=0.81;entryX=1;entryY=0.14;" target="10">
            <mxGeometry relative="1" as="geometry">
              <Array as="points">
                <mxPoint x="605" y="481" />
              </Array>
            </mxGeometry>
          </mxCell>
        </UserObject>
        <UserObject label="gère" mermaidId="e:UserActivities-&gt;Accounts#0" mermaidBaseStyle="curved=1;startArrow=none;endArrow=classic;endSize=9;strokeColor=light-dark(#333333,#cccccc);html=1;fontSize=16;labelBackgroundColor=light-dark(#ECECFF,#1f2020);fontFamily=Trebuchet MS,Verdana,Arial,sans-serif;fontColor=light-dark(#333333,#cccccc);exitX=1;exitY=0.83;entryX=0.61;entryY=0;" mermaidBaseValue="gère" id="96">
          <mxCell edge="1" parent="102" source="73" style="curved=1;startArrow=none;endArrow=classic;endSize=9;strokeColor=light-dark(#333333,#cccccc);html=1;fontSize=16;labelBackgroundColor=light-dark(#ECECFF,#1f2020);fontFamily=Trebuchet MS,Verdana,Arial,sans-serif;fontColor=light-dark(#333333,#cccccc);exitX=1;exitY=0.83;entryX=0.61;entryY=0;" target="26">
            <mxGeometry relative="1" as="geometry">
              <Array as="points">
                <mxPoint x="1352" y="481" />
                <mxPoint x="1352" y="734" />
                <mxPoint x="1352" y="987" />
              </Array>
            </mxGeometry>
          </mxCell>
        </UserObject>
        <UserObject label="administre" mermaidId="e:AdminActivities-&gt;Users#0" mermaidBaseStyle="curved=1;startArrow=none;endArrow=classic;endSize=9;strokeColor=light-dark(#333333,#cccccc);html=1;fontSize=16;labelBackgroundColor=light-dark(#ECECFF,#1f2020);fontFamily=Trebuchet MS,Verdana,Arial,sans-serif;fontColor=light-dark(#333333,#cccccc);exitX=0;exitY=0.77;entryX=1;entryY=0.31;" mermaidBaseValue="administre" id="97">
          <mxCell edge="1" parent="102" source="80" style="curved=1;startArrow=none;endArrow=classic;endSize=9;strokeColor=light-dark(#333333,#cccccc);html=1;fontSize=16;labelBackgroundColor=light-dark(#ECECFF,#1f2020);fontFamily=Trebuchet MS,Verdana,Arial,sans-serif;fontColor=light-dark(#333333,#cccccc);exitX=0;exitY=0.77;entryX=1;entryY=0.31;" target="10">
            <mxGeometry relative="1" as="geometry">
              <Array as="points">
                <mxPoint x="847" y="481" />
              </Array>
            </mxGeometry>
          </mxCell>
        </UserObject>
        <UserObject label="compte" mermaidId="e:AdminActivities-&gt;Accounts#0" mermaidBaseStyle="curved=1;startArrow=none;endArrow=classic;endSize=9;strokeColor=light-dark(#333333,#cccccc);html=1;fontSize=16;labelBackgroundColor=light-dark(#ECECFF,#1f2020);fontFamily=Trebuchet MS,Verdana,Arial,sans-serif;fontColor=light-dark(#333333,#cccccc);exitX=0.82;exitY=1;entryX=1;entryY=0.13;" mermaidBaseValue="compte" id="98">
          <mxCell edge="1" parent="102" source="80" style="curved=1;startArrow=none;endArrow=classic;endSize=9;strokeColor=light-dark(#333333,#cccccc);html=1;fontSize=16;labelBackgroundColor=light-dark(#ECECFF,#1f2020);fontFamily=Trebuchet MS,Verdana,Arial,sans-serif;fontColor=light-dark(#333333,#cccccc);exitX=0.82;exitY=1;entryX=1;entryY=0.13;" target="26">
            <mxGeometry relative="1" as="geometry">
              <Array as="points">
                <mxPoint x="1581" y="481" />
                <mxPoint x="1581" y="734" />
                <mxPoint x="1581" y="987" />
              </Array>
            </mxGeometry>
          </mxCell>
        </UserObject>
        <UserObject label="enregistre" mermaidId="e:ApiController-&gt;AuthController#0" mermaidBaseStyle="curved=1;startArrow=mermaidDiamond;startSize=17;startFill=0;endArrow=none;strokeColor=light-dark(#333333,#cccccc);html=1;fontSize=16;labelBackgroundColor=light-dark(#ECECFF,#1f2020);fontFamily=Trebuchet MS,Verdana,Arial,sans-serif;fontColor=light-dark(#333333,#cccccc);exitX=0;exitY=0.84;entryX=0.5;entryY=0;" mermaidBaseValue="enregistre" id="99">
          <mxCell edge="1" parent="102" source="65" style="curved=1;startArrow=mermaidDiamond;startSize=17;startFill=0;endArrow=none;strokeColor=light-dark(#333333,#cccccc);html=1;fontSize=16;labelBackgroundColor=light-dark(#ECECFF,#1f2020);fontFamily=Trebuchet MS,Verdana,Arial,sans-serif;fontColor=light-dark(#333333,#cccccc);exitX=0;exitY=0.84;entryX=0.5;entryY=0;" target="68">
            <mxGeometry relative="1" as="geometry">
              <Array as="points">
                <mxPoint x="624" y="167" />
              </Array>
            </mxGeometry>
          </mxCell>
        </UserObject>
        <UserObject label="enregistre" mermaidId="e:ApiController-&gt;UserActivities#0" mermaidBaseStyle="curved=1;startArrow=mermaidDiamond;startSize=17;startFill=0;endArrow=none;strokeColor=light-dark(#333333,#cccccc);html=1;fontSize=16;labelBackgroundColor=light-dark(#ECECFF,#1f2020);fontFamily=Trebuchet MS,Verdana,Arial,sans-serif;fontColor=light-dark(#333333,#cccccc);exitX=0.5;exitY=1;entryX=0.5;entryY=0;" mermaidBaseValue="enregistre" id="100">
          <mxCell edge="1" parent="102" source="65" style="curved=1;startArrow=mermaidDiamond;startSize=17;startFill=0;endArrow=none;strokeColor=light-dark(#333333,#cccccc);html=1;fontSize=16;labelBackgroundColor=light-dark(#ECECFF,#1f2020);fontFamily=Trebuchet MS,Verdana,Arial,sans-serif;fontColor=light-dark(#333333,#cccccc);exitX=0.5;exitY=1;entryX=0.5;entryY=0;" target="73">
            <mxGeometry relative="1" as="geometry">
              <Array as="points" />
            </mxGeometry>
          </mxCell>
        </UserObject>
        <UserObject label="enregistre" mermaidId="e:ApiController-&gt;AdminActivities#0" mermaidBaseStyle="curved=1;startArrow=mermaidDiamond;startSize=17;startFill=0;endArrow=none;strokeColor=light-dark(#333333,#cccccc);html=1;fontSize=16;labelBackgroundColor=light-dark(#ECECFF,#1f2020);fontFamily=Trebuchet MS,Verdana,Arial,sans-serif;fontColor=light-dark(#333333,#cccccc);exitX=1;exitY=0.82;entryX=0.5;entryY=0;" mermaidBaseValue="enregistre" id="101">
          <mxCell edge="1" parent="102" source="65" style="curved=1;startArrow=mermaidDiamond;startSize=17;startFill=0;endArrow=none;strokeColor=light-dark(#333333,#cccccc);html=1;fontSize=16;labelBackgroundColor=light-dark(#ECECFF,#1f2020);fontFamily=Trebuchet MS,Verdana,Arial,sans-serif;fontColor=light-dark(#333333,#cccccc);exitX=1;exitY=0.82;entryX=0.5;entryY=0;" target="80">
            <mxGeometry relative="1" as="geometry">
              <Array as="points">
                <mxPoint x="1390" y="167" />
              </Array>
            </mxGeometry>
          </mxCell>
        </UserObject>
      </root>
    </mxGraphModel>
  </diagram>
</mxfile>
        </UserObject>
        <UserObject label="Réinitialiser le mot de passe utilisateur" mermaidId="n:UC_ResetPwd" mermaidBaseStyle="html=1;whiteSpace=wrap;strokeWidth=1;fillColor=light-dark(#ECECFF,#1f2020);strokeColor=light-dark(#9370DB,#cccccc);fontColor=light-dark(#333333,#cccccc);fontFamily=Trebuchet MS,Verdana,Arial,sans-serif;fontSize=16;" mermaidBaseValue="Réinitialiser le mot de passe utilisateur" id="25">
          <mxCell parent="20" style="html=1;whiteSpace=wrap;strokeWidth=1;fillColor=light-dark(#ECECFF,#1f2020);strokeColor=light-dark(#9370DB,#cccccc);fontColor=light-dark(#333333,#cccccc);fontFamily=Trebuchet MS,Verdana,Arial,sans-serif;fontSize=16;rounded=1;roundedPerimeter=1;" vertex="1">
            <mxGeometry height="54" width="342" x="461" y="149" as="geometry" />
          </mxCell>
        </UserObject>
        <UserObject label="Supprimer un utilisateur" mermaidId="n:UC_DeleteUser" mermaidBaseStyle="html=1;whiteSpace=wrap;strokeWidth=1;fillColor=light-dark(#ECECFF,#1f2020);strokeColor=light-dark(#9370DB,#cccccc);fontColor=light-dark(#333333,#cccccc);fontFamily=Trebuchet MS,Verdana,Arial,sans-serif;fontSize=16;" mermaidBaseValue="Supprimer un utilisateur" id="26">
          <mxCell parent="20" style="html=1;whiteSpace=wrap;strokeWidth=1;fillColor=light-dark(#ECECFF,#1f2020);strokeColor=light-dark(#9370DB,#cccccc);fontColor=light-dark(#333333,#cccccc);fontFamily=Trebuchet MS,Verdana,Arial,sans-serif;fontSize=16;rounded=1;roundedPerimeter=1;" vertex="1">
            <mxGeometry height="54" width="234" x="66" y="45" as="geometry" />
          </mxCell>
        </UserObject>
        <UserObject label="Confirmer / annuler la suppression" mermaidId="n:UC_ConfirmDeleteUser" mermaidBaseStyle="html=1;whiteSpace=wrap;strokeWidth=1;fillColor=light-dark(#ECECFF,#1f2020);strokeColor=light-dark(#9370DB,#cccccc);fontColor=light-dark(#333333,#cccccc);fontFamily=Trebuchet MS,Verdana,Arial,sans-serif;fontSize=16;" mermaidBaseValue="Confirmer / annuler la suppression" id="27">
          <mxCell parent="20" style="html=1;whiteSpace=wrap;strokeWidth=1;fillColor=light-dark(#ECECFF,#1f2020);strokeColor=light-dark(#9370DB,#cccccc);fontColor=light-dark(#333333,#cccccc);fontFamily=Trebuchet MS,Verdana,Arial,sans-serif;fontSize=16;rounded=1;roundedPerimeter=1;" vertex="1">
            <mxGeometry height="54" width="310" x="477" y="45" as="geometry" />
          </mxCell>
        </UserObject>
        <UserObject label="&amp;lt;&amp;lt;include&amp;gt;&amp;gt;" mermaidId="e:UC_EditUser-&gt;UC_Role#0" mermaidBaseStyle="curved=1;dashed=1;dashPattern=2 3;fixDash=1;startArrow=none;endArrow=block;endSize=7;strokeColor=light-dark(#333333,#cccccc);html=1;fontSize=16;labelBackgroundColor=light-dark(#E8E8E88D,#2a2a2a8D);fontFamily=Trebuchet MS,Verdana,Arial,sans-serif;fontColor=light-dark(#333333,#cccccc);exitX=0.72;exitY=1;entryX=0;entryY=0.5;" mermaidBaseValue="inclut" id="50">
          <mxCell edge="1" parent="20" source="23" style="curved=1;dashed=1;dashPattern=2 3;fixDash=1;startArrow=none;endArrow=open;endSize=7;strokeColor=light-dark(#333333,#cccccc);html=1;fontSize=16;labelBackgroundColor=light-dark(#E8E8E88D,#2a2a2a8D);fontFamily=Trebuchet MS,Verdana,Arial,sans-serif;fontColor=light-dark(#333333,#cccccc);exitX=0.72;exitY=1;entryX=0;entryY=0.5;endFill=0;rounded=1;" target="24">
            <mxGeometry relative="1" as="geometry">
              <Array as="points">
                <mxPoint x="370" y="332" />
                <mxPoint x="416" y="332" />
              </Array>
            </mxGeometry>
          </mxCell>
        </UserObject>
        <UserObject label="&amp;lt;&amp;lt;include&amp;gt;&amp;gt;" mermaidId="e:UC_EditUser-&gt;UC_ResetPwd#0" mermaidBaseStyle="curved=1;dashed=1;dashPattern=2 3;fixDash=1;startArrow=none;endArrow=block;endSize=7;strokeColor=light-dark(#333333,#cccccc);html=1;fontSize=16;labelBackgroundColor=light-dark(#E8E8E88D,#2a2a2a8D);fontFamily=Trebuchet MS,Verdana,Arial,sans-serif;fontColor=light-dark(#333333,#cccccc);exitX=0.94;exitY=0;entryX=0;entryY=0.5;" mermaidBaseValue="inclut" id="51">
          <mxCell edge="1" parent="20" source="23" style="curved=1;dashed=1;dashPattern=2 3;fixDash=1;startArrow=none;endArrow=open;endSize=7;strokeColor=light-dark(#333333,#cccccc);html=1;fontSize=16;labelBackgroundColor=light-dark(#E8E8E88D,#2a2a2a8D);fontFamily=Trebuchet MS,Verdana,Arial,sans-serif;fontColor=light-dark(#333333,#cccccc);exitX=0.94;exitY=0;entryX=0;entryY=0.5;endFill=0;rounded=1;" target="25">
            <mxGeometry relative="1" as="geometry">
              <Array as="points">
                <mxPoint x="370" y="176" />
                <mxPoint x="416" y="176" />
              </Array>
            </mxGeometry>
          </mxCell>
        </UserObject>
        <UserObject label="&amp;lt;&amp;lt;include&amp;gt;&amp;gt;" mermaidId="e:UC_DeleteUser-&gt;UC_ConfirmDeleteUser#0" mermaidBaseStyle="curved=1;dashed=1;dashPattern=2 3;fixDash=1;startArrow=none;endArrow=block;endSize=7;strokeColor=light-dark(#333333,#cccccc);html=1;fontSize=16;labelBackgroundColor=light-dark(#E8E8E88D,#2a2a2a8D);fontFamily=Trebuchet MS,Verdana,Arial,sans-serif;fontColor=light-dark(#333333,#cccccc);exitX=1;exitY=0.5;entryX=0;entryY=0.5;" mermaidBaseValue="inclut" id="52">
          <mxCell edge="1" parent="20" source="26" style="curved=1;dashed=1;dashPattern=2 3;fixDash=1;startArrow=none;endArrow=open;endSize=7;strokeColor=light-dark(#333333,#cccccc);html=1;fontSize=16;labelBackgroundColor=light-dark(#E8E8E88D,#2a2a2a8D);fontFamily=Trebuchet MS,Verdana,Arial,sans-serif;fontColor=light-dark(#333333,#cccccc);exitX=1;exitY=0.5;entryX=0;entryY=0.5;endFill=0;rounded=1;" target="27">
            <mxGeometry relative="1" as="geometry">
              <Array as="points" />
            </mxGeometry>
          </mxCell>
        </UserObject>
        <UserObject label="&amp;lt;&amp;lt;include&amp;gt;&amp;gt;" mermaidId="e:UC_Profile-&gt;UC_List#0" mermaidBaseStyle="curved=1;dashed=1;dashPattern=2 3;fixDash=1;startArrow=none;endArrow=block;endSize=7;strokeColor=light-dark(#333333,#cccccc);html=1;fontSize=16;labelBackgroundColor=light-dark(#E8E8E88D,#2a2a2a8D);fontFamily=Trebuchet MS,Verdana,Arial,sans-serif;fontColor=light-dark(#333333,#cccccc);exitX=1;exitY=0.5;entryX=0;entryY=0.7;" mermaidBaseValue="inclut" id="47">
          <mxCell edge="1" parent="2" source="8" style="curved=1;dashed=1;dashPattern=2 3;fixDash=1;startArrow=none;endArrow=open;endSize=7;strokeColor=light-dark(#333333,#cccccc);html=1;fontSize=16;labelBackgroundColor=light-dark(#E8E8E88D,#2a2a2a8D);fontFamily=Trebuchet MS,Verdana,Arial,sans-serif;fontColor=light-dark(#333333,#cccccc);exitX=1;exitY=0.5;entryX=0;entryY=0.7;endFill=0;rounded=1;" target="12">
            <mxGeometry relative="1" as="geometry">
              <Array as="points">
                <mxPoint x="420" y="1470" />
                <mxPoint x="466" y="1134" />
              </Array>
            </mxGeometry>
          </mxCell>
        </UserObject>
        <UserObject label="" mermaidId="e:User-&gt;UC_Register#0" mermaidBaseStyle="curved=1;startArrow=none;endArrow=block;endSize=7;strokeColor=light-dark(#333333,#cccccc);exitX=0.54;exitY=1;entryX=0;entryY=0.5;" mermaidBaseValue="" id="30">
          <mxCell edge="1" parent="53" style="curved=1;startArrow=none;endArrow=none;endSize=7;strokeColor=light-dark(#333333,#cccccc);entryX=0;entryY=0.5;endFill=0;rounded=1;" target="4">
            <mxGeometry relative="1" as="geometry">
              <Array as="points">
                <mxPoint x="430" y="1832" />
                <mxPoint x="455" y="1832" />
                <mxPoint x="480" y="1832" />
              </Array>
              <mxPoint x="310" y="1250" as="sourcePoint" />
            </mxGeometry>
          </mxCell>
        </UserObject>
        <UserObject label="" mermaidId="e:User-&gt;UC_Login#0" mermaidBaseStyle="curved=1;startArrow=none;endArrow=block;endSize=7;strokeColor=light-dark(#333333,#cccccc);exitX=0.55;exitY=1;entryX=0;entryY=0.5;" mermaidBaseValue="" id="31">
          <mxCell edge="1" parent="53" style="curved=1;startArrow=none;endArrow=none;endSize=7;strokeColor=light-dark(#333333,#cccccc);entryX=0;entryY=0.5;endFill=0;rounded=1;" target="5">
            <mxGeometry relative="1" as="geometry">
              <Array as="points">
                <mxPoint x="430" y="1728" />
                <mxPoint x="455" y="1728" />
                <mxPoint x="480" y="1728" />
              </Array>
              <mxPoint x="330" y="1250" as="sourcePoint" />
            </mxGeometry>
          </mxCell>
        </UserObject>
        <UserObject label="" mermaidId="e:User-&gt;UC_Refresh#0" mermaidBaseStyle="curved=1;startArrow=none;endArrow=block;endSize=7;strokeColor=light-dark(#333333,#cccccc);exitX=0.56;exitY=1;entryX=0;entryY=0.5;" mermaidBaseValue="" id="32">
          <mxCell edge="1" parent="53" style="curved=1;startArrow=none;endArrow=none;endSize=7;strokeColor=light-dark(#333333,#cccccc);entryX=0;entryY=0.5;endFill=0;rounded=1;" target="7">
            <mxGeometry relative="1" as="geometry">
              <Array as="points">
                <mxPoint x="430" y="1584" />
                <mxPoint x="455" y="1584" />
                <mxPoint x="480" y="1584" />
              </Array>
              <mxPoint x="340" y="1250" as="sourcePoint" />
            </mxGeometry>
          </mxCell>
        </UserObject>
        <UserObject label="" mermaidId="e:User-&gt;UC_Profile#0" mermaidBaseStyle="curved=1;startArrow=none;endArrow=block;endSize=7;strokeColor=light-dark(#333333,#cccccc);exitX=0.59;exitY=1;entryX=0;entryY=0.5;" mermaidBaseValue="" id="33">
          <mxCell edge="1" parent="53" style="curved=1;startArrow=none;endArrow=none;endSize=7;strokeColor=light-dark(#333333,#cccccc);entryX=0;entryY=0.5;endFill=0;rounded=1;" target="8">
            <mxGeometry relative="1" as="geometry">
              <Array as="points">
                <mxPoint x="430" y="1480" />
                <mxPoint x="455" y="1480" />
                <mxPoint x="480" y="1480" />
              </Array>
              <mxPoint x="360" y="1250" as="sourcePoint" />
            </mxGeometry>
          </mxCell>
        </UserObject>
        <UserObject label="" mermaidId="e:User-&gt;UC_Reload#0" mermaidBaseStyle="curved=1;startArrow=none;endArrow=block;endSize=7;strokeColor=light-dark(#333333,#cccccc);exitX=0.64;exitY=1;entryX=0;entryY=0.5;" mermaidBaseValue="" id="34">
          <mxCell edge="1" parent="53" style="curved=1;startArrow=none;endArrow=none;endSize=7;strokeColor=light-dark(#333333,#cccccc);entryX=0;entryY=0.5;endFill=0;rounded=1;" target="9">
            <mxGeometry relative="1" as="geometry">
              <Array as="points">
                <mxPoint x="430" y="1376" />
                <mxPoint x="455" y="1376" />
                <mxPoint x="480" y="1376" />
              </Array>
              <mxPoint x="370" y="1250" as="sourcePoint" />
            </mxGeometry>
          </mxCell>
        </UserObject>
        <UserObject label="" mermaidId="e:User-&gt;UC_Logout#0" mermaidBaseStyle="curved=1;startArrow=none;endArrow=block;endSize=7;strokeColor=light-dark(#333333,#cccccc);exitX=0.84;exitY=1;entryX=0;entryY=0.5;" mermaidBaseValue="" id="35">
          <mxCell edge="1" parent="53" style="curved=1;startArrow=none;endArrow=none;endSize=7;strokeColor=light-dark(#333333,#cccccc);exitX=0.84;exitY=1;entryX=0;entryY=0.5;endFill=0;rounded=1;" target="10">
            <mxGeometry relative="1" as="geometry">
              <Array as="points">
                <mxPoint x="430" y="1272" />
                <mxPoint x="455" y="1272" />
                <mxPoint x="480" y="1272" />
              </Array>
              <mxPoint x="383.4" y="1235.9999999999998" as="sourcePoint" />
            </mxGeometry>
          </mxCell>
        </UserObject>
        <UserObject label="" mermaidId="e:User-&gt;UC_List#0" mermaidBaseStyle="curved=1;startArrow=none;endArrow=block;endSize=7;strokeColor=light-dark(#333333,#cccccc);exitX=0.79;exitY=0;entryX=0;entryY=0.3;" mermaidBaseValue="" id="36">
          <mxCell edge="1" parent="53" style="curved=1;startArrow=none;endArrow=none;endSize=7;strokeColor=light-dark(#333333,#cccccc);exitX=0.79;exitY=0;entryX=0;entryY=0.3;endFill=0;rounded=1;" target="12">
            <mxGeometry relative="1" as="geometry">
              <Array as="points">
                <mxPoint x="430" y="1113" />
                <mxPoint x="455" y="1113" />
                <mxPoint x="480" y="1113" />
                <mxPoint x="668" y="1113" />
                <mxPoint x="855" y="1113" />
                <mxPoint x="901" y="1113" />
              </Array>
              <mxPoint x="376.64999999999986" y="1163" as="sourcePoint" />
            </mxGeometry>
          </mxCell>
        </UserObject>
        <UserObject label="" mermaidId="e:User-&gt;UC_Gen#0" mermaidBaseStyle="curved=1;startArrow=none;endArrow=block;endSize=7;strokeColor=light-dark(#333333,#cccccc);exitX=0.67;exitY=0;entryX=0;entryY=0.5;" mermaidBaseValue="" id="37">
          <mxCell edge="1" parent="53" style="curved=1;startArrow=none;endArrow=none;endSize=7;strokeColor=light-dark(#333333,#cccccc);exitX=0.67;exitY=0;entryX=0;entryY=0.5;endFill=0;rounded=1;" target="13">
            <mxGeometry relative="1" as="geometry">
              <Array as="points">
                <mxPoint x="430" y="1051" />
                <mxPoint x="455" y="1051" />
                <mxPoint x="480" y="1051" />
              </Array>
              <mxPoint x="360.45000000000005" y="1163" as="sourcePoint" />
            </mxGeometry>
          </mxCell>
        </UserObject>
        <UserObject label="" mermaidId="e:User-&gt;UC_Add#0" mermaidBaseStyle="curved=1;startArrow=none;endArrow=block;endSize=7;strokeColor=light-dark(#333333,#cccccc);exitX=0.6;exitY=0;entryX=0;entryY=0.5;" mermaidBaseValue="" id="38">
          <mxCell edge="1" parent="53" style="curved=1;startArrow=none;endArrow=none;endSize=7;strokeColor=light-dark(#333333,#cccccc);exitX=0.6;exitY=0;entryX=0;entryY=0.5;endFill=0;rounded=1;" target="14">
            <mxGeometry relative="1" as="geometry">
              <Array as="points">
                <mxPoint x="430" y="947" />
                <mxPoint x="455" y="947" />
                <mxPoint x="480" y="947" />
              </Array>
              <mxPoint x="351" y="1163" as="sourcePoint" />
            </mxGeometry>
          </mxCell>
        </UserObject>
        <UserObject label="" mermaidId="e:User-&gt;UC_Edit#0" mermaidBaseStyle="curved=1;startArrow=none;endArrow=block;endSize=7;strokeColor=light-dark(#333333,#cccccc);exitX=0.57;exitY=0;entryX=0;entryY=0.5;" mermaidBaseValue="" id="39">
          <mxCell edge="1" parent="53" style="curved=1;startArrow=none;endArrow=none;endSize=7;strokeColor=light-dark(#333333,#cccccc);exitX=0.57;exitY=0;entryX=0;entryY=0.5;endFill=0;rounded=1;" target="16">
            <mxGeometry relative="1" as="geometry">
              <Array as="points">
                <mxPoint x="430" y="843" />
                <mxPoint x="455" y="843" />
                <mxPoint x="480" y="843" />
              </Array>
              <mxPoint x="346.95000000000005" y="1163" as="sourcePoint" />
            </mxGeometry>
          </mxCell>
        </UserObject>
        <UserObject label="" mermaidId="e:User-&gt;UC_Toggle#0" mermaidBaseStyle="curved=1;startArrow=none;endArrow=block;endSize=7;strokeColor=light-dark(#333333,#cccccc);exitX=0.56;exitY=0;entryX=0;entryY=0.5;" mermaidBaseValue="" id="40">
          <mxCell edge="1" parent="53" style="curved=1;startArrow=none;endArrow=none;endSize=7;strokeColor=light-dark(#333333,#cccccc);exitX=0.56;exitY=0;entryX=0;entryY=0.5;endFill=0;rounded=1;" target="17">
            <mxGeometry relative="1" as="geometry">
              <Array as="points">
                <mxPoint x="430" y="739" />
                <mxPoint x="455" y="739" />
                <mxPoint x="480" y="739" />
              </Array>
              <mxPoint x="345.60000000000014" y="1163" as="sourcePoint" />
            </mxGeometry>
          </mxCell>
        </UserObject>
        <UserObject label="" mermaidId="e:User-&gt;UC_Delete#0" mermaidBaseStyle="curved=1;startArrow=none;endArrow=block;endSize=7;strokeColor=light-dark(#333333,#cccccc);exitX=0.54;exitY=0;entryX=0;entryY=0.5;" mermaidBaseValue="" id="41">
          <mxCell edge="1" parent="53" style="curved=1;startArrow=none;endArrow=none;endSize=7;strokeColor=light-dark(#333333,#cccccc);exitX=0.54;exitY=0;entryX=0;entryY=0.5;endFill=0;rounded=1;" target="18">
            <mxGeometry relative="1" as="geometry">
              <Array as="points">
                <mxPoint x="430" y="635" />
                <mxPoint x="455" y="635" />
                <mxPoint x="480" y="635" />
              </Array>
              <mxPoint x="342.9" y="1163" as="sourcePoint" />
            </mxGeometry>
          </mxCell>
        </UserObject>
        <UserObject label="hérite" mermaidId="e:Admin-&gt;User#0" mermaidBaseStyle="curved=1;startArrow=none;endArrow=block;endSize=7;strokeColor=light-dark(#333333,#cccccc);html=1;fontSize=16;labelBackgroundColor=light-dark(#E8E8E88D,#2a2a2a8D);fontFamily=Trebuchet MS,Verdana,Arial,sans-serif;fontColor=light-dark(#333333,#cccccc);exitX=0.53;exitY=1;entryX=0;entryY=0.51;" mermaidBaseValue="hérite" id="42">
          <mxCell edge="1" parent="53" style="curved=1;startArrow=none;endArrow=block;endSize=7;strokeColor=light-dark(#333333,#cccccc);html=1;fontSize=16;labelBackgroundColor=light-dark(#E8E8E88D,#2a2a2a8D);fontFamily=Trebuchet MS,Verdana,Arial,sans-serif;fontColor=light-dark(#333333,#cccccc);entryX=0;entryY=0.51;rounded=1;">
            <mxGeometry relative="1" x="-0.0197" as="geometry">
              <Array as="points">
                <mxPoint x="224" y="1200" />
              </Array>
              <mxPoint x="100" y="440" as="sourcePoint" />
              <mxPoint x="270" y="1200.2300000000002" as="targetPoint" />
            </mxGeometry>
          </mxCell>
        </UserObject>
        <UserObject label="" mermaidId="e:Admin-&gt;UC_Users#0" mermaidBaseStyle="curved=1;startArrow=none;endArrow=block;endSize=7;strokeColor=light-dark(#333333,#cccccc);exitX=0.77;exitY=1;entryX=0;entryY=0.5;" mermaidBaseValue="" id="43">
          <mxCell edge="1" parent="53" style="curved=1;startArrow=none;endArrow=none;endSize=7;strokeColor=light-dark(#333333,#cccccc);entryX=0;entryY=0.5;endFill=0;rounded=1;" target="21">
            <mxGeometry relative="1" x="-0.0498" as="geometry">
              <Array as="points">
                <mxPoint x="224" y="491" />
                <mxPoint x="338" y="491" />
                <mxPoint x="430" y="491" />
                <mxPoint x="455" y="491" />
                <mxPoint x="480" y="491" />
              </Array>
              <mxPoint x="150" y="440" as="sourcePoint" />
            </mxGeometry>
          </mxCell>
        </UserObject>
        <UserObject label="" mermaidId="e:Admin-&gt;UC_Stats#0" mermaidBaseStyle="curved=1;startArrow=none;endArrow=block;endSize=7;strokeColor=light-dark(#333333,#cccccc);exitX=1;exitY=0.49;entryX=0;entryY=0.5;" mermaidBaseValue="" id="44">
          <mxCell edge="1" parent="53" style="curved=1;startArrow=none;endArrow=none;endSize=7;strokeColor=light-dark(#333333,#cccccc);exitX=1;exitY=0.49;entryX=0;entryY=0.5;endFill=0;rounded=1;" target="22">
            <mxGeometry relative="1" as="geometry">
              <Array as="points" />
              <mxPoint x="177" y="386.77" as="sourcePoint" />
            </mxGeometry>
          </mxCell>
        </UserObject>
        <UserObject label="" mermaidId="e:Admin-&gt;UC_EditUser#0" mermaidBaseStyle="curved=1;startArrow=none;endArrow=block;endSize=7;strokeColor=light-dark(#333333,#cccccc);exitX=0.77;exitY=0;entryX=0;entryY=0.5;" mermaidBaseValue="" id="45">
          <mxCell edge="1" parent="53" style="curved=1;startArrow=none;endArrow=none;endSize=7;strokeColor=light-dark(#333333,#cccccc);exitX=0.77;exitY=0;entryX=0;entryY=0.5;endFill=0;rounded=1;" target="23">
            <mxGeometry relative="1" as="geometry">
              <Array as="points">
                <mxPoint x="224" y="283" />
                <mxPoint x="338" y="283" />
                <mxPoint x="430" y="283" />
                <mxPoint x="455" y="283" />
                <mxPoint x="480" y="283" />
              </Array>
              <mxPoint x="138.59000000000003" y="351" as="sourcePoint" />
            </mxGeometry>
          </mxCell>
        </UserObject>
        <UserObject label="" mermaidId="e:Admin-&gt;UC_DeleteUser#0" mermaidBaseStyle="curved=1;startArrow=none;endArrow=block;endSize=7;strokeColor=light-dark(#333333,#cccccc);exitX=0.61;exitY=0;entryX=0;entryY=0.5;" mermaidBaseValue="" id="46">
          <mxCell edge="1" parent="53" style="curved=1;startArrow=none;endArrow=none;endSize=7;strokeColor=light-dark(#333333,#cccccc);exitX=0.61;exitY=0;entryX=0;entryY=0.5;endFill=0;rounded=1;" target="26">
            <mxGeometry relative="1" as="geometry">
              <Array as="points">
                <mxPoint x="224" y="127" />
                <mxPoint x="338" y="127" />
                <mxPoint x="430" y="127" />
                <mxPoint x="455" y="127" />
                <mxPoint x="480" y="127" />
              </Array>
              <mxPoint x="111.87" y="351" as="sourcePoint" />
            </mxGeometry>
          </mxCell>
        </UserObject>
        <mxCell id="_jSDeN6eyaMF-yaqFwGB-53" parent="53" style="shape=umlActor;verticalLabelPosition=bottom;verticalAlign=top;html=1;outlineConnect=0;labelPerimeter=1;fontColor=light-dark(#F0F0F0,#FFFFFF);rounded=1;roundedPerimeter=1;" value="&lt;span style=&quot;font-family: &amp;quot;Trebuchet MS&amp;quot;, Verdana, Arial, sans-serif; font-size: 16px; white-space: normal;&quot;&gt;&lt;b&gt;Administrateur&lt;/b&gt;&lt;/span&gt;" vertex="1">
          <mxGeometry height="60" width="30" x="80" y="350" as="geometry" />
        </mxCell>
        <mxCell id="_jSDeN6eyaMF-yaqFwGB-54" parent="53" style="shape=umlActor;verticalLabelPosition=bottom;verticalAlign=top;html=1;outlineConnect=0;labelPerimeter=1;fontColor=light-dark(#F0F0F0,#FFFFFF);rounded=1;roundedPerimeter=1;" value="&lt;span style=&quot;font-family: &amp;quot;Trebuchet MS&amp;quot;, Verdana, Arial, sans-serif; font-size: 16px; white-space: normal;&quot;&gt;&lt;b&gt;Utilisateur&lt;/b&gt;&lt;/span&gt;" vertex="1">
          <mxGeometry height="60" width="30" x="310" y="1160" as="geometry" />
        </mxCell>
      </root>
    </mxGraphModel>
  </diagram>
</mxfile>

```

> **Note sur les permissions :** l’inscription et la connexion sont publiques. Les actions de session/tableau de bord et la gestion des comptes exigent un `accessToken` valide et sont strictement filtrées par `id_user`. Le renouvellement de session utilise le `refreshToken`. Les actions d’administration exigent en plus `id_role = 1`.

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

```drawio
<mxfile>
  <diagram id="bDOe3ACjtcKtt1VTJ3-O" name="Page-1">
    <mxGraphModel dx="2090" dy="1807" grid="1" gridSize="10" guides="1" tooltips="0" connect="1" arrows="1" fold="1" page="1" pageScale="1" pageWidth="850" pageHeight="1100" math="0" shadow="0">
      <root>
        <mxCell id="0" />
        <mxCell id="1" parent="0" />
        <UserObject label="" mermaidData="{&#xa;  &quot;data&quot;: &quot;classDiagram\r\n    class Role {\r\n        #int id_role\r\n        #String role_name\r\n        +Role(int id_role, String role_name)\r\n        +int getId_role()\r\n        +String getRole_name()\r\n        +boolean exists()\r\n    }\r\n\r\n    class Users {\r\n        #int id_user\r\n        #String email\r\n        #String phone\r\n        #String username\r\n        #String password\r\n        #Date date_created\r\n        +boolean save()\r\n        +boolean update()\r\n        +boolean delete()\r\n        +Users getUserByEmail()\r\n        +Users getUserById(int id)\r\n        +List~Users~ getAllUsers()\r\n        +boolean checkPassword(String password)\r\n        +boolean isAdmin()\r\n    }\r\n\r\n    class Accounts {\r\n        -int id_account\r\n        -String account_type\r\n        -String account_username\r\n        -String account_pass\r\n        -Date date_created\r\n        -Date date_updated\r\n        +List~Accounts~ getAllAccountsByUser()\r\n        +Accounts getAccountById()\r\n        +boolean save()\r\n        +boolean update()\r\n        +boolean deleteAccount()\r\n    }\r\n\r\n    class JwtService {\r\n        -SecretKey SIGNING_KEY\r\n        -long ACCESS_TOKEN_EXPIRATION_MINUTES\r\n        +String generateAccessToken(Users user)\r\n        +String generateRefreshToken(Users user)\r\n        +boolean validateToken(String token)\r\n        +Claims getClaims(String token)\r\n    }\r\n\r\n    class AesGcmService {\r\n        -SecretKey masterKey\r\n        -String TRANSFORMATION\r\n        -int TAG_LENGTH_BITS\r\n        +String encrypt(String plainText)\r\n        +String decrypt(String encryptedPayload)\r\n        +SecretKey loadMasterKeyFromEnvironment()\r\n    }\r\n\r\n    class DatabaseConnection {\r\n        -String URL\r\n        -String USER\r\n        -String PASS\r\n        -Connection connection\r\n        +void init()\r\n        +Connection getConnection()\r\n        +boolean testConnection()\r\n        +void close()\r\n    }\r\n\r\n    class ApiController {\r\n        +void registerRoutes(Javalin app)\r\n    }\r\n\r\n    class AuthController {\r\n        +void registerUser(Context ctx)\r\n        +void loginUser(Context ctx)\r\n        +void refreshToken(Context ctx)\r\n    }\r\n\r\n    class UserActivities {\r\n        +void profile(Context ctx)\r\n        +void getUserAccounts(Context ctx)\r\n        +void addAccount(Context ctx)\r\n        +void updateAccount(Context ctx)\r\n        +void deleteAccount(Context ctx)\r\n    }\r\n\r\n    class AdminActivities {\r\n        +void getUsers(Context ctx)\r\n        +void getNumberAccounts(Context ctx)\r\n        +void updateUser(Context ctx)\r\n        +void deleteUser(Context ctx)\r\n    }\r\n\r\n    Role &lt;|-- Users : hérite\r\n    Users \&quot;1\&quot; *-- \&quot;0..*\&quot; Accounts : possède\r\n    Users --&gt; DatabaseConnection : utilise\r\n    Accounts --&gt; DatabaseConnection : utilise\r\n    Accounts --&gt; AesGcmService : chiffre\r\n    AuthController --&gt; JwtService : génère\r\n    AuthController --&gt; Users : authentifie\r\n    UserActivities --&gt; Users : autorise\r\n    UserActivities --&gt; Accounts : gère\r\n    AdminActivities --&gt; Users : administre\r\n    AdminActivities --&gt; Accounts : compte\r\n    ApiController o-- AuthController : enregistre\r\n    ApiController o-- UserActivities : enregistre\r\n    ApiController o-- AdminActivities : enregistre&quot;,&#xa;  &quot;config&quot;: null&#xa;}" id="102">
          <mxCell connectable="0" parent="1" style="group;transparentBounds=1;editIcon=1;lockedGroup=0;groupPadding=10;" vertex="1">
            <mxGeometry as="geometry" />
          </mxCell>
        </UserObject>
        <UserObject label="&lt;b&gt;Role&lt;/b&gt;" mermaidId="n:Role" mermaidBaseStyle="swimlane;html=1;fontStyle=1;fontSize=16;align=center;verticalAlign=middle;horizontal=1;childLayout=stackLayout;startSize=48;horizontalStack=0;resizeParent=1;resizeParentMax=0;resizeLast=0;collapsible=0;marginTop=12;marginBottom=12;stackSpacing=0;swimlaneFillColor=light-dark(#ECECFF,#1f2020);whiteSpace=wrap;fillColor=light-dark(#ECECFF,#1f2020);strokeColor=light-dark(#9370DB,#cccccc);fontColor=light-dark(#333333,#cccccc);fontFamily=Trebuchet MS,Verdana,Arial,sans-serif;" mermaidBaseValue="&lt;b&gt;Role&lt;/b&gt;" id="2">
          <mxCell parent="102" style="swimlane;html=1;fontStyle=1;fontSize=16;align=center;verticalAlign=middle;horizontal=1;childLayout=stackLayout;startSize=48;horizontalStack=0;resizeParent=1;resizeParentMax=0;resizeLast=0;collapsible=0;marginTop=12;marginBottom=12;stackSpacing=0;swimlaneFillColor=light-dark(#ECECFF,#1f2020);whiteSpace=wrap;fillColor=light-dark(#ECECFF,#1f2020);strokeColor=light-dark(#9370DB,#cccccc);fontColor=light-dark(#333333,#cccccc);fontFamily=Trebuchet MS,Verdana,Arial,sans-serif;" vertex="1">
            <mxGeometry height="240" width="298" x="10" y="204" as="geometry" />
          </mxCell>
        </UserObject>
        <mxCell id="3" parent="2" style="text;fontSize=16;strokeColor=none;fillColor=none;align=left;verticalAlign=middle;spacingLeft=10;spacingRight=12;spacingBottom=2;overflow=hidden;rotatable=0;points=[[0,0.5],[1,0.5]];portConstraint=eastwest;fontFamily=Trebuchet MS,Verdana,Arial,sans-serif;fontColor=light-dark(#333333,#cccccc);" value="#int id_role" vertex="1">
          <mxGeometry height="24" width="298" y="60" as="geometry" />
        </mxCell>
        <mxCell id="4" parent="2" style="text;fontSize=16;strokeColor=none;fillColor=none;align=left;verticalAlign=middle;spacingLeft=10;spacingRight=12;spacingBottom=2;overflow=hidden;rotatable=0;points=[[0,0.5],[1,0.5]];portConstraint=eastwest;fontFamily=Trebuchet MS,Verdana,Arial,sans-serif;fontColor=light-dark(#333333,#cccccc);" value="#String role_name" vertex="1">
          <mxGeometry height="24" width="298" y="84" as="geometry" />
        </mxCell>
        <mxCell id="5" parent="2" style="line;strokeWidth=1;fillColor=none;spacingLeft=3;spacingRight=3;rotatable=0;points=[];strokeColor=inherit;" vertex="1">
          <mxGeometry height="24" width="298" y="108" as="geometry" />
        </mxCell>
        <mxCell id="6" parent="2" style="text;fontSize=16;strokeColor=none;fillColor=none;align=left;verticalAlign=middle;spacingLeft=10;spacingRight=12;spacingBottom=2;overflow=hidden;rotatable=0;points=[[0,0.5],[1,0.5]];portConstraint=eastwest;fontFamily=Trebuchet MS,Verdana,Arial,sans-serif;fontColor=light-dark(#333333,#cccccc);" value="+Role(int id_role, String role_name)" vertex="1">
          <mxGeometry height="24" width="298" y="132" as="geometry" />
        </mxCell>
        <mxCell id="7" parent="2" style="text;fontSize=16;strokeColor=none;fillColor=none;align=left;verticalAlign=middle;spacingLeft=10;spacingRight=12;spacingBottom=2;overflow=hidden;rotatable=0;points=[[0,0.5],[1,0.5]];portConstraint=eastwest;fontFamily=Trebuchet MS,Verdana,Arial,sans-serif;fontColor=light-dark(#333333,#cccccc);" value="+int getId_role()" vertex="1">
          <mxGeometry height="24" width="298" y="156" as="geometry" />
        </mxCell>
        <mxCell id="8" parent="2" style="text;fontSize=16;strokeColor=none;fillColor=none;align=left;verticalAlign=middle;spacingLeft=10;spacingRight=12;spacingBottom=2;overflow=hidden;rotatable=0;points=[[0,0.5],[1,0.5]];portConstraint=eastwest;fontFamily=Trebuchet MS,Verdana,Arial,sans-serif;fontColor=light-dark(#333333,#cccccc);" value="+String getRole_name()" vertex="1">
          <mxGeometry height="24" width="298" y="180" as="geometry" />
        </mxCell>
        <mxCell id="9" parent="2" style="text;fontSize=16;strokeColor=none;fillColor=none;align=left;verticalAlign=middle;spacingLeft=10;spacingRight=12;spacingBottom=2;overflow=hidden;rotatable=0;points=[[0,0.5],[1,0.5]];portConstraint=eastwest;fontFamily=Trebuchet MS,Verdana,Arial,sans-serif;fontColor=light-dark(#333333,#cccccc);" value="+boolean exists()" vertex="1">
          <mxGeometry height="24" width="298" y="204" as="geometry" />
        </mxCell>
        <UserObject label="&lt;b&gt;Users&lt;/b&gt;" mermaidId="n:Users" mermaidBaseStyle="swimlane;html=1;fontStyle=1;fontSize=16;align=center;verticalAlign=middle;horizontal=1;childLayout=stackLayout;startSize=48;horizontalStack=0;resizeParent=1;resizeParentMax=0;resizeLast=0;collapsible=0;marginTop=12;marginBottom=12;stackSpacing=0;swimlaneFillColor=light-dark(#ECECFF,#1f2020);whiteSpace=wrap;fillColor=light-dark(#ECECFF,#1f2020);strokeColor=light-dark(#9370DB,#cccccc);fontColor=light-dark(#333333,#cccccc);fontFamily=Trebuchet MS,Verdana,Arial,sans-serif;" mermaidBaseValue="&lt;b&gt;Users&lt;/b&gt;" id="10">
          <mxCell parent="102" style="swimlane;html=1;fontStyle=1;fontSize=16;align=center;verticalAlign=middle;horizontal=1;childLayout=stackLayout;startSize=48;horizontalStack=0;resizeParent=1;resizeParentMax=0;resizeLast=0;collapsible=0;marginTop=12;marginBottom=12;stackSpacing=0;swimlaneFillColor=light-dark(#ECECFF,#1f2020);whiteSpace=wrap;fillColor=light-dark(#ECECFF,#1f2020);strokeColor=light-dark(#9370DB,#cccccc);fontColor=light-dark(#333333,#cccccc);fontFamily=Trebuchet MS,Verdana,Arial,sans-serif;" vertex="1">
            <mxGeometry height="432" width="343" x="158" y="518" as="geometry" />
          </mxCell>
        </UserObject>
        <mxCell id="11" parent="10" style="text;fontSize=16;strokeColor=none;fillColor=none;align=left;verticalAlign=middle;spacingLeft=10;spacingRight=12;spacingBottom=2;overflow=hidden;rotatable=0;points=[[0,0.5],[1,0.5]];portConstraint=eastwest;fontFamily=Trebuchet MS,Verdana,Arial,sans-serif;fontColor=light-dark(#333333,#cccccc);" value="#int id_user" vertex="1">
          <mxGeometry height="24" width="343" y="60" as="geometry" />
        </mxCell>
        <mxCell id="12" parent="10" style="text;fontSize=16;strokeColor=none;fillColor=none;align=left;verticalAlign=middle;spacingLeft=10;spacingRight=12;spacingBottom=2;overflow=hidden;rotatable=0;points=[[0,0.5],[1,0.5]];portConstraint=eastwest;fontFamily=Trebuchet MS,Verdana,Arial,sans-serif;fontColor=light-dark(#333333,#cccccc);" value="#String email" vertex="1">
          <mxGeometry height="24" width="343" y="84" as="geometry" />
        </mxCell>
        <mxCell id="13" parent="10" style="text;fontSize=16;strokeColor=none;fillColor=none;align=left;verticalAlign=middle;spacingLeft=10;spacingRight=12;spacingBottom=2;overflow=hidden;rotatable=0;points=[[0,0.5],[1,0.5]];portConstraint=eastwest;fontFamily=Trebuchet MS,Verdana,Arial,sans-serif;fontColor=light-dark(#333333,#cccccc);" value="#String phone" vertex="1">
          <mxGeometry height="24" width="343" y="108" as="geometry" />
        </mxCell>
        <mxCell id="14" parent="10" style="text;fontSize=16;strokeColor=none;fillColor=none;align=left;verticalAlign=middle;spacingLeft=10;spacingRight=12;spacingBottom=2;overflow=hidden;rotatable=0;points=[[0,0.5],[1,0.5]];portConstraint=eastwest;fontFamily=Trebuchet MS,Verdana,Arial,sans-serif;fontColor=light-dark(#333333,#cccccc);" value="#String username" vertex="1">
          <mxGeometry height="24" width="343" y="132" as="geometry" />
        </mxCell>
        <mxCell id="15" parent="10" style="text;fontSize=16;strokeColor=none;fillColor=none;align=left;verticalAlign=middle;spacingLeft=10;spacingRight=12;spacingBottom=2;overflow=hidden;rotatable=0;points=[[0,0.5],[1,0.5]];portConstraint=eastwest;fontFamily=Trebuchet MS,Verdana,Arial,sans-serif;fontColor=light-dark(#333333,#cccccc);" value="#String password" vertex="1">
          <mxGeometry height="24" width="343" y="156" as="geometry" />
        </mxCell>
        <mxCell id="16" parent="10" style="text;fontSize=16;strokeColor=none;fillColor=none;align=left;verticalAlign=middle;spacingLeft=10;spacingRight=12;spacingBottom=2;overflow=hidden;rotatable=0;points=[[0,0.5],[1,0.5]];portConstraint=eastwest;fontFamily=Trebuchet MS,Verdana,Arial,sans-serif;fontColor=light-dark(#333333,#cccccc);" value="#Date date_created" vertex="1">
          <mxGeometry height="24" width="343" y="180" as="geometry" />
        </mxCell>
        <mxCell id="17" parent="10" style="line;strokeWidth=1;fillColor=none;spacingLeft=3;spacingRight=3;rotatable=0;points=[];strokeColor=inherit;" vertex="1">
          <mxGeometry height="24" width="343" y="204" as="geometry" />
        </mxCell>
        <mxCell id="18" parent="10" style="text;fontSize=16;strokeColor=none;fillColor=none;align=left;verticalAlign=middle;spacingLeft=10;spacingRight=12;spacingBottom=2;overflow=hidden;rotatable=0;points=[[0,0.5],[1,0.5]];portConstraint=eastwest;fontFamily=Trebuchet MS,Verdana,Arial,sans-serif;fontColor=light-dark(#333333,#cccccc);" value="+boolean save()" vertex="1">
          <mxGeometry height="24" width="343" y="228" as="geometry" />
        </mxCell>
        <mxCell id="19" parent="10" style="text;fontSize=16;strokeColor=none;fillColor=none;align=left;verticalAlign=middle;spacingLeft=10;spacingRight=12;spacingBottom=2;overflow=hidden;rotatable=0;points=[[0,0.5],[1,0.5]];portConstraint=eastwest;fontFamily=Trebuchet MS,Verdana,Arial,sans-serif;fontColor=light-dark(#333333,#cccccc);" value="+boolean update()" vertex="1">
          <mxGeometry height="24" width="343" y="252" as="geometry" />
        </mxCell>
        <mxCell id="20" parent="10" style="text;fontSize=16;strokeColor=none;fillColor=none;align=left;verticalAlign=middle;spacingLeft=10;spacingRight=12;spacingBottom=2;overflow=hidden;rotatable=0;points=[[0,0.5],[1,0.5]];portConstraint=eastwest;fontFamily=Trebuchet MS,Verdana,Arial,sans-serif;fontColor=light-dark(#333333,#cccccc);" value="+boolean delete()" vertex="1">
          <mxGeometry height="24" width="343" y="276" as="geometry" />
        </mxCell>
        <mxCell id="21" parent="10" style="text;fontSize=16;strokeColor=none;fillColor=none;align=left;verticalAlign=middle;spacingLeft=10;spacingRight=12;spacingBottom=2;overflow=hidden;rotatable=0;points=[[0,0.5],[1,0.5]];portConstraint=eastwest;fontFamily=Trebuchet MS,Verdana,Arial,sans-serif;fontColor=light-dark(#333333,#cccccc);" value="+Users getUserByEmail()" vertex="1">
          <mxGeometry height="24" width="343" y="300" as="geometry" />
        </mxCell>
        <mxCell id="22" parent="10" style="text;fontSize=16;strokeColor=none;fillColor=none;align=left;verticalAlign=middle;spacingLeft=10;spacingRight=12;spacingBottom=2;overflow=hidden;rotatable=0;points=[[0,0.5],[1,0.5]];portConstraint=eastwest;fontFamily=Trebuchet MS,Verdana,Arial,sans-serif;fontColor=light-dark(#333333,#cccccc);" value="+Users getUserById(int id)" vertex="1">
          <mxGeometry height="24" width="343" y="324" as="geometry" />
        </mxCell>
        <mxCell id="23" parent="10" style="text;fontSize=16;strokeColor=none;fillColor=none;align=left;verticalAlign=middle;spacingLeft=10;spacingRight=12;spacingBottom=2;overflow=hidden;rotatable=0;points=[[0,0.5],[1,0.5]];portConstraint=eastwest;fontFamily=Trebuchet MS,Verdana,Arial,sans-serif;fontColor=light-dark(#333333,#cccccc);" value="+List&lt;Users&gt; getAllUsers()" vertex="1">
          <mxGeometry height="24" width="343" y="348" as="geometry" />
        </mxCell>
        <mxCell id="24" parent="10" style="text;fontSize=16;strokeColor=none;fillColor=none;align=left;verticalAlign=middle;spacingLeft=10;spacingRight=12;spacingBottom=2;overflow=hidden;rotatable=0;points=[[0,0.5],[1,0.5]];portConstraint=eastwest;fontFamily=Trebuchet MS,Verdana,Arial,sans-serif;fontColor=light-dark(#333333,#cccccc);" value="+boolean checkPassword(String password)" vertex="1">
          <mxGeometry height="24" width="343" y="372" as="geometry" />
        </mxCell>
        <mxCell id="25" parent="10" style="text;fontSize=16;strokeColor=none;fillColor=none;align=left;verticalAlign=middle;spacingLeft=10;spacingRight=12;spacingBottom=2;overflow=hidden;rotatable=0;points=[[0,0.5],[1,0.5]];portConstraint=eastwest;fontFamily=Trebuchet MS,Verdana,Arial,sans-serif;fontColor=light-dark(#333333,#cccccc);" value="+boolean isAdmin()" vertex="1">
          <mxGeometry height="24" width="343" y="396" as="geometry" />
        </mxCell>
        <UserObject label="&lt;b&gt;Accounts&lt;/b&gt;" mermaidId="n:Accounts" mermaidBaseStyle="swimlane;html=1;fontStyle=1;fontSize=16;align=center;verticalAlign=middle;horizontal=1;childLayout=stackLayout;startSize=48;horizontalStack=0;resizeParent=1;resizeParentMax=0;resizeLast=0;collapsible=0;marginTop=12;marginBottom=12;stackSpacing=0;swimlaneFillColor=light-dark(#ECECFF,#1f2020);whiteSpace=wrap;fillColor=light-dark(#ECECFF,#1f2020);strokeColor=light-dark(#9370DB,#cccccc);fontColor=light-dark(#333333,#cccccc);fontFamily=Trebuchet MS,Verdana,Arial,sans-serif;" mermaidBaseValue="&lt;b&gt;Accounts&lt;/b&gt;" id="26">
          <mxCell parent="102" style="swimlane;html=1;fontStyle=1;fontSize=16;align=center;verticalAlign=middle;horizontal=1;childLayout=stackLayout;startSize=48;horizontalStack=0;resizeParent=1;resizeParentMax=0;resizeLast=0;collapsible=0;marginTop=12;marginBottom=12;stackSpacing=0;swimlaneFillColor=light-dark(#ECECFF,#1f2020);whiteSpace=wrap;fillColor=light-dark(#ECECFF,#1f2020);strokeColor=light-dark(#9370DB,#cccccc);fontColor=light-dark(#333333,#cccccc);fontFamily=Trebuchet MS,Verdana,Arial,sans-serif;" vertex="1">
            <mxGeometry height="360" width="342" x="1134" y="1024" as="geometry" />
          </mxCell>
        </UserObject>
        <mxCell id="27" parent="26" style="text;fontSize=16;strokeColor=none;fillColor=none;align=left;verticalAlign=middle;spacingLeft=10;spacingRight=12;spacingBottom=2;overflow=hidden;rotatable=0;points=[[0,0.5],[1,0.5]];portConstraint=eastwest;fontFamily=Trebuchet MS,Verdana,Arial,sans-serif;fontColor=light-dark(#333333,#cccccc);" value="-int id_account" vertex="1">
          <mxGeometry height="24" width="342" y="60" as="geometry" />
        </mxCell>
        <mxCell id="28" parent="26" style="text;fontSize=16;strokeColor=none;fillColor=none;align=left;verticalAlign=middle;spacingLeft=10;spacingRight=12;spacingBottom=2;overflow=hidden;rotatable=0;points=[[0,0.5],[1,0.5]];portConstraint=eastwest;fontFamily=Trebuchet MS,Verdana,Arial,sans-serif;fontColor=light-dark(#333333,#cccccc);" value="-String account_type" vertex="1">
          <mxGeometry height="24" width="342" y="84" as="geometry" />
        </mxCell>
        <mxCell id="29" parent="26" style="text;fontSize=16;strokeColor=none;fillColor=none;align=left;verticalAlign=middle;spacingLeft=10;spacingRight=12;spacingBottom=2;overflow=hidden;rotatable=0;points=[[0,0.5],[1,0.5]];portConstraint=eastwest;fontFamily=Trebuchet MS,Verdana,Arial,sans-serif;fontColor=light-dark(#333333,#cccccc);" value="-String account_username" vertex="1">
          <mxGeometry height="24" width="342" y="108" as="geometry" />
        </mxCell>
        <mxCell id="30" parent="26" style="text;fontSize=16;strokeColor=none;fillColor=none;align=left;verticalAlign=middle;spacingLeft=10;spacingRight=12;spacingBottom=2;overflow=hidden;rotatable=0;points=[[0,0.5],[1,0.5]];portConstraint=eastwest;fontFamily=Trebuchet MS,Verdana,Arial,sans-serif;fontColor=light-dark(#333333,#cccccc);" value="-String account_pass" vertex="1">
          <mxGeometry height="24" width="342" y="132" as="geometry" />
        </mxCell>
        <mxCell id="31" parent="26" style="text;fontSize=16;strokeColor=none;fillColor=none;align=left;verticalAlign=middle;spacingLeft=10;spacingRight=12;spacingBottom=2;overflow=hidden;rotatable=0;points=[[0,0.5],[1,0.5]];portConstraint=eastwest;fontFamily=Trebuchet MS,Verdana,Arial,sans-serif;fontColor=light-dark(#333333,#cccccc);" value="-Date date_created" vertex="1">
          <mxGeometry height="24" width="342" y="156" as="geometry" />
        </mxCell>
        <mxCell id="32" parent="26" style="text;fontSize=16;strokeColor=none;fillColor=none;align=left;verticalAlign=middle;spacingLeft=10;spacingRight=12;spacingBottom=2;overflow=hidden;rotatable=0;points=[[0,0.5],[1,0.5]];portConstraint=eastwest;fontFamily=Trebuchet MS,Verdana,Arial,sans-serif;fontColor=light-dark(#333333,#cccccc);" value="-Date date_updated" vertex="1">
          <mxGeometry height="24" width="342" y="180" as="geometry" />
        </mxCell>
        <mxCell id="33" parent="26" style="line;strokeWidth=1;fillColor=none;spacingLeft=3;spacingRight=3;rotatable=0;points=[];strokeColor=inherit;" vertex="1">
          <mxGeometry height="24" width="342" y="204" as="geometry" />
        </mxCell>
        <mxCell id="34" parent="26" style="text;fontSize=16;strokeColor=none;fillColor=none;align=left;verticalAlign=middle;spacingLeft=10;spacingRight=12;spacingBottom=2;overflow=hidden;rotatable=0;points=[[0,0.5],[1,0.5]];portConstraint=eastwest;fontFamily=Trebuchet MS,Verdana,Arial,sans-serif;fontColor=light-dark(#333333,#cccccc);" value="+List&lt;Accounts&gt; getAllAccountsByUser()" vertex="1">
          <mxGeometry height="24" width="342" y="228" as="geometry" />
        </mxCell>
        <mxCell id="35" parent="26" style="text;fontSize=16;strokeColor=none;fillColor=none;align=left;verticalAlign=middle;spacingLeft=10;spacingRight=12;spacingBottom=2;overflow=hidden;rotatable=0;points=[[0,0.5],[1,0.5]];portConstraint=eastwest;fontFamily=Trebuchet MS,Verdana,Arial,sans-serif;fontColor=light-dark(#333333,#cccccc);" value="+Accounts getAccountById()" vertex="1">
          <mxGeometry height="24" width="342" y="252" as="geometry" />
        </mxCell>
        <mxCell id="36" parent="26" style="text;fontSize=16;strokeColor=none;fillColor=none;align=left;verticalAlign=middle;spacingLeft=10;spacingRight=12;spacingBottom=2;overflow=hidden;rotatable=0;points=[[0,0.5],[1,0.5]];portConstraint=eastwest;fontFamily=Trebuchet MS,Verdana,Arial,sans-serif;fontColor=light-dark(#333333,#cccccc);" value="+boolean save()" vertex="1">
          <mxGeometry height="24" width="342" y="276" as="geometry" />
        </mxCell>
        <mxCell id="37" parent="26" style="text;fontSize=16;strokeColor=none;fillColor=none;align=left;verticalAlign=middle;spacingLeft=10;spacingRight=12;spacingBottom=2;overflow=hidden;rotatable=0;points=[[0,0.5],[1,0.5]];portConstraint=eastwest;fontFamily=Trebuchet MS,Verdana,Arial,sans-serif;fontColor=light-dark(#333333,#cccccc);" value="+boolean update()" vertex="1">
          <mxGeometry height="24" width="342" y="300" as="geometry" />
        </mxCell>
        <mxCell id="38" parent="26" style="text;fontSize=16;strokeColor=none;fillColor=none;align=left;verticalAlign=middle;spacingLeft=10;spacingRight=12;spacingBottom=2;overflow=hidden;rotatable=0;points=[[0,0.5],[1,0.5]];portConstraint=eastwest;fontFamily=Trebuchet MS,Verdana,Arial,sans-serif;fontColor=light-dark(#333333,#cccccc);" value="+boolean deleteAccount()" vertex="1">
          <mxGeometry height="24" width="342" y="324" as="geometry" />
        </mxCell>
        <UserObject label="&lt;b&gt;JwtService&lt;/b&gt;" mermaidId="n:JwtService" mermaidBaseStyle="swimlane;html=1;fontStyle=1;fontSize=16;align=center;verticalAlign=middle;horizontal=1;childLayout=stackLayout;startSize=48;horizontalStack=0;resizeParent=1;resizeParentMax=0;resizeLast=0;collapsible=0;marginTop=12;marginBottom=12;stackSpacing=0;swimlaneFillColor=light-dark(#ECECFF,#1f2020);whiteSpace=wrap;fillColor=light-dark(#ECECFF,#1f2020);strokeColor=light-dark(#9370DB,#cccccc);fontColor=light-dark(#333333,#cccccc);fontFamily=Trebuchet MS,Verdana,Arial,sans-serif;" mermaidBaseValue="&lt;b&gt;JwtService&lt;/b&gt;" id="39">
          <mxCell parent="102" style="swimlane;html=1;fontStyle=1;fontSize=16;align=center;verticalAlign=middle;horizontal=1;childLayout=stackLayout;startSize=48;horizontalStack=0;resizeParent=1;resizeParentMax=0;resizeLast=0;collapsible=0;marginTop=12;marginBottom=12;stackSpacing=0;swimlaneFillColor=light-dark(#ECECFF,#1f2020);whiteSpace=wrap;fillColor=light-dark(#ECECFF,#1f2020);strokeColor=light-dark(#9370DB,#cccccc);fontColor=light-dark(#333333,#cccccc);fontFamily=Trebuchet MS,Verdana,Arial,sans-serif;" vertex="1">
            <mxGeometry height="240" width="373" x="862" y="614" as="geometry" />
          </mxCell>
        </UserObject>
        <mxCell id="40" parent="39" style="text;fontSize=16;strokeColor=none;fillColor=none;align=left;verticalAlign=middle;spacingLeft=10;spacingRight=12;spacingBottom=2;overflow=hidden;rotatable=0;points=[[0,0.5],[1,0.5]];portConstraint=eastwest;fontFamily=Trebuchet MS,Verdana,Arial,sans-serif;fontColor=light-dark(#333333,#cccccc);" value="-SecretKey SIGNING_KEY" vertex="1">
          <mxGeometry height="24" width="373" y="60" as="geometry" />
        </mxCell>
        <mxCell id="41" parent="39" style="text;fontSize=16;strokeColor=none;fillColor=none;align=left;verticalAlign=middle;spacingLeft=10;spacingRight=12;spacingBottom=2;overflow=hidden;rotatable=0;points=[[0,0.5],[1,0.5]];portConstraint=eastwest;fontFamily=Trebuchet MS,Verdana,Arial,sans-serif;fontColor=light-dark(#333333,#cccccc);" value="-long ACCESS_TOKEN_EXPIRATION_MINUTES" vertex="1">
          <mxGeometry height="24" width="373" y="84" as="geometry" />
        </mxCell>
        <mxCell id="42" parent="39" style="line;strokeWidth=1;fillColor=none;spacingLeft=3;spacingRight=3;rotatable=0;points=[];strokeColor=inherit;" vertex="1">
          <mxGeometry height="24" width="373" y="108" as="geometry" />
        </mxCell>
        <mxCell id="43" parent="39" style="text;fontSize=16;strokeColor=none;fillColor=none;align=left;verticalAlign=middle;spacingLeft=10;spacingRight=12;spacingBottom=2;overflow=hidden;rotatable=0;points=[[0,0.5],[1,0.5]];portConstraint=eastwest;fontFamily=Trebuchet MS,Verdana,Arial,sans-serif;fontColor=light-dark(#333333,#cccccc);" value="+String generateAccessToken(Users user)" vertex="1">
          <mxGeometry height="24" width="373" y="132" as="geometry" />
        </mxCell>
        <mxCell id="44" parent="39" style="text;fontSize=16;strokeColor=none;fillColor=none;align=left;verticalAlign=middle;spacingLeft=10;spacingRight=12;spacingBottom=2;overflow=hidden;rotatable=0;points=[[0,0.5],[1,0.5]];portConstraint=eastwest;fontFamily=Trebuchet MS,Verdana,Arial,sans-serif;fontColor=light-dark(#333333,#cccccc);" value="+String generateRefreshToken(Users user)" vertex="1">
          <mxGeometry height="24" width="373" y="156" as="geometry" />
        </mxCell>
        <mxCell id="45" parent="39" style="text;fontSize=16;strokeColor=none;fillColor=none;align=left;verticalAlign=middle;spacingLeft=10;spacingRight=12;spacingBottom=2;overflow=hidden;rotatable=0;points=[[0,0.5],[1,0.5]];portConstraint=eastwest;fontFamily=Trebuchet MS,Verdana,Arial,sans-serif;fontColor=light-dark(#333333,#cccccc);" value="+boolean validateToken(String token)" vertex="1">
          <mxGeometry height="24" width="373" y="180" as="geometry" />
        </mxCell>
        <mxCell id="46" parent="39" style="text;fontSize=16;strokeColor=none;fillColor=none;align=left;verticalAlign=middle;spacingLeft=10;spacingRight=12;spacingBottom=2;overflow=hidden;rotatable=0;points=[[0,0.5],[1,0.5]];portConstraint=eastwest;fontFamily=Trebuchet MS,Verdana,Arial,sans-serif;fontColor=light-dark(#333333,#cccccc);" value="+Claims getClaims(String token)" vertex="1">
          <mxGeometry height="24" width="373" y="204" as="geometry" />
        </mxCell>
        <UserObject label="&lt;b&gt;AesGcmService&lt;/b&gt;" mermaidId="n:AesGcmService" mermaidBaseStyle="swimlane;html=1;fontStyle=1;fontSize=16;align=center;verticalAlign=middle;horizontal=1;childLayout=stackLayout;startSize=48;horizontalStack=0;resizeParent=1;resizeParentMax=0;resizeLast=0;collapsible=0;marginTop=12;marginBottom=12;stackSpacing=0;swimlaneFillColor=light-dark(#ECECFF,#1f2020);whiteSpace=wrap;fillColor=light-dark(#ECECFF,#1f2020);strokeColor=light-dark(#9370DB,#cccccc);fontColor=light-dark(#333333,#cccccc);fontFamily=Trebuchet MS,Verdana,Arial,sans-serif;" mermaidBaseValue="&lt;b&gt;AesGcmService&lt;/b&gt;" id="47">
          <mxCell parent="102" style="swimlane;html=1;fontStyle=1;fontSize=16;align=center;verticalAlign=middle;horizontal=1;childLayout=stackLayout;startSize=48;horizontalStack=0;resizeParent=1;resizeParentMax=0;resizeLast=0;collapsible=0;marginTop=12;marginBottom=12;stackSpacing=0;swimlaneFillColor=light-dark(#ECECFF,#1f2020);whiteSpace=wrap;fillColor=light-dark(#ECECFF,#1f2020);strokeColor=light-dark(#9370DB,#cccccc);fontColor=light-dark(#333333,#cccccc);fontFamily=Trebuchet MS,Verdana,Arial,sans-serif;" vertex="1">
            <mxGeometry height="240" width="404" x="1103" y="1482" as="geometry" />
          </mxCell>
        </UserObject>
        <mxCell id="48" parent="47" style="text;fontSize=16;strokeColor=none;fillColor=none;align=left;verticalAlign=middle;spacingLeft=10;spacingRight=12;spacingBottom=2;overflow=hidden;rotatable=0;points=[[0,0.5],[1,0.5]];portConstraint=eastwest;fontFamily=Trebuchet MS,Verdana,Arial,sans-serif;fontColor=light-dark(#333333,#cccccc);" value="-SecretKey masterKey" vertex="1">
          <mxGeometry height="24" width="404" y="60" as="geometry" />
        </mxCell>
        <mxCell id="49" parent="47" style="text;fontSize=16;strokeColor=none;fillColor=none;align=left;verticalAlign=middle;spacingLeft=10;spacingRight=12;spacingBottom=2;overflow=hidden;rotatable=0;points=[[0,0.5],[1,0.5]];portConstraint=eastwest;fontFamily=Trebuchet MS,Verdana,Arial,sans-serif;fontColor=light-dark(#333333,#cccccc);" value="-String TRANSFORMATION" vertex="1">
          <mxGeometry height="24" width="404" y="84" as="geometry" />
        </mxCell>
        <mxCell id="50" parent="47" style="text;fontSize=16;strokeColor=none;fillColor=none;align=left;verticalAlign=middle;spacingLeft=10;spacingRight=12;spacingBottom=2;overflow=hidden;rotatable=0;points=[[0,0.5],[1,0.5]];portConstraint=eastwest;fontFamily=Trebuchet MS,Verdana,Arial,sans-serif;fontColor=light-dark(#333333,#cccccc);" value="-int TAG_LENGTH_BITS" vertex="1">
          <mxGeometry height="24" width="404" y="108" as="geometry" />
        </mxCell>
        <mxCell id="51" parent="47" style="line;strokeWidth=1;fillColor=none;spacingLeft=3;spacingRight=3;rotatable=0;points=[];strokeColor=inherit;" vertex="1">
          <mxGeometry height="24" width="404" y="132" as="geometry" />
        </mxCell>
        <mxCell id="52" parent="47" style="text;fontSize=16;strokeColor=none;fillColor=none;align=left;verticalAlign=middle;spacingLeft=10;spacingRight=12;spacingBottom=2;overflow=hidden;rotatable=0;points=[[0,0.5],[1,0.5]];portConstraint=eastwest;fontFamily=Trebuchet MS,Verdana,Arial,sans-serif;fontColor=light-dark(#333333,#cccccc);" value="+String encrypt(String plainText)" vertex="1">
          <mxGeometry height="24" width="404" y="156" as="geometry" />
        </mxCell>
        <mxCell id="53" parent="47" style="text;fontSize=16;strokeColor=none;fillColor=none;align=left;verticalAlign=middle;spacingLeft=10;spacingRight=12;spacingBottom=2;overflow=hidden;rotatable=0;points=[[0,0.5],[1,0.5]];portConstraint=eastwest;fontFamily=Trebuchet MS,Verdana,Arial,sans-serif;fontColor=light-dark(#333333,#cccccc);" value="+String decrypt(String encryptedPayload)" vertex="1">
          <mxGeometry height="24" width="404" y="180" as="geometry" />
        </mxCell>
        <mxCell id="54" parent="47" style="text;fontSize=16;strokeColor=none;fillColor=none;align=left;verticalAlign=middle;spacingLeft=10;spacingRight=12;spacingBottom=2;overflow=hidden;rotatable=0;points=[[0,0.5],[1,0.5]];portConstraint=eastwest;fontFamily=Trebuchet MS,Verdana,Arial,sans-serif;fontColor=light-dark(#333333,#cccccc);" value="+SecretKey loadMasterKeyFromEnvironment()" vertex="1">
          <mxGeometry height="24" width="404" y="204" as="geometry" />
        </mxCell>
        <UserObject label="&lt;b&gt;DatabaseConnection&lt;/b&gt;" mermaidId="n:DatabaseConnection" mermaidBaseStyle="swimlane;html=1;fontStyle=1;fontSize=16;align=center;verticalAlign=middle;horizontal=1;childLayout=stackLayout;startSize=48;horizontalStack=0;resizeParent=1;resizeParentMax=0;resizeLast=0;collapsible=0;marginTop=12;marginBottom=12;stackSpacing=0;swimlaneFillColor=light-dark(#ECECFF,#1f2020);whiteSpace=wrap;fillColor=light-dark(#ECECFF,#1f2020);strokeColor=light-dark(#9370DB,#cccccc);fontColor=light-dark(#333333,#cccccc);fontFamily=Trebuchet MS,Verdana,Arial,sans-serif;" mermaidBaseValue="&lt;b&gt;DatabaseConnection&lt;/b&gt;" id="55">
          <mxCell parent="102" style="swimlane;html=1;fontStyle=1;fontSize=16;align=center;verticalAlign=middle;horizontal=1;childLayout=stackLayout;startSize=48;horizontalStack=0;resizeParent=1;resizeParentMax=0;resizeLast=0;collapsible=0;marginTop=12;marginBottom=12;stackSpacing=0;swimlaneFillColor=light-dark(#ECECFF,#1f2020);whiteSpace=wrap;fillColor=light-dark(#ECECFF,#1f2020);strokeColor=light-dark(#9370DB,#cccccc);fontColor=light-dark(#333333,#cccccc);fontFamily=Trebuchet MS,Verdana,Arial,sans-serif;" vertex="1">
            <mxGeometry height="288" width="306" x="170" y="1458" as="geometry" />
          </mxCell>
        </UserObject>
        <mxCell id="56" parent="55" style="text;fontSize=16;strokeColor=none;fillColor=none;align=left;verticalAlign=middle;spacingLeft=10;spacingRight=12;spacingBottom=2;overflow=hidden;rotatable=0;points=[[0,0.5],[1,0.5]];portConstraint=eastwest;fontFamily=Trebuchet MS,Verdana,Arial,sans-serif;fontColor=light-dark(#333333,#cccccc);" value="-String URL" vertex="1">
          <mxGeometry height="24" width="306" y="60" as="geometry" />
        </mxCell>
        <mxCell id="57" parent="55" style="text;fontSize=16;strokeColor=none;fillColor=none;align=left;verticalAlign=middle;spacingLeft=10;spacingRight=12;spacingBottom=2;overflow=hidden;rotatable=0;points=[[0,0.5],[1,0.5]];portConstraint=eastwest;fontFamily=Trebuchet MS,Verdana,Arial,sans-serif;fontColor=light-dark(#333333,#cccccc);" value="-String USER" vertex="1">
          <mxGeometry height="24" width="306" y="84" as="geometry" />
        </mxCell>
        <mxCell id="58" parent="55" style="text;fontSize=16;strokeColor=none;fillColor=none;align=left;verticalAlign=middle;spacingLeft=10;spacingRight=12;spacingBottom=2;overflow=hidden;rotatable=0;points=[[0,0.5],[1,0.5]];portConstraint=eastwest;fontFamily=Trebuchet MS,Verdana,Arial,sans-serif;fontColor=light-dark(#333333,#cccccc);" value="-String PASS" vertex="1">
          <mxGeometry height="24" width="306" y="108" as="geometry" />
        </mxCell>
        <mxCell id="59" parent="55" style="text;fontSize=16;strokeColor=none;fillColor=none;align=left;verticalAlign=middle;spacingLeft=10;spacingRight=12;spacingBottom=2;overflow=hidden;rotatable=0;points=[[0,0.5],[1,0.5]];portConstraint=eastwest;fontFamily=Trebuchet MS,Verdana,Arial,sans-serif;fontColor=light-dark(#333333,#cccccc);" value="-Connection connection" vertex="1">
          <mxGeometry height="24" width="306" y="132" as="geometry" />
        </mxCell>
        <mxCell id="60" parent="55" style="line;strokeWidth=1;fillColor=none;spacingLeft=3;spacingRight=3;rotatable=0;points=[];strokeColor=inherit;" vertex="1">
          <mxGeometry height="24" width="306" y="156" as="geometry" />
        </mxCell>
        <mxCell id="61" parent="55" style="text;fontSize=16;strokeColor=none;fillColor=none;align=left;verticalAlign=middle;spacingLeft=10;spacingRight=12;spacingBottom=2;overflow=hidden;rotatable=0;points=[[0,0.5],[1,0.5]];portConstraint=eastwest;fontFamily=Trebuchet MS,Verdana,Arial,sans-serif;fontColor=light-dark(#333333,#cccccc);" value="+void init()" vertex="1">
          <mxGeometry height="24" width="306" y="180" as="geometry" />
        </mxCell>
        <mxCell id="62" parent="55" style="text;fontSize=16;strokeColor=none;fillColor=none;align=left;verticalAlign=middle;spacingLeft=10;spacingRight=12;spacingBottom=2;overflow=hidden;rotatable=0;points=[[0,0.5],[1,0.5]];portConstraint=eastwest;fontFamily=Trebuchet MS,Verdana,Arial,sans-serif;fontColor=light-dark(#333333,#cccccc);" value="+Connection getConnection()" vertex="1">
          <mxGeometry height="24" width="306" y="204" as="geometry" />
        </mxCell>
        <mxCell id="63" parent="55" style="text;fontSize=16;strokeColor=none;fillColor=none;align=left;verticalAlign=middle;spacingLeft=10;spacingRight=12;spacingBottom=2;overflow=hidden;rotatable=0;points=[[0,0.5],[1,0.5]];portConstraint=eastwest;fontFamily=Trebuchet MS,Verdana,Arial,sans-serif;fontColor=light-dark(#333333,#cccccc);" value="+boolean testConnection()" vertex="1">
          <mxGeometry height="24" width="306" y="228" as="geometry" />
        </mxCell>
        <mxCell id="64" parent="55" style="text;fontSize=16;strokeColor=none;fillColor=none;align=left;verticalAlign=middle;spacingLeft=10;spacingRight=12;spacingBottom=2;overflow=hidden;rotatable=0;points=[[0,0.5],[1,0.5]];portConstraint=eastwest;fontFamily=Trebuchet MS,Verdana,Arial,sans-serif;fontColor=light-dark(#333333,#cccccc);" value="+void close()" vertex="1">
          <mxGeometry height="24" width="306" y="252" as="geometry" />
        </mxCell>
        <UserObject label="&lt;b&gt;ApiController&lt;/b&gt;" mermaidId="n:ApiController" mermaidBaseStyle="swimlane;html=1;fontStyle=1;fontSize=16;align=center;verticalAlign=middle;horizontal=1;childLayout=stackLayout;startSize=48;horizontalStack=0;resizeParent=1;resizeParentMax=0;resizeLast=0;collapsible=0;marginTop=12;marginBottom=12;stackSpacing=0;swimlaneFillColor=light-dark(#ECECFF,#1f2020);whiteSpace=wrap;fillColor=light-dark(#ECECFF,#1f2020);strokeColor=light-dark(#9370DB,#cccccc);fontColor=light-dark(#333333,#cccccc);fontFamily=Trebuchet MS,Verdana,Arial,sans-serif;" mermaidBaseValue="&lt;b&gt;ApiController&lt;/b&gt;" id="65">
          <mxCell parent="102" style="swimlane;html=1;fontStyle=1;fontSize=16;align=center;verticalAlign=middle;horizontal=1;childLayout=stackLayout;startSize=48;horizontalStack=0;resizeParent=1;resizeParentMax=0;resizeLast=0;collapsible=0;marginTop=12;marginBottom=12;stackSpacing=0;swimlaneFillColor=light-dark(#ECECFF,#1f2020);whiteSpace=wrap;fillColor=light-dark(#ECECFF,#1f2020);strokeColor=light-dark(#9370DB,#cccccc);fontColor=light-dark(#333333,#cccccc);fontFamily=Trebuchet MS,Verdana,Arial,sans-serif;" vertex="1">
            <mxGeometry height="120" width="311" x="838" y="10" as="geometry" />
          </mxCell>
        </UserObject>
        <mxCell id="66" parent="65" style="line;strokeWidth=1;fillColor=none;spacingLeft=3;spacingRight=3;rotatable=0;points=[];strokeColor=inherit;" vertex="1">
          <mxGeometry height="24" width="311" y="60" as="geometry" />
        </mxCell>
        <mxCell id="67" parent="65" style="text;fontSize=16;strokeColor=none;fillColor=none;align=left;verticalAlign=middle;spacingLeft=10;spacingRight=12;spacingBottom=2;overflow=hidden;rotatable=0;points=[[0,0.5],[1,0.5]];portConstraint=eastwest;fontFamily=Trebuchet MS,Verdana,Arial,sans-serif;fontColor=light-dark(#333333,#cccccc);" value="+void registerRoutes(Javalin app)" vertex="1">
          <mxGeometry height="24" width="311" y="84" as="geometry" />
        </mxCell>
        <UserObject label="&lt;b&gt;AuthController&lt;/b&gt;" mermaidId="n:AuthController" mermaidBaseStyle="swimlane;html=1;fontStyle=1;fontSize=16;align=center;verticalAlign=middle;horizontal=1;childLayout=stackLayout;startSize=48;horizontalStack=0;resizeParent=1;resizeParentMax=0;resizeLast=0;collapsible=0;marginTop=12;marginBottom=12;stackSpacing=0;swimlaneFillColor=light-dark(#ECECFF,#1f2020);whiteSpace=wrap;fillColor=light-dark(#ECECFF,#1f2020);strokeColor=light-dark(#9370DB,#cccccc);fontColor=light-dark(#333333,#cccccc);fontFamily=Trebuchet MS,Verdana,Arial,sans-serif;" mermaidBaseValue="&lt;b&gt;AuthController&lt;/b&gt;" id="68">
          <mxCell parent="102" style="swimlane;html=1;fontStyle=1;fontSize=16;align=center;verticalAlign=middle;horizontal=1;childLayout=stackLayout;startSize=48;horizontalStack=0;resizeParent=1;resizeParentMax=0;resizeLast=0;collapsible=0;marginTop=12;marginBottom=12;stackSpacing=0;swimlaneFillColor=light-dark(#ECECFF,#1f2020);whiteSpace=wrap;fillColor=light-dark(#ECECFF,#1f2020);strokeColor=light-dark(#9370DB,#cccccc);fontColor=light-dark(#333333,#cccccc);fontFamily=Trebuchet MS,Verdana,Arial,sans-serif;" vertex="1">
            <mxGeometry height="168" width="308" x="470" y="240" as="geometry" />
          </mxCell>
        </UserObject>
        <mxCell id="69" parent="68" style="line;strokeWidth=1;fillColor=none;spacingLeft=3;spacingRight=3;rotatable=0;points=[];strokeColor=inherit;" vertex="1">
          <mxGeometry height="24" width="308" y="60" as="geometry" />
        </mxCell>
        <mxCell id="70" parent="68" style="text;fontSize=16;strokeColor=none;fillColor=none;align=left;verticalAlign=middle;spacingLeft=10;spacingRight=12;spacingBottom=2;overflow=hidden;rotatable=0;points=[[0,0.5],[1,0.5]];portConstraint=eastwest;fontFamily=Trebuchet MS,Verdana,Arial,sans-serif;fontColor=light-dark(#333333,#cccccc);" value="+void registerUser(Context ctx)" vertex="1">
          <mxGeometry height="24" width="308" y="84" as="geometry" />
        </mxCell>
        <mxCell id="71" parent="68" style="text;fontSize=16;strokeColor=none;fillColor=none;align=left;verticalAlign=middle;spacingLeft=10;spacingRight=12;spacingBottom=2;overflow=hidden;rotatable=0;points=[[0,0.5],[1,0.5]];portConstraint=eastwest;fontFamily=Trebuchet MS,Verdana,Arial,sans-serif;fontColor=light-dark(#333333,#cccccc);" value="+void loginUser(Context ctx)" vertex="1">
          <mxGeometry height="24" width="308" y="108" as="geometry" />
        </mxCell>
        <mxCell id="72" parent="68" style="text;fontSize=16;strokeColor=none;fillColor=none;align=left;verticalAlign=middle;spacingLeft=10;spacingRight=12;spacingBottom=2;overflow=hidden;rotatable=0;points=[[0,0.5],[1,0.5]];portConstraint=eastwest;fontFamily=Trebuchet MS,Verdana,Arial,sans-serif;fontColor=light-dark(#333333,#cccccc);" value="+void refreshToken(Context ctx)" vertex="1">
          <mxGeometry height="24" width="308" y="132" as="geometry" />
        </mxCell>
        <UserObject label="&lt;b&gt;UserActivities&lt;/b&gt;" mermaidId="n:UserActivities" mermaidBaseStyle="swimlane;html=1;fontStyle=1;fontSize=16;align=center;verticalAlign=middle;horizontal=1;childLayout=stackLayout;startSize=48;horizontalStack=0;resizeParent=1;resizeParentMax=0;resizeLast=0;collapsible=0;marginTop=12;marginBottom=12;stackSpacing=0;swimlaneFillColor=light-dark(#ECECFF,#1f2020);whiteSpace=wrap;fillColor=light-dark(#ECECFF,#1f2020);strokeColor=light-dark(#9370DB,#cccccc);fontColor=light-dark(#333333,#cccccc);fontFamily=Trebuchet MS,Verdana,Arial,sans-serif;" mermaidBaseValue="&lt;b&gt;UserActivities&lt;/b&gt;" id="73">
          <mxCell parent="102" style="swimlane;html=1;fontStyle=1;fontSize=16;align=center;verticalAlign=middle;horizontal=1;childLayout=stackLayout;startSize=48;horizontalStack=0;resizeParent=1;resizeParentMax=0;resizeLast=0;collapsible=0;marginTop=12;marginBottom=12;stackSpacing=0;swimlaneFillColor=light-dark(#ECECFF,#1f2020);whiteSpace=wrap;fillColor=light-dark(#ECECFF,#1f2020);strokeColor=light-dark(#9370DB,#cccccc);fontColor=light-dark(#333333,#cccccc);fontFamily=Trebuchet MS,Verdana,Arial,sans-serif;" vertex="1">
            <mxGeometry height="216" width="331" x="828" y="216" as="geometry" />
          </mxCell>
        </UserObject>
        <mxCell id="74" parent="73" style="line;strokeWidth=1;fillColor=none;spacingLeft=3;spacingRight=3;rotatable=0;points=[];strokeColor=inherit;" vertex="1">
          <mxGeometry height="24" width="331" y="60" as="geometry" />
        </mxCell>
        <mxCell id="75" parent="73" style="text;fontSize=16;strokeColor=none;fillColor=none;align=left;verticalAlign=middle;spacingLeft=10;spacingRight=12;spacingBottom=2;overflow=hidden;rotatable=0;points=[[0,0.5],[1,0.5]];portConstraint=eastwest;fontFamily=Trebuchet MS,Verdana,Arial,sans-serif;fontColor=light-dark(#333333,#cccccc);" value="+void profile(Context ctx)" vertex="1">
          <mxGeometry height="24" width="331" y="84" as="geometry" />
        </mxCell>
        <mxCell id="76" parent="73" style="text;fontSize=16;strokeColor=none;fillColor=none;align=left;verticalAlign=middle;spacingLeft=10;spacingRight=12;spacingBottom=2;overflow=hidden;rotatable=0;points=[[0,0.5],[1,0.5]];portConstraint=eastwest;fontFamily=Trebuchet MS,Verdana,Arial,sans-serif;fontColor=light-dark(#333333,#cccccc);" value="+void getUserAccounts(Context ctx)" vertex="1">
          <mxGeometry height="24" width="331" y="108" as="geometry" />
        </mxCell>
        <mxCell id="77" parent="73" style="text;fontSize=16;strokeColor=none;fillColor=none;align=left;verticalAlign=middle;spacingLeft=10;spacingRight=12;spacingBottom=2;overflow=hidden;rotatable=0;points=[[0,0.5],[1,0.5]];portConstraint=eastwest;fontFamily=Trebuchet MS,Verdana,Arial,sans-serif;fontColor=light-dark(#333333,#cccccc);" value="+void addAccount(Context ctx)" vertex="1">
          <mxGeometry height="24" width="331" y="132" as="geometry" />
        </mxCell>
        <mxCell id="78" parent="73" style="text;fontSize=16;strokeColor=none;fillColor=none;align=left;verticalAlign=middle;spacingLeft=10;spacingRight=12;spacingBottom=2;overflow=hidden;rotatable=0;points=[[0,0.5],[1,0.5]];portConstraint=eastwest;fontFamily=Trebuchet MS,Verdana,Arial,sans-serif;fontColor=light-dark(#333333,#cccccc);" value="+void updateAccount(Context ctx)" vertex="1">
          <mxGeometry height="24" width="331" y="156" as="geometry" />
        </mxCell>
        <mxCell id="79" parent="73" style="text;fontSize=16;strokeColor=none;fillColor=none;align=left;verticalAlign=middle;spacingLeft=10;spacingRight=12;spacingBottom=2;overflow=hidden;rotatable=0;points=[[0,0.5],[1,0.5]];portConstraint=eastwest;fontFamily=Trebuchet MS,Verdana,Arial,sans-serif;fontColor=light-dark(#333333,#cccccc);" value="+void deleteAccount(Context ctx)" vertex="1">
          <mxGeometry height="24" width="331" y="180" as="geometry" />
        </mxCell>
        <UserObject label="&lt;b&gt;AdminActivities&lt;/b&gt;" mermaidId="n:AdminActivities" mermaidBaseStyle="swimlane;html=1;fontStyle=1;fontSize=16;align=center;verticalAlign=middle;horizontal=1;childLayout=stackLayout;startSize=48;horizontalStack=0;resizeParent=1;resizeParentMax=0;resizeLast=0;collapsible=0;marginTop=12;marginBottom=12;stackSpacing=0;swimlaneFillColor=light-dark(#ECECFF,#1f2020);whiteSpace=wrap;fillColor=light-dark(#ECECFF,#1f2020);strokeColor=light-dark(#9370DB,#cccccc);fontColor=light-dark(#333333,#cccccc);fontFamily=Trebuchet MS,Verdana,Arial,sans-serif;" mermaidBaseValue="&lt;b&gt;AdminActivities&lt;/b&gt;" id="80">
          <mxCell parent="102" style="swimlane;html=1;fontStyle=1;fontSize=16;align=center;verticalAlign=middle;horizontal=1;childLayout=stackLayout;startSize=48;horizontalStack=0;resizeParent=1;resizeParentMax=0;resizeLast=0;collapsible=0;marginTop=12;marginBottom=12;stackSpacing=0;swimlaneFillColor=light-dark(#ECECFF,#1f2020);whiteSpace=wrap;fillColor=light-dark(#ECECFF,#1f2020);strokeColor=light-dark(#9370DB,#cccccc);fontColor=light-dark(#333333,#cccccc);fontFamily=Trebuchet MS,Verdana,Arial,sans-serif;" vertex="1">
            <mxGeometry height="192" width="362" x="1209" y="228" as="geometry" />
          </mxCell>
        </UserObject>
        <mxCell id="81" parent="80" style="line;strokeWidth=1;fillColor=none;spacingLeft=3;spacingRight=3;rotatable=0;points=[];strokeColor=inherit;" vertex="1">
          <mxGeometry height="24" width="362" y="60" as="geometry" />
        </mxCell>
        <mxCell id="82" parent="80" style="text;fontSize=16;strokeColor=none;fillColor=none;align=left;verticalAlign=middle;spacingLeft=10;spacingRight=12;spacingBottom=2;overflow=hidden;rotatable=0;points=[[0,0.5],[1,0.5]];portConstraint=eastwest;fontFamily=Trebuchet MS,Verdana,Arial,sans-serif;fontColor=light-dark(#333333,#cccccc);" value="+void getUsers(Context ctx)" vertex="1">
          <mxGeometry height="24" width="362" y="84" as="geometry" />
        </mxCell>
        <mxCell id="83" parent="80" style="text;fontSize=16;strokeColor=none;fillColor=none;align=left;verticalAlign=middle;spacingLeft=10;spacingRight=12;spacingBottom=2;overflow=hidden;rotatable=0;points=[[0,0.5],[1,0.5]];portConstraint=eastwest;fontFamily=Trebuchet MS,Verdana,Arial,sans-serif;fontColor=light-dark(#333333,#cccccc);" value="+void getNumberAccounts(Context ctx)" vertex="1">
          <mxGeometry height="24" width="362" y="108" as="geometry" />
        </mxCell>
        <mxCell id="84" parent="80" style="text;fontSize=16;strokeColor=none;fillColor=none;align=left;verticalAlign=middle;spacingLeft=10;spacingRight=12;spacingBottom=2;overflow=hidden;rotatable=0;points=[[0,0.5],[1,0.5]];portConstraint=eastwest;fontFamily=Trebuchet MS,Verdana,Arial,sans-serif;fontColor=light-dark(#333333,#cccccc);" value="+void updateUser(Context ctx)" vertex="1">
          <mxGeometry height="24" width="362" y="132" as="geometry" />
        </mxCell>
        <mxCell id="85" parent="80" style="text;fontSize=16;strokeColor=none;fillColor=none;align=left;verticalAlign=middle;spacingLeft=10;spacingRight=12;spacingBottom=2;overflow=hidden;rotatable=0;points=[[0,0.5],[1,0.5]];portConstraint=eastwest;fontFamily=Trebuchet MS,Verdana,Arial,sans-serif;fontColor=light-dark(#333333,#cccccc);" value="+void deleteUser(Context ctx)" vertex="1">
          <mxGeometry height="24" width="362" y="156" as="geometry" />
        </mxCell>
        <UserObject label="hérite" mermaidId="e:Role-&gt;Users#0" mermaidBaseStyle="curved=1;startArrow=mermaidExtension;startSize=17;startFill=0;endArrow=none;strokeColor=light-dark(#333333,#cccccc);html=1;fontSize=16;labelBackgroundColor=light-dark(#ECECFF,#1f2020);fontFamily=Trebuchet MS,Verdana,Arial,sans-serif;fontColor=light-dark(#333333,#cccccc);exitX=0.5;exitY=1;entryX=0.08;entryY=0;" mermaidBaseValue="hérite" id="86">
          <mxCell edge="1" parent="102" source="2" style="curved=1;startArrow=mermaidExtension;startSize=17;startFill=0;endArrow=none;strokeColor=light-dark(#333333,#cccccc);html=1;fontSize=16;labelBackgroundColor=light-dark(#ECECFF,#1f2020);fontFamily=Trebuchet MS,Verdana,Arial,sans-serif;fontColor=light-dark(#333333,#cccccc);exitX=0.5;exitY=1;entryX=0.08;entryY=0;" target="10">
            <mxGeometry relative="1" as="geometry">
              <Array as="points">
                <mxPoint x="159" y="481" />
              </Array>
            </mxGeometry>
          </mxCell>
        </UserObject>
        <UserObject label="possède" mermaidId="e:Users-&gt;Accounts#0" mermaidBaseStyle="curved=1;startArrow=mermaidDiamond;startSize=17;startFill=1;endArrow=none;strokeColor=light-dark(#333333,#cccccc);html=1;fontSize=16;labelBackgroundColor=light-dark(#ECECFF,#1f2020);fontFamily=Trebuchet MS,Verdana,Arial,sans-serif;fontColor=light-dark(#333333,#cccccc);exitX=0.71;exitY=1;entryX=0;entryY=0.38;" mermaidBaseValue="possède" id="87">
          <mxCell edge="1" parent="102" source="10" style="curved=1;startArrow=mermaidDiamond;startSize=17;startFill=1;endArrow=none;strokeColor=light-dark(#333333,#cccccc);html=1;fontSize=16;labelBackgroundColor=light-dark(#ECECFF,#1f2020);fontFamily=Trebuchet MS,Verdana,Arial,sans-serif;fontColor=light-dark(#333333,#cccccc);exitX=0.71;exitY=1;entryX=0;entryY=0.38;" target="26">
            <mxGeometry relative="1" as="geometry">
              <Array as="points">
                <mxPoint x="414" y="987" />
              </Array>
            </mxGeometry>
          </mxCell>
        </UserObject>
        <mxCell id="88" parent="87" style="edgeLabel;resizable=0;labelBackgroundColor=none;fontSize=11;spacing=8;align=left;verticalAlign=top;" value="1" vertex="1">
          <mxGeometry relative="1" x="-1" as="geometry" />
        </mxCell>
        <mxCell id="89" parent="87" style="edgeLabel;resizable=0;labelBackgroundColor=none;fontSize=11;spacing=8;align=right;verticalAlign=bottom;" value="0..*" vertex="1">
          <mxGeometry relative="1" x="1" as="geometry" />
        </mxCell>
        <UserObject label="utilise" mermaidId="e:Users-&gt;DatabaseConnection#0" mermaidBaseStyle="curved=1;startArrow=none;endArrow=classic;endSize=9;strokeColor=light-dark(#333333,#cccccc);html=1;fontSize=16;labelBackgroundColor=light-dark(#ECECFF,#1f2020);fontFamily=Trebuchet MS,Verdana,Arial,sans-serif;fontColor=light-dark(#333333,#cccccc);exitX=0.38;exitY=1;entryX=0.39;entryY=0;" mermaidBaseValue="utilise" id="90">
          <mxCell edge="1" parent="102" source="10" style="curved=1;startArrow=none;endArrow=classic;endSize=9;strokeColor=light-dark(#333333,#cccccc);html=1;fontSize=16;labelBackgroundColor=light-dark(#ECECFF,#1f2020);fontFamily=Trebuchet MS,Verdana,Arial,sans-serif;fontColor=light-dark(#333333,#cccccc);exitX=0.38;exitY=1;entryX=0.39;entryY=0;" target="55">
            <mxGeometry relative="1" as="geometry">
              <Array as="points">
                <mxPoint x="281" y="987" />
                <mxPoint x="281" y="1204" />
                <mxPoint x="281" y="1421" />
              </Array>
            </mxGeometry>
          </mxCell>
        </UserObject>
        <UserObject label="utilise" mermaidId="e:Accounts-&gt;DatabaseConnection#0" mermaidBaseStyle="curved=1;startArrow=none;endArrow=classic;endSize=9;strokeColor=light-dark(#333333,#cccccc);html=1;fontSize=16;labelBackgroundColor=light-dark(#ECECFF,#1f2020);fontFamily=Trebuchet MS,Verdana,Arial,sans-serif;fontColor=light-dark(#333333,#cccccc);exitX=0;exitY=0.61;entryX=0.73;entryY=0;" mermaidBaseValue="utilise" id="91">
          <mxCell edge="1" parent="102" source="26" style="curved=1;startArrow=none;endArrow=classic;endSize=9;strokeColor=light-dark(#333333,#cccccc);html=1;fontSize=16;labelBackgroundColor=light-dark(#ECECFF,#1f2020);fontFamily=Trebuchet MS,Verdana,Arial,sans-serif;fontColor=light-dark(#333333,#cccccc);exitX=0;exitY=0.61;entryX=0.73;entryY=0;" target="55">
            <mxGeometry relative="1" as="geometry">
              <Array as="points">
                <mxPoint x="410" y="1421" />
              </Array>
            </mxGeometry>
          </mxCell>
        </UserObject>
        <UserObject label="chiffre" mermaidId="e:Accounts-&gt;AesGcmService#0" mermaidBaseStyle="curved=1;startArrow=none;endArrow=classic;endSize=9;strokeColor=light-dark(#333333,#cccccc);html=1;fontSize=16;labelBackgroundColor=light-dark(#ECECFF,#1f2020);fontFamily=Trebuchet MS,Verdana,Arial,sans-serif;fontColor=light-dark(#333333,#cccccc);exitX=0.5;exitY=1;entryX=0.5;entryY=0;" mermaidBaseValue="chiffre" id="92">
          <mxCell edge="1" parent="102" source="26" style="curved=1;startArrow=none;endArrow=classic;endSize=9;strokeColor=light-dark(#333333,#cccccc);html=1;fontSize=16;labelBackgroundColor=light-dark(#ECECFF,#1f2020);fontFamily=Trebuchet MS,Verdana,Arial,sans-serif;fontColor=light-dark(#333333,#cccccc);exitX=0.5;exitY=1;entryX=0.5;entryY=0;" target="47">
            <mxGeometry relative="1" as="geometry">
              <Array as="points" />
            </mxGeometry>
          </mxCell>
        </UserObject>
        <UserObject label="génère" mermaidId="e:AuthController-&gt;JwtService#0" mermaidBaseStyle="curved=1;startArrow=none;endArrow=classic;endSize=9;strokeColor=light-dark(#333333,#cccccc);html=1;fontSize=16;labelBackgroundColor=light-dark(#ECECFF,#1f2020);fontFamily=Trebuchet MS,Verdana,Arial,sans-serif;fontColor=light-dark(#333333,#cccccc);exitX=1;exitY=0.84;entryX=0.5;entryY=0;" mermaidBaseValue="génère" id="93">
          <mxCell edge="1" parent="102" source="68" style="curved=1;startArrow=none;endArrow=classic;endSize=9;strokeColor=light-dark(#333333,#cccccc);html=1;fontSize=16;labelBackgroundColor=light-dark(#ECECFF,#1f2020);fontFamily=Trebuchet MS,Verdana,Arial,sans-serif;fontColor=light-dark(#333333,#cccccc);exitX=1;exitY=0.84;entryX=0.5;entryY=0;" target="39">
            <mxGeometry relative="1" as="geometry">
              <Array as="points">
                <mxPoint x="1048" y="481" />
              </Array>
            </mxGeometry>
          </mxCell>
        </UserObject>
        <UserObject label="authentifie" mermaidId="e:AuthController-&gt;Users#0" mermaidBaseStyle="curved=1;startArrow=none;endArrow=classic;endSize=9;strokeColor=light-dark(#333333,#cccccc);html=1;fontSize=16;labelBackgroundColor=light-dark(#ECECFF,#1f2020);fontFamily=Trebuchet MS,Verdana,Arial,sans-serif;fontColor=light-dark(#333333,#cccccc);exitX=0.07;exitY=1;entryX=0.62;entryY=0;" mermaidBaseValue="authentifie" id="94">
          <mxCell edge="1" parent="102" source="68" style="curved=1;startArrow=none;endArrow=classic;endSize=9;strokeColor=light-dark(#333333,#cccccc);html=1;fontSize=16;labelBackgroundColor=light-dark(#ECECFF,#1f2020);fontFamily=Trebuchet MS,Verdana,Arial,sans-serif;fontColor=light-dark(#333333,#cccccc);exitX=0.07;exitY=1;entryX=0.62;entryY=0;" target="10">
            <mxGeometry relative="1" as="geometry">
              <Array as="points">
                <mxPoint x="376" y="481" />
              </Array>
            </mxGeometry>
          </mxCell>
        </UserObject>
        <UserObject label="autorise" mermaidId="e:UserActivities-&gt;Users#0" mermaidBaseStyle="curved=1;startArrow=none;endArrow=classic;endSize=9;strokeColor=light-dark(#333333,#cccccc);html=1;fontSize=16;labelBackgroundColor=light-dark(#ECECFF,#1f2020);fontFamily=Trebuchet MS,Verdana,Arial,sans-serif;fontColor=light-dark(#333333,#cccccc);exitX=0;exitY=0.81;entryX=1;entryY=0.14;" mermaidBaseValue="autorise" id="95">
          <mxCell edge="1" parent="102" source="73" style="curved=1;startArrow=none;endArrow=classic;endSize=9;strokeColor=light-dark(#333333,#cccccc);html=1;fontSize=16;labelBackgroundColor=light-dark(#ECECFF,#1f2020);fontFamily=Trebuchet MS,Verdana,Arial,sans-serif;fontColor=light-dark(#333333,#cccccc);exitX=0;exitY=0.81;entryX=1;entryY=0.14;" target="10">
            <mxGeometry relative="1" as="geometry">
              <Array as="points">
                <mxPoint x="605" y="481" />
              </Array>
            </mxGeometry>
          </mxCell>
        </UserObject>
        <UserObject label="gère" mermaidId="e:UserActivities-&gt;Accounts#0" mermaidBaseStyle="curved=1;startArrow=none;endArrow=classic;endSize=9;strokeColor=light-dark(#333333,#cccccc);html=1;fontSize=16;labelBackgroundColor=light-dark(#ECECFF,#1f2020);fontFamily=Trebuchet MS,Verdana,Arial,sans-serif;fontColor=light-dark(#333333,#cccccc);exitX=1;exitY=0.83;entryX=0.61;entryY=0;" mermaidBaseValue="gère" id="96">
          <mxCell edge="1" parent="102" source="73" style="curved=1;startArrow=none;endArrow=classic;endSize=9;strokeColor=light-dark(#333333,#cccccc);html=1;fontSize=16;labelBackgroundColor=light-dark(#ECECFF,#1f2020);fontFamily=Trebuchet MS,Verdana,Arial,sans-serif;fontColor=light-dark(#333333,#cccccc);exitX=1;exitY=0.83;entryX=0.61;entryY=0;" target="26">
            <mxGeometry relative="1" as="geometry">
              <Array as="points">
                <mxPoint x="1352" y="481" />
                <mxPoint x="1352" y="734" />
                <mxPoint x="1352" y="987" />
              </Array>
            </mxGeometry>
          </mxCell>
        </UserObject>
        <UserObject label="administre" mermaidId="e:AdminActivities-&gt;Users#0" mermaidBaseStyle="curved=1;startArrow=none;endArrow=classic;endSize=9;strokeColor=light-dark(#333333,#cccccc);html=1;fontSize=16;labelBackgroundColor=light-dark(#ECECFF,#1f2020);fontFamily=Trebuchet MS,Verdana,Arial,sans-serif;fontColor=light-dark(#333333,#cccccc);exitX=0;exitY=0.77;entryX=1;entryY=0.31;" mermaidBaseValue="administre" id="97">
          <mxCell edge="1" parent="102" source="80" style="curved=1;startArrow=none;endArrow=classic;endSize=9;strokeColor=light-dark(#333333,#cccccc);html=1;fontSize=16;labelBackgroundColor=light-dark(#ECECFF,#1f2020);fontFamily=Trebuchet MS,Verdana,Arial,sans-serif;fontColor=light-dark(#333333,#cccccc);exitX=0;exitY=0.77;entryX=1;entryY=0.31;" target="10">
            <mxGeometry relative="1" as="geometry">
              <Array as="points">
                <mxPoint x="847" y="481" />
              </Array>
            </mxGeometry>
          </mxCell>
        </UserObject>
        <UserObject label="compte" mermaidId="e:AdminActivities-&gt;Accounts#0" mermaidBaseStyle="curved=1;startArrow=none;endArrow=classic;endSize=9;strokeColor=light-dark(#333333,#cccccc);html=1;fontSize=16;labelBackgroundColor=light-dark(#ECECFF,#1f2020);fontFamily=Trebuchet MS,Verdana,Arial,sans-serif;fontColor=light-dark(#333333,#cccccc);exitX=0.82;exitY=1;entryX=1;entryY=0.13;" mermaidBaseValue="compte" id="98">
          <mxCell edge="1" parent="102" source="80" style="curved=1;startArrow=none;endArrow=classic;endSize=9;strokeColor=light-dark(#333333,#cccccc);html=1;fontSize=16;labelBackgroundColor=light-dark(#ECECFF,#1f2020);fontFamily=Trebuchet MS,Verdana,Arial,sans-serif;fontColor=light-dark(#333333,#cccccc);exitX=0.82;exitY=1;entryX=1;entryY=0.13;" target="26">
            <mxGeometry relative="1" as="geometry">
              <Array as="points">
                <mxPoint x="1581" y="481" />
                <mxPoint x="1581" y="734" />
                <mxPoint x="1581" y="987" />
              </Array>
            </mxGeometry>
          </mxCell>
        </UserObject>
        <UserObject label="enregistre" mermaidId="e:ApiController-&gt;AuthController#0" mermaidBaseStyle="curved=1;startArrow=mermaidDiamond;startSize=17;startFill=0;endArrow=none;strokeColor=light-dark(#333333,#cccccc);html=1;fontSize=16;labelBackgroundColor=light-dark(#ECECFF,#1f2020);fontFamily=Trebuchet MS,Verdana,Arial,sans-serif;fontColor=light-dark(#333333,#cccccc);exitX=0;exitY=0.84;entryX=0.5;entryY=0;" mermaidBaseValue="enregistre" id="99">
          <mxCell edge="1" parent="102" source="65" style="curved=1;startArrow=mermaidDiamond;startSize=17;startFill=0;endArrow=none;strokeColor=light-dark(#333333,#cccccc);html=1;fontSize=16;labelBackgroundColor=light-dark(#ECECFF,#1f2020);fontFamily=Trebuchet MS,Verdana,Arial,sans-serif;fontColor=light-dark(#333333,#cccccc);exitX=0;exitY=0.84;entryX=0.5;entryY=0;" target="68">
            <mxGeometry relative="1" as="geometry">
              <Array as="points">
                <mxPoint x="624" y="167" />
              </Array>
            </mxGeometry>
          </mxCell>
        </UserObject>
        <UserObject label="enregistre" mermaidId="e:ApiController-&gt;UserActivities#0" mermaidBaseStyle="curved=1;startArrow=mermaidDiamond;startSize=17;startFill=0;endArrow=none;strokeColor=light-dark(#333333,#cccccc);html=1;fontSize=16;labelBackgroundColor=light-dark(#ECECFF,#1f2020);fontFamily=Trebuchet MS,Verdana,Arial,sans-serif;fontColor=light-dark(#333333,#cccccc);exitX=0.5;exitY=1;entryX=0.5;entryY=0;" mermaidBaseValue="enregistre" id="100">
          <mxCell edge="1" parent="102" source="65" style="curved=1;startArrow=mermaidDiamond;startSize=17;startFill=0;endArrow=none;strokeColor=light-dark(#333333,#cccccc);html=1;fontSize=16;labelBackgroundColor=light-dark(#ECECFF,#1f2020);fontFamily=Trebuchet MS,Verdana,Arial,sans-serif;fontColor=light-dark(#333333,#cccccc);exitX=0.5;exitY=1;entryX=0.5;entryY=0;" target="73">
            <mxGeometry relative="1" as="geometry">
              <Array as="points" />
            </mxGeometry>
          </mxCell>
        </UserObject>
        <UserObject label="enregistre" mermaidId="e:ApiController-&gt;AdminActivities#0" mermaidBaseStyle="curved=1;startArrow=mermaidDiamond;startSize=17;startFill=0;endArrow=none;strokeColor=light-dark(#333333,#cccccc);html=1;fontSize=16;labelBackgroundColor=light-dark(#ECECFF,#1f2020);fontFamily=Trebuchet MS,Verdana,Arial,sans-serif;fontColor=light-dark(#333333,#cccccc);exitX=1;exitY=0.82;entryX=0.5;entryY=0;" mermaidBaseValue="enregistre" id="101">
          <mxCell edge="1" parent="102" source="65" style="curved=1;startArrow=mermaidDiamond;startSize=17;startFill=0;endArrow=none;strokeColor=light-dark(#333333,#cccccc);html=1;fontSize=16;labelBackgroundColor=light-dark(#ECECFF,#1f2020);fontFamily=Trebuchet MS,Verdana,Arial,sans-serif;fontColor=light-dark(#333333,#cccccc);exitX=1;exitY=0.82;entryX=0.5;entryY=0;" target="80">
            <mxGeometry relative="1" as="geometry">
              <Array as="points">
                <mxPoint x="1390" y="167" />
              </Array>
            </mxGeometry>
          </mxCell>
        </UserObject>
      </root>
    </mxGraphModel>
  </diagram>
</mxfile>

```

### 4.4 Diagrammes de séquences (UML)

#### a) Authentification et génération de tokens

```drawio
<mxfile>
  <diagram id="DXrMlZqqOk0QMxZU8JtK" name="Page-1">
    <mxGraphModel dx="1289" dy="1465" grid="1" gridSize="10" guides="1" tooltips="0" connect="1" arrows="1" fold="1" page="1" pageScale="1" pageWidth="850" pageHeight="1100" math="0" shadow="0">
      <root>
        <mxCell id="0" />
        <mxCell id="1" parent="0" />
        <UserObject label="" mermaidData="{&#xa;  &quot;data&quot;: &quot;sequenceDiagram\r\n    actor Utilisateur\r\n    participant React as Interface React\r\n    participant Auth as AuthController\r\n    participant Users as Users\r\n    participant Jwt as JwtService\r\n    participant Oracle as Oracle Database\r\n\r\n    Utilisateur-&gt;&gt;React: Saisit email et mot de passe\r\n    React-&gt;&gt;Auth: POST /api/auth/login\r\n    Auth-&gt;&gt;Users: getUserByEmail(email)\r\n    Users-&gt;&gt;Oracle: SELECT FROM users WHERE email = ?\r\n    Oracle--&gt;&gt;Users: Enregistrement ou null\r\n\r\n    alt Identifiants invalides\r\n        Auth--&gt;&gt;React: 401 Unauthorized\r\n        React--&gt;&gt;Utilisateur: Affiche une erreur générique\r\n    else Mot de passe valide (BCrypt)\r\n        Users--&gt;&gt;Auth: true\r\n        Auth-&gt;&gt;Jwt: generateAccessToken / generateRefreshToken\r\n        Jwt--&gt;&gt;Auth: accessToken, refreshToken\r\n        Auth--&gt;&gt;React: 200 OK (tokens)\r\n        React--&gt;&gt;Utilisateur: Accès au tableau de bord\r\n    end&quot;,&#xa;  &quot;config&quot;: null&#xa;}" id="24">
          <mxCell connectable="0" parent="1" style="group;transparentBounds=1;editIcon=1;lockedGroup=0;groupPadding=10;" vertex="1">
            <mxGeometry as="geometry" />
          </mxCell>
        </UserObject>
        <UserObject label="Utilisateur" mermaidId="n:Utilisateur" mermaidBaseStyle="html=1;shape=umlLifeline;perimeter=lifelinePerimeter;whiteSpace=wrap;container=1;dropTarget=0;collapsible=0;recursiveResize=0;outlineConnect=0;portConstraint=eastwest;newEdgeStyle={&quot;edgeStyle&quot;:&quot;sequenceEdgeStyle&quot;,&quot;libavoidRouting&quot;:0,&quot;curved&quot;:0,&quot;rounded&quot;:0};lifelineDashed=0;strokeWidth=2;rounded=1;absoluteArcSize=1;arcSize=6;lifelineColor=light-dark(#9370DB,#cccccc);participant=seqActorStick;verticalAlign=bottom;align=center;spacingBottom=4;size=90;lifelineMirror=1;fillColor=light-dark(#ECECFF,#1f2020);strokeColor=light-dark(#9370DB,#cccccc);fontColor=light-dark(#333333,#cccccc);fontFamily=Trebuchet MS,Verdana,Arial,sans-serif;fontSize=16;" mermaidBaseValue="Utilisateur" id="2">
          <mxCell parent="24" style="html=1;shape=umlLifeline;perimeter=lifelinePerimeter;whiteSpace=wrap;container=1;dropTarget=0;collapsible=0;recursiveResize=0;outlineConnect=0;portConstraint=eastwest;newEdgeStyle={&quot;edgeStyle&quot;:&quot;sequenceEdgeStyle&quot;,&quot;libavoidRouting&quot;:0,&quot;curved&quot;:0,&quot;rounded&quot;:0};lifelineDashed=0;strokeWidth=2;rounded=1;absoluteArcSize=1;arcSize=6;lifelineColor=light-dark(#9370DB,#cccccc);participant=seqActorStick;verticalAlign=bottom;align=center;spacingBottom=4;size=90;lifelineMirror=1;fillColor=light-dark(#ECECFF,#1f2020);strokeColor=light-dark(#9370DB,#cccccc);fontColor=light-dark(#333333,#cccccc);fontFamily=Trebuchet MS,Verdana,Arial,sans-serif;fontSize=16;" vertex="1">
            <mxGeometry height="827" width="150" x="10" y="10" as="geometry" />
          </mxCell>
        </UserObject>
        <UserObject label="Interface React" mermaidId="n:React" mermaidBaseStyle="html=1;shape=umlLifeline;perimeter=lifelinePerimeter;whiteSpace=wrap;container=1;dropTarget=0;collapsible=0;recursiveResize=0;outlineConnect=0;portConstraint=eastwest;newEdgeStyle={&quot;edgeStyle&quot;:&quot;sequenceEdgeStyle&quot;,&quot;libavoidRouting&quot;:0,&quot;curved&quot;:0,&quot;rounded&quot;:0};lifelineDashed=0;strokeWidth=2;rounded=1;absoluteArcSize=1;arcSize=6;lifelineColor=light-dark(#9370DB,#cccccc);size=65;lifelineMirror=1;fillColor=light-dark(#ECECFF,#1f2020);strokeColor=light-dark(#9370DB,#cccccc);fontColor=light-dark(#333333,#cccccc);fontFamily=Trebuchet MS,Verdana,Arial,sans-serif;fontSize=16;" mermaidBaseValue="Interface React" id="3">
          <mxCell parent="24" style="html=1;shape=umlLifeline;perimeter=lifelinePerimeter;whiteSpace=wrap;container=1;dropTarget=0;collapsible=0;recursiveResize=0;outlineConnect=0;portConstraint=eastwest;newEdgeStyle={&quot;edgeStyle&quot;:&quot;sequenceEdgeStyle&quot;,&quot;libavoidRouting&quot;:0,&quot;curved&quot;:0,&quot;rounded&quot;:0};lifelineDashed=0;strokeWidth=2;rounded=1;absoluteArcSize=1;arcSize=6;lifelineColor=light-dark(#9370DB,#cccccc);size=65;lifelineMirror=1;fillColor=light-dark(#ECECFF,#1f2020);strokeColor=light-dark(#9370DB,#cccccc);fontColor=light-dark(#333333,#cccccc);fontFamily=Trebuchet MS,Verdana,Arial,sans-serif;fontSize=16;" vertex="1">
            <mxGeometry height="802" width="150" x="268" y="10" as="geometry" />
          </mxCell>
        </UserObject>
        <UserObject label="AuthController" mermaidId="n:Auth" mermaidBaseStyle="html=1;shape=umlLifeline;perimeter=lifelinePerimeter;whiteSpace=wrap;container=1;dropTarget=0;collapsible=0;recursiveResize=0;outlineConnect=0;portConstraint=eastwest;newEdgeStyle={&quot;edgeStyle&quot;:&quot;sequenceEdgeStyle&quot;,&quot;libavoidRouting&quot;:0,&quot;curved&quot;:0,&quot;rounded&quot;:0};lifelineDashed=0;strokeWidth=2;rounded=1;absoluteArcSize=1;arcSize=6;lifelineColor=light-dark(#9370DB,#cccccc);size=65;lifelineMirror=1;fillColor=light-dark(#ECECFF,#1f2020);strokeColor=light-dark(#9370DB,#cccccc);fontColor=light-dark(#333333,#cccccc);fontFamily=Trebuchet MS,Verdana,Arial,sans-serif;fontSize=16;" mermaidBaseValue="AuthController" id="4">
          <mxCell parent="24" style="html=1;shape=umlLifeline;perimeter=lifelinePerimeter;whiteSpace=wrap;container=1;dropTarget=0;collapsible=0;recursiveResize=0;outlineConnect=0;portConstraint=eastwest;newEdgeStyle={&quot;edgeStyle&quot;:&quot;sequenceEdgeStyle&quot;,&quot;libavoidRouting&quot;:0,&quot;curved&quot;:0,&quot;rounded&quot;:0};lifelineDashed=0;strokeWidth=2;rounded=1;absoluteArcSize=1;arcSize=6;lifelineColor=light-dark(#9370DB,#cccccc);size=65;lifelineMirror=1;fillColor=light-dark(#ECECFF,#1f2020);strokeColor=light-dark(#9370DB,#cccccc);fontColor=light-dark(#333333,#cccccc);fontFamily=Trebuchet MS,Verdana,Arial,sans-serif;fontSize=16;" vertex="1">
            <mxGeometry height="802" width="150" x="473" y="10" as="geometry" />
          </mxCell>
        </UserObject>
        <UserObject label="Users" mermaidId="n:Users" mermaidBaseStyle="html=1;shape=umlLifeline;perimeter=lifelinePerimeter;whiteSpace=wrap;container=1;dropTarget=0;collapsible=0;recursiveResize=0;outlineConnect=0;portConstraint=eastwest;newEdgeStyle={&quot;edgeStyle&quot;:&quot;sequenceEdgeStyle&quot;,&quot;libavoidRouting&quot;:0,&quot;curved&quot;:0,&quot;rounded&quot;:0};lifelineDashed=0;strokeWidth=2;rounded=1;absoluteArcSize=1;arcSize=6;lifelineColor=light-dark(#9370DB,#cccccc);size=65;lifelineMirror=1;fillColor=light-dark(#ECECFF,#1f2020);strokeColor=light-dark(#9370DB,#cccccc);fontColor=light-dark(#333333,#cccccc);fontFamily=Trebuchet MS,Verdana,Arial,sans-serif;fontSize=16;" mermaidBaseValue="Users" id="5">
          <mxCell parent="24" style="html=1;shape=umlLifeline;perimeter=lifelinePerimeter;whiteSpace=wrap;container=1;dropTarget=0;collapsible=0;recursiveResize=0;outlineConnect=0;portConstraint=eastwest;newEdgeStyle={&quot;edgeStyle&quot;:&quot;sequenceEdgeStyle&quot;,&quot;libavoidRouting&quot;:0,&quot;curved&quot;:0,&quot;rounded&quot;:0};lifelineDashed=0;strokeWidth=2;rounded=1;absoluteArcSize=1;arcSize=6;lifelineColor=light-dark(#9370DB,#cccccc);size=65;lifelineMirror=1;fillColor=light-dark(#ECECFF,#1f2020);strokeColor=light-dark(#9370DB,#cccccc);fontColor=light-dark(#333333,#cccccc);fontFamily=Trebuchet MS,Verdana,Arial,sans-serif;fontSize=16;" vertex="1">
            <mxGeometry height="802" width="150" x="686" y="10" as="geometry" />
          </mxCell>
        </UserObject>
        <UserObject label="JwtService" mermaidId="n:Jwt" mermaidBaseStyle="html=1;shape=umlLifeline;perimeter=lifelinePerimeter;whiteSpace=wrap;container=1;dropTarget=0;collapsible=0;recursiveResize=0;outlineConnect=0;portConstraint=eastwest;newEdgeStyle={&quot;edgeStyle&quot;:&quot;sequenceEdgeStyle&quot;,&quot;libavoidRouting&quot;:0,&quot;curved&quot;:0,&quot;rounded&quot;:0};lifelineDashed=0;strokeWidth=2;rounded=1;absoluteArcSize=1;arcSize=6;lifelineColor=light-dark(#9370DB,#cccccc);size=65;lifelineMirror=1;fillColor=light-dark(#ECECFF,#1f2020);strokeColor=light-dark(#9370DB,#cccccc);fontColor=light-dark(#333333,#cccccc);fontFamily=Trebuchet MS,Verdana,Arial,sans-serif;fontSize=16;" mermaidBaseValue="JwtService" id="6">
          <mxCell parent="24" style="html=1;shape=umlLifeline;perimeter=lifelinePerimeter;whiteSpace=wrap;container=1;dropTarget=0;collapsible=0;recursiveResize=0;outlineConnect=0;portConstraint=eastwest;newEdgeStyle={&quot;edgeStyle&quot;:&quot;sequenceEdgeStyle&quot;,&quot;libavoidRouting&quot;:0,&quot;curved&quot;:0,&quot;rounded&quot;:0};lifelineDashed=0;strokeWidth=2;rounded=1;absoluteArcSize=1;arcSize=6;lifelineColor=light-dark(#9370DB,#cccccc);size=65;lifelineMirror=1;fillColor=light-dark(#ECECFF,#1f2020);strokeColor=light-dark(#9370DB,#cccccc);fontColor=light-dark(#333333,#cccccc);fontFamily=Trebuchet MS,Verdana,Arial,sans-serif;fontSize=16;" vertex="1">
            <mxGeometry height="802" width="150" x="886" y="10" as="geometry" />
          </mxCell>
        </UserObject>
        <UserObject label="Oracle Database" mermaidId="n:Oracle" mermaidBaseStyle="html=1;shape=umlLifeline;perimeter=lifelinePerimeter;whiteSpace=wrap;container=1;dropTarget=0;collapsible=0;recursiveResize=0;outlineConnect=0;portConstraint=eastwest;newEdgeStyle={&quot;edgeStyle&quot;:&quot;sequenceEdgeStyle&quot;,&quot;libavoidRouting&quot;:0,&quot;curved&quot;:0,&quot;rounded&quot;:0};lifelineDashed=0;strokeWidth=2;rounded=1;absoluteArcSize=1;arcSize=6;lifelineColor=light-dark(#9370DB,#cccccc);size=65;lifelineMirror=1;fillColor=light-dark(#ECECFF,#1f2020);strokeColor=light-dark(#9370DB,#cccccc);fontColor=light-dark(#333333,#cccccc);fontFamily=Trebuchet MS,Verdana,Arial,sans-serif;fontSize=16;" mermaidBaseValue="Oracle Database" id="7">
          <mxCell parent="24" style="html=1;shape=umlLifeline;perimeter=lifelinePerimeter;whiteSpace=wrap;container=1;dropTarget=0;collapsible=0;recursiveResize=0;outlineConnect=0;portConstraint=eastwest;newEdgeStyle={&quot;edgeStyle&quot;:&quot;sequenceEdgeStyle&quot;,&quot;libavoidRouting&quot;:0,&quot;curved&quot;:0,&quot;rounded&quot;:0};lifelineDashed=0;strokeWidth=2;rounded=1;absoluteArcSize=1;arcSize=6;lifelineColor=light-dark(#9370DB,#cccccc);size=65;lifelineMirror=1;fillColor=light-dark(#ECECFF,#1f2020);strokeColor=light-dark(#9370DB,#cccccc);fontColor=light-dark(#333333,#cccccc);fontFamily=Trebuchet MS,Verdana,Arial,sans-serif;fontSize=16;" vertex="1">
            <mxGeometry height="802" width="150" x="1086" y="10" as="geometry" />
          </mxCell>
        </UserObject>
        <UserObject label="alt" mermaidId="n:f0" mermaidBaseStyle="html=1;shape=umlFrame;dashed=1;fixDash=1;dashPattern=2 2;strokeWidth=2;pointerEvents=0;dropTarget=0;fillColor=light-dark(#ECECFF,#1f2020);strokeColor=light-dark(#9370DB,#cccccc);fontSize=16;align=center;verticalAlign=middle;fontFamily=Trebuchet MS,Verdana,Arial,sans-serif;fontColor=light-dark(#333333,#cccccc);height=20;width=50;" mermaidBaseValue="alt" id="8">
          <mxCell parent="24" style="html=1;shape=umlFrame;dashed=1;fixDash=1;dashPattern=2 2;strokeWidth=2;pointerEvents=0;dropTarget=0;fillColor=light-dark(#ECECFF,#1f2020);strokeColor=light-dark(#9370DB,#cccccc);fontSize=16;align=center;verticalAlign=middle;fontFamily=Trebuchet MS,Verdana,Arial,sans-serif;fontColor=light-dark(#333333,#cccccc);height=20;width=50;" vertex="1">
            <mxGeometry height="412" width="896" x="75" y="315" as="geometry" />
          </mxCell>
        </UserObject>
        <mxCell id="9" parent="8" style="text;strokeColor=none;fillColor=none;align=center;verticalAlign=middle;whiteSpace=wrap;fontSize=16;fontFamily=Trebuchet MS,Verdana,Arial,sans-serif;fontColor=light-dark(#333333,#cccccc);" value="[Identifiants invalides]" vertex="1">
          <mxGeometry height="16" width="842" x="54" y="2" as="geometry" />
        </mxCell>
        <mxCell id="10" parent="8" style="shape=line;dashed=1;fixDash=1;dashPattern=2 2;strokeColor=light-dark(#9370DB,#cccccc);" vertex="1">
          <mxGeometry height="1" width="896" y="142" as="geometry" />
        </mxCell>
        <mxCell id="11" parent="8" style="text;strokeColor=none;fillColor=none;align=center;verticalAlign=middle;whiteSpace=wrap;fontSize=16;fontFamily=Trebuchet MS,Verdana,Arial,sans-serif;fontColor=light-dark(#333333,#cccccc);" value="[Mot de passe valide (BCrypt)]" vertex="1">
          <mxGeometry height="16" width="896" y="144" as="geometry" />
        </mxCell>
        <UserObject label="Saisit email et mot de passe" mermaidId="e:Utilisateur-&gt;React#0" mermaidBaseStyle="endArrow=block;endSize=9;verticalAlign=bottom;spacingBottom=2;edgeStyle=sequenceEdgeStyle;libavoidRouting=0;curved=0;rounded=0;fontSize=16;labelBackgroundColor=none;strokeWidth=1.5;strokeColor=light-dark(#333333,#cccccc);fontColor=light-dark(#333333,#cccccc);fontFamily=Trebuchet MS,Verdana,Arial,sans-serif;" mermaidBaseValue="Saisit email et mot de passe" id="12">
          <mxCell edge="1" parent="24" source="2" style="endArrow=block;endSize=9;verticalAlign=bottom;spacingBottom=2;edgeStyle=sequenceEdgeStyle;libavoidRouting=0;curved=0;rounded=0;fontSize=16;labelBackgroundColor=none;strokeWidth=1.5;strokeColor=light-dark(#333333,#cccccc);fontColor=light-dark(#333333,#cccccc);fontFamily=Trebuchet MS,Verdana,Arial,sans-serif;" target="3">
            <mxGeometry relative="1" as="geometry">
              <Array as="points">
                <mxPoint x="214" y="121" />
              </Array>
              <mxPoint x="85" y="121" as="sourcePoint" />
              <mxPoint x="343" y="121" as="targetPoint" />
            </mxGeometry>
          </mxCell>
        </UserObject>
        <UserObject label="POST /api/auth/login" mermaidId="e:React-&gt;Auth#0" mermaidBaseStyle="endArrow=block;endSize=9;verticalAlign=bottom;spacingBottom=2;edgeStyle=sequenceEdgeStyle;libavoidRouting=0;curved=0;rounded=0;fontSize=16;labelBackgroundColor=none;strokeWidth=1.5;strokeColor=light-dark(#333333,#cccccc);fontColor=light-dark(#333333,#cccccc);fontFamily=Trebuchet MS,Verdana,Arial,sans-serif;" mermaidBaseValue="POST /api/auth/login" id="13">
          <mxCell edge="1" parent="24" source="3" style="endArrow=block;endSize=9;verticalAlign=bottom;spacingBottom=2;edgeStyle=sequenceEdgeStyle;libavoidRouting=0;curved=0;rounded=0;fontSize=16;labelBackgroundColor=none;strokeWidth=1.5;strokeColor=light-dark(#333333,#cccccc);fontColor=light-dark(#333333,#cccccc);fontFamily=Trebuchet MS,Verdana,Arial,sans-serif;" target="4">
            <mxGeometry relative="1" as="geometry">
              <Array as="points">
                <mxPoint x="446" y="167" />
              </Array>
              <mxPoint x="343" y="167" as="sourcePoint" />
              <mxPoint x="548" y="167" as="targetPoint" />
            </mxGeometry>
          </mxCell>
        </UserObject>
        <UserObject label="getUserByEmail(email)" mermaidId="e:Auth-&gt;Users#0" mermaidBaseStyle="endArrow=block;endSize=9;verticalAlign=bottom;spacingBottom=2;edgeStyle=sequenceEdgeStyle;libavoidRouting=0;curved=0;rounded=0;fontSize=16;labelBackgroundColor=none;strokeWidth=1.5;strokeColor=light-dark(#333333,#cccccc);fontColor=light-dark(#333333,#cccccc);fontFamily=Trebuchet MS,Verdana,Arial,sans-serif;" mermaidBaseValue="getUserByEmail(email)" id="14">
          <mxCell edge="1" parent="24" source="4" style="endArrow=block;endSize=9;verticalAlign=bottom;spacingBottom=2;edgeStyle=sequenceEdgeStyle;libavoidRouting=0;curved=0;rounded=0;fontSize=16;labelBackgroundColor=none;strokeWidth=1.5;strokeColor=light-dark(#333333,#cccccc);fontColor=light-dark(#333333,#cccccc);fontFamily=Trebuchet MS,Verdana,Arial,sans-serif;" target="5">
            <mxGeometry relative="1" as="geometry">
              <Array as="points">
                <mxPoint x="655" y="213" />
              </Array>
              <mxPoint x="548" y="213" as="sourcePoint" />
              <mxPoint x="761" y="213" as="targetPoint" />
            </mxGeometry>
          </mxCell>
        </UserObject>
        <UserObject label="SELECT FROM users WHERE email = ?" mermaidId="e:Users-&gt;Oracle#0" mermaidBaseStyle="endArrow=block;endSize=9;verticalAlign=bottom;spacingBottom=2;edgeStyle=sequenceEdgeStyle;libavoidRouting=0;curved=0;rounded=0;fontSize=16;labelBackgroundColor=none;strokeWidth=1.5;strokeColor=light-dark(#333333,#cccccc);fontColor=light-dark(#333333,#cccccc);fontFamily=Trebuchet MS,Verdana,Arial,sans-serif;" mermaidBaseValue="SELECT FROM users WHERE email = ?" id="15">
          <mxCell edge="1" parent="24" source="5" style="endArrow=block;endSize=9;verticalAlign=bottom;spacingBottom=2;edgeStyle=sequenceEdgeStyle;libavoidRouting=0;curved=0;rounded=0;fontSize=16;labelBackgroundColor=none;strokeWidth=1.5;strokeColor=light-dark(#333333,#cccccc);fontColor=light-dark(#333333,#cccccc);fontFamily=Trebuchet MS,Verdana,Arial,sans-serif;" target="7">
            <mxGeometry relative="1" as="geometry">
              <Array as="points">
                <mxPoint x="961" y="259" />
              </Array>
              <mxPoint x="761" y="259" as="sourcePoint" />
              <mxPoint x="1161" y="259" as="targetPoint" />
            </mxGeometry>
          </mxCell>
        </UserObject>
        <UserObject label="Enregistrement ou null" mermaidId="e:Oracle-&gt;Users#0" mermaidBaseStyle="dashed=1;fixDash=1;dashPattern=3 3;endArrow=block;endSize=9;verticalAlign=bottom;spacingBottom=2;edgeStyle=sequenceEdgeStyle;libavoidRouting=0;curved=0;rounded=0;fontSize=16;labelBackgroundColor=none;strokeWidth=1.5;strokeColor=light-dark(#333333,#cccccc);fontColor=light-dark(#333333,#cccccc);fontFamily=Trebuchet MS,Verdana,Arial,sans-serif;" mermaidBaseValue="Enregistrement ou null" id="16">
          <mxCell edge="1" parent="24" source="7" style="dashed=1;fixDash=1;dashPattern=3 3;endArrow=open;endSize=9;verticalAlign=bottom;spacingBottom=2;edgeStyle=sequenceEdgeStyle;libavoidRouting=0;curved=0;rounded=0;fontSize=16;labelBackgroundColor=none;strokeWidth=1.5;strokeColor=light-dark(#333333,#cccccc);fontColor=light-dark(#333333,#cccccc);fontFamily=Trebuchet MS,Verdana,Arial,sans-serif;endFill=0;" target="5">
            <mxGeometry relative="1" as="geometry">
              <Array as="points">
                <mxPoint x="961" y="305" />
              </Array>
              <mxPoint x="1161" y="305" as="sourcePoint" />
              <mxPoint x="761" y="305" as="targetPoint" />
            </mxGeometry>
          </mxCell>
        </UserObject>
        <UserObject label="401 Unauthorized" mermaidId="e:Auth-&gt;React#0" mermaidBaseStyle="dashed=1;fixDash=1;dashPattern=3 3;endArrow=block;endSize=9;verticalAlign=bottom;spacingBottom=2;edgeStyle=sequenceEdgeStyle;libavoidRouting=0;curved=0;rounded=0;fontSize=16;labelBackgroundColor=none;strokeWidth=1.5;strokeColor=light-dark(#333333,#cccccc);fontColor=light-dark(#333333,#cccccc);fontFamily=Trebuchet MS,Verdana,Arial,sans-serif;" mermaidBaseValue="401 Unauthorized" id="17">
          <mxCell edge="1" parent="24" source="4" style="dashed=1;fixDash=1;dashPattern=3 3;endArrow=open;endSize=9;verticalAlign=bottom;spacingBottom=2;edgeStyle=sequenceEdgeStyle;libavoidRouting=0;curved=0;rounded=0;fontSize=16;labelBackgroundColor=none;strokeWidth=1.5;strokeColor=light-dark(#333333,#cccccc);fontColor=light-dark(#333333,#cccccc);fontFamily=Trebuchet MS,Verdana,Arial,sans-serif;endFill=0;" target="3">
            <mxGeometry relative="1" as="geometry">
              <Array as="points">
                <mxPoint x="446" y="396" />
              </Array>
              <mxPoint x="548" y="396" as="sourcePoint" />
              <mxPoint x="343" y="396" as="targetPoint" />
            </mxGeometry>
          </mxCell>
        </UserObject>
        <UserObject label="Affiche une erreur générique" mermaidId="e:React-&gt;Utilisateur#0" mermaidBaseStyle="dashed=1;fixDash=1;dashPattern=3 3;endArrow=block;endSize=9;verticalAlign=bottom;spacingBottom=2;edgeStyle=sequenceEdgeStyle;libavoidRouting=0;curved=0;rounded=0;fontSize=16;labelBackgroundColor=none;strokeWidth=1.5;strokeColor=light-dark(#333333,#cccccc);fontColor=light-dark(#333333,#cccccc);fontFamily=Trebuchet MS,Verdana,Arial,sans-serif;" mermaidBaseValue="Affiche une erreur générique" id="18">
          <mxCell edge="1" parent="24" source="3" style="dashed=1;fixDash=1;dashPattern=3 3;endArrow=open;endSize=9;verticalAlign=bottom;spacingBottom=2;edgeStyle=sequenceEdgeStyle;libavoidRouting=0;curved=0;rounded=0;fontSize=16;labelBackgroundColor=none;strokeWidth=1.5;strokeColor=light-dark(#333333,#cccccc);fontColor=light-dark(#333333,#cccccc);fontFamily=Trebuchet MS,Verdana,Arial,sans-serif;endFill=0;" target="2">
            <mxGeometry relative="1" as="geometry">
              <Array as="points">
                <mxPoint x="214" y="442" />
              </Array>
              <mxPoint x="343" y="442" as="sourcePoint" />
              <mxPoint x="85" y="442" as="targetPoint" />
            </mxGeometry>
          </mxCell>
        </UserObject>
        <UserObject label="true" mermaidId="e:Users-&gt;Auth#0" mermaidBaseStyle="dashed=1;fixDash=1;dashPattern=3 3;endArrow=block;endSize=9;verticalAlign=bottom;spacingBottom=2;edgeStyle=sequenceEdgeStyle;libavoidRouting=0;curved=0;rounded=0;fontSize=16;labelBackgroundColor=none;strokeWidth=1.5;strokeColor=light-dark(#333333,#cccccc);fontColor=light-dark(#333333,#cccccc);fontFamily=Trebuchet MS,Verdana,Arial,sans-serif;" mermaidBaseValue="true" id="19">
          <mxCell edge="1" parent="24" source="5" style="dashed=1;fixDash=1;dashPattern=3 3;endArrow=open;endSize=9;verticalAlign=bottom;spacingBottom=2;edgeStyle=sequenceEdgeStyle;libavoidRouting=0;curved=0;rounded=0;fontSize=16;labelBackgroundColor=none;strokeWidth=1.5;strokeColor=light-dark(#333333,#cccccc);fontColor=light-dark(#333333,#cccccc);fontFamily=Trebuchet MS,Verdana,Arial,sans-serif;endFill=0;" target="4">
            <mxGeometry relative="1" as="geometry">
              <Array as="points">
                <mxPoint x="655" y="533" />
              </Array>
              <mxPoint x="761" y="533" as="sourcePoint" />
              <mxPoint x="548" y="533" as="targetPoint" />
            </mxGeometry>
          </mxCell>
        </UserObject>
        <UserObject label="generateAccessToken / generateRefreshToken" mermaidId="e:Auth-&gt;Jwt#0" mermaidBaseStyle="endArrow=block;endSize=9;verticalAlign=bottom;spacingBottom=2;edgeStyle=sequenceEdgeStyle;libavoidRouting=0;curved=0;rounded=0;fontSize=16;labelBackgroundColor=none;strokeWidth=1.5;strokeColor=light-dark(#333333,#cccccc);fontColor=light-dark(#333333,#cccccc);fontFamily=Trebuchet MS,Verdana,Arial,sans-serif;" mermaidBaseValue="generateAccessToken / generateRefreshToken" id="20">
          <mxCell edge="1" parent="24" source="4" style="endArrow=block;endSize=9;verticalAlign=bottom;spacingBottom=2;edgeStyle=sequenceEdgeStyle;libavoidRouting=0;curved=0;rounded=0;fontSize=16;labelBackgroundColor=none;strokeWidth=1.5;strokeColor=light-dark(#333333,#cccccc);fontColor=light-dark(#333333,#cccccc);fontFamily=Trebuchet MS,Verdana,Arial,sans-serif;" target="6">
            <mxGeometry relative="1" as="geometry">
              <Array as="points">
                <mxPoint x="755" y="579" />
              </Array>
              <mxPoint x="548" y="579" as="sourcePoint" />
              <mxPoint x="961" y="579" as="targetPoint" />
            </mxGeometry>
          </mxCell>
        </UserObject>
        <UserObject label="accessToken, refreshToken" mermaidId="e:Jwt-&gt;Auth#0" mermaidBaseStyle="dashed=1;fixDash=1;dashPattern=3 3;endArrow=block;endSize=9;verticalAlign=bottom;spacingBottom=2;edgeStyle=sequenceEdgeStyle;libavoidRouting=0;curved=0;rounded=0;fontSize=16;labelBackgroundColor=none;strokeWidth=1.5;strokeColor=light-dark(#333333,#cccccc);fontColor=light-dark(#333333,#cccccc);fontFamily=Trebuchet MS,Verdana,Arial,sans-serif;" mermaidBaseValue="accessToken, refreshToken" id="21">
          <mxCell edge="1" parent="24" source="6" style="dashed=1;fixDash=1;dashPattern=3 3;endArrow=open;endSize=9;verticalAlign=bottom;spacingBottom=2;edgeStyle=sequenceEdgeStyle;libavoidRouting=0;curved=0;rounded=0;fontSize=16;labelBackgroundColor=none;strokeWidth=1.5;strokeColor=light-dark(#333333,#cccccc);fontColor=light-dark(#333333,#cccccc);fontFamily=Trebuchet MS,Verdana,Arial,sans-serif;endFill=0;" target="4">
            <mxGeometry relative="1" as="geometry">
              <Array as="points">
                <mxPoint x="755" y="625" />
              </Array>
              <mxPoint x="961" y="625" as="sourcePoint" />
              <mxPoint x="548" y="625" as="targetPoint" />
            </mxGeometry>
          </mxCell>
        </UserObject>
        <UserObject label="200 OK (tokens)" mermaidId="e:Auth-&gt;React#1" mermaidBaseStyle="dashed=1;fixDash=1;dashPattern=3 3;endArrow=block;endSize=9;verticalAlign=bottom;spacingBottom=2;edgeStyle=sequenceEdgeStyle;libavoidRouting=0;curved=0;rounded=0;fontSize=16;labelBackgroundColor=none;strokeWidth=1.5;strokeColor=light-dark(#333333,#cccccc);fontColor=light-dark(#333333,#cccccc);fontFamily=Trebuchet MS,Verdana,Arial,sans-serif;" mermaidBaseValue="200 OK (tokens)" id="22">
          <mxCell edge="1" parent="24" source="4" style="dashed=1;fixDash=1;dashPattern=3 3;endArrow=open;endSize=9;verticalAlign=bottom;spacingBottom=2;edgeStyle=sequenceEdgeStyle;libavoidRouting=0;curved=0;rounded=0;fontSize=16;labelBackgroundColor=none;strokeWidth=1.5;strokeColor=light-dark(#333333,#cccccc);fontColor=light-dark(#333333,#cccccc);fontFamily=Trebuchet MS,Verdana,Arial,sans-serif;endFill=0;" target="3">
            <mxGeometry relative="1" as="geometry">
              <Array as="points">
                <mxPoint x="446" y="671" />
              </Array>
              <mxPoint x="548" y="671" as="sourcePoint" />
              <mxPoint x="343" y="671" as="targetPoint" />
            </mxGeometry>
          </mxCell>
        </UserObject>
        <UserObject label="Accès au tableau de bord" mermaidId="e:React-&gt;Utilisateur#1" mermaidBaseStyle="dashed=1;fixDash=1;dashPattern=3 3;endArrow=block;endSize=9;verticalAlign=bottom;spacingBottom=2;edgeStyle=sequenceEdgeStyle;libavoidRouting=0;curved=0;rounded=0;fontSize=16;labelBackgroundColor=none;strokeWidth=1.5;strokeColor=light-dark(#333333,#cccccc);fontColor=light-dark(#333333,#cccccc);fontFamily=Trebuchet MS,Verdana,Arial,sans-serif;" mermaidBaseValue="Accès au tableau de bord" id="23">
          <mxCell edge="1" parent="24" source="3" style="dashed=1;fixDash=1;dashPattern=3 3;endArrow=open;endSize=9;verticalAlign=bottom;spacingBottom=2;edgeStyle=sequenceEdgeStyle;libavoidRouting=0;curved=0;rounded=0;fontSize=16;labelBackgroundColor=none;strokeWidth=1.5;strokeColor=light-dark(#333333,#cccccc);fontColor=light-dark(#333333,#cccccc);fontFamily=Trebuchet MS,Verdana,Arial,sans-serif;endFill=0;" target="2">
            <mxGeometry relative="1" as="geometry">
              <Array as="points">
                <mxPoint x="214" y="717" />
              </Array>
              <mxPoint x="343" y="717" as="sourcePoint" />
              <mxPoint x="85" y="717" as="targetPoint" />
            </mxGeometry>
          </mxCell>
        </UserObject>
      </root>
    </mxGraphModel>
  </diagram>
</mxfile>

```

#### b) Ajout chiffré d’un compte externe

```drawio
<mxfile>
  <diagram id="xPxm5-RbddriF3ZaZ0Ps" name="Page-1">
    <mxGraphModel dx="1704" dy="1936" grid="1" gridSize="10" guides="1" tooltips="0" connect="1" arrows="1" fold="1" page="1" pageScale="1" pageWidth="850" pageHeight="1100" math="0" shadow="0">
      <root>
        <mxCell id="0" />
        <mxCell id="1" parent="0" />
        <UserObject label="" mermaidData="{&#xa;  &quot;data&quot;: &quot;sequenceDiagram\r\n    actor Utilisateur\r\n    participant React as Interface React\r\n    participant API as UserActivities\r\n    participant Jwt as JwtService\r\n    participant Accounts as Accounts\r\n    participant AES as AesGcmService\r\n    participant Oracle as Oracle Database\r\n\r\n    Utilisateur-&gt;&gt;React: Soumet un nouveau compte externe\r\n    React-&gt;&gt;API: POST /api/user/accounts (Bearer token)\r\n    API-&gt;&gt;Jwt: getClaims(token)\r\n\r\n    alt Token invalide ou expiré\r\n        API--&gt;&gt;React: 401 Unauthorized\r\n        React--&gt;&gt;Utilisateur: Redirige vers la connexion\r\n    else Token valide\r\n        Jwt--&gt;&gt;API: Claims (id_user, id_role)\r\n        API-&gt;&gt;Accounts: save(account_pass)\r\n        Accounts-&gt;&gt;AES: encrypt(account_pass)\r\n        AES--&gt;&gt;Accounts: v1:iv:ciphertext\r\n        Accounts-&gt;&gt;Oracle: INSERT INTO accounts (id_user, ...)\r\n        Oracle--&gt;&gt;Accounts: id_account\r\n        API--&gt;&gt;React: 201 Created\r\n        React--&gt;&gt;Utilisateur: Liste des comptes actualisée\r\n    end&quot;,&#xa;  &quot;config&quot;: null&#xa;}" id="26">
          <mxCell connectable="0" parent="1" style="group;transparentBounds=1;editIcon=1;lockedGroup=0;groupPadding=10;" vertex="1">
            <mxGeometry as="geometry" />
          </mxCell>
        </UserObject>
        <UserObject label="Utilisateur" mermaidId="n:Utilisateur" mermaidBaseStyle="html=1;shape=umlLifeline;perimeter=lifelinePerimeter;whiteSpace=wrap;container=1;dropTarget=0;collapsible=0;recursiveResize=0;outlineConnect=0;portConstraint=eastwest;newEdgeStyle={&quot;edgeStyle&quot;:&quot;sequenceEdgeStyle&quot;,&quot;libavoidRouting&quot;:0,&quot;curved&quot;:0,&quot;rounded&quot;:0};lifelineDashed=0;strokeWidth=2;rounded=1;absoluteArcSize=1;arcSize=6;lifelineColor=light-dark(#9370DB,#cccccc);participant=seqActorStick;verticalAlign=bottom;align=center;spacingBottom=4;size=90;lifelineMirror=1;fillColor=light-dark(#ECECFF,#1f2020);strokeColor=light-dark(#9370DB,#cccccc);fontColor=light-dark(#333333,#cccccc);fontFamily=Trebuchet MS,Verdana,Arial,sans-serif;fontSize=16;" mermaidBaseValue="Utilisateur" id="2">
          <mxCell parent="26" style="html=1;shape=umlLifeline;perimeter=lifelinePerimeter;whiteSpace=wrap;container=1;dropTarget=0;collapsible=0;recursiveResize=0;outlineConnect=0;portConstraint=eastwest;newEdgeStyle={&quot;edgeStyle&quot;:&quot;sequenceEdgeStyle&quot;,&quot;libavoidRouting&quot;:0,&quot;curved&quot;:0,&quot;rounded&quot;:0};lifelineDashed=0;strokeWidth=2;rounded=1;absoluteArcSize=1;arcSize=6;lifelineColor=light-dark(#9370DB,#cccccc);participant=seqActorStick;verticalAlign=bottom;align=center;spacingBottom=4;size=90;lifelineMirror=1;fillColor=light-dark(#ECECFF,#1f2020);strokeColor=light-dark(#9370DB,#cccccc);fontColor=light-dark(#333333,#cccccc);fontFamily=Trebuchet MS,Verdana,Arial,sans-serif;fontSize=16;" vertex="1">
            <mxGeometry height="873" width="150" x="10" y="10" as="geometry" />
          </mxCell>
        </UserObject>
        <UserObject label="Interface React" mermaidId="n:React" mermaidBaseStyle="html=1;shape=umlLifeline;perimeter=lifelinePerimeter;whiteSpace=wrap;container=1;dropTarget=0;collapsible=0;recursiveResize=0;outlineConnect=0;portConstraint=eastwest;newEdgeStyle={&quot;edgeStyle&quot;:&quot;sequenceEdgeStyle&quot;,&quot;libavoidRouting&quot;:0,&quot;curved&quot;:0,&quot;rounded&quot;:0};lifelineDashed=0;strokeWidth=2;rounded=1;absoluteArcSize=1;arcSize=6;lifelineColor=light-dark(#9370DB,#cccccc);size=65;lifelineMirror=1;fillColor=light-dark(#ECECFF,#1f2020);strokeColor=light-dark(#9370DB,#cccccc);fontColor=light-dark(#333333,#cccccc);fontFamily=Trebuchet MS,Verdana,Arial,sans-serif;fontSize=16;" mermaidBaseValue="Interface React" id="3">
          <mxCell parent="26" style="html=1;shape=umlLifeline;perimeter=lifelinePerimeter;whiteSpace=wrap;container=1;dropTarget=0;collapsible=0;recursiveResize=0;outlineConnect=0;portConstraint=eastwest;newEdgeStyle={&quot;edgeStyle&quot;:&quot;sequenceEdgeStyle&quot;,&quot;libavoidRouting&quot;:0,&quot;curved&quot;:0,&quot;rounded&quot;:0};lifelineDashed=0;strokeWidth=2;rounded=1;absoluteArcSize=1;arcSize=6;lifelineColor=light-dark(#9370DB,#cccccc);size=65;lifelineMirror=1;fillColor=light-dark(#ECECFF,#1f2020);strokeColor=light-dark(#9370DB,#cccccc);fontColor=light-dark(#333333,#cccccc);fontFamily=Trebuchet MS,Verdana,Arial,sans-serif;fontSize=16;" vertex="1">
            <mxGeometry height="848" width="150" x="319" y="10" as="geometry" />
          </mxCell>
        </UserObject>
        <UserObject label="UserActivities" mermaidId="n:API" mermaidBaseStyle="html=1;shape=umlLifeline;perimeter=lifelinePerimeter;whiteSpace=wrap;container=1;dropTarget=0;collapsible=0;recursiveResize=0;outlineConnect=0;portConstraint=eastwest;newEdgeStyle={&quot;edgeStyle&quot;:&quot;sequenceEdgeStyle&quot;,&quot;libavoidRouting&quot;:0,&quot;curved&quot;:0,&quot;rounded&quot;:0};lifelineDashed=0;strokeWidth=2;rounded=1;absoluteArcSize=1;arcSize=6;lifelineColor=light-dark(#9370DB,#cccccc);size=65;lifelineMirror=1;fillColor=light-dark(#ECECFF,#1f2020);strokeColor=light-dark(#9370DB,#cccccc);fontColor=light-dark(#333333,#cccccc);fontFamily=Trebuchet MS,Verdana,Arial,sans-serif;fontSize=16;" mermaidBaseValue="UserActivities" id="4">
          <mxCell parent="26" style="html=1;shape=umlLifeline;perimeter=lifelinePerimeter;whiteSpace=wrap;container=1;dropTarget=0;collapsible=0;recursiveResize=0;outlineConnect=0;portConstraint=eastwest;newEdgeStyle={&quot;edgeStyle&quot;:&quot;sequenceEdgeStyle&quot;,&quot;libavoidRouting&quot;:0,&quot;curved&quot;:0,&quot;rounded&quot;:0};lifelineDashed=0;strokeWidth=2;rounded=1;absoluteArcSize=1;arcSize=6;lifelineColor=light-dark(#9370DB,#cccccc);size=65;lifelineMirror=1;fillColor=light-dark(#ECECFF,#1f2020);strokeColor=light-dark(#9370DB,#cccccc);fontColor=light-dark(#333333,#cccccc);fontFamily=Trebuchet MS,Verdana,Arial,sans-serif;fontSize=16;" vertex="1">
            <mxGeometry height="848" width="150" x="660" y="10" as="geometry" />
          </mxCell>
        </UserObject>
        <UserObject label="JwtService" mermaidId="n:Jwt" mermaidBaseStyle="html=1;shape=umlLifeline;perimeter=lifelinePerimeter;whiteSpace=wrap;container=1;dropTarget=0;collapsible=0;recursiveResize=0;outlineConnect=0;portConstraint=eastwest;newEdgeStyle={&quot;edgeStyle&quot;:&quot;sequenceEdgeStyle&quot;,&quot;libavoidRouting&quot;:0,&quot;curved&quot;:0,&quot;rounded&quot;:0};lifelineDashed=0;strokeWidth=2;rounded=1;absoluteArcSize=1;arcSize=6;lifelineColor=light-dark(#9370DB,#cccccc);size=65;lifelineMirror=1;fillColor=light-dark(#ECECFF,#1f2020);strokeColor=light-dark(#9370DB,#cccccc);fontColor=light-dark(#333333,#cccccc);fontFamily=Trebuchet MS,Verdana,Arial,sans-serif;fontSize=16;" mermaidBaseValue="JwtService" id="5">
          <mxCell parent="26" style="html=1;shape=umlLifeline;perimeter=lifelinePerimeter;whiteSpace=wrap;container=1;dropTarget=0;collapsible=0;recursiveResize=0;outlineConnect=0;portConstraint=eastwest;newEdgeStyle={&quot;edgeStyle&quot;:&quot;sequenceEdgeStyle&quot;,&quot;libavoidRouting&quot;:0,&quot;curved&quot;:0,&quot;rounded&quot;:0};lifelineDashed=0;strokeWidth=2;rounded=1;absoluteArcSize=1;arcSize=6;lifelineColor=light-dark(#9370DB,#cccccc);size=65;lifelineMirror=1;fillColor=light-dark(#ECECFF,#1f2020);strokeColor=light-dark(#9370DB,#cccccc);fontColor=light-dark(#333333,#cccccc);fontFamily=Trebuchet MS,Verdana,Arial,sans-serif;fontSize=16;" vertex="1">
            <mxGeometry height="848" width="150" x="884" y="10" as="geometry" />
          </mxCell>
        </UserObject>
        <UserObject label="Accounts" mermaidId="n:Accounts" mermaidBaseStyle="html=1;shape=umlLifeline;perimeter=lifelinePerimeter;whiteSpace=wrap;container=1;dropTarget=0;collapsible=0;recursiveResize=0;outlineConnect=0;portConstraint=eastwest;newEdgeStyle={&quot;edgeStyle&quot;:&quot;sequenceEdgeStyle&quot;,&quot;libavoidRouting&quot;:0,&quot;curved&quot;:0,&quot;rounded&quot;:0};lifelineDashed=0;strokeWidth=2;rounded=1;absoluteArcSize=1;arcSize=6;lifelineColor=light-dark(#9370DB,#cccccc);size=65;lifelineMirror=1;fillColor=light-dark(#ECECFF,#1f2020);strokeColor=light-dark(#9370DB,#cccccc);fontColor=light-dark(#333333,#cccccc);fontFamily=Trebuchet MS,Verdana,Arial,sans-serif;fontSize=16;" mermaidBaseValue="Accounts" id="6">
          <mxCell parent="26" style="html=1;shape=umlLifeline;perimeter=lifelinePerimeter;whiteSpace=wrap;container=1;dropTarget=0;collapsible=0;recursiveResize=0;outlineConnect=0;portConstraint=eastwest;newEdgeStyle={&quot;edgeStyle&quot;:&quot;sequenceEdgeStyle&quot;,&quot;libavoidRouting&quot;:0,&quot;curved&quot;:0,&quot;rounded&quot;:0};lifelineDashed=0;strokeWidth=2;rounded=1;absoluteArcSize=1;arcSize=6;lifelineColor=light-dark(#9370DB,#cccccc);size=65;lifelineMirror=1;fillColor=light-dark(#ECECFF,#1f2020);strokeColor=light-dark(#9370DB,#cccccc);fontColor=light-dark(#333333,#cccccc);fontFamily=Trebuchet MS,Verdana,Arial,sans-serif;fontSize=16;" vertex="1">
            <mxGeometry height="848" width="150" x="1084" y="10" as="geometry" />
          </mxCell>
        </UserObject>
        <UserObject label="AesGcmService" mermaidId="n:AES" mermaidBaseStyle="html=1;shape=umlLifeline;perimeter=lifelinePerimeter;whiteSpace=wrap;container=1;dropTarget=0;collapsible=0;recursiveResize=0;outlineConnect=0;portConstraint=eastwest;newEdgeStyle={&quot;edgeStyle&quot;:&quot;sequenceEdgeStyle&quot;,&quot;libavoidRouting&quot;:0,&quot;curved&quot;:0,&quot;rounded&quot;:0};lifelineDashed=0;strokeWidth=2;rounded=1;absoluteArcSize=1;arcSize=6;lifelineColor=light-dark(#9370DB,#cccccc);size=65;lifelineMirror=1;fillColor=light-dark(#ECECFF,#1f2020);strokeColor=light-dark(#9370DB,#cccccc);fontColor=light-dark(#333333,#cccccc);fontFamily=Trebuchet MS,Verdana,Arial,sans-serif;fontSize=16;" mermaidBaseValue="AesGcmService" id="7">
          <mxCell parent="26" style="html=1;shape=umlLifeline;perimeter=lifelinePerimeter;whiteSpace=wrap;container=1;dropTarget=0;collapsible=0;recursiveResize=0;outlineConnect=0;portConstraint=eastwest;newEdgeStyle={&quot;edgeStyle&quot;:&quot;sequenceEdgeStyle&quot;,&quot;libavoidRouting&quot;:0,&quot;curved&quot;:0,&quot;rounded&quot;:0};lifelineDashed=0;strokeWidth=2;rounded=1;absoluteArcSize=1;arcSize=6;lifelineColor=light-dark(#9370DB,#cccccc);size=65;lifelineMirror=1;fillColor=light-dark(#ECECFF,#1f2020);strokeColor=light-dark(#9370DB,#cccccc);fontColor=light-dark(#333333,#cccccc);fontFamily=Trebuchet MS,Verdana,Arial,sans-serif;fontSize=16;" vertex="1">
            <mxGeometry height="848" width="150" x="1296" y="10" as="geometry" />
          </mxCell>
        </UserObject>
        <UserObject label="Oracle Database" mermaidId="n:Oracle" mermaidBaseStyle="html=1;shape=umlLifeline;perimeter=lifelinePerimeter;whiteSpace=wrap;container=1;dropTarget=0;collapsible=0;recursiveResize=0;outlineConnect=0;portConstraint=eastwest;newEdgeStyle={&quot;edgeStyle&quot;:&quot;sequenceEdgeStyle&quot;,&quot;libavoidRouting&quot;:0,&quot;curved&quot;:0,&quot;rounded&quot;:0};lifelineDashed=0;strokeWidth=2;rounded=1;absoluteArcSize=1;arcSize=6;lifelineColor=light-dark(#9370DB,#cccccc);size=65;lifelineMirror=1;fillColor=light-dark(#ECECFF,#1f2020);strokeColor=light-dark(#9370DB,#cccccc);fontColor=light-dark(#333333,#cccccc);fontFamily=Trebuchet MS,Verdana,Arial,sans-serif;fontSize=16;" mermaidBaseValue="Oracle Database" id="8">
          <mxCell parent="26" style="html=1;shape=umlLifeline;perimeter=lifelinePerimeter;whiteSpace=wrap;container=1;dropTarget=0;collapsible=0;recursiveResize=0;outlineConnect=0;portConstraint=eastwest;newEdgeStyle={&quot;edgeStyle&quot;:&quot;sequenceEdgeStyle&quot;,&quot;libavoidRouting&quot;:0,&quot;curved&quot;:0,&quot;rounded&quot;:0};lifelineDashed=0;strokeWidth=2;rounded=1;absoluteArcSize=1;arcSize=6;lifelineColor=light-dark(#9370DB,#cccccc);size=65;lifelineMirror=1;fillColor=light-dark(#ECECFF,#1f2020);strokeColor=light-dark(#9370DB,#cccccc);fontColor=light-dark(#333333,#cccccc);fontFamily=Trebuchet MS,Verdana,Arial,sans-serif;fontSize=16;" vertex="1">
            <mxGeometry height="848" width="150" x="1496" y="10" as="geometry" />
          </mxCell>
        </UserObject>
        <UserObject label="alt" mermaidId="n:f0" mermaidBaseStyle="html=1;shape=umlFrame;dashed=1;fixDash=1;dashPattern=2 2;strokeWidth=2;pointerEvents=0;dropTarget=0;fillColor=light-dark(#ECECFF,#1f2020);strokeColor=light-dark(#9370DB,#cccccc);fontSize=16;align=center;verticalAlign=middle;fontFamily=Trebuchet MS,Verdana,Arial,sans-serif;fontColor=light-dark(#333333,#cccccc);height=20;width=50;" mermaidBaseValue="alt" id="9">
          <mxCell parent="26" style="html=1;shape=umlFrame;dashed=1;fixDash=1;dashPattern=2 2;strokeWidth=2;pointerEvents=0;dropTarget=0;fillColor=light-dark(#ECECFF,#1f2020);strokeColor=light-dark(#9370DB,#cccccc);fontSize=16;align=center;verticalAlign=middle;fontFamily=Trebuchet MS,Verdana,Arial,sans-serif;fontColor=light-dark(#333333,#cccccc);height=20;width=50;" vertex="1">
            <mxGeometry height="550" width="1506" x="75" y="223" as="geometry" />
          </mxCell>
        </UserObject>
        <mxCell id="10" parent="9" style="text;strokeColor=none;fillColor=none;align=center;verticalAlign=middle;whiteSpace=wrap;fontSize=16;fontFamily=Trebuchet MS,Verdana,Arial,sans-serif;fontColor=light-dark(#333333,#cccccc);" value="[Token invalide ou expiré]" vertex="1">
          <mxGeometry height="16" width="1452" x="54" y="2" as="geometry" />
        </mxCell>
        <mxCell id="11" parent="9" style="shape=line;dashed=1;fixDash=1;dashPattern=2 2;strokeColor=light-dark(#9370DB,#cccccc);" vertex="1">
          <mxGeometry height="1" width="1506" y="142" as="geometry" />
        </mxCell>
        <mxCell id="12" parent="9" style="text;strokeColor=none;fillColor=none;align=center;verticalAlign=middle;whiteSpace=wrap;fontSize=16;fontFamily=Trebuchet MS,Verdana,Arial,sans-serif;fontColor=light-dark(#333333,#cccccc);" value="[Token valide]" vertex="1">
          <mxGeometry height="16" width="1506" y="144" as="geometry" />
        </mxCell>
        <UserObject label="Soumet un nouveau compte externe" mermaidId="e:Utilisateur-&gt;React#0" mermaidBaseStyle="endArrow=block;endSize=9;verticalAlign=bottom;spacingBottom=2;edgeStyle=sequenceEdgeStyle;libavoidRouting=0;curved=0;rounded=0;fontSize=16;labelBackgroundColor=none;strokeWidth=1.5;strokeColor=light-dark(#333333,#cccccc);fontColor=light-dark(#333333,#cccccc);fontFamily=Trebuchet MS,Verdana,Arial,sans-serif;" mermaidBaseValue="Soumet un nouveau compte externe" id="13">
          <mxCell edge="1" parent="26" source="2" style="endArrow=block;endSize=9;verticalAlign=bottom;spacingBottom=2;edgeStyle=sequenceEdgeStyle;libavoidRouting=0;curved=0;rounded=0;fontSize=16;labelBackgroundColor=none;strokeWidth=1.5;strokeColor=light-dark(#333333,#cccccc);fontColor=light-dark(#333333,#cccccc);fontFamily=Trebuchet MS,Verdana,Arial,sans-serif;" target="3">
            <mxGeometry relative="1" as="geometry">
              <Array as="points">
                <mxPoint x="240" y="121" />
              </Array>
              <mxPoint x="85" y="121" as="sourcePoint" />
              <mxPoint x="394" y="121" as="targetPoint" />
            </mxGeometry>
          </mxCell>
        </UserObject>
        <UserObject label="POST /api/user/accounts (Bearer token)" mermaidId="e:React-&gt;API#0" mermaidBaseStyle="endArrow=block;endSize=9;verticalAlign=bottom;spacingBottom=2;edgeStyle=sequenceEdgeStyle;libavoidRouting=0;curved=0;rounded=0;fontSize=16;labelBackgroundColor=none;strokeWidth=1.5;strokeColor=light-dark(#333333,#cccccc);fontColor=light-dark(#333333,#cccccc);fontFamily=Trebuchet MS,Verdana,Arial,sans-serif;" mermaidBaseValue="POST /api/user/accounts (Bearer token)" id="14">
          <mxCell edge="1" parent="26" source="3" style="endArrow=block;endSize=9;verticalAlign=bottom;spacingBottom=2;edgeStyle=sequenceEdgeStyle;libavoidRouting=0;curved=0;rounded=0;fontSize=16;labelBackgroundColor=none;strokeWidth=1.5;strokeColor=light-dark(#333333,#cccccc);fontColor=light-dark(#333333,#cccccc);fontFamily=Trebuchet MS,Verdana,Arial,sans-serif;" target="4">
            <mxGeometry relative="1" as="geometry">
              <Array as="points">
                <mxPoint x="565" y="167" />
              </Array>
              <mxPoint x="394" y="167" as="sourcePoint" />
              <mxPoint x="735" y="167" as="targetPoint" />
            </mxGeometry>
          </mxCell>
        </UserObject>
        <UserObject label="getClaims(token)" mermaidId="e:API-&gt;Jwt#0" mermaidBaseStyle="endArrow=block;endSize=9;verticalAlign=bottom;spacingBottom=2;edgeStyle=sequenceEdgeStyle;libavoidRouting=0;curved=0;rounded=0;fontSize=16;labelBackgroundColor=none;strokeWidth=1.5;strokeColor=light-dark(#333333,#cccccc);fontColor=light-dark(#333333,#cccccc);fontFamily=Trebuchet MS,Verdana,Arial,sans-serif;" mermaidBaseValue="getClaims(token)" id="15">
          <mxCell edge="1" parent="26" source="4" style="endArrow=block;endSize=9;verticalAlign=bottom;spacingBottom=2;edgeStyle=sequenceEdgeStyle;libavoidRouting=0;curved=0;rounded=0;fontSize=16;labelBackgroundColor=none;strokeWidth=1.5;strokeColor=light-dark(#333333,#cccccc);fontColor=light-dark(#333333,#cccccc);fontFamily=Trebuchet MS,Verdana,Arial,sans-serif;" target="5">
            <mxGeometry relative="1" as="geometry">
              <Array as="points">
                <mxPoint x="847" y="213" />
              </Array>
              <mxPoint x="735" y="213" as="sourcePoint" />
              <mxPoint x="959" y="213" as="targetPoint" />
            </mxGeometry>
          </mxCell>
        </UserObject>
        <UserObject label="401 Unauthorized" mermaidId="e:API-&gt;React#0" mermaidBaseStyle="dashed=1;fixDash=1;dashPattern=3 3;endArrow=block;endSize=9;verticalAlign=bottom;spacingBottom=2;edgeStyle=sequenceEdgeStyle;libavoidRouting=0;curved=0;rounded=0;fontSize=16;labelBackgroundColor=none;strokeWidth=1.5;strokeColor=light-dark(#333333,#cccccc);fontColor=light-dark(#333333,#cccccc);fontFamily=Trebuchet MS,Verdana,Arial,sans-serif;" mermaidBaseValue="401 Unauthorized" id="16">
          <mxCell edge="1" parent="26" source="4" style="dashed=1;fixDash=1;dashPattern=3 3;endArrow=open;endSize=9;verticalAlign=bottom;spacingBottom=2;edgeStyle=sequenceEdgeStyle;libavoidRouting=0;curved=0;rounded=0;fontSize=16;labelBackgroundColor=none;strokeWidth=1.5;strokeColor=light-dark(#333333,#cccccc);fontColor=light-dark(#333333,#cccccc);fontFamily=Trebuchet MS,Verdana,Arial,sans-serif;endFill=0;" target="3">
            <mxGeometry relative="1" as="geometry">
              <Array as="points">
                <mxPoint x="565" y="304" />
              </Array>
              <mxPoint x="735" y="304" as="sourcePoint" />
              <mxPoint x="394" y="304" as="targetPoint" />
            </mxGeometry>
          </mxCell>
        </UserObject>
        <UserObject label="Redirige vers la connexion" mermaidId="e:React-&gt;Utilisateur#0" mermaidBaseStyle="dashed=1;fixDash=1;dashPattern=3 3;endArrow=block;endSize=9;verticalAlign=bottom;spacingBottom=2;edgeStyle=sequenceEdgeStyle;libavoidRouting=0;curved=0;rounded=0;fontSize=16;labelBackgroundColor=none;strokeWidth=1.5;strokeColor=light-dark(#333333,#cccccc);fontColor=light-dark(#333333,#cccccc);fontFamily=Trebuchet MS,Verdana,Arial,sans-serif;" mermaidBaseValue="Redirige vers la connexion" id="17">
          <mxCell edge="1" parent="26" source="3" style="dashed=1;fixDash=1;dashPattern=3 3;endArrow=open;endSize=9;verticalAlign=bottom;spacingBottom=2;edgeStyle=sequenceEdgeStyle;libavoidRouting=0;curved=0;rounded=0;fontSize=16;labelBackgroundColor=none;strokeWidth=1.5;strokeColor=light-dark(#333333,#cccccc);fontColor=light-dark(#333333,#cccccc);fontFamily=Trebuchet MS,Verdana,Arial,sans-serif;endFill=0;" target="2">
            <mxGeometry relative="1" as="geometry">
              <Array as="points">
                <mxPoint x="240" y="350" />
              </Array>
              <mxPoint x="394" y="350" as="sourcePoint" />
              <mxPoint x="85" y="350" as="targetPoint" />
            </mxGeometry>
          </mxCell>
        </UserObject>
        <UserObject label="Claims (id_user, id_role)" mermaidId="e:Jwt-&gt;API#0" mermaidBaseStyle="dashed=1;fixDash=1;dashPattern=3 3;endArrow=block;endSize=9;verticalAlign=bottom;spacingBottom=2;edgeStyle=sequenceEdgeStyle;libavoidRouting=0;curved=0;rounded=0;fontSize=16;labelBackgroundColor=none;strokeWidth=1.5;strokeColor=light-dark(#333333,#cccccc);fontColor=light-dark(#333333,#cccccc);fontFamily=Trebuchet MS,Verdana,Arial,sans-serif;" mermaidBaseValue="Claims (id_user, id_role)" id="18">
          <mxCell edge="1" parent="26" source="5" style="dashed=1;fixDash=1;dashPattern=3 3;endArrow=open;endSize=9;verticalAlign=bottom;spacingBottom=2;edgeStyle=sequenceEdgeStyle;libavoidRouting=0;curved=0;rounded=0;fontSize=16;labelBackgroundColor=none;strokeWidth=1.5;strokeColor=light-dark(#333333,#cccccc);fontColor=light-dark(#333333,#cccccc);fontFamily=Trebuchet MS,Verdana,Arial,sans-serif;endFill=0;" target="4">
            <mxGeometry relative="1" as="geometry">
              <Array as="points">
                <mxPoint x="847" y="441" />
              </Array>
              <mxPoint x="959" y="441" as="sourcePoint" />
              <mxPoint x="735" y="441" as="targetPoint" />
            </mxGeometry>
          </mxCell>
        </UserObject>
        <UserObject label="save(account_pass)" mermaidId="e:API-&gt;Accounts#0" mermaidBaseStyle="endArrow=block;endSize=9;verticalAlign=bottom;spacingBottom=2;edgeStyle=sequenceEdgeStyle;libavoidRouting=0;curved=0;rounded=0;fontSize=16;labelBackgroundColor=none;strokeWidth=1.5;strokeColor=light-dark(#333333,#cccccc);fontColor=light-dark(#333333,#cccccc);fontFamily=Trebuchet MS,Verdana,Arial,sans-serif;" mermaidBaseValue="save(account_pass)" id="19">
          <mxCell edge="1" parent="26" source="4" style="endArrow=block;endSize=9;verticalAlign=bottom;spacingBottom=2;edgeStyle=sequenceEdgeStyle;libavoidRouting=0;curved=0;rounded=0;fontSize=16;labelBackgroundColor=none;strokeWidth=1.5;strokeColor=light-dark(#333333,#cccccc);fontColor=light-dark(#333333,#cccccc);fontFamily=Trebuchet MS,Verdana,Arial,sans-serif;" target="6">
            <mxGeometry relative="1" as="geometry">
              <Array as="points">
                <mxPoint x="947" y="487" />
              </Array>
              <mxPoint x="735" y="487" as="sourcePoint" />
              <mxPoint x="1159" y="487" as="targetPoint" />
            </mxGeometry>
          </mxCell>
        </UserObject>
        <UserObject label="encrypt(account_pass)" mermaidId="e:Accounts-&gt;AES#0" mermaidBaseStyle="endArrow=block;endSize=9;verticalAlign=bottom;spacingBottom=2;edgeStyle=sequenceEdgeStyle;libavoidRouting=0;curved=0;rounded=0;fontSize=16;labelBackgroundColor=none;strokeWidth=1.5;strokeColor=light-dark(#333333,#cccccc);fontColor=light-dark(#333333,#cccccc);fontFamily=Trebuchet MS,Verdana,Arial,sans-serif;" mermaidBaseValue="encrypt(account_pass)" id="20">
          <mxCell edge="1" parent="26" source="6" style="endArrow=block;endSize=9;verticalAlign=bottom;spacingBottom=2;edgeStyle=sequenceEdgeStyle;libavoidRouting=0;curved=0;rounded=0;fontSize=16;labelBackgroundColor=none;strokeWidth=1.5;strokeColor=light-dark(#333333,#cccccc);fontColor=light-dark(#333333,#cccccc);fontFamily=Trebuchet MS,Verdana,Arial,sans-serif;" target="7">
            <mxGeometry relative="1" as="geometry">
              <Array as="points">
                <mxPoint x="1265" y="533" />
              </Array>
              <mxPoint x="1159" y="533" as="sourcePoint" />
              <mxPoint x="1371" y="533" as="targetPoint" />
            </mxGeometry>
          </mxCell>
        </UserObject>
        <UserObject label="v1:iv:ciphertext" mermaidId="e:AES-&gt;Accounts#0" mermaidBaseStyle="dashed=1;fixDash=1;dashPattern=3 3;endArrow=block;endSize=9;verticalAlign=bottom;spacingBottom=2;edgeStyle=sequenceEdgeStyle;libavoidRouting=0;curved=0;rounded=0;fontSize=16;labelBackgroundColor=none;strokeWidth=1.5;strokeColor=light-dark(#333333,#cccccc);fontColor=light-dark(#333333,#cccccc);fontFamily=Trebuchet MS,Verdana,Arial,sans-serif;" mermaidBaseValue="v1:iv:ciphertext" id="21">
          <mxCell edge="1" parent="26" source="7" style="dashed=1;fixDash=1;dashPattern=3 3;endArrow=open;endSize=9;verticalAlign=bottom;spacingBottom=2;edgeStyle=sequenceEdgeStyle;libavoidRouting=0;curved=0;rounded=0;fontSize=16;labelBackgroundColor=none;strokeWidth=1.5;strokeColor=light-dark(#333333,#cccccc);fontColor=light-dark(#333333,#cccccc);fontFamily=Trebuchet MS,Verdana,Arial,sans-serif;endFill=0;" target="6">
            <mxGeometry relative="1" as="geometry">
              <Array as="points">
                <mxPoint x="1265" y="579" />
              </Array>
              <mxPoint x="1371" y="579" as="sourcePoint" />
              <mxPoint x="1159" y="579" as="targetPoint" />
            </mxGeometry>
          </mxCell>
        </UserObject>
        <UserObject label="INSERT INTO accounts (id_user, ...)" mermaidId="e:Accounts-&gt;Oracle#0" mermaidBaseStyle="endArrow=block;endSize=9;verticalAlign=bottom;spacingBottom=2;edgeStyle=sequenceEdgeStyle;libavoidRouting=0;curved=0;rounded=0;fontSize=16;labelBackgroundColor=none;strokeWidth=1.5;strokeColor=light-dark(#333333,#cccccc);fontColor=light-dark(#333333,#cccccc);fontFamily=Trebuchet MS,Verdana,Arial,sans-serif;" mermaidBaseValue="INSERT INTO accounts (id_user, ...)" id="22">
          <mxCell edge="1" parent="26" source="6" style="endArrow=block;endSize=9;verticalAlign=bottom;spacingBottom=2;edgeStyle=sequenceEdgeStyle;libavoidRouting=0;curved=0;rounded=0;fontSize=16;labelBackgroundColor=none;strokeWidth=1.5;strokeColor=light-dark(#333333,#cccccc);fontColor=light-dark(#333333,#cccccc);fontFamily=Trebuchet MS,Verdana,Arial,sans-serif;" target="8">
            <mxGeometry relative="1" as="geometry">
              <Array as="points">
                <mxPoint x="1365" y="625" />
              </Array>
              <mxPoint x="1159" y="625" as="sourcePoint" />
              <mxPoint x="1571" y="625" as="targetPoint" />
            </mxGeometry>
          </mxCell>
        </UserObject>
        <UserObject label="id_account" mermaidId="e:Oracle-&gt;Accounts#0" mermaidBaseStyle="dashed=1;fixDash=1;dashPattern=3 3;endArrow=block;endSize=9;verticalAlign=bottom;spacingBottom=2;edgeStyle=sequenceEdgeStyle;libavoidRouting=0;curved=0;rounded=0;fontSize=16;labelBackgroundColor=none;strokeWidth=1.5;strokeColor=light-dark(#333333,#cccccc);fontColor=light-dark(#333333,#cccccc);fontFamily=Trebuchet MS,Verdana,Arial,sans-serif;" mermaidBaseValue="id_account" id="23">
          <mxCell edge="1" parent="26" source="8" style="dashed=1;fixDash=1;dashPattern=3 3;endArrow=open;endSize=9;verticalAlign=bottom;spacingBottom=2;edgeStyle=sequenceEdgeStyle;libavoidRouting=0;curved=0;rounded=0;fontSize=16;labelBackgroundColor=none;strokeWidth=1.5;strokeColor=light-dark(#333333,#cccccc);fontColor=light-dark(#333333,#cccccc);fontFamily=Trebuchet MS,Verdana,Arial,sans-serif;endFill=0;" target="6">
            <mxGeometry relative="1" as="geometry">
              <Array as="points">
                <mxPoint x="1365" y="671" />
              </Array>
              <mxPoint x="1571" y="671" as="sourcePoint" />
              <mxPoint x="1159" y="671" as="targetPoint" />
            </mxGeometry>
          </mxCell>
        </UserObject>
        <UserObject label="201 Created" mermaidId="e:API-&gt;React#1" mermaidBaseStyle="dashed=1;fixDash=1;dashPattern=3 3;endArrow=block;endSize=9;verticalAlign=bottom;spacingBottom=2;edgeStyle=sequenceEdgeStyle;libavoidRouting=0;curved=0;rounded=0;fontSize=16;labelBackgroundColor=none;strokeWidth=1.5;strokeColor=light-dark(#333333,#cccccc);fontColor=light-dark(#333333,#cccccc);fontFamily=Trebuchet MS,Verdana,Arial,sans-serif;" mermaidBaseValue="201 Created" id="24">
          <mxCell edge="1" parent="26" source="4" style="dashed=1;fixDash=1;dashPattern=3 3;endArrow=block;endSize=9;verticalAlign=bottom;spacingBottom=2;edgeStyle=sequenceEdgeStyle;libavoidRouting=0;curved=0;rounded=0;fontSize=16;labelBackgroundColor=none;strokeWidth=1.5;strokeColor=light-dark(#333333,#cccccc);fontColor=light-dark(#333333,#cccccc);fontFamily=Trebuchet MS,Verdana,Arial,sans-serif;startArrow=open;startFill=0;" target="3">
            <mxGeometry relative="1" as="geometry">
              <Array as="points">
                <mxPoint x="565" y="717" />
              </Array>
              <mxPoint x="735" y="717" as="sourcePoint" />
              <mxPoint x="394" y="717" as="targetPoint" />
            </mxGeometry>
          </mxCell>
        </UserObject>
        <UserObject label="Liste des comptes actualisée" mermaidId="e:React-&gt;Utilisateur#1" mermaidBaseStyle="dashed=1;fixDash=1;dashPattern=3 3;endArrow=block;endSize=9;verticalAlign=bottom;spacingBottom=2;edgeStyle=sequenceEdgeStyle;libavoidRouting=0;curved=0;rounded=0;fontSize=16;labelBackgroundColor=none;strokeWidth=1.5;strokeColor=light-dark(#333333,#cccccc);fontColor=light-dark(#333333,#cccccc);fontFamily=Trebuchet MS,Verdana,Arial,sans-serif;" mermaidBaseValue="Liste des comptes actualisée" id="25">
          <mxCell edge="1" parent="26" source="3" style="dashed=1;fixDash=1;dashPattern=3 3;endArrow=open;endSize=9;verticalAlign=bottom;spacingBottom=2;edgeStyle=sequenceEdgeStyle;libavoidRouting=0;curved=0;rounded=0;fontSize=16;labelBackgroundColor=none;strokeWidth=1.5;strokeColor=light-dark(#333333,#cccccc);fontColor=light-dark(#333333,#cccccc);fontFamily=Trebuchet MS,Verdana,Arial,sans-serif;endFill=0;" target="2">
            <mxGeometry relative="1" as="geometry">
              <Array as="points">
                <mxPoint x="240" y="763" />
              </Array>
              <mxPoint x="394" y="763" as="sourcePoint" />
              <mxPoint x="85" y="763" as="targetPoint" />
            </mxGeometry>
          </mxCell>
        </UserObject>
      </root>
    </mxGraphModel>
  </diagram>
</mxfile>

```

#### c) Suppression administrative et contrôle d’autorisation

```drawio
<mxfile>
  <diagram id="qmki5eVQ9TIVgpKt4Fdj" name="Page-1">
    <mxGraphModel dx="2074" dy="2357" grid="1" gridSize="10" guides="1" tooltips="0" connect="1" arrows="1" fold="1" page="1" pageScale="1" pageWidth="850" pageHeight="1100" math="0" shadow="0">
      <root>
        <mxCell id="G3KZFTKVL6aiv1-J5Dtr-0" />
        <mxCell id="G3KZFTKVL6aiv1-J5Dtr-1" parent="G3KZFTKVL6aiv1-J5Dtr-0" />
        <UserObject label="" mermaidData="{&#xa;  &quot;data&quot;: &quot;sequenceDiagram\r\n    actor Admin as Administrateur\r\n    participant React as Interface React\r\n    participant API as AdminActivities\r\n    participant Jwt as JwtService\r\n    participant Users as Users\r\n    participant Oracle as Oracle Database\r\n\r\n    Admin-&gt;&gt;React: Demande la suppression d&#39;un utilisateur\r\n    React-&gt;&gt;API: DELETE /api/admin/users/{id} (Bearer token)\r\n    API-&gt;&gt;Jwt: getClaims(token)\r\n\r\n    alt Token absent ou invalide\r\n        API--&gt;&gt;React: 401 Unauthorized\r\n    else Rôle différent de Admin (id_role != 1)\r\n        API--&gt;&gt;React: 403 Forbidden\r\n    else Rôle Admin confirmé\r\n        API-&gt;&gt;Users: getUserById(id)\r\n        Users-&gt;&gt;Oracle: SELECT FROM users WHERE id_user = ?\r\n        alt Utilisateur introuvable\r\n            API--&gt;&gt;React: 404 Not Found\r\n        else Utilisateur existant\r\n            API-&gt;&gt;Users: delete()\r\n            Users-&gt;&gt;Oracle: DELETE accounts puis users (transaction)\r\n            Oracle--&gt;&gt;Users: COMMIT\r\n            API--&gt;&gt;React: 200 OK\r\n            React--&gt;&gt;Admin: Liste des utilisateurs mise à jour\r\n        end\r\n    end&quot;,&#xa;  &quot;config&quot;: null&#xa;}" id="rcU-O5z5ldxM6Hob1YQD-0">
          <mxCell connectable="0" parent="G3KZFTKVL6aiv1-J5Dtr-1" style="group;transparentBounds=1;editIcon=1;lockedGroup=0;groupPadding=10;" vertex="1">
            <mxGeometry as="geometry" />
          </mxCell>
        </UserObject>
        <UserObject label="Administrateur" mermaidId="n:Admin" mermaidBaseStyle="html=1;shape=umlLifeline;perimeter=lifelinePerimeter;whiteSpace=wrap;container=1;dropTarget=0;collapsible=0;recursiveResize=0;outlineConnect=0;portConstraint=eastwest;newEdgeStyle={&quot;edgeStyle&quot;:&quot;sequenceEdgeStyle&quot;,&quot;libavoidRouting&quot;:0,&quot;curved&quot;:0,&quot;rounded&quot;:0};lifelineDashed=0;strokeWidth=2;rounded=1;absoluteArcSize=1;arcSize=6;lifelineColor=light-dark(#9370DB,#cccccc);participant=seqActorStick;verticalAlign=bottom;align=center;spacingBottom=4;size=90;lifelineMirror=1;fillColor=light-dark(#ECECFF,#1f2020);strokeColor=light-dark(#9370DB,#cccccc);fontColor=light-dark(#333333,#cccccc);fontFamily=Trebuchet MS,Verdana,Arial,sans-serif;fontSize=16;" mermaidBaseValue="Administrateur" id="G3KZFTKVL6aiv1-J5Dtr-2">
          <mxCell parent="rcU-O5z5ldxM6Hob1YQD-0" style="html=1;shape=umlLifeline;perimeter=lifelinePerimeter;whiteSpace=wrap;container=1;dropTarget=0;collapsible=0;recursiveResize=0;outlineConnect=0;portConstraint=eastwest;newEdgeStyle={&quot;edgeStyle&quot;:&quot;sequenceEdgeStyle&quot;,&quot;libavoidRouting&quot;:0,&quot;curved&quot;:0,&quot;rounded&quot;:0};lifelineDashed=0;strokeWidth=2;rounded=1;absoluteArcSize=1;arcSize=6;lifelineColor=light-dark(#9370DB,#cccccc);participant=seqActorStick;verticalAlign=bottom;align=center;spacingBottom=4;size=90;lifelineMirror=1;fillColor=light-dark(#ECECFF,#1f2020);strokeColor=light-dark(#9370DB,#cccccc);fontColor=light-dark(#333333,#cccccc);fontFamily=Trebuchet MS,Verdana,Arial,sans-serif;fontSize=16;" vertex="1">
            <mxGeometry height="1018" width="150" x="10" y="10" as="geometry" />
          </mxCell>
        </UserObject>
        <UserObject label="Interface React" mermaidId="n:React" mermaidBaseStyle="html=1;shape=umlLifeline;perimeter=lifelinePerimeter;whiteSpace=wrap;container=1;dropTarget=0;collapsible=0;recursiveResize=0;outlineConnect=0;portConstraint=eastwest;newEdgeStyle={&quot;edgeStyle&quot;:&quot;sequenceEdgeStyle&quot;,&quot;libavoidRouting&quot;:0,&quot;curved&quot;:0,&quot;rounded&quot;:0};lifelineDashed=0;strokeWidth=2;rounded=1;absoluteArcSize=1;arcSize=6;lifelineColor=light-dark(#9370DB,#cccccc);size=65;lifelineMirror=1;fillColor=light-dark(#ECECFF,#1f2020);strokeColor=light-dark(#9370DB,#cccccc);fontColor=light-dark(#333333,#cccccc);fontFamily=Trebuchet MS,Verdana,Arial,sans-serif;fontSize=16;" mermaidBaseValue="Interface React" id="G3KZFTKVL6aiv1-J5Dtr-3">
          <mxCell parent="rcU-O5z5ldxM6Hob1YQD-0" style="html=1;shape=umlLifeline;perimeter=lifelinePerimeter;whiteSpace=wrap;container=1;dropTarget=0;collapsible=0;recursiveResize=0;outlineConnect=0;portConstraint=eastwest;newEdgeStyle={&quot;edgeStyle&quot;:&quot;sequenceEdgeStyle&quot;,&quot;libavoidRouting&quot;:0,&quot;curved&quot;:0,&quot;rounded&quot;:0};lifelineDashed=0;strokeWidth=2;rounded=1;absoluteArcSize=1;arcSize=6;lifelineColor=light-dark(#9370DB,#cccccc);size=65;lifelineMirror=1;fillColor=light-dark(#ECECFF,#1f2020);strokeColor=light-dark(#9370DB,#cccccc);fontColor=light-dark(#333333,#cccccc);fontFamily=Trebuchet MS,Verdana,Arial,sans-serif;fontSize=16;" vertex="1">
            <mxGeometry height="993" width="150" x="345" y="10" as="geometry" />
          </mxCell>
        </UserObject>
        <UserObject label="AdminActivities" mermaidId="n:API" mermaidBaseStyle="html=1;shape=umlLifeline;perimeter=lifelinePerimeter;whiteSpace=wrap;container=1;dropTarget=0;collapsible=0;recursiveResize=0;outlineConnect=0;portConstraint=eastwest;newEdgeStyle={&quot;edgeStyle&quot;:&quot;sequenceEdgeStyle&quot;,&quot;libavoidRouting&quot;:0,&quot;curved&quot;:0,&quot;rounded&quot;:0};lifelineDashed=0;strokeWidth=2;rounded=1;absoluteArcSize=1;arcSize=6;lifelineColor=light-dark(#9370DB,#cccccc);size=65;lifelineMirror=1;fillColor=light-dark(#ECECFF,#1f2020);strokeColor=light-dark(#9370DB,#cccccc);fontColor=light-dark(#333333,#cccccc);fontFamily=Trebuchet MS,Verdana,Arial,sans-serif;fontSize=16;" mermaidBaseValue="AdminActivities" id="G3KZFTKVL6aiv1-J5Dtr-4">
          <mxCell parent="rcU-O5z5ldxM6Hob1YQD-0" style="html=1;shape=umlLifeline;perimeter=lifelinePerimeter;whiteSpace=wrap;container=1;dropTarget=0;collapsible=0;recursiveResize=0;outlineConnect=0;portConstraint=eastwest;newEdgeStyle={&quot;edgeStyle&quot;:&quot;sequenceEdgeStyle&quot;,&quot;libavoidRouting&quot;:0,&quot;curved&quot;:0,&quot;rounded&quot;:0};lifelineDashed=0;strokeWidth=2;rounded=1;absoluteArcSize=1;arcSize=6;lifelineColor=light-dark(#9370DB,#cccccc);size=65;lifelineMirror=1;fillColor=light-dark(#ECECFF,#1f2020);strokeColor=light-dark(#9370DB,#cccccc);fontColor=light-dark(#333333,#cccccc);fontFamily=Trebuchet MS,Verdana,Arial,sans-serif;fontSize=16;" vertex="1">
            <mxGeometry height="993" width="150" x="723" y="10" as="geometry" />
          </mxCell>
        </UserObject>
        <UserObject label="JwtService" mermaidId="n:Jwt" mermaidBaseStyle="html=1;shape=umlLifeline;perimeter=lifelinePerimeter;whiteSpace=wrap;container=1;dropTarget=0;collapsible=0;recursiveResize=0;outlineConnect=0;portConstraint=eastwest;newEdgeStyle={&quot;edgeStyle&quot;:&quot;sequenceEdgeStyle&quot;,&quot;libavoidRouting&quot;:0,&quot;curved&quot;:0,&quot;rounded&quot;:0};lifelineDashed=0;strokeWidth=2;rounded=1;absoluteArcSize=1;arcSize=6;lifelineColor=light-dark(#9370DB,#cccccc);size=65;lifelineMirror=1;fillColor=light-dark(#ECECFF,#1f2020);strokeColor=light-dark(#9370DB,#cccccc);fontColor=light-dark(#333333,#cccccc);fontFamily=Trebuchet MS,Verdana,Arial,sans-serif;fontSize=16;" mermaidBaseValue="JwtService" id="G3KZFTKVL6aiv1-J5Dtr-5">
          <mxCell parent="rcU-O5z5ldxM6Hob1YQD-0" style="html=1;shape=umlLifeline;perimeter=lifelinePerimeter;whiteSpace=wrap;container=1;dropTarget=0;collapsible=0;recursiveResize=0;outlineConnect=0;portConstraint=eastwest;newEdgeStyle={&quot;edgeStyle&quot;:&quot;sequenceEdgeStyle&quot;,&quot;libavoidRouting&quot;:0,&quot;curved&quot;:0,&quot;rounded&quot;:0};lifelineDashed=0;strokeWidth=2;rounded=1;absoluteArcSize=1;arcSize=6;lifelineColor=light-dark(#9370DB,#cccccc);size=65;lifelineMirror=1;fillColor=light-dark(#ECECFF,#1f2020);strokeColor=light-dark(#9370DB,#cccccc);fontColor=light-dark(#333333,#cccccc);fontFamily=Trebuchet MS,Verdana,Arial,sans-serif;fontSize=16;" vertex="1">
            <mxGeometry height="993" width="150" x="923" y="10" as="geometry" />
          </mxCell>
        </UserObject>
        <UserObject label="Users" mermaidId="n:Users" mermaidBaseStyle="html=1;shape=umlLifeline;perimeter=lifelinePerimeter;whiteSpace=wrap;container=1;dropTarget=0;collapsible=0;recursiveResize=0;outlineConnect=0;portConstraint=eastwest;newEdgeStyle={&quot;edgeStyle&quot;:&quot;sequenceEdgeStyle&quot;,&quot;libavoidRouting&quot;:0,&quot;curved&quot;:0,&quot;rounded&quot;:0};lifelineDashed=0;strokeWidth=2;rounded=1;absoluteArcSize=1;arcSize=6;lifelineColor=light-dark(#9370DB,#cccccc);size=65;lifelineMirror=1;fillColor=light-dark(#ECECFF,#1f2020);strokeColor=light-dark(#9370DB,#cccccc);fontColor=light-dark(#333333,#cccccc);fontFamily=Trebuchet MS,Verdana,Arial,sans-serif;fontSize=16;" mermaidBaseValue="Users" id="G3KZFTKVL6aiv1-J5Dtr-6">
          <mxCell parent="rcU-O5z5ldxM6Hob1YQD-0" style="html=1;shape=umlLifeline;perimeter=lifelinePerimeter;whiteSpace=wrap;container=1;dropTarget=0;collapsible=0;recursiveResize=0;outlineConnect=0;portConstraint=eastwest;newEdgeStyle={&quot;edgeStyle&quot;:&quot;sequenceEdgeStyle&quot;,&quot;libavoidRouting&quot;:0,&quot;curved&quot;:0,&quot;rounded&quot;:0};lifelineDashed=0;strokeWidth=2;rounded=1;absoluteArcSize=1;arcSize=6;lifelineColor=light-dark(#9370DB,#cccccc);size=65;lifelineMirror=1;fillColor=light-dark(#ECECFF,#1f2020);strokeColor=light-dark(#9370DB,#cccccc);fontColor=light-dark(#333333,#cccccc);fontFamily=Trebuchet MS,Verdana,Arial,sans-serif;fontSize=16;" vertex="1">
            <mxGeometry height="993" width="150" x="1123" y="10" as="geometry" />
          </mxCell>
        </UserObject>
        <UserObject label="Oracle Database" mermaidId="n:Oracle" mermaidBaseStyle="html=1;shape=umlLifeline;perimeter=lifelinePerimeter;whiteSpace=wrap;container=1;dropTarget=0;collapsible=0;recursiveResize=0;outlineConnect=0;portConstraint=eastwest;newEdgeStyle={&quot;edgeStyle&quot;:&quot;sequenceEdgeStyle&quot;,&quot;libavoidRouting&quot;:0,&quot;curved&quot;:0,&quot;rounded&quot;:0};lifelineDashed=0;strokeWidth=2;rounded=1;absoluteArcSize=1;arcSize=6;lifelineColor=light-dark(#9370DB,#cccccc);size=65;lifelineMirror=1;fillColor=light-dark(#ECECFF,#1f2020);strokeColor=light-dark(#9370DB,#cccccc);fontColor=light-dark(#333333,#cccccc);fontFamily=Trebuchet MS,Verdana,Arial,sans-serif;fontSize=16;" mermaidBaseValue="Oracle Database" id="G3KZFTKVL6aiv1-J5Dtr-7">
          <mxCell parent="rcU-O5z5ldxM6Hob1YQD-0" style="html=1;shape=umlLifeline;perimeter=lifelinePerimeter;whiteSpace=wrap;container=1;dropTarget=0;collapsible=0;recursiveResize=0;outlineConnect=0;portConstraint=eastwest;newEdgeStyle={&quot;edgeStyle&quot;:&quot;sequenceEdgeStyle&quot;,&quot;libavoidRouting&quot;:0,&quot;curved&quot;:0,&quot;rounded&quot;:0};lifelineDashed=0;strokeWidth=2;rounded=1;absoluteArcSize=1;arcSize=6;lifelineColor=light-dark(#9370DB,#cccccc);size=65;lifelineMirror=1;fillColor=light-dark(#ECECFF,#1f2020);strokeColor=light-dark(#9370DB,#cccccc);fontColor=light-dark(#333333,#cccccc);fontFamily=Trebuchet MS,Verdana,Arial,sans-serif;fontSize=16;" vertex="1">
            <mxGeometry height="993" width="150" x="1466" y="10" as="geometry" />
          </mxCell>
        </UserObject>
        <UserObject label="alt" mermaidId="n:f0" mermaidBaseStyle="html=1;shape=umlFrame;dashed=1;fixDash=1;dashPattern=2 2;strokeWidth=2;pointerEvents=0;dropTarget=0;fillColor=light-dark(#ECECFF,#1f2020);strokeColor=light-dark(#9370DB,#cccccc);fontSize=16;align=center;verticalAlign=middle;fontFamily=Trebuchet MS,Verdana,Arial,sans-serif;fontColor=light-dark(#333333,#cccccc);height=20;width=50;" mermaidBaseValue="alt" id="G3KZFTKVL6aiv1-J5Dtr-8">
          <mxCell parent="rcU-O5z5ldxM6Hob1YQD-0" style="html=1;shape=umlFrame;dashed=1;fixDash=1;dashPattern=2 2;strokeWidth=2;pointerEvents=0;dropTarget=0;fillColor=light-dark(#ECECFF,#1f2020);strokeColor=light-dark(#9370DB,#cccccc);fontSize=16;align=center;verticalAlign=middle;fontFamily=Trebuchet MS,Verdana,Arial,sans-serif;fontColor=light-dark(#333333,#cccccc);height=20;width=50;" vertex="1">
            <mxGeometry height="695" width="1496" x="65" y="223" as="geometry" />
          </mxCell>
        </UserObject>
        <mxCell id="G3KZFTKVL6aiv1-J5Dtr-9" parent="G3KZFTKVL6aiv1-J5Dtr-8" style="text;strokeColor=none;fillColor=none;align=center;verticalAlign=middle;whiteSpace=wrap;fontSize=16;fontFamily=Trebuchet MS,Verdana,Arial,sans-serif;fontColor=light-dark(#333333,#cccccc);" value="[Token absent ou invalide]" vertex="1">
          <mxGeometry height="16" width="1442" x="54" y="2" as="geometry" />
        </mxCell>
        <mxCell id="G3KZFTKVL6aiv1-J5Dtr-10" parent="G3KZFTKVL6aiv1-J5Dtr-8" style="shape=line;dashed=1;fixDash=1;dashPattern=2 2;strokeColor=light-dark(#9370DB,#cccccc);" vertex="1">
          <mxGeometry height="1" width="1496" y="96" as="geometry" />
        </mxCell>
        <mxCell id="G3KZFTKVL6aiv1-J5Dtr-11" parent="G3KZFTKVL6aiv1-J5Dtr-8" style="text;strokeColor=none;fillColor=none;align=center;verticalAlign=middle;whiteSpace=wrap;fontSize=16;fontFamily=Trebuchet MS,Verdana,Arial,sans-serif;fontColor=light-dark(#333333,#cccccc);" value="[Rôle différent de Admin (id_role != 1)]" vertex="1">
          <mxGeometry height="16" width="1496" y="98" as="geometry" />
        </mxCell>
        <mxCell id="G3KZFTKVL6aiv1-J5Dtr-12" parent="G3KZFTKVL6aiv1-J5Dtr-8" style="shape=line;dashed=1;fixDash=1;dashPattern=2 2;strokeColor=light-dark(#9370DB,#cccccc);" vertex="1">
          <mxGeometry height="1" width="1496" y="187" as="geometry" />
        </mxCell>
        <mxCell id="G3KZFTKVL6aiv1-J5Dtr-13" parent="G3KZFTKVL6aiv1-J5Dtr-8" style="text;strokeColor=none;fillColor=none;align=center;verticalAlign=middle;whiteSpace=wrap;fontSize=16;fontFamily=Trebuchet MS,Verdana,Arial,sans-serif;fontColor=light-dark(#333333,#cccccc);" value="[Rôle Admin confirmé]" vertex="1">
          <mxGeometry height="16" width="1496" y="189" as="geometry" />
        </mxCell>
        <UserObject label="alt" mermaidId="n:f1" mermaidBaseStyle="html=1;shape=umlFrame;dashed=1;fixDash=1;dashPattern=2 2;strokeWidth=2;pointerEvents=0;dropTarget=0;fillColor=light-dark(#ECECFF,#1f2020);strokeColor=light-dark(#9370DB,#cccccc);fontSize=16;align=center;verticalAlign=middle;fontFamily=Trebuchet MS,Verdana,Arial,sans-serif;fontColor=light-dark(#333333,#cccccc);height=20;width=50;" mermaidBaseValue="alt" id="G3KZFTKVL6aiv1-J5Dtr-14">
          <mxCell parent="rcU-O5z5ldxM6Hob1YQD-0" style="html=1;shape=umlFrame;dashed=1;fixDash=1;dashPattern=2 2;strokeWidth=2;pointerEvents=0;dropTarget=0;fillColor=light-dark(#ECECFF,#1f2020);strokeColor=light-dark(#9370DB,#cccccc);fontSize=16;align=center;verticalAlign=middle;fontFamily=Trebuchet MS,Verdana,Arial,sans-serif;fontColor=light-dark(#333333,#cccccc);height=20;width=50;" vertex="1">
            <mxGeometry height="366" width="1476" x="75" y="542" as="geometry" />
          </mxCell>
        </UserObject>
        <mxCell id="G3KZFTKVL6aiv1-J5Dtr-15" parent="G3KZFTKVL6aiv1-J5Dtr-14" style="text;strokeColor=none;fillColor=none;align=center;verticalAlign=middle;whiteSpace=wrap;fontSize=16;fontFamily=Trebuchet MS,Verdana,Arial,sans-serif;fontColor=light-dark(#333333,#cccccc);" value="[Utilisateur introuvable]" vertex="1">
          <mxGeometry height="16" width="1422" x="54" y="2" as="geometry" />
        </mxCell>
        <mxCell id="G3KZFTKVL6aiv1-J5Dtr-16" parent="G3KZFTKVL6aiv1-J5Dtr-14" style="shape=line;dashed=1;fixDash=1;dashPattern=2 2;strokeColor=light-dark(#9370DB,#cccccc);" vertex="1">
          <mxGeometry height="1" width="1476" y="96" as="geometry" />
        </mxCell>
        <mxCell id="G3KZFTKVL6aiv1-J5Dtr-17" parent="G3KZFTKVL6aiv1-J5Dtr-14" style="text;strokeColor=none;fillColor=none;align=center;verticalAlign=middle;whiteSpace=wrap;fontSize=16;fontFamily=Trebuchet MS,Verdana,Arial,sans-serif;fontColor=light-dark(#333333,#cccccc);" value="[Utilisateur existant]" vertex="1">
          <mxGeometry height="16" width="1476" y="98" as="geometry" />
        </mxCell>
        <UserObject label="Demande la suppression d&#39;un utilisateur" mermaidId="e:Admin-&gt;React#0" mermaidBaseStyle="endArrow=block;endSize=9;verticalAlign=bottom;spacingBottom=2;edgeStyle=sequenceEdgeStyle;libavoidRouting=0;curved=0;rounded=0;fontSize=16;labelBackgroundColor=none;strokeWidth=1.5;strokeColor=light-dark(#333333,#cccccc);fontColor=light-dark(#333333,#cccccc);fontFamily=Trebuchet MS,Verdana,Arial,sans-serif;" mermaidBaseValue="Demande la suppression d&#39;un utilisateur" id="G3KZFTKVL6aiv1-J5Dtr-18">
          <mxCell edge="1" parent="rcU-O5z5ldxM6Hob1YQD-0" source="G3KZFTKVL6aiv1-J5Dtr-2" style="endArrow=block;endSize=9;verticalAlign=bottom;spacingBottom=2;edgeStyle=sequenceEdgeStyle;libavoidRouting=0;curved=0;rounded=0;fontSize=16;labelBackgroundColor=none;strokeWidth=1.5;strokeColor=light-dark(#333333,#cccccc);fontColor=light-dark(#333333,#cccccc);fontFamily=Trebuchet MS,Verdana,Arial,sans-serif;" target="G3KZFTKVL6aiv1-J5Dtr-3">
            <mxGeometry relative="1" as="geometry">
              <Array as="points">
                <mxPoint x="253" y="121" />
              </Array>
              <mxPoint x="85" y="121" as="sourcePoint" />
              <mxPoint x="420" y="121" as="targetPoint" />
            </mxGeometry>
          </mxCell>
        </UserObject>
        <UserObject label="DELETE /api/admin/users/{id} (Bearer token)" mermaidId="e:React-&gt;API#0" mermaidBaseStyle="endArrow=block;endSize=9;verticalAlign=bottom;spacingBottom=2;edgeStyle=sequenceEdgeStyle;libavoidRouting=0;curved=0;rounded=0;fontSize=16;labelBackgroundColor=none;strokeWidth=1.5;strokeColor=light-dark(#333333,#cccccc);fontColor=light-dark(#333333,#cccccc);fontFamily=Trebuchet MS,Verdana,Arial,sans-serif;" mermaidBaseValue="DELETE /api/admin/users/{id} (Bearer token)" id="G3KZFTKVL6aiv1-J5Dtr-19">
          <mxCell edge="1" parent="rcU-O5z5ldxM6Hob1YQD-0" source="G3KZFTKVL6aiv1-J5Dtr-3" style="endArrow=block;endSize=9;verticalAlign=bottom;spacingBottom=2;edgeStyle=sequenceEdgeStyle;libavoidRouting=0;curved=0;rounded=0;fontSize=16;labelBackgroundColor=none;strokeWidth=1.5;strokeColor=light-dark(#333333,#cccccc);fontColor=light-dark(#333333,#cccccc);fontFamily=Trebuchet MS,Verdana,Arial,sans-serif;" target="G3KZFTKVL6aiv1-J5Dtr-4">
            <mxGeometry relative="1" as="geometry">
              <Array as="points">
                <mxPoint x="609" y="167" />
              </Array>
              <mxPoint x="420" y="167" as="sourcePoint" />
              <mxPoint x="798" y="167" as="targetPoint" />
            </mxGeometry>
          </mxCell>
        </UserObject>
        <UserObject label="getClaims(token)" mermaidId="e:API-&gt;Jwt#0" mermaidBaseStyle="endArrow=block;endSize=9;verticalAlign=bottom;spacingBottom=2;edgeStyle=sequenceEdgeStyle;libavoidRouting=0;curved=0;rounded=0;fontSize=16;labelBackgroundColor=none;strokeWidth=1.5;strokeColor=light-dark(#333333,#cccccc);fontColor=light-dark(#333333,#cccccc);fontFamily=Trebuchet MS,Verdana,Arial,sans-serif;" mermaidBaseValue="getClaims(token)" id="G3KZFTKVL6aiv1-J5Dtr-20">
          <mxCell edge="1" parent="rcU-O5z5ldxM6Hob1YQD-0" source="G3KZFTKVL6aiv1-J5Dtr-4" style="endArrow=block;endSize=9;verticalAlign=bottom;spacingBottom=2;edgeStyle=sequenceEdgeStyle;libavoidRouting=0;curved=0;rounded=0;fontSize=16;labelBackgroundColor=none;strokeWidth=1.5;strokeColor=light-dark(#333333,#cccccc);fontColor=light-dark(#333333,#cccccc);fontFamily=Trebuchet MS,Verdana,Arial,sans-serif;" target="G3KZFTKVL6aiv1-J5Dtr-5">
            <mxGeometry relative="1" as="geometry">
              <Array as="points">
                <mxPoint x="898" y="213" />
              </Array>
              <mxPoint x="798" y="213" as="sourcePoint" />
              <mxPoint x="998" y="213" as="targetPoint" />
            </mxGeometry>
          </mxCell>
        </UserObject>
        <UserObject label="401 Unauthorized" mermaidId="e:API-&gt;React#0" mermaidBaseStyle="dashed=1;fixDash=1;dashPattern=3 3;endArrow=block;endSize=9;verticalAlign=bottom;spacingBottom=2;edgeStyle=sequenceEdgeStyle;libavoidRouting=0;curved=0;rounded=0;fontSize=16;labelBackgroundColor=none;strokeWidth=1.5;strokeColor=light-dark(#333333,#cccccc);fontColor=light-dark(#333333,#cccccc);fontFamily=Trebuchet MS,Verdana,Arial,sans-serif;" mermaidBaseValue="401 Unauthorized" id="G3KZFTKVL6aiv1-J5Dtr-21">
          <mxCell edge="1" parent="rcU-O5z5ldxM6Hob1YQD-0" source="G3KZFTKVL6aiv1-J5Dtr-4" style="dashed=1;fixDash=1;dashPattern=3 3;endArrow=open;endSize=9;verticalAlign=bottom;spacingBottom=2;edgeStyle=sequenceEdgeStyle;libavoidRouting=0;curved=0;rounded=0;fontSize=16;labelBackgroundColor=none;strokeWidth=1.5;strokeColor=light-dark(#333333,#cccccc);fontColor=light-dark(#333333,#cccccc);fontFamily=Trebuchet MS,Verdana,Arial,sans-serif;endFill=0;" target="G3KZFTKVL6aiv1-J5Dtr-3">
            <mxGeometry relative="1" as="geometry">
              <Array as="points">
                <mxPoint x="609" y="304" />
              </Array>
              <mxPoint x="798" y="304" as="sourcePoint" />
              <mxPoint x="420" y="304" as="targetPoint" />
            </mxGeometry>
          </mxCell>
        </UserObject>
        <UserObject label="403 Forbidden" mermaidId="e:API-&gt;React#1" mermaidBaseStyle="dashed=1;fixDash=1;dashPattern=3 3;endArrow=block;endSize=9;verticalAlign=bottom;spacingBottom=2;edgeStyle=sequenceEdgeStyle;libavoidRouting=0;curved=0;rounded=0;fontSize=16;labelBackgroundColor=none;strokeWidth=1.5;strokeColor=light-dark(#333333,#cccccc);fontColor=light-dark(#333333,#cccccc);fontFamily=Trebuchet MS,Verdana,Arial,sans-serif;" mermaidBaseValue="403 Forbidden" id="G3KZFTKVL6aiv1-J5Dtr-22">
          <mxCell edge="1" parent="rcU-O5z5ldxM6Hob1YQD-0" source="G3KZFTKVL6aiv1-J5Dtr-4" style="dashed=1;fixDash=1;dashPattern=3 3;endArrow=open;endSize=9;verticalAlign=bottom;spacingBottom=2;edgeStyle=sequenceEdgeStyle;libavoidRouting=0;curved=0;rounded=0;fontSize=16;labelBackgroundColor=none;strokeWidth=1.5;strokeColor=light-dark(#333333,#cccccc);fontColor=light-dark(#333333,#cccccc);fontFamily=Trebuchet MS,Verdana,Arial,sans-serif;endFill=0;" target="G3KZFTKVL6aiv1-J5Dtr-3">
            <mxGeometry relative="1" as="geometry">
              <Array as="points">
                <mxPoint x="609" y="395" />
              </Array>
              <mxPoint x="798" y="395" as="sourcePoint" />
              <mxPoint x="420" y="395" as="targetPoint" />
            </mxGeometry>
          </mxCell>
        </UserObject>
        <UserObject label="getUserById(id)" mermaidId="e:API-&gt;Users#0" mermaidBaseStyle="endArrow=block;endSize=9;verticalAlign=bottom;spacingBottom=2;edgeStyle=sequenceEdgeStyle;libavoidRouting=0;curved=0;rounded=0;fontSize=16;labelBackgroundColor=none;strokeWidth=1.5;strokeColor=light-dark(#333333,#cccccc);fontColor=light-dark(#333333,#cccccc);fontFamily=Trebuchet MS,Verdana,Arial,sans-serif;" mermaidBaseValue="getUserById(id)" id="G3KZFTKVL6aiv1-J5Dtr-23">
          <mxCell edge="1" parent="rcU-O5z5ldxM6Hob1YQD-0" source="G3KZFTKVL6aiv1-J5Dtr-4" style="endArrow=block;endSize=9;verticalAlign=bottom;spacingBottom=2;edgeStyle=sequenceEdgeStyle;libavoidRouting=0;curved=0;rounded=0;fontSize=16;labelBackgroundColor=none;strokeWidth=1.5;strokeColor=light-dark(#333333,#cccccc);fontColor=light-dark(#333333,#cccccc);fontFamily=Trebuchet MS,Verdana,Arial,sans-serif;" target="G3KZFTKVL6aiv1-J5Dtr-6">
            <mxGeometry relative="1" as="geometry">
              <Array as="points">
                <mxPoint x="998" y="486" />
              </Array>
              <mxPoint x="798" y="486" as="sourcePoint" />
              <mxPoint x="1198" y="486" as="targetPoint" />
            </mxGeometry>
          </mxCell>
        </UserObject>
        <UserObject label="SELECT FROM users WHERE id_user = ?" mermaidId="e:Users-&gt;Oracle#0" mermaidBaseStyle="endArrow=block;endSize=9;verticalAlign=bottom;spacingBottom=2;edgeStyle=sequenceEdgeStyle;libavoidRouting=0;curved=0;rounded=0;fontSize=16;labelBackgroundColor=none;strokeWidth=1.5;strokeColor=light-dark(#333333,#cccccc);fontColor=light-dark(#333333,#cccccc);fontFamily=Trebuchet MS,Verdana,Arial,sans-serif;" mermaidBaseValue="SELECT FROM users WHERE id_user = ?" id="G3KZFTKVL6aiv1-J5Dtr-24">
          <mxCell edge="1" parent="rcU-O5z5ldxM6Hob1YQD-0" source="G3KZFTKVL6aiv1-J5Dtr-6" style="endArrow=block;endSize=9;verticalAlign=bottom;spacingBottom=2;edgeStyle=sequenceEdgeStyle;libavoidRouting=0;curved=0;rounded=0;fontSize=16;labelBackgroundColor=none;strokeWidth=1.5;strokeColor=light-dark(#333333,#cccccc);fontColor=light-dark(#333333,#cccccc);fontFamily=Trebuchet MS,Verdana,Arial,sans-serif;" target="G3KZFTKVL6aiv1-J5Dtr-7">
            <mxGeometry relative="1" as="geometry">
              <Array as="points">
                <mxPoint x="1370" y="532" />
              </Array>
              <mxPoint x="1198" y="532" as="sourcePoint" />
              <mxPoint x="1541" y="532" as="targetPoint" />
            </mxGeometry>
          </mxCell>
        </UserObject>
        <UserObject label="404 Not Found" mermaidId="e:API-&gt;React#2" mermaidBaseStyle="dashed=1;fixDash=1;dashPattern=3 3;endArrow=block;endSize=9;verticalAlign=bottom;spacingBottom=2;edgeStyle=sequenceEdgeStyle;libavoidRouting=0;curved=0;rounded=0;fontSize=16;labelBackgroundColor=none;strokeWidth=1.5;strokeColor=light-dark(#333333,#cccccc);fontColor=light-dark(#333333,#cccccc);fontFamily=Trebuchet MS,Verdana,Arial,sans-serif;" mermaidBaseValue="404 Not Found" id="G3KZFTKVL6aiv1-J5Dtr-25">
          <mxCell edge="1" parent="rcU-O5z5ldxM6Hob1YQD-0" source="G3KZFTKVL6aiv1-J5Dtr-4" style="dashed=1;fixDash=1;dashPattern=3 3;endArrow=open;endSize=9;verticalAlign=bottom;spacingBottom=2;edgeStyle=sequenceEdgeStyle;libavoidRouting=0;curved=0;rounded=0;fontSize=16;labelBackgroundColor=none;strokeWidth=1.5;strokeColor=light-dark(#333333,#cccccc);fontColor=light-dark(#333333,#cccccc);fontFamily=Trebuchet MS,Verdana,Arial,sans-serif;endFill=0;" target="G3KZFTKVL6aiv1-J5Dtr-3">
            <mxGeometry relative="1" as="geometry">
              <Array as="points">
                <mxPoint x="609" y="623" />
              </Array>
              <mxPoint x="798" y="623" as="sourcePoint" />
              <mxPoint x="420" y="623" as="targetPoint" />
            </mxGeometry>
          </mxCell>
        </UserObject>
        <UserObject label="delete()" mermaidId="e:API-&gt;Users#1" mermaidBaseStyle="endArrow=block;endSize=9;verticalAlign=bottom;spacingBottom=2;edgeStyle=sequenceEdgeStyle;libavoidRouting=0;curved=0;rounded=0;fontSize=16;labelBackgroundColor=none;strokeWidth=1.5;strokeColor=light-dark(#333333,#cccccc);fontColor=light-dark(#333333,#cccccc);fontFamily=Trebuchet MS,Verdana,Arial,sans-serif;" mermaidBaseValue="delete()" id="G3KZFTKVL6aiv1-J5Dtr-26">
          <mxCell edge="1" parent="rcU-O5z5ldxM6Hob1YQD-0" source="G3KZFTKVL6aiv1-J5Dtr-4" style="endArrow=block;endSize=9;verticalAlign=bottom;spacingBottom=2;edgeStyle=sequenceEdgeStyle;libavoidRouting=0;curved=0;rounded=0;fontSize=16;labelBackgroundColor=none;strokeWidth=1.5;strokeColor=light-dark(#333333,#cccccc);fontColor=light-dark(#333333,#cccccc);fontFamily=Trebuchet MS,Verdana,Arial,sans-serif;" target="G3KZFTKVL6aiv1-J5Dtr-6">
            <mxGeometry relative="1" as="geometry">
              <Array as="points">
                <mxPoint x="998" y="714" />
              </Array>
              <mxPoint x="798" y="714" as="sourcePoint" />
              <mxPoint x="1198" y="714" as="targetPoint" />
            </mxGeometry>
          </mxCell>
        </UserObject>
        <UserObject label="DELETE accounts puis users (transaction)" mermaidId="e:Users-&gt;Oracle#1" mermaidBaseStyle="endArrow=block;endSize=9;verticalAlign=bottom;spacingBottom=2;edgeStyle=sequenceEdgeStyle;libavoidRouting=0;curved=0;rounded=0;fontSize=16;labelBackgroundColor=none;strokeWidth=1.5;strokeColor=light-dark(#333333,#cccccc);fontColor=light-dark(#333333,#cccccc);fontFamily=Trebuchet MS,Verdana,Arial,sans-serif;" mermaidBaseValue="DELETE accounts puis users (transaction)" id="G3KZFTKVL6aiv1-J5Dtr-27">
          <mxCell edge="1" parent="rcU-O5z5ldxM6Hob1YQD-0" source="G3KZFTKVL6aiv1-J5Dtr-6" style="endArrow=block;endSize=9;verticalAlign=bottom;spacingBottom=2;edgeStyle=sequenceEdgeStyle;libavoidRouting=0;curved=0;rounded=0;fontSize=16;labelBackgroundColor=none;strokeWidth=1.5;strokeColor=light-dark(#333333,#cccccc);fontColor=light-dark(#333333,#cccccc);fontFamily=Trebuchet MS,Verdana,Arial,sans-serif;" target="G3KZFTKVL6aiv1-J5Dtr-7">
            <mxGeometry relative="1" as="geometry">
              <Array as="points">
                <mxPoint x="1370" y="760" />
              </Array>
              <mxPoint x="1198" y="760" as="sourcePoint" />
              <mxPoint x="1541" y="760" as="targetPoint" />
            </mxGeometry>
          </mxCell>
        </UserObject>
        <UserObject label="COMMIT" mermaidId="e:Oracle-&gt;Users#0" mermaidBaseStyle="dashed=1;fixDash=1;dashPattern=3 3;endArrow=block;endSize=9;verticalAlign=bottom;spacingBottom=2;edgeStyle=sequenceEdgeStyle;libavoidRouting=0;curved=0;rounded=0;fontSize=16;labelBackgroundColor=none;strokeWidth=1.5;strokeColor=light-dark(#333333,#cccccc);fontColor=light-dark(#333333,#cccccc);fontFamily=Trebuchet MS,Verdana,Arial,sans-serif;" mermaidBaseValue="COMMIT" id="G3KZFTKVL6aiv1-J5Dtr-28">
          <mxCell edge="1" parent="rcU-O5z5ldxM6Hob1YQD-0" source="G3KZFTKVL6aiv1-J5Dtr-7" style="dashed=1;fixDash=1;dashPattern=3 3;endArrow=open;endSize=9;verticalAlign=bottom;spacingBottom=2;edgeStyle=sequenceEdgeStyle;libavoidRouting=0;curved=0;rounded=0;fontSize=16;labelBackgroundColor=none;strokeWidth=1.5;strokeColor=light-dark(#333333,#cccccc);fontColor=light-dark(#333333,#cccccc);fontFamily=Trebuchet MS,Verdana,Arial,sans-serif;endFill=0;" target="G3KZFTKVL6aiv1-J5Dtr-6">
            <mxGeometry relative="1" as="geometry">
              <Array as="points">
                <mxPoint x="1370" y="806" />
              </Array>
              <mxPoint x="1541" y="806" as="sourcePoint" />
              <mxPoint x="1198" y="806" as="targetPoint" />
            </mxGeometry>
          </mxCell>
        </UserObject>
        <UserObject label="200 OK" mermaidId="e:API-&gt;React#3" mermaidBaseStyle="dashed=1;fixDash=1;dashPattern=3 3;endArrow=block;endSize=9;verticalAlign=bottom;spacingBottom=2;edgeStyle=sequenceEdgeStyle;libavoidRouting=0;curved=0;rounded=0;fontSize=16;labelBackgroundColor=none;strokeWidth=1.5;strokeColor=light-dark(#333333,#cccccc);fontColor=light-dark(#333333,#cccccc);fontFamily=Trebuchet MS,Verdana,Arial,sans-serif;" mermaidBaseValue="200 OK" id="G3KZFTKVL6aiv1-J5Dtr-29">
          <mxCell edge="1" parent="rcU-O5z5ldxM6Hob1YQD-0" source="G3KZFTKVL6aiv1-J5Dtr-4" style="dashed=1;fixDash=1;dashPattern=3 3;endArrow=open;endSize=9;verticalAlign=bottom;spacingBottom=2;edgeStyle=sequenceEdgeStyle;libavoidRouting=0;curved=0;rounded=0;fontSize=16;labelBackgroundColor=none;strokeWidth=1.5;strokeColor=light-dark(#333333,#cccccc);fontColor=light-dark(#333333,#cccccc);fontFamily=Trebuchet MS,Verdana,Arial,sans-serif;endFill=0;" target="G3KZFTKVL6aiv1-J5Dtr-3">
            <mxGeometry relative="1" as="geometry">
              <Array as="points">
                <mxPoint x="609" y="852" />
              </Array>
              <mxPoint x="798" y="852" as="sourcePoint" />
              <mxPoint x="420" y="852" as="targetPoint" />
            </mxGeometry>
          </mxCell>
        </UserObject>
        <UserObject label="Liste des utilisateurs mise à jour" mermaidId="e:React-&gt;Admin#0" mermaidBaseStyle="dashed=1;fixDash=1;dashPattern=3 3;endArrow=block;endSize=9;verticalAlign=bottom;spacingBottom=2;edgeStyle=sequenceEdgeStyle;libavoidRouting=0;curved=0;rounded=0;fontSize=16;labelBackgroundColor=none;strokeWidth=1.5;strokeColor=light-dark(#333333,#cccccc);fontColor=light-dark(#333333,#cccccc);fontFamily=Trebuchet MS,Verdana,Arial,sans-serif;" mermaidBaseValue="Liste des utilisateurs mise à jour" id="G3KZFTKVL6aiv1-J5Dtr-30">
          <mxCell edge="1" parent="rcU-O5z5ldxM6Hob1YQD-0" source="G3KZFTKVL6aiv1-J5Dtr-3" style="dashed=1;fixDash=1;dashPattern=3 3;endArrow=open;endSize=9;verticalAlign=bottom;spacingBottom=2;edgeStyle=sequenceEdgeStyle;libavoidRouting=0;curved=0;rounded=0;fontSize=16;labelBackgroundColor=none;strokeWidth=1.5;strokeColor=light-dark(#333333,#cccccc);fontColor=light-dark(#333333,#cccccc);fontFamily=Trebuchet MS,Verdana,Arial,sans-serif;endFill=0;" target="G3KZFTKVL6aiv1-J5Dtr-2">
            <mxGeometry relative="1" as="geometry">
              <Array as="points">
                <mxPoint x="253" y="898" />
              </Array>
              <mxPoint x="420" y="898" as="sourcePoint" />
              <mxPoint x="85" y="898" as="targetPoint" />
            </mxGeometry>
          </mxCell>
        </UserObject>
      </root>
    </mxGraphModel>
  </diagram>
</mxfile>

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
