# Travaux après publication — Session du 23–24 juillet 2026

Branche : `fix/release-crash-r8-camera-v1.0.2`

Résumé des modifications demandées par le client après la première publication, sur l'app **Velox Livreur** (Kotlin / Jetpack Compose).

---

## 1. Prix de la livraison : 400 → 500 FDJ ✅

- **`core/utils/Constants.kt`** : `AppConfig.BASE_EARNINGS_PER_DELIVERY = 500.0` (était `400.0`).
- Se propage automatiquement :
  - `driverEarnings` écrit à l'acceptation (`OrderRepositoryImpl.kt:108`)
  - `totalEarnings` incrémenté à la livraison (`OrderRepositoryImpl.kt:164`)
- C'était la seule occurrence de « 400 » dans le code (le `total` affiché sur la carte commande est le montant client, dynamique — non concerné).

## 2. Bouton DISPONIBLE conditionné au GPS du téléphone ✅

**Distinction clé** : « GPS activé » (interrupteur localisation système) ≠ « permission accordée ». Aucune détection du premier n'existait avant.

- **Nouveau `core/utils/LocationStateProvider.kt`** (singleton Hilt) :
  - `isLocationEnabled()` via `LocationManagerCompat.isLocationEnabled(...)`
  - `locationEnabledFlow: Flow<Boolean>` réactif via `BroadcastReceiver` sur `PROVIDERS_CHANGED_ACTION` / `MODE_CHANGED_ACTION`.
- **`ui/home/HomeViewModel.kt`** :
  - Injecte `LocationStateProvider` (+ `NotificationRepository`).
  - `toggleAvailable()` : si passage à disponible **et** GPS éteint → `showLocationRequiredDialog = true`, ne bascule pas.
  - Observe `locationEnabledFlow` : si GPS coupé alors que `isAvailable` → `updateAvailability(uid, false)` automatique.
  - `HomeUiState.showLocationDisabledBanner` = `isOnline && !isLocationEnabled`.
- **`ui/home/tabs/HomeTab.kt`** :
  - La tuile DISPONIBLE appelle directement `onToggleAvailable` (les garde-fous sont dans le VM).
  - Bandeau rouge `LocationDisabledBanner` : « Vous n'êtes pas considéré comme disponible car votre localisation est désactivée. »
- **`ui/home/HomeScreen.kt`** :
  - `LocationRequiredDialog` (rouge) : bouton **Activer** ouvre `Settings.ACTION_LOCATION_SOURCE_SETTINGS`, bouton Annuler.

## 3. Pop-up in-app « nouvelle commande » ✅

- **`HomeViewModel`** observe `notificationRepository.observeAvailableNotifications(uid)` ; sélectionne la plus récente non expirée / non écartée, **uniquement si `livreur.canAcceptOrders`** → `pendingNewOrder`.
- **`HomeScreen`** : `NewOrderDialog` (AlertDialog) avec restaurant, adresses départ/arrivée, client, distance/temps/montant.
  - **Accepter** → `acceptNewOrder()` (réutilise `orderRepository.acceptOrder`) → `acceptedOrderId` → navigation vers l'écran de livraison (workflow existant).
  - **Refuser** → `rejectNewOrder()` → `rejectNotification` + ajout à `dismissedNotificationIds` (pas de ré-affichage).
- Portée : **écran d'accueil uniquement** (décision client).

## 4. TTL 5h sur les commandes disponibles ✅

- **`Constants.kt`** : `AppConfig.NOTIFICATION_TTL_MILLIS = 5h`.
- **`domain/repository/NotificationRepository.kt`** + **`data/remote/NotificationRepositoryImpl.kt`** : nouvelle méthode `deleteNotification(id)` = `.delete()` (suppression réelle du document).
- **`ui/orders/NotificationViewModel.kt`** : filtre les notifs de plus de 5h (elles disparaissent de la liste) **et** supprime leur document Firestore.
- **Décision** : on **ne touche PAS** à la commande `orders` (l'app livreur n'annule pas une commande du système restaurant/client) — seule la notif livreur est supprimée.
- **Garde-fou** : `createdAt == 0L` (serverTimestamp pas encore résolu) = considéré comme frais, jamais supprimé.

