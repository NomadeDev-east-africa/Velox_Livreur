# Travaux 5 — 2026-05-03

## Contexte
Suite de la session 4. App en production (dj.nomade.velox_livreur), objectif : réduire les frames sautées
de 62 vers 20. DeepSeek avait permis de passer de 95 → 62 frames sautées dans une session précédente.

---

## 1. Fix Davey 1625ms — DeliveryViewModel.kt

**Fichier :** `app/src/main/java/com/example/velox_livreur/ui/active/DeliveryViewModel.kt`

**Problème identifié (session précédente) :** `fetchRoute()` était appelé à chaque update GPS (~10s)
sans annuler la requête précédente. Plusieurs appels OSRM simultanés s'accumulaient, causant le freeze
de 1625ms au lancement du DeliveryScreen.

**Corrections apportées :**

- Ajout de `private var routeJob: Job? = null` — un seul job OSRM en vol à la fois
- Ajout de `private var lastRouteFetchMs = 0L` — throttle de 15 secondes minimum entre deux fetches
- `routeJob?.cancel()` avant chaque nouveau fetch — annule la requête précédente
- Check `if (!isActive) return@runCatching` — stoppe le parsing JSON si le job est annulé
- `lastRouteFetchMs = 0L` lors d'un changement de phase — force un recalcul immédiat quand
  la destination change (restaurant → client)

**Imports ajoutés :**
```kotlin
import kotlinx.coroutines.Job
import kotlinx.coroutines.isActive
```

**Résultat attendu :** Plus de Davey 1625ms, un seul appel OSRM actif à la fois, route recalculée
au maximum toutes les 15s (sauf changement de destination).

---

## 2. Nettoyage cache Gradle

```
./gradlew clean
```
BUILD SUCCESSFUL in 20s

---

## 3. Analyse des suggestions DeepSeek (lecture + décision)

DeepSeek avait proposé 3 optimisations pour passer de 62 → 20 frames sautées.
Analyse et décision pour chacune :

### 3a. HomeTab.kt — single rememberInfiniteTransition
**Décision : Déjà appliqué.** Notre version actuelle est identique à la suggestion.
Le `rememberInfiniteTransition` unique avec `slowPulse`, `fastPulse`, `radarPulse` est déjà en place
depuis la session 3. Aucun changement nécessaire.

### 3b. DeliveryMap avec key() — REJETÉ
**Décision : Ne pas appliquer.** DeepSeek proposait de wrapper `AndroidView` dans `key(phase,
driverLocation?.latitude, driverLocation?.longitude, routePoints.size)`.

Problème : `key()` détruit et recrée la `MapView` complète à chaque changement de position GPS.
Cela causerait :
- Re-initialisation OSMDroid à chaque update
- Re-chargement des tuiles depuis le cache disque
- Allocation de GPU buffers → gralloc4 spam recommence
- Plus de frames sautées, pas moins

Notre approche actuelle (guard state avec `lastRenderedPhase`, `lastDriverLat`, `lastDriverLng`,
`lastRouteSize`) est supérieure : la MapView reste en vie, seuls les overlays sont redessinés
quand quelque chose change réellement.

### 3c. StabilityAnnotations.kt avec ImmutableOrder — REJETÉ
**Décision : Trop invasif pour le gain marginal.** Créer des wrappers `ImmutableOrder`,
`ImmutableLocation`, `ImmutableOrderItem` et migrer tous les ViewModels/Screens = refactor majeur.
Remplacé par une solution ciblée (voir section 4).

---

## 4. @Stable sur HomeUiState — HomeViewModel.kt

**Fichier :** `app/src/main/java/com/example/velox_livreur/ui/home/HomeViewModel.kt`

**Problème :** `HomeUiState` contient `Order` qui lui-même contient `GeoPoint` (classe Java).
Le compilateur Compose ne peut pas inférer la stabilité d'une classe Java, donc il recomposait
`HomeTab` de façon défensive même quand l'état n'avait pas changé. Les Firestore listeners
ré-émettent souvent la même valeur, amplifiant ce problème.

**Correction :** Ajout de `@Stable` sur `HomeUiState` + import correspondant.

```kotlin
import androidx.compose.runtime.Stable

@Stable
data class HomeUiState(
    val livreur: Livreur? = null,
    val activeOrder: Order? = null,
    val isLoading: Boolean = true,
    val error: String? = null,
    val restoredOrderId: String? = null,
)
```

**Résultat :** Compose fait confiance aux égalités structurelles de `HomeUiState` et saute les
recompositions de `HomeTab` quand l'état n'a pas réellement changé.

---

## État global du projet

