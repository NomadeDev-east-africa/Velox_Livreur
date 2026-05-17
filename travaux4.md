# Travaux4 — Session résumé

## Contexte

Analyse de logs logcat → 3 problèmes identifiés et corrigés : GPS `interval=0ms`, spam Gralloc4/animations, texte invisible, puis une 2e session sur les frames sautées.

---

## 1. GPS interval=0ms → Fix LocationForegroundService

**Problème :** Le service utilisait `getCurrentLocation()` en boucle avec `delay(10s)`. Chaque appel = requête one-shot vers le FLP → le hardware GPS recevait `interval=0ms` (polling constant).

**Fichiers modifiés :**
- `core/utils/LocationHelper.kt`
- `service/LocationForegroundService.kt`

**Ce qui a été fait :**

### LocationHelper
- Ajout de `locationFlow()` : `callbackFlow` qui appelle `fusedClient.requestLocationUpdates()` avec `LocationRequest.Builder(intervalMs)`. Le FLP configure le GPS hardware à 10s d'intervalle et émet via `LocationCallback`.
- `awaitClose { fusedClient.removeLocationUpdates(callback) }` pour la cancellation propre.
- `getCurrentLocation()` conservé pour les usages one-shot du `DeliveryViewModel`.

### LocationForegroundService
- Remplacement de la boucle `while(isActive) { updateLocation(); delay(10s) }` par `locationHelper.locationFlow().collect { ... }`.
- Suppression de la méthode `updateLocation()` et des imports `delay`, `isActive`.

**Résultat confirmé dans les logs :** `gps interval=10000ms` visible à 21:25:43, 21:34:31, 21:35:19, 21:35:31.

---

## 2. Spam Gralloc4 / Recompositions animations → Fix draw-phase pattern

**Problème :** `val x by animateFloat(...)` lit la valeur animée pendant la **composition** → recomposition à 60fps → CPU surchargé. Le Gralloc4 HAL de Samsung log `set_metadata: update dataspace` à chaque frame GPU — ces logs sont normaux mais amplifient la perception du spam.

**Fichiers modifiés :**
- `ui/home/tabs/HomeTab.kt`
- `ui/profile/ProfileTab.kt`

**Pattern appliqué :** `val xState = animateFloat(...)` (sans `by`) + lecture de `xState.value` uniquement dans les lambdas `drawBehind {}` ou `Canvas {}` (draw phase). Zéro recomposition déclenchée par l'animation.

### HomeTab.kt — 4 composables corrigés
| Composable | Avant | Après |
|---|---|---|
| `StatusGlassCard` | `val alpha by animateFloat` lu en composition | `val borderAlphaState = animateFloat` lu dans `.drawBehind { drawRoundRect(color = activeColor.copy(alpha = borderAlphaState.value)) }` |
| `RadarCanvas` | `val dotAlpha by animateFloat` lu en composition | `val dotAlphaState = animateFloat` lu dans `Canvas {}` |
| `PulsingMissionAlert` | idem | idem pattern drawBehind |
| `PulsingDot` | `Box` avec `background(color.copy(alpha))` → recomposition | `Canvas { val a = alphaState.value; drawCircle(...) }` → draw phase uniquement |

### ProfileTab.kt — 2 composables corrigés
- `ProfilePhotoSection` : ring animé via `drawBehind` avec `ringAlphaState.value`
- `LogoutButton` : bordure animée via `drawBehind` avec `borderAlphaState.value`

**Résultat :** Le spam Gralloc4 persiste (comportement normal du HAL Samsung, une entrée par frame GPU soumis) mais la charge CPU de recomposition est éliminée.

---

## 3. Texte invisible dans DeliveryScreen (client info cards)

**Problème :** Material3 `contentColorFor()` retourne `Color.Unspecified` pour les `containerColor` personnalisés semi-transparents (ex. `ColorSuccess.copy(alpha = 0.08f)`) → les `Text` sans couleur explicite héritent d'une couleur invalide → texte noir sur fond sombre = invisible.

**Fichier modifié :** `ui/active/DeliveryScreen.kt`

