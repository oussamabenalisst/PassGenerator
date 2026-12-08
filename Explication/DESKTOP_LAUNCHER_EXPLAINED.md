# Explication du module Desktop Launcher

Ce document explique le fonctionnement du module `desktop-launcher`, qui est la fenêtre de bureau (JavaFX) qui affiche l'interface React servie par le backend Java.

## 1. Rôle du module

Le `desktop-launcher` est une application de bureau autonome construite avec **JavaFX**. Sa seule responsabilité est d'ouvrir une fenêtre et d'afficher l'interface web (React + Vite) servie par le backend Javalin sur `http://localhost:7000/`.

## 2. Architecture

```
┌─────────────────────────────────────┐
│         Fenêtre JavaFX              │
│  ┌───────────────────────────────┐  │
│  │  Barre de titre (noire)        │  │
│  │  [PassGenerator]     [─] [□]   │  │
│  │                            [✕] │  │
│  ├───────────────────────────────┤  │
│  │                               │  │
│  │      WebView (JavaFX)         │  │
│  │  Affiche http://localhost:7000/ │  │
│  │                               │  │
│  └───────────────────────────────┘  │
└─────────────────────────────────────┘
```

## 3. Flux d'exécution

1. L'utilisateur lance `y.DesktopLauncher`
2. La méthode `init()` configure les propriétés système JavaFX (performance)
3. La méthode `start()` :
   - Crée une fenêtre `Stage` sans décoration système (`StageStyle.UNDECORATED`)
   - Instancie un composant `WebView`
   - Charge l'URL `http://localhost:7000/?v=<timestamp>`
   - Crée une barre de titre personnalisée noire avec boutons de contrôle
   - Affiche la fenêtre
4. Le backend Javalin doit déjà être démarré sur le port 7000

## 4. Détails techniques

### Barre de titre personnalisée

Comme `StageStyle.UNDECORATED` supprime la barre de titre native de Windows, une barre personnalisée est créée avec `HBox` :
- Titre "PassGenerator" à gauche
- Espaceur flexible (`Region`) pour pousser les boutons à droite
- Bouton de réduction (`─`)
- Bouton de maximisation/restauration (`□` / `❐`)
- Bouton de fermeture (`✕`)

### Gestion des boutons de contrôle

Chaque bouton possède un style personnalisé avec effet de survol (`hover`) :
- **Réduction** (`─`) : fond noir, texte gris `#888888`, survol fond `#333333` texte blanc
- **Maximisation** (`□`) : fond noir, texte gris `#888888`, survol fond `#333333` texte blanc
- **Fermeture** (`✕`) : fond noir, texte gris `#888888`, survol fond rouge `#8b0000` texte blanc

### Déplacement de la fenêtre

Puisque la barre de titre native est supprimée, le déplacement de la fenêtre est géré manuellement :
- `setOnMousePressed` : enregistre la position initiale de la souris
- `setOnMouseDragged` : déplace la fenêtre selon les coordonnées de la souris

### Gestion de la maximisation

Un écouteur sur `primaryStage.maximizedProperty()` ajuste la taille du WebView :
- **Fenêtre maximisée** : suppression du margé supérieur (35px) pour utiliser tout l'espace
- **Fenêtre restaurée** : réapplication du margé supérieur (35px) pour laisser place à la barre de titre

### Propriétés système (performance)

Dans la méthode `init()` :
- `prism.order = "sw"` : rend logiciel (plus stable que GPU sur certains Windows)
- `prism.forceGPU = "false"` : désactive l'accélération GPU forcée
- `prism.text = "msdf"` : rendu de texte optimisé
- `glass.platform = "Win32"` : plateforme Windows native
- `webview.process-per-tab = "true"` : processus séparé pour WebView

### WebView

- `setContextMenuEnabled(false)` : désactive le menu contextuel pour la performance
- `setJavaScriptEnabled(true)` : active JavaScript (nécessaire pour React)
- `setUserAgent` : simule un navigateur Chrome moderne pour une meilleure compatibilité
- `load(BACKEND_URL)` : charge l'interface servie par le backend

### Mise en page (Layout)

- `VBox` : conteneur principal avec la barre de titre en haut et le WebView en dessous
- `StackPane` : contient le WebView centré
- `VBox.setVgrow(root, Priority.ALWAYS)` : permet au WebView de s'étendre verticalement
- `HBox.setHgrow(root, Priority.ALWAYS)` : permet au WebView de s'étendre horizontalement
- `scene.setFill(Color.TRANSPARENT)` : fond de scène transparent

## 5. Prérequis

- **JavaFX SDK 17.0.21** doit être installé séparément (OpenJDK 17 ne l'inclut pas)
- **Backend Javalin** doit être démarré sur `http://localhost:7000/` avant le lanceur
- **Frontend** doit être construit (`npm run build`) pour que les fichiers statiques soient disponibles dans `frontend/dist/`

## 6. Commandes de lancement

```powershell
# 1. Démarrer le backend (terminal 1)
cd backend/demo
mvn clean package
java -cp target/user-records-backend-1.0-SNAPSHOT.jar y.App

# 2. Démarrer le lanceur de bureau (terminal 2)
cd desktop-launcher
mvn clean package
java -Xmx1024m --module-path "C:\javafx-sdk-17.0.21\lib" --add-modules javafx.controls,javafx.web -cp target/desktop-launcher-1.0-SNAPSHOT.jar y.DesktopLauncher
```

## 7. Limitations

- JavaFX WebView est basé sur WebKit, pas sur Chromium. Certaines fonctionnalités web modernes peuvent ne pas fonctionner parfaitement.
- Le rendu dans WebView Windows peut être plus lent que dans un navigateur natif (Chrome, Edge, Firefox).
- Pour une meilleure performance, JavaFX WebView nécessite une bonne quantité de mémoire RAM (recommandé : `-Xmx1024m` ou plus).

## 8. Améliorations possibles

- Remplacer JavaFX WebView par **JxBrowser** (moteur Chromium réel, payant avec essai gratuit)
- Remplacer par **JCEF** (Chromium Embedded Framework, gratuit mais configuration complexe)
- Ajouter des icônes personnalisées pour les boutons de la barre de titre
- Ajouter une icône de fenêtre (icône dans la barre des tâches Windows)
