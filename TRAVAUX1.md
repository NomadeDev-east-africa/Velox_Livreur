# TRAVAUX1 — Velox Livreur (App Android Kotlin)
## Synthèse du travail effectué et des tâches restantes

---

## CONTEXTE

Application Android native en **Kotlin + Jetpack Compose** pour les livreurs de la plateforme
Nomade253 (Djibouti, monnaie FDJ). Elle remplace l'ancienne app Flutter `nomade_livreur`.

**Stack technique :** Kotlin, Jetpack Compose (Material 3), MVVM + Clean Architecture,
Hilt (DI), StateFlow, Room, DataStore, Navigation Compose, Firebase (Firestore / Auth /
FCM / Storage / Functions), Coil, Google Maps Compose, WorkManager.

---

## CE QUI A ÉTÉ FAIT

### Phase 1 — Fondations

| Fichier | Description |
|---------|-------------|
| `gradle/libs.versions.toml` | Catalogue de versions (AGP 9.1.1, Kotlin 2.2.10, KSP 2.2.10-1.0.31, Hilt 2.52, Firebase BOM 33.7.0, Room 2.7.1, Compose BOM 2025.05.00) |
| `app/build.gradle.kts` | Config build : 8 plugins, compileSdk 36, minSdk 24, desugaring activé, MAPS_API_KEY via local.properties |
| `build.gradle.kts` (racine) | Déclarations plugins avec `apply false` |
| `VeloxApp.kt` | `@HiltAndroidApp class VeloxApp : Application()` |
| `core/di/FirebaseModule.kt` | Fournit Auth, Firestore (persistence ON), Storage, Functions, Messaging en `@Singleton` |
| `core/di/RepositoryModule.kt` | `@Binds` pour les 5 interfaces de repository |
| `core/utils/Constants.kt` | Toutes les constantes : `FirebaseCollections`, `FirebaseFields`, `OrderStatus`, `DeliveryStatus`, `NotificationDataKeys` (snake_case), `VehicleType`, `AppConfig`, `StoragePaths`, `DataStoreKeys` |
| `core/utils/RetryHelper.kt` | `withRetry(maxAttempts=3, initialDelayMs=500)` avec backoff exponentiel |
| `core/utils/AppPreferences.kt` | DataStore wrapper : `currentOrderId`, `livreurId`, `saveCurrentOrderId()`, `clearAll()` |
| `core/utils/NotificationHelper.kt` | Canaux `velox_location` (LOW) et `velox_orders` (HIGH), `showNewOrderNotification()` avec PendingIntent vers AvailableOrders |
| `core/utils/LocationServiceManager.kt` | Start/stop du LocationForegroundService |
| `data/model/Livreur.kt` | Modèle livreur avec `canAcceptOrders`, `statusLabel`, `totalEarningsFormatted` |
| `data/model/Order.kt` | Modèle commande avec **double statut** : `status` (top-level) + `deliveryStatus` (détaillé) |
| `data/model/OrderItem.kt` | Item de commande |
| `data/model/LivreurNotification.kt` | Notification avec `rejected` + `rejectedAt` |
| `data/model/NotificationData.kt` | `fromMap()` lit les clés **snake_case** du champ `data` Firestore |
| `data/model/AcceptOrderResult.kt` | Résultat d'acceptation de commande |
| `data/local/AppDatabase.kt` | Base Room avec `OrderEntity` |
| `data/local/dao/OrderDao.kt` | DAO Room |
| `data/local/entity/OrderEntity.kt` | Entité Room (items sérialisés en JSON) |
| `data/remote/AuthRepositoryImpl.kt` | Login/logout Firebase Auth, gestion token FCM au login, suppression token au logout |
| `data/remote/LivreurRepositoryImpl.kt` | CRUD Firestore livreur : observe, updateOnlineStatus, updateAvailability, updateLocation, updateFcmToken, updateCurrentOrder, setOfflineOnLogout, **updateProfile** |
| `data/remote/OrderRepositoryImpl.kt` | Observe commandes actives/historique, **transaction atomique** `acceptOrder()`, `markAsPickedUp()`, `completeDelivery()` (batch), `cancelDelivery()` (batch) |
| `data/remote/NotificationRepositoryImpl.kt` | Stream notifications filtrées (`accepted==false`, client-side `!rejected`) |
| `data/remote/StorageRepositoryImpl.kt` | Upload photo livraison + photo profil vers Firebase Storage |
| `domain/repository/` (5 interfaces) | `AuthRepository`, `LivreurRepository`, `OrderRepository`, `NotificationRepository`, `StorageRepository` |
| `ui/auth/LoginViewModel.kt` | Login Firebase avec validation |
| `ui/auth/LoginScreen.kt` | Écran de connexion Material 3 |
| `ui/theme/Color.kt` | Palette Nomade253 : OrangeNomade, BleuNomade, ColorSuccess/Warning/Error |
| `ui/theme/Theme.kt` + `Type.kt` | Thème Material 3 |