**Ce qui a été fait :** Ajout de `color = MaterialTheme.colorScheme.onSurface` sur tous les `Text` sans couleur explicite dans :
- `RestaurantCard` : `order.restaurantName`
- `CustomerCard` : `order.userName`
- `ClientInfoCard` : `order.userName`
- `OrderSummaryCard` : label "Commande", items `"${item.quantity}x ${item.name}"`, label "Total commande"

---

## 4. Frames sautées (65 / 76 / 120 frames)

**Problème :** L'app saute jusqu'à 120 frames (~2.3s de freeze) à des moments précis du cycle de vie.

**Causes identifiées :**
- **65/76 frames (startup/retour au premier plan)** → initialisation Hilt + Firebase SDK (gRPC, SSL, cache Firestore). Inévitable au premier lancement, non adressable depuis le code applicatif.
- **120 frames (navigation vers DeliveryScreen)** → deux causes cumulées :
  1. `startLocationLoop()` appelait `getCurrentLocation()` sur `Dispatchers.Main` → IPC vers Google Play Services bloquant le thread au moment de l'ouverture de l'écran.
  2. `AndroidView.factory { MapView(ctx) }` initialise SQLite tile cache, render threads et tile downloader d'osmdroid — tout sur le Main thread lors de la première composition.

**Fichiers modifiés :**
- `ui/active/DeliveryViewModel.kt`
- `ui/orders/NotificationViewModel.kt`
- `MainActivity.kt`
- `ui/active/DeliveryScreen.kt`

### Fix 1 — DeliveryViewModel : polling → locationFlow()
- Remplacement de `startLocationLoop()` : la boucle `while(true) { getCurrentLocation(); delay(10s) }` remplacée par `locationHelper.locationFlow().onEach { ... }.launchIn(viewModelScope)`.
- Suppression des imports `AppConfig` et `delay` devenus inutiles.
- Cohérent avec le fix du `LocationForegroundService` (session précédente). Le FLP gère une seule session GPS partagée entre le service et le ViewModel.

### Fix 2 — NotificationViewModel : clearStaleNotifications() parallèle
- Remplacement du `forEach` séquentiel (N lectures Firestore l'une après l'autre) par `map { async { ... } }.awaitAll()`.
- Résultat : N lectures partent en parallèle, durée totale = latence de la requête la plus lente au lieu de Σ toutes les latences.
- Ajout des imports `kotlinx.coroutines.async` et `kotlinx.coroutines.awaitAll`.

### Fix 3 — osmdroid pré-initialisé dans MainActivity
- `Configuration.getInstance().userAgentValue = packageName` déplacé dans `MainActivity.onCreate()`.
- Supprimé du `AndroidView.factory` dans `DeliveryScreen` (et l'import `Configuration` correspondant).
- Résultat : la configuration osmdroid est faite au démarrage de l'app, pas sur le chemin critique de la première composition de la carte.

**Ce qui reste inévitable :** `MapView(ctx)` dans `AndroidView.factory` (création SQLite tile cache, render threads) est une dette technique d'osmdroid — les Views Android doivent être créées sur le Main thread. La seule solution radicale serait de migrer vers une lib Compose-native (MapLibre Android).

---

## Bilan des fichiers modifiés cette session

| Fichier | Modifications |
|---|---|
| `core/utils/LocationHelper.kt` | Ajout `locationFlow()` |
| `service/LocationForegroundService.kt` | Remplacement boucle par `locationFlow().collect` |
| `ui/home/tabs/HomeTab.kt` | Draw-phase pattern sur 4 composables animés |
| `ui/profile/ProfileTab.kt` | Draw-phase pattern sur 2 composables animés |
| `ui/active/DeliveryScreen.kt` | `color = onSurface` sur textes invisibles, suppression import `Configuration` |
| `ui/active/DeliveryViewModel.kt` | `startLocationLoop()` → `locationFlow()`, suppression `AppConfig`/`delay` |
| `ui/orders/NotificationViewModel.kt` | `clearStaleNotifications()` parallèle avec `async/awaitAll` |
| `MainActivity.kt` | Pré-init osmdroid `Configuration` |
