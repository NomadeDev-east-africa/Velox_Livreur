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
