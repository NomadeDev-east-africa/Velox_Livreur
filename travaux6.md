# Travaux — Session du 23 août 2026

Branche : `fix/release-crash-r8-camera-v1.0.2` (toujours non commitée depuis le début).

Point de départ : reprise du chantier après la session du 1er–2 août (`travauxApresPublication.md`).
Le code contenait déjà, non documenté, du travail supplémentaire (son de notification `orders_v2`,
`FcmTokenSynchronizer`, versionCode 11) — cette session documente ce travail et ajoute la navigation
plein écran.

---

## 1. Channel de notification personnalisé `velox_orders_v2` ✅ (déjà en place, documenté ici)

Reproduit le correctif décrit dans `PROMPT_APP_RESTAURANT.md` (rédigé pour l'app restaurant, en
s'appuyant sur ce qui avait été fait ici côté livreur) :

- **`res/raw/new_order.mp3`** : son de notification (≤ 5 s).
- **`core/utils/NotificationHelper.kt`** : `ensureChannels()` supprime l'ancien channel `orders`
  (son immuable après création) et crée `orders_v2`/`velox_orders_v2` avec `setSound(...)` sur le
  fichier `res/raw`.
- **`VeloxApp.kt`** : `ensureChannels()` appelé dans `onCreate()` — obligatoire pour le cas où un
  message FCM à payload `notification` arrive app **tuée** : c'est alors le SDK Firebase qui
  affiche la notification lui-même (jamais `onMessageReceived()`), et le channel doit déjà exister.
- **`AndroidManifest.xml`** : meta-data `default_notification_channel_id` → `@string/default_notification_channel_id`.
- **`strings.xml`** : `default_notification_channel_id = "velox_orders_v2"` (source de vérité
  unique, référencée par le manifest et par le code Kotlin).

**Why** : sans le meta-data + channel pré-créé, une notification reçue app tuée retombe sur le
channel de secours de Firebase → son système par défaut, malgré le payload `sound`/`channelId`
envoyé par la Cloud Function.

## 2. `FcmTokenSynchronizer` — resynchronisation du token FCM au démarrage ✅ (déjà en place, documenté ici)

- **Nouveau `core/utils/FcmTokenSynchronizer.kt`** (singleton Hilt) :
  - `syncCurrentToken()` : lit le token FCM courant (`FirebaseMessaging.token`), le compare/écrit
    dans `livreurs/{uid}.fcmToken`. Fallback hors ligne : rejoue le dernier token connu sauvegardé
    localement (`AppPreferences.pendingFcmToken()`).
  - `onTokenRefreshed(token)` : appelé depuis `onNewToken` — sauvegarde locale d'abord (au cas où
    Firestore serait injoignable ou aucune session active), puis persistance.
- **`MainActivity.onCreate()`** : `lifecycleScope.launch { tokenSynchronizer.syncCurrentToken() }`.
- **`core/utils/AppPreferences.kt`** : nouveau champ `pendingFcmToken` (DataStore).

**Why** : Android ne garantit pas la livraison de `onNewToken` (données effacées, restauration de
sauvegarde, mise à jour Play Services, token expiré côté FCM…). Sans resynchronisation au
démarrage, le token en base devient obsolète et le livreur ne reçoit plus rien jusqu'à une
reconnexion manuelle.

## 3. AD_ID déclarée explicitement ✅ (déjà en place, documenté ici)

- **`AndroidManifest.xml`** : `com.google.android.gms.permission.AD_ID` ajoutée (firebase-analytics
  l'utilise ; sans elle, l'identifiant publicitaire est mis à zéro sur Android 13+). Correspond à la
  déclaration Play Console « Identifiant publicitaire = Oui, raison Analytics » (cf. `correctionApresRejet.md`).

## 4. Version bump

- `app/build.gradle.kts` : `versionCode` 10 → 11 → **12** (11 rejeté par Play Console : « Version
  code 11 has already been used » — déjà consommé par un upload antérieur, cf. règle notée dans
  `correctionApresRejet.md` : un versionCode est grillé dès l'upload même si la release est ensuite
  supprimée), `versionName` 1.0.6 → **1.0.8**.

## 5. Navigation plein écran (livreur → client) ✅ nouveau, cette session

**Demande** : le bouton « Naviguer » sur l'écran de livraison n'ouvrait qu'une carte agrandie
(360dp, toujours une *card* dans la colonne scrollable) — pas assez d'espace pour bien suivre la
route tracée.