---

### Phase 2 — Navigation et onglets principaux

| Fichier | Description |
|---------|-------------|
| `navigation/Routes.kt` | Constantes de routes : LOGIN, HOME, AVAILABLE_ORDERS, DELIVERY/{orderId} |
| `navigation/VeloxNavGraph.kt` | NavHost complet : LOGIN→HOME (clear backstack), HOME→AVAILABLE_ORDERS, HOME→DELIVERY (launchSingleTop), DELIVERY→HOME |
| `ui/home/HomeViewModel.kt` | Observable livreur + commande active, crash recovery (DataStore), toggle online/available, `lastOnlineState` pour démarrage service GPS à l'état initial |
| `ui/home/HomeScreen.kt` | Scaffold avec BottomNavigation 3 onglets (Accueil / Historique / Profil) |
| `ui/home/tabs/HomeTab.kt` | Onglet accueil : toggle online/available, EarningsCard, bouton commandes disponibles, accès commande active |
| `ui/available/AvailableOrdersViewModel.kt` | Stream notifications Firestore, acceptation via transaction, rejet |
| `ui/available/AvailableOrdersScreen.kt` | Liste des commandes disponibles avec cartes détaillées (restaurant, distance, montant) |

---

### Phase 3 — Écran de livraison

| Fichier | Description |
|---------|-------------|
| `ui/active/DeliveryViewModel.kt` | `DeliveryPhase` enum (GOING_TO_RESTAURANT / DELIVERING / COMPLETED), `resolvePhase()` sur les deux champs status, `SavedStateHandle` pour orderId, clear DataStore à la complétion |
| `ui/active/DeliveryScreen.kt` | Google Maps avec marqueur orange (restaurant) et vert (client), TopAppBar avec bouton appel, CTA contextuel selon phase, dialog annulation avec champ motif |

---

### Phase 4 — Services background

| Fichier | Description |
|---------|-------------|
| `service/LocationForegroundService.kt` | `@AndroidEntryPoint`, `START_STICKY`, boucle coroutine : `getCurrentLocation()` → `updateLocation()` → `delay(10s)`, s'arrête si `currentUid == null` |
| `service/VeloxFcmService.kt` | `onNewToken()` sauvegarde dans Firestore, `onMessageReceived()` gère `new_order` (notification) et `order_cancelled` (le stream Firestore gère la UI) |
| `AndroidManifest.xml` (mis à jour) | Tous les `<uses-permission>`, `<service>` pour FCM et LocationForegroundService (`foregroundServiceType="location"`), FileProvider |

---

### Phase 5 — Historique, Profil, Permissions

