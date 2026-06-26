# Travaux — Carte & Navigation (Velox Livreur)

Date : 2026-06-25

Objectif : aligner la carte de l'app livreur sur celle de l'app **client** (`Velox_client`)
et ajouter un bouton de navigation livreur → client.

---

## Contexte

- **Avant** : l'app livreur utilisait **osmdroid** (tuiles MAPNIK) dans `DeliveryScreen.kt`.
- **App client** (`Velox_client`) : utilise **MapLibre + tuiles raster CartoDB**
  (`dark_all` en thème sombre / `light_all` en clair), sans clé API.
  Fichier de référence : `feature/taxi/map/VeloxMap.kt`.

Décision : **migrer la carte du livreur vers MapLibre/CartoDB** pour un design identique.

---

## Tâche 1 — Même carte que l'app client (MapLibre + CartoDB)

### Nouveau fichier
- `app/src/main/java/com/example/velox_livreur/ui/map/VeloxMap.kt`
  - Porté depuis l'app client.
  - Tuiles **CartoDB** `dark_all` / `light_all` selon le thème (`MaterialTheme...luminance`).
  - Tracé d'itinéraire bleu `#2D7FF9` (LineLayer).
  - Marqueurs cercles : **départ vert `#22C55E`** (livreur) / **arrivée bleu `#2D7FF9`** (destination).
  - Montage différé (placeholder + `withFrameNanos`) pour éviter le freeze d'init OpenGL.
  - Gestion du cycle de vie de la `MapView` (`onStart/onResume/onPause/onStop/onDestroy`).
  - Modèle `LatLng` local (latitude/longitude).

### Modifs
- `DeliveryScreen.kt`
  - Ancienne `DeliveryMap` osmdroid (Polyline + Marker + BoundingBox) **remplacée** par `VeloxMap`.
  - Suppression des fonctions `createDriverMarker` / `createClientMarker` (bitmaps osmdroid).
  - Destination adaptée à la phase : **restaurant** en `GOING_TO_RESTAURANT`, **client** ensuite.
  - Conversion `routePoints` (`List<Pair<Double,Double>>`) → `List<LatLng>`.

### Nettoyage osmdroid (dépendance entièrement retirée)
- `gradle/libs.versions.toml` : `osmdroid` → `maplibre = "11.8.0"`
  (lib `org.maplibre.gl:android-sdk`).
- `app/build.gradle.kts` : `implementation(libs.osmdroid.android)` → `implementation(libs.maplibre)`.
- `app/proguard-rules.pro` : ajout des règles MapLibre
  (`-keep class org.maplibre.** { *; }` / `-dontwarn org.maplibre.**`).
- `VeloxApp.kt` : suppression du bloc `Configuration.getInstance()` osmdroid (+ imports inutiles).
- `MainActivity.kt` : suppression de `Configuration.getInstance().userAgentValue` + import osmdroid.

---

## Tâche 2 — Bouton navigation (livreur → client)

- **`ExtendedFloatingActionButton`** superposé en bas à droite de la carte.
- **Visible uniquement en phase `DELIVERING`** (livreur → client). Invisible quand le livreur
  va chercher la commande au restaurant.
- Au clic → **mode navigation suivi** dans `VeloxMap` (param `navigating`) :
  - caméra qui **suit la position du livreur**,
  - zoom rapproché (17), inclinaison 50°,
  - orientation selon le **cap GPS** (`Location.bearing`),
  - hauteur de carte agrandie : 360 dp (vs 220 dp).
- Le bouton bascule en **« Arrêter »** (rouge) quand la navigation est active.
- État `isNavigating` (`rememberSaveable`), **réinitialisé** dès qu'on quitte la phase de livraison.

### Important — choix de navigation
- La navigation est **intégrée à l'app** (MapLibre + CartoDB), pas d'app externe.
- **Pas de guidage vocal turn-by-turn** : MapLibre seul ne le fournit pas. Pour l'ajouter,
  il faudrait une lib de navigation supplémentaire (MapLibre Navigation / Mapbox Navigation).
- Alternative possible si besoin : ouvrir Google Maps/Waze via `Intent google.navigation:` (non retenu).

---

## Validation

- `./gradlew :app:compileDebugKotlin` → **BUILD SUCCESSFUL** (exit 0).

---

## Note hors-carte — APK « source inconnue »

Le client n'a pas pu installer l'APK à cause du blocage **« source inconnue »** :
- Ce n'est **pas un bug de l'app**, c'est une protection Android (APK hors Play Store).
- Correctif côté client : autoriser l'installation pour l'app qui ouvre l'APK
  (Paramètres → Applications → Accès spécial → Installer des applis inconnues → WhatsApp/Chrome/Fichiers → Autoriser).
- Pour éviter durablement : publier en **test interne Google Play** (aucun blocage côté client)
  ou **Firebase App Distribution** (testeurs).

---

## Fichiers touchés
- `app/src/main/java/com/example/velox_livreur/ui/map/VeloxMap.kt` *(nouveau)*
- `app/src/main/java/com/example/velox_livreur/ui/active/DeliveryScreen.kt`
- `app/src/main/java/com/example/velox_livreur/VeloxApp.kt`
- `app/src/main/java/com/example/velox_livreur/MainActivity.kt`
- `gradle/libs.versions.toml`
- `app/build.gradle.kts`
- `app/proguard-rules.pro`