- **`ui/active/DeliveryScreen.kt`** :
  - `DeliveryMap` (mode normal, hauteur fixe 220dp) : le bouton **Naviguer** ne fait plus que
    déclencher `isNavigating = true` — il ne gère plus lui-même un état "suivi inline".
  - **Nouveau composable `FullScreenNavigationMap`** : remplace entièrement le contenu de l'écran
    quand `isNavigating` est vrai — `VeloxMap` en `fillMaxSize()`, `TopAppBar` masquée (le
    `Scaffold` n'affiche plus de topBar dans ce mode), overlay haut (bouton fermer ✕ + appeler le
    client) et overlay bas (adresse de livraison + bouton **Livraison terminée**), tous deux sur un
    scrim noir semi-transparent pour rester lisibles quel que soit le fond de carte (thème clair/sombre).
  - `isNavigating` est maintenant hissé au-dessus du `Scaffold` (au lieu d'être déclaré dans le
    contenu) pour piloter à la fois l'affichage de la `TopAppBar` et le contenu plein écran.
  - Comportement inchangé : navigation disponible uniquement en phase `DELIVERING`, réinitialisée
    automatiquement si la phase change (`LaunchedEffect(uiState.phase)`).

**Why** : donner au livreur une vue complète du trajet pendant le suivi actif, au lieu d'une
carte partielle mêlée à des infos secondaires (résumé commande, etc.) qui n'ont plus d'utilité une
fois la navigation lancée.

## État de compilation

`./gradlew :app:compileDebugKotlin` → **BUILD SUCCESSFUL** après le changement de navigation plein écran.

## Fichiers modifiés / créés (cumulé, non commité depuis le début de la branche)

| Fichier | Nature |
|---|---|
| `core/utils/FcmTokenSynchronizer.kt` | **créé** (session précédente, documenté ici) |
| `core/utils/NotificationHelper.kt` | modifié — channel `velox_orders_v2` + son |
| `core/utils/AppPreferences.kt` | modifié — `pendingFcmToken` |
| `VeloxApp.kt` | modifié — `ensureChannels()` dans `onCreate()` |
| `MainActivity.kt` | modifié — `tokenSynchronizer.syncCurrentToken()` au démarrage |
| `AndroidManifest.xml` | modifié — `default_notification_channel_id`, `AD_ID` |
| `res/values/strings.xml` | modifié — `default_notification_channel_id` |
| `app/build.gradle.kts` | modifié — versionCode 11, versionName 1.0.7 |
| `ui/active/DeliveryScreen.kt` | modifié — navigation plein écran (`FullScreenNavigationMap`) |

## TODO (session du 23 août — soldé le 26 août, voir plus bas)

- [ ] Tester sur device : bouton **Naviguer** en phase `DELIVERING` → carte plein écran, bouton
  fermer (✕) retourne à l'écran normal, bouton appel fonctionne, **Livraison terminée** complète la
  course depuis le mode plein écran.
- [ ] Vérifier le son `orders_v2` sur un appareil n'ayant **jamais eu l'app installée** (le piège
  documenté dans `PROMPT_APP_RESTAURANT.md` : le son d'un channel existant est immuable — un
  appareil de test ayant déjà l'ancien channel `orders` faussera le test).
- [x] Committer l'ensemble des changements de la branche → fait le 26 août, commit `33e8cb8`.
- [x] Rebuild + upload — voir session du 26 août ci-dessous (versionCode 12 jamais uploadé, on est
  passé directement par 13 puis 14).

---

# Session du 26 août 2026

Branche : `fix/release-crash-r8-camera-v1.0.2`, poursuite directe de la session précédente.

## 1. Commit du travail accumulé ✅

Tout le travail de la session du 23 août (channel `orders_v2`, `FcmTokenSynchronizer`, `AD_ID`,
navigation plein écran) était encore non commité depuis `61638e9`. Constat fait en creusant un bug
signalé sur le livreur **Kassim Issack** : `versionCode`/`versionName` du dernier commit (`61638e9`)
étaient encore à **3 / 1.0.2**, alors que le working tree était à **13 / 1.0.9** — dix versions de
travail jamais livrées à un seul appareil réel. Commit `33e8cb8` (39 fichiers), en excluant
volontairement :
- `.claude/settings.local.json` — contenait un mot de passe de keystore en clair
  (`storepass Velox2025`) ajouté à l'historique de permissions ; **non commité, à traiter séparément
  (rotation du mot de passe recommandée)**.
- `hs_err_pid26280.log` — dump de crash JVM local sans intérêt.

## 2. Bug « Kassim ne voit plus les commandes disponibles » — deuxième cause distincte ✅

Signalement initial confondu avec le bug de filtre `NotificationRepositoryImpl` déjà corrigé
(Travaux 8, `travaux5.md`, livré dans `33e8cb8`). Après vérification directe de la prod (Firestore,
via `firebase-mcp` en CLI — le serveur MCP timeout systématiquement côté Claude Code depuis le 23
août, cause probable : contention réseau au démarrage des ~9 serveurs MCP configurés globalement),
**deuxième bug, indépendant** :

- `livreurs/{Kassim}.currentOrderId` restait rempli (`"9Hl42hV9Cm9QcV2ISmis"`) alors que
  `isAvailable = true` — `Livreur.canAcceptOrders` (`isActive && isOnline && isAvailable &&
  currentOrderId == null`) bloqué à `false` en permanence.
- La commande en question avait `status: "cancelled"` mais **aucun** champ `cancelledBy` /
  `cancellationReason` / `cancelledAt`, et `deliveryDriverId` toujours présent — signature qui ne
  correspond à AUCUN chemin de code connu (`OrderRepositoryImpl.cancelDelivery()` passe à `"ready"`
  et libère le livreur en transaction atomique ; les `cancelOrder()` client/resto ajoutent toujours
  `cancelledBy`/`cancellationReason`).
- Cause trouvée : `NOMADE_ADMIN_COMPLETE/lib/screens/orders/orders_screen.dart` (panel admin web),
  fonction `_confirmCancel` (~ligne 567) — écrit `{status: 'cancelled', updatedAt: ...}` sur `orders`
  et **ne touche jamais** `livreurs/{driverId}`. Explique aussi pourquoi `cleanupStuckOrders`
  (cloud function programmée) ne rattrapait rien : elle ne surveille que `status == "delivering"`,
  déjà passé à `"cancelled"` par l'action admin avant son passage.

**Correctifs appliqués :**
1. Kassim débloqué immédiatement en prod (`currentOrderId → null`, écriture directe Firestore).
2. Nouvelle Cloud Function **`onOrderCancelledReleaseDriver`** ajoutée à
   `nomade_client/functions/index.js` (trigger `onDocumentUpdated` sur `orders/{orderId}`) : libère
   automatiquement `livreurs/{driverId}` dès qu'une commande passe à `"cancelled"` avec un
   `deliveryDriverId` encore attaché, quelle que soit la source de l'annulation (panel admin, app
   client/resto, futur code). **Déployée** (`europe-west1`, Node.js 24, 2nd Gen).