| Fichier | Description |
|---------|-------------|
| `core/utils/PermissionHelper.kt` | `locationPermissions`, `notificationPermission` (API 33+ seulement), `cameraPermission`, `allRequired`, `hasXxxPermission()` |
| `core/utils/PhotoHelper.kt` | `createTempPhotoFile()` dans `cacheDir/photos/`, `getUri()` via FileProvider |
| `res/xml/file_paths.xml` | `<cache-path name="velox_photos" path="photos/" />` |
| `ui/history/HistoryViewModel.kt` | Stream `observeOrderHistory()`, `todayStart` calculé à l'init, stats du jour (`todayDeliveries`, `todayEarnings`) |
| `ui/history/HistoryTab.kt` | 2 StatCards (Aujourd'hui / Total), LazyColumn des commandes terminées (restaurant, adresse, gains, date) |
| `ui/profile/ProfileViewModel.kt` | Observer livreur indépendant, `saveProfile()` via `updateProfile()`, `uploadProfilePhoto()` (Storage puis Firestore) |
| `ui/profile/ProfileTab.kt` | Photo profil (Coil + fallback), bouton caméra (`TakePicture`), champs éditables (nom, téléphone, type véhicule segmenté, plaque), stats read-only, bouton Sauvegarder (actif si `isDirty`), dialog déconnexion |
| `LivreurRepository.kt` (mis à jour) | Ajout `updateProfile(uid, updates: Map<String, Any>)` |
| `LivreurRepositoryImpl.kt` (mis à jour) | Implémentation avec `withRetry` + `serverTimestamp()` auto |
| `HomeScreen.kt` (mis à jour) | `HistoryTab(livreur)` et `ProfileTab(onLogout)` |
| `MainActivity.kt` (mis à jour) | `registerForActivityResult(RequestMultiplePermissions)` → `requestMissingPermissions()` après `setContent` |

---

## CE QUI RESTE À FAIRE

### 1. Configuration obligatoire (sans ça l'app ne compile pas)

| Tâche | Détail |
|-------|--------|
| `app/google-services.json` | Télécharger depuis la console Firebase et placer dans `app/` |
| `local.properties` | Ajouter la ligne `MAPS_API_KEY=TA_CLE_ICI` (clé Google Maps activée pour Maps SDK Android) |

### 2. Firebase Console — à configurer

| Tâche | Détail |
|-------|--------|
| Firestore — règles de sécurité | Autoriser lecture/écriture livreur uniquement si `request.auth.uid == resource.data.id` |
| Firestore — index composites | `orders` : index sur `deliveryDriverId` + `status` + `createdAt` (pour `observeOrderHistory`) |
| Firebase Storage — règles | Autoriser upload uniquement aux livreurs authentifiés dans leur dossier |
| FCM — Cloud Function | La function qui envoie le token FCM du livreur doit exister côté backend |

### 3. Permission `ACCESS_BACKGROUND_LOCATION` (Android 10+)

Sur Android 10+, cette permission ne peut **pas** être demandée en même temps que les permissions de localisation au premier plan. Si le suivi GPS doit continuer même quand l'app est **complètement fermée** (sans service foreground actif), il faut ajouter une demande séparée avec une explication à l'utilisateur. Le `LocationForegroundService` actuel couvre le cas normal (service en vie = localisation autorisée sans background location).

### 4. Tests

| Tâche | Détail |
|-------|--------|
| Tests d'intégration Firestore | Vérifier la transaction `acceptOrder()` avec concurrence (2 livreurs sur la même commande) |
| Tests UI | Login, toggle online, acceptation commande, complétion livraison |
| Tests de robustesse | Redémarrage app en pleine livraison (crash recovery DataStore) |

### 5. Mise en production

| Tâche | Détail |
|-------|--------|
| Keystore de signature | Créer un keystore et configurer `signingConfigs` dans `app/build.gradle.kts` |
| `buildType release` | Activer ProGuard/R8, vérifier les règles keep pour Firebase et Hilt |
| Firebase Crashlytics | Vérifier que les crashes remontent bien dans la console |
| Play Store | Préparer les assets (icône, captures, description) |

---

## POINTS CLÉS DE L'ARCHITECTURE (rappel)

- **Double statut commande** : `status` (top-level Firestore) + `deliveryStatus` (suivi détaillé livreur)
- **Transaction atomique** : `acceptOrder()` vérifie `status=="ready" && deliveryDriverId==null` avant d'écrire
- **Clés snake_case** : le champ `data` dans `livreurNotifications` utilise `order_type`, `restaurant_name`, etc.
- **Crash recovery** : `currentOrderId` sauvegardé dans DataStore → navigation auto vers DeliveryScreen au redémarrage
- **GPS** : Foreground Service uniquement, intervalle 10s, filtre distance 10m, seuil arrivée 50m
- **Gains** : 400 FDJ fixe par livraison (`AppConfig.BASE_EARNINGS_PER_DELIVERY`)
- **Véhicules** : `"moto"` ou `"velo"` uniquement (champ `vehicleType`)
- **Plaque** : champ `licensePlate` (pas `vehiclePlate`)