## 5. Notifications push FCM — diagnostic (⚠️ à finaliser demain)

**Symptôme** : la pop-up in-app s'affiche mais **le livreur ne reçoit pas de notification système**.

**Compris** : deux chemins indépendants —
- Pop-up in-app = doc Firestore `livreurNotifications` (temps réel) → marche.
- Notification système = push FCM séparé vers le token → ne marchait pas.

**Vérifié cette session** :
- Le token est bien écrit dans `livreurs/{uid}.fcmToken` au **login** (`AuthRepositoryImpl:38-50`) et sur **refresh** (`VeloxFcmService.onNewToken`). Effacé au logout.
- **Test « Send test message » depuis la console Firebase → FONCTIONNE** (confirmé par le client). Donc : infra push OK, token en base valide, permission `POST_NOTIFICATIONS` OK.

**Correctif appliqué** — **`service/VeloxFcmService.kt`** :
- Avant : `val type = message.data["type"] ?: return` → au **premier plan**, un message de type *notification* (sans `data.type`) était **abandonné** → rien affiché.
- Après : fallback — si `message.notification != null`, on affiche quand même via `handleNewOrder`. Log de diagnostic ajouté (tag `VeloxFCM`, affiche `data` + présence notification).

**Reste à trancher demain** (car le test console marche, mais une vraie commande n'affichait rien) :
1. Rebuild + réinstaller l'app livreur (le fix foreground n'est pas encore sur le device testé).
2. Logcat tag `VeloxFCM` pendant une **vraie** commande :
   - ligne `Message reçu — data=…` → le push atteint le device (le fix l'affiche désormais).
   - **aucune** ligne → le push n'atteint jamais le device → **le backend n'envoie pas le push FCM au livreur** (il n'écrit que le doc Firestore). C'est alors côté backend qu'il faut ajouter/corriger l'appel `messaging.send()` vers `livreurs/{uid}.fcmToken`.

---

## État de compilation

`./gradlew :app:compileDebugKotlin` → **OK** (aucune erreur) après tous les changements.

## Fichiers modifiés / créés

| Fichier | Nature |
|---|---|
| `core/utils/Constants.kt` | modifié (prix 500, TTL 5h) |
| `core/utils/LocationStateProvider.kt` | **créé** |
| `domain/repository/NotificationRepository.kt` | modifié (`deleteNotification`) |
| `data/remote/NotificationRepositoryImpl.kt` | modifié (`deleteNotification`) |
| `ui/orders/NotificationViewModel.kt` | modifié (filtre + suppression TTL) |
| `ui/home/HomeViewModel.kt` | modifié (GPS, dispo auto, pop-up commande) |
| `ui/home/tabs/HomeTab.kt` | modifié (bandeau, clic dispo) |
| `ui/home/HomeScreen.kt` | modifié (dialogs localisation + nouvelle commande) |
| `service/VeloxFcmService.kt` | modifié (robustesse foreground + logs) |

## TODO demain

- [ ] Rebuild + réinstaller l'app livreur, tester une vraie commande avec logcat `VeloxFCM`.
- [ ] Si logcat vide → corriger le **backend** pour envoyer le push FCM au token `livreurs/{uid}` en plus du doc Firestore.
- [ ] Tests manuels : couper le GPS en étant disponible (coupure auto + bandeau) ; réception vraie commande (pop-up).
- [ ] Commit des changements (pas encore committé).

---

# Session du 1er–2 août 2026

Branche : `fix/release-crash-r8-camera-v1.0.2` (toujours pas committée).

Point de départ : le livreur reçoit bien la notification push, mais la commande n'apparaît pas dans l'app (ni sur l'accueil, ni sur « Commandes disponibles »), et les relances du restaurant ont le même problème.

## 1. Cloud Function `resendOrderToDrivers` — dédup cassée ✅ (déployé)

- **Symptôme** : bouton « Relancer » (app resto) → le livreur reçoit bien le push, mais rien ne s'affiche.
- **Cause** : `nomade_client/functions/index.js` — dès qu'un doc `livreurNotifications` existait déjà pour ce `(userId, orderId)`, la fonction faisait un `return` sans jamais rafraîchir son `createdAt`. Le push partait quand même, mais le doc restait périmé (filtré par le TTL 5h côté app).
- **Fix** : ne bloque plus que si le livreur a explicitement refusé (`rejected == true`) ; sinon, rafraîchit `createdAt` + `read: false` sur le(s) doc(s) existant(s) au lieu de les ignorer.
- **Déployé** : `firebase deploy --only functions:resendOrderToDrivers`.

## 2. Nouvelle Cloud Function `cleanupOldLivreurNotifications` ✅ (déployé)

- Rien ne supprimait jamais les documents `livreurNotifications` (contrairement à `cleanupExpiredOffers`, spécifique aux courses taxi). Un livreur actif depuis des semaines accumulait des dizaines de docs `accepted == false` jamais nettoyés, qui pouvaient noyer les commandes du jour dans la limite de 20 résultats de la requête app.
- **Nouvelle CF planifiée** (toutes les heures) : supprime `rejected == true` (quel que soit l'âge) OU `accepted == false` + `createdAt` > 24h. Ne touche jamais `accepted == true` (historique).
- **Déployé** : `firebase deploy --only functions:cleanupOldLivreurNotifications`.

## 3. Purge manuelle Firestore (déblocage immédiat) ✅

- Livreur test « Kassim » (`Tm6gPoGzFJYxMyIInD8DwgCDL923`) : 71 docs `livreurNotifications`, dont 22 périmés (16 refusés + 6 en attente de plus de 24h) → supprimés directement via l'outil Firebase MCP pour débloquer le test en cours. 49 conservés (39 acceptés + 10 en attente récents).

## 4. `NotificationRepositoryImpl.kt` — tri avant limite ✅

- `observeAvailableNotifications()` faisait `.limit(20)` **sans** `.orderBy()` avant : Firestore renvoyait ses 20 premiers résultats dans un ordre non garanti. Avec des vieux documents accumulés, les commandes du jour pouvaient sortir du lot de 20.
- Fix : `.orderBy(CREATED_AT, DESCENDING)` ajouté avant `.limit()`.
- ⚠️ Nécessitera probablement un index composite Firestore (`userId`, `accepted`, `createdAt`) — le SDK donnera le lien de création au premier lancement si besoin.

## 5. Popup rouge « Course déjà prise » ✅

- **Cause du message « permission denied »** : la règle Firestore sur `orders` n'autorise la lecture d'une commande `ready` qu'au livreur assigné (ou tant que `deliveryDriverId == null`). Dès qu'un autre livreur accepte entre l'affichage de la carte et le clic, `transaction.get(orderRef)` est refusé côté règles **avant** que la logique « déjà prise » de l'app ait pu s'exécuter → message technique Firebase brut.
- **`data/model/AcceptOrderResult.kt`** : nouveau cas `AlreadyTaken`.
- **`data/remote/OrderRepositoryImpl.kt`** : `acceptOrder()` intercepte spécifiquement le `PERMISSION_DENIED` et le mappe sur `AlreadyTaken` (au lieu de le laisser remonter en erreur générique **et** se faire retenter inutilement par `withRetry`).
- **`ui/home/HomeViewModel.kt` / `HomeScreen.kt`** et **`ui/orders/NotificationViewModel.kt` / `AvailableOrdersScreen.kt`** : `AlertDialog` rouge « Course déjà prise » sur les deux écrans qui peuvent déclencher un accept (popup accueil + liste).

## 6. Règles Firestore — audit, pas de modification nécessaire

- Le fichier de règles réellement déployé (`Desktop\...\firestores regles unique\firestore_rules.rules`, seul fichier que le client déploie manuellement) contenait déjà tout ce qu'il fallait pour le livreur : lecture des commandes `ready` non assignées ouverte à tout livreur, clause self-assign complète (avec `driverEarnings`), et `livreurNotifications` acceptant `rejected`/`rejectedAt`. **Aucune modification apportée à ce fichier.**
- Un patch scopé (mêmes 3 changements) a été appliqué par erreur puis en partie laissé sur la copie obsolète du repo Git (`nomade_client/firestore.rules`, jamais déployée depuis ce repo) — sans effet sur la prod, juste une trace non commitée à nettoyer si besoin.

## 7. Fonctionnalité « Commandes disponibles » — parcours libre + auto-assignation ✅

- Avant : l'écran ne listait que les `livreurNotifications` personnelles du livreur → vide si la notif avait été ratée, expirée, ou jamais poussée.
- **`domain/repository/OrderRepository.kt` + `OrderRepositoryImpl.kt`** : nouvelle méthode `observeAvailableOrders()` (requête `orders` où `status == 'ready'`, pas de filtre séparé sur `deliveryDriverId` — un `ready` a toujours ce champ à `null` par construction). `acceptOrder()` accepte un `notificationId` vide (self-assign pur, ne touche pas `livreurNotifications` si aucune notif n'existe pour cette commande).
- **`ui/orders/NotificationViewModel.kt`** : fusionne notifications personnelles + commandes parcourues (dédoublonnage par `orderId`).
- **`ui/orders/AvailableOrdersScreen.kt`** : deux sections — « Vos offres » (inchangé, Accepter/Refuser) et « Autres commandes disponibles » (nouveau, carte simplifiée, Accepter uniquement).

## 8. Splash screen : fond orange → noir ✅

- `res/values/themes.xml` : `windowSplashScreenBackground` passé de `#FF6B00` à `#000000`. Logo inchangé.

## 9. Version bump + build release ✅

- `app/build.gradle.kts` : `versionCode` 9 → **10**, `versionName` 1.0.5 → **1.0.6**.
- `./gradlew :app:bundleRelease` → **BUILD SUCCESSFUL** (19 min, après plusieurs échecs par manque de RAM sur la machine — daemons Gradle en compétition avec d'autres process, résolu en fermant des applications).
- AAB généré : `app/build/outputs/bundle/release/app-release.aab` (23,64 Mo), signé, **pas encore uploadé sur Play Console**.

---

## Fichiers modifiés / créés (session du 1er–2 août)

| Fichier | Nature |
|---|---|
| `nomade_client/functions/index.js` | modifié — `resendOrderToDrivers` (fix dédup) + `cleanupOldLivreurNotifications` (créée) — **déployé** |
| `data/remote/NotificationRepositoryImpl.kt` | modifié (orderBy avant limit) |
| `data/model/AcceptOrderResult.kt` | modifié (`AlreadyTaken`) |
| `data/remote/OrderRepositoryImpl.kt` | modifié (catch PERMISSION_DENIED, `observeAvailableOrders`, self-assign sans notif) |
| `domain/repository/OrderRepository.kt` | modifié (`observeAvailableOrders`, `notificationId` optionnel) |
| `ui/home/HomeViewModel.kt` / `HomeScreen.kt` | modifié (dialog « déjà prise ») |
| `ui/orders/NotificationViewModel.kt` / `AvailableOrdersScreen.kt` | modifié (dialog « déjà prise » + parcours libre) |
| `res/values/themes.xml` | modifié (splash noir) |
| `app/build.gradle.kts` | modifié (versionCode 10, versionName 1.0.6) |
| `nomade_client/firestore.rules` | modifié **non commité, sans effet** (copie obsolète non déployée) |

## TODO

- [ ] Uploader `app-release.aab` sur la Play Console.
- [ ] Commit des changements (branche `fix/release-crash-r8-camera-v1.0.2`, toujours rien committé depuis le début).
- [ ] Décider si `nomade_client/firestore.rules` (copie repo) doit être nettoyée/synchronisée avec le fichier Desktop réellement déployé, pour éviter que l'écart ne se reproduise.
- [ ] Vérifier après quelques jours en prod si un index composite Firestore est réclamé dans les logs (app ou Cloud Function `cleanupOldLivreurNotifications`).