| Problème                        | Statut     |
|---------------------------------|------------|
| Skipped frames (95 → 62)        | Fait (session précédente) |
| Davey 1625ms OSRM               | Corrigé (session 5)       |
| @Stable HomeUiState             | Corrigé (session 5)       |
| gralloc4 spam                   | Corrigé (session 3)       |
| Client card invisible           | Corrigé (session 3/4)     |
| applicationId production        | Corrigé (session 3)       |
| Signing release                 | Corrigé (session 3)       |
| Firebase App Check              | Désactivé (session 6)     |
| Firebase Crashlytics            | Intégré (session 6)       |
| Cloud Functions sécurité        | Corrigé (session 4)       |
| Firestore Security Rules        | Prêt dans context_and_Rules.md (déploiement différé) |
| AAB release                     | BUILD SUCCESSFUL (session 6) |
| Deploy Cloud Functions          | Différé                   |

---

# Travaux 6 — 2026-05-11

## 1. Désactivation Firebase App Check

**Raison :** App Check était actif mais causait des frictions inutiles en production. Décision de le désactiver proprement plutôt que de laisser une config incomplète.

**Fichiers modifiés :**

| Fichier | Modification |
|---------|-------------|
| `VeloxApp.kt` | Suppression du bloc `installAppCheckProviderFactory` + imports App Check |
| `app/build.gradle.kts` | Suppression des 2 lignes `implementation(libs.firebase.appcheck.*)` |
| `gradle/libs.versions.toml` | Suppression des 2 entrées `firebase-appcheck-debug` et `firebase-appcheck-playintegrity` |

---

## 2. Intégration Firebase Crashlytics (code Kotlin)

Le plugin et la dépendance `firebase-crashlytics` étaient déjà présents depuis la session 3 mais aucun appel SDK n'existait dans le code Kotlin.

**Ce qui a été ajouté :**

### `VeloxApp.kt`
- `FirebaseCrashlytics.getInstance().setCrashlyticsCollectionEnabled(!BuildConfig.DEBUG)`
- Désactivé en debug → aucune pollution de la console Firebase pendant le développement
- Actif automatiquement en release

### `AuthViewModel.kt`
- `FirebaseCrashlytics.getInstance().setUserId(livreur.id)` dans `signIn().onSuccess`
- Chaque crash en production est associé à l'ID du livreur concerné

### `HomeViewModel.kt`
- `FirebaseCrashlytics.getInstance().setUserId("")` dans `signOut()` → efface l'identité après déconnexion
- `recordException(e)` dans `toggleOnline().onFailure`
- `recordException(e)` dans `toggleAvailable().onFailure`

### `DeliveryViewModel.kt`
- `recordException(e)` dans `markAsPickedUp().onFailure`
- `recordException(e)` dans `completeDelivery().onFailure`
- `recordException(e)` dans `cancelDelivery().onFailure`

### `NotificationViewModel.kt`
- `recordException(e)` dans `rejectOrder().onFailure`

### `ProfileViewModel.kt`
- `recordException(e)` dans `saveProfile().onFailure`
- `recordException(e)` dans `uploadProfilePhoto().onFailure`

**Résultat :** Les crashes fatals remontent automatiquement. Les erreurs non-fatales apparaissent dans l'onglet "Non-fatal issues" de la console Firebase avec l'ID du livreur attaché.

---

## 3. Correction mot de passe keystore

**Fichier modifié :** `keystore.properties`

- `storePassword` et `keyPassword` corrigés de `REMPLACE_PAR_TON_MOT_DE_PASSE` → `Velox2025`
- Keystore : `C:\Users\PC\StudioProjects\velox_release.keystore`
- Alias : `velox`

---

## 4. Build AAB release

```
./gradlew bundleRelease
BUILD SUCCESSFUL in 2m 17s
63 actionable tasks: 17 executed, 46 up-to-date
```

**Sortie :** `app/build/outputs/bundle/release/app-release.aab`

**Note MAPS_API_KEY :** Le placeholder dans `local.properties` est un résidu de la phase 1, jamais branché. L'app utilise exclusivement OSMDroid (OpenStreetMap), aucune clé Google Maps n'est requise.

**Index Firestore :** Les 2 index composites (`livreurNotifications` et `orders`) sont déjà générés et actifs dans la console Firebase — l'app fonctionne en production.

---

## Ce qui reste à faire avant soumission Play Store

| Tâche | Priorité |
|-------|----------|
| Déployer Firestore Security Rules (prêtes dans `context_and_Rules.md`) | 🟠 Sécurité |
| Configurer Firebase Storage Rules | 🟠 Sécurité |
| Déployer Cloud Functions (notifications push) | 🟡 Fonctionnel |
| Uploader `app-release.aab` sur Play Store | Play Store |

