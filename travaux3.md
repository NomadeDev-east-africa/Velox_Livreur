# Travaux3 — Session résumé

## 1. Bouton "Vider commandes obsolètes" (AvailableOrders)

**Fichiers modifiés :**
- `ui/orders/NotificationViewModel.kt`
- `ui/orders/AvailableOrdersScreen.kt`

**Ce qui a été fait :**
- Ajout de `isClearingStale: Boolean = false` dans `NotificationUiState`
- Ajout de la fonction `clearStaleNotifications()` : itère les notifications, appelle `orderRepository.getOrder()` pour chacune, rejette celles dont la commande est null / status != READY / deliveryDriverId != null
- Dans `AvailableOrdersScreen`, ajout d'un bouton `ClearAll` dans le `TopAppBar` (visible seulement si la liste n'est pas vide, affiche un spinner pendant le nettoyage)

---

## 2. Map DeliveryScreen — Pin GPS livreur + icône client + route

**Fichiers modifiés :**
- `ui/active/DeliveryViewModel.kt`
- `ui/active/DeliveryScreen.kt`

**Ce qui a été fait :**

### DeliveryViewModel
- Ajout de `driverLocation` et `routePoints` dans `DeliveryUiState`
- Injection de `LocationHelper` via Hilt
- Ajout de `startLocationLoop()` : boucle infinie qui récupère le GPS toutes les `AppConfig.GPS_UPDATE_INTERVAL_SECONDS` secondes
- Ajout de `fetchRoute()` : appel OSRM (`router.project-osrm.org/route/v1/driving/`) sur `Dispatchers.IO` via `HttpURLConnection`, parse le GeoJSON et stocke les `routePoints`
- Dans `observeOrder()` : recalcul de la route quand la phase change

### DeliveryScreen
- Pin vert livreur : dessiné via Canvas Android (cercle NeonGreen `#39FF14`, bordure sombre, anneau blanc + point central)
- Icône client : dessinée via Canvas Android (cercle orange `#FF8C00`, tête + arc de corps en blanc)
- Route bleue (`#1976D2`) tracée avec `Polyline` OSMDroid entre la position du livreur et la destination (restaurant ou client selon la phase)
- Map centrée sur la position du livreur en temps réel

---

## 3. Nom et numéro de téléphone du client dans DeliveryScreen

**Fichiers modifiés :**
- `ui/active/DeliveryScreen.kt`

**Ce qui a été fait :**
- Phase `GOING_TO_RESTAURANT` : affiche maintenant `RestaurantCard` ET `ClientInfoCard` simultanément
- Ajout du composable `ClientInfoCard` : affiche le nom du client, son numéro de téléphone avec icône Call, et un bouton bleu pour appeler directement
- Phase `DELIVERING` : `CustomerCard` enrichi avec une ligne numéro de téléphone (icône + numéro)

---

## 4. Bug statistiques — Gains semaine > gains mois

**Fichier modifié :**
- `ui/history/HistoryTab.kt`

**Cause :** `weekStart` utilisait `set(Calendar.DAY_OF_WEEK, firstDayOfWeek)` qui pointait sur le lundi de la semaine calendaire courante. En milieu de mois (ex: vendredi 2 mai), ce lundi (28 avril) tombait avant le `monthStart` (1er mai), donc des commandes de fin avril apparaissaient dans "Semaine" mais pas dans "Mois".

**Fix :** Remplacement par des fenêtres glissantes :
- `weekStart` = maintenant - 7 jours
- `monthStart` = maintenant - 30 jours

Garantit l'invariant mathématique : `gains_30j ≥ gains_7j ≥ gains_aujourd'hui`.

---

## 5. UI overflow — barre de navigation + barre de statut

**Fichier modifié :**
- `ui/home/HomeScreen.kt`

**Cause :** `enableEdgeToEdge()` dans `MainActivity` fait que l'app dessine derrière les barres système Android. Les composables custom `CockpitTopAppBar` et `CockpitBottomNav` n'avaient aucune gestion des insets.

**Fix :**
- `CockpitTopAppBar` : ajout de `.statusBarsPadding()` sur le modifier du Row
- `CockpitBottomNav` : ajout de `.navigationBarsPadding()` sur le modifier du Row

---

## 6. Bug doublons — même commande reçue 2 fois

**Fichier modifié :**
- `data/remote/NotificationRepositoryImpl.kt`

**Cause :** Deux systèmes backend écrivent simultanément dans `livreurNotifications` pour le même `(livreurId, orderId)` :
- "Type 2" (sans emoji, avec `livreurName`) créé à T+0
- "Type 1" (avec emoji `🍽️`, sans `livreurName`) créé à T+4-5 secondes
Les deux ont `accepted: false` donc les deux remontent dans la liste.

**Fix :** Ajout de `.distinctBy { it.orderId }` dans le pipeline de `observeAvailableNotifications()`, après le tri par `createdAt` DESC — garde la notification la plus récente par commande et élimine le doublon.

---

## Collections Firebase utilisées

| Constante | Valeur Firebase |
|-----------|----------------|
| `LIVREUR_NOTIFICATIONS` | `livreurNotifications` |
| `LIVREURS` | `livreurs` |
| `ORDERS` | `orders` |