3. Prompt de correctif généré dans `NOMADE_ADMIN_COMPLETE/PROMPT_FIX_CANCEL_LIBERE_LIVREUR.md`
   (à soumettre à un agent Claude Code sur ce projet — pas encore appliqué) : corriger
   `_confirmCancel` pour libérer le livreur en même temps que l'annulation (batch/transaction),
   défense en profondeur en plus du trigger serveur.

## 3. Bug perf — flood logcat `gralloc4` ✅

Signalé via une analyse de logcat (app `dj.nomade.velox_livreur`) : des dizaines de milliers de
lignes `gralloc4: @set_metadata: update dataspace` toutes les ~15 ms tant que l'app est ouverte.

Cause trouvée dans **`ui/home/tabs/HomeTab.kt`** : 3 `rememberInfiniteTransition`
(`slowPulse`/`fastPulse`/`radarPulse`) tournaient en continu à 60 fps sans aucune condition, tant
que l'écran d'accueil est composé — en particulier `RadarCanvas` ("RADAR DE ZONE"), toujours affiché
à l'écran, se redessinait à chaque frame même livreur **hors ligne**. ~16 ms/frame correspond
exactement à l'intervalle observé dans le log.

**Correctif** : les 3 animations ne tournent plus que si `isOnline == true` (valeurs statiques
sinon). Sans risque de régression visuelle : `isAvailable` ne peut jamais être `true` si `isOnline`
est `false` (forcé par `HomeViewModel`), donc aucune carte "active" ne peut se retrouver privée de
son pulse.

## 4. Version bumps

- `versionCode` 13 → **14**, `versionName` 1.0.9 → **1.0.10** : Play Console a rejeté l'upload de la
  13 (« Version code 13 has already been used ») — même piège que la 11 documenté dans
  `correctionApresRejet.md`, un versionCode est grillé dès l'upload même si la release est ensuite
  supprimée.

## Commits de la session

| Commit | Contenu |
|---|---|
| `33e8cb8` | Rattrapage du travail accumulé (notifications v2, FcmTokenSynchronizer, nav plein écran, versionCode 13) |
| `61cfec7` | Fix flood gralloc4 (`HomeTab.kt`) |
| `27eef72` | Bump versionCode 13 → 14 |

## État de compilation / build

`./gradlew :app:compileDebugKotlin` → BUILD SUCCESSFUL.
`./gradlew bundleRelease` → BUILD SUCCESSFUL, `app-release.aab` généré (versionCode 14 / 1.0.10).

## TODO

- [ ] Uploader `app-release.aab` (versionCode 14) sur Play Console.
- [ ] Soumettre `PROMPT_FIX_CANCEL_LIBERE_LIVREUR.md` à un agent sur `NOMADE_ADMIN_COMPLETE` pour
  corriger `_confirmCancel` (et vérifier `taxi_rides_screen.dart` pour le même pattern côté VTC).
- [ ] Faire tourner le mot de passe du keystore release (`Velox2025`, actuellement en clair dans
  `.claude/settings.local.json`, jamais commité mais à ne pas laisser traîner).
- [ ] Confirmer avec Kassim que les commandes disponibles réapparaissent bien en prod.
- [ ] Nettoyer `hs_err_pid26280.log` (débris, jamais commité).