---

# Travaux 7 — 2026-05-17

## Contexte

Analyse du log Android (émulateur/appareil Samsung). Objectifs : allumer l'écran sur réception FCM + corrections des erreurs identifiées dans le log.

---

## 1. Wake screen sur notification FCM

### `AndroidManifest.xml`
- Ajout de `<uses-permission android:name="android.permission.USE_FULL_SCREEN_INTENT" />` (obligatoire Android 14+)

### `NotificationHelper.kt`

**Canal `CHANNEL_ORDERS` :** ajout de `enableLights(true)` et `lockscreenVisibility = Notification.VISIBILITY_PUBLIC` — la notification apparaît sur l'écran de verrouillage.

**Nouvelle méthode `wakeScreen()` :**
```kotlin
private fun wakeScreen() {
    val pm = context.getSystemService(PowerManager::class.java)
    @Suppress("DEPRECATION")
    val wl = pm.newWakeLock(
        PowerManager.SCREEN_BRIGHT_WAKE_LOCK or PowerManager.ACQUIRE_CAUSES_WAKEUP,
        "velox:new_order_wake",
    )
    wl.acquire(5_000L)
}
```
`ACQUIRE_CAUSES_WAKEUP` est le flag qui allume physiquement l'écran depuis la veille. Auto-libéré après 5 secondes.

**`showNewOrderNotification()` :** appel `wakeScreen()` + ajout `setVisibility(VISIBILITY_PUBLIC)` + `setFullScreenIntent(openOrdersIntent(), false)` — heads-up visible sur le lock screen.

**Import ajouté :** `android.os.PowerManager`

### `MainActivity.kt`

Ajout dans `onCreate()` — permet à l'app de s'ouvrir directement depuis l'écran verrouillé sans déverrouiller :
```kotlin
if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O_MR1) {
    setShowWhenLocked(true)
    setTurnScreenOn(true)
} else {
    @Suppress("DEPRECATION")
    window.addFlags(
        WindowManager.LayoutParams.FLAG_SHOW_WHEN_LOCKED or
            WindowManager.LayoutParams.FLAG_TURN_SCREEN_ON
    )
}
```
**Imports ajoutés :** `android.os.Build`, `android.view.WindowManager`

---

## 2. Config OSM déplacée sur thread IO — `VeloxApp.kt`

La configuration OSMDroid (lecture/écriture de fichier cache) s'exécutait sur le main thread au démarrage, contribuant aux frames sautées (Davey 2416ms / 2673ms au log).

```kotlin
CoroutineScope(Dispatchers.IO + SupervisorJob()).launch {
    Configuration.getInstance().apply {
        userAgentValue = "VeloxLivreur/1.0 (${packageName})"
        osmdroidTileCache = File(cacheDir, "osmdroid")
    }
}
```
Imports ajoutés : `kotlinx.coroutines.CoroutineScope`, `kotlinx.coroutines.Dispatchers`, `kotlinx.coroutines.SupervisorJob`, `kotlinx.coroutines.launch`

---

## 3. Analyse des erreurs log non corrigibles en code

| Erreur | Cause | Action requise |
|--------|-------|----------------|
| SecurityException SHA-256 `e6c64b9d...` | Empreinte debug absente de Firebase Console | Ajouter dans Firebase Console → Project Settings → ton app → "Add fingerprint" |
| Unknown calling package `com.google.android.gms` | Conséquence directe du SHA manquant | Résolu automatiquement après l'ajout du SHA |
| ProviderInstaller dynamite not found | GMS indisponible sur l'appareil/émulateur | Normal sans GMS ; OK sur vrai appareil Google |
| OpenGL wide gamut / libmagtsync.so | Spécifique Samsung | Rien à faire |
| Autofill non configuré | Paramètre utilisateur | Rien à faire côté app |

---

## Build final

```
./gradlew assembleDebug
BUILD SUCCESSFUL in 11m 43s
44 actionable tasks: 39 executed, 5 up-to-date
```

---

# Travaux 8 — 2026-07-06

## Contexte

Bug signalé : « une fois la notification de commande reçue (FCM), elle n'apparaît PAS dans *Commandes disponibles* → impossible d'accepter → le workflow s'arrête. » Investigation croisée app Velox Livreur ↔ backend `nomade_client/functions/index.js` ↔ règles Firestore.

---

## 1. Diagnostic — ce qui était SAIN (vérifié)

- **Backend `index.js` (`sendOrderReadyNotifications`)** : crée bien le doc `livreurNotifications` avec `userId = livreurDoc.id`, `accepted: false`, `rejected: false`. Vérifié directement en Firestore : la notif la plus récente (order `V13Jqpg…`, userId `Tm6gPoGzFJYxMyIInD8DwgCDL923` = Kassim, online/available) contient tous les bons champs. **Pas la cause.**
- **`userId == authUid`** : les docs `livreurs` sont indexés par auth uid (`signIn` lit `livreurs/{uid}`), donc `userId` de la notif = auth uid du livreur. **OK.**
- **Règles Firestore `livreurNotifications`** : `allow read: isOwner(resource.data.userId) || restaurantOwnsOrder(...)`. Le livreur lisant ses propres notifs satisfait `isOwner`, qui **court-circuite** le `||` — le `get()` de `restaurantOwnsOrder` n'est jamais exécuté. La requête filtre `userId == authUid`, correspond structurellement à la règle. **Autorisé. Pas la cause.**
- **Index** : requête à 3 filtres `==` uniquement → servie par les index single-field (zigzag merge), aucun index composite requis. **Pas la cause.**

## 2. Cause racine — régression client (commit `5074c3a`)

`data/remote/NotificationRepositoryImpl.kt` → `observeAvailableNotifications()` avait été modifié :
- ajout d'un 3ᵉ filtre **serveur** `.whereEqualTo(REJECTED, false)`
- suppression du filtre **client** `.filter { !it.rejected }`
- gestion d'erreur passée de `close(error)` à `Log.e(...) + return` → **erreur avalée en silence**

Conséquences (l'une OU l'autre suffit à tout casser sans aucun message) :
1. Firestore **n'égalise jamais un champ absent** : un doc `livreurNotifications` sans champ `rejected` (anciennes notifs « Type 2 ») est exclu par `whereEqualTo("rejected", false)`. L'ancien filtre client traitait champ absent = `false` → la notif passait.
2. Si la requête échoue pour toute autre raison (permission, exemption d'index sur booléen), l'erreur est loggée puis **avalée** → liste vide, `isLoading` bloqué, **aucun feedback**.

## 3. Correctif appliqué

**Fichier : `data/remote/NotificationRepositoryImpl.kt` (uniquement — AUCUNE modif des règles ni de `index.js`)**

| Avant | Après |
|---|---|
| `.whereEqualTo(REJECTED, false)` (serveur) | supprimé |
| `Log.e(...) + return` | `Log.e(...)` + **`close(error)`** (l'erreur remonte) |
| — | `.filter { !it.rejected }` **rétabli côté client** |

→ Une notif sans champ `rejected` réapparaît ; toute erreur de requête redevient visible au lieu d'une liste vide muette.

**À faire :** rebuild + réinstaller l'app livreur (fix 100 % client). Pour trancher la cause exacte en prod : logcat tag `NotificationRepo`.

---

## 4. Suivi — même symptôme sur l'app CLIENT Flutter `velox_client` (iOS)

L'app **client Kotlin** reçoit les notifs parfaitement. L'app **client Flutter** (iOS) non. Point important : l'envoi de test depuis la **console Firebase arrive** sur l'iPhone → **APNs / clé .p8 / device OK**. Donc ce n'est PAS l'infra push, c'est le **contrat token/Firestore** (même classe de bug que le livreur).

Consignes données à l'agent Claude Code qui travaille sur `velox_client` (à vérifier DANS CET ORDRE, sans toucher à APNs/Xcode) :

1. **Chemin du token** : l'app doit écrire dans **`users/{uid}.fcmToken`** exactement — c'est ce que lit le backend via `getClientFcmToken()` (`users/{userId}` en priorité, fallback query par `phone`). Stocké ailleurs → le backend n'a aucun token.
2. **Token réellement en base** : comparer le `fcmToken` du doc `users/{uid}` en Firestore avec celui loggé par l'app iOS → doivent être identiques. Vide/différent = bug d'écriture.
3. **Cohérence des IDs** (même piège que le livreur) : doc `users` avec ID = auth uid, et `orders`/`taxiRides.userId == auth uid` (le backend fait `users/{ride.userId}`).
4. **Moment d'écriture** : token écrit au **login** + sur **`onTokenRefresh`** ; sur iOS, `getAPNSToken()` non-null AVANT `getToken()`.

**Test qui tranche :** envoyer un "Send test message" au token **stocké dans `users/{uid}`** (pas celui du device). N'arrive pas → token en base mauvais/périmé (écriture Flutter). Arrive → problème de lookup backend (userId). Référence à copier : la logique de persistance du token de l'app **client Kotlin** (qui fonctionne).
