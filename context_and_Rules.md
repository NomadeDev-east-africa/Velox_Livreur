# Velox Livreur — Firestore Interaction Report & Security Rules

Firebase Project ID : `nomade253-478a9`  
Auth : Firebase Auth email/password  
Généré depuis analyse du code source Kotlin (data/remote/, data/model/, core/utils/Constants.kt)

---

## 1. Schéma des collections

### Collection `livreurs`
Document ID = UID Firebase Auth du livreur

| Champ | Type | Obligatoire | Notes |
|---|---|---|---|
| `name` | String | ✅ | |
| `phone` | String | ✅ | |
| `email` | String | ❌ | |
| `photoUrl` | String | ❌ | |
| `vehicleType` | String | ✅ | `"moto"` ou `"velo"` |
| `licensePlate` | String | ✅ | |
| `vehicleBrand` | String | ❌ | |
| `vehicleModel` | String | ❌ | |
| `vehicleYear` | Number | ❌ | |
| `vehicleColor` | String | ❌ | |
| `isActive` | Boolean | ✅ | Compte actif |
| `isOnline` | Boolean | ✅ | En ligne |
| `isAvailable` | Boolean | ✅ | Disponible pour commande |
| `currentLocation` | GeoPoint | ❌ | Position GPS temps réel |
| `locationAccuracy` | Number | ❌ | Précision GPS en mètres |
| `currentOrderId` | String | ❌ | Livraison en cours |
| `totalDeliveries` | Number | ✅ | Compteur cumulé |
| `totalEarnings` | Number | ✅ | Gains cumulés en FDJ |
| `rating` | Number | ✅ | Note moyenne |
| `fcmToken` | String | ✅ | Token FCM pour notifications push |
| `fcmTokenUpdatedAt` | Timestamp | ✅ | |
| `createdAt` | Timestamp | ✅ | |
| `lastActiveAt` | Timestamp | ❌ | |
| `updatedAt` | Timestamp | ✅ | |

---

### Collection `orders`
Document ID = ID de commande (auto-généré côté restaurant)

| Champ | Type | Obligatoire | Notes |
|---|---|---|---|
| `status` | String | ✅ | `pending → accepted → preparing → ready → delivering → completed / cancelled` |
| `deliveryStatus` | String | ❌ | `going_to_restaurant → at_restaurant → picked_up → going_to_client → at_client → delivered / failed` |
| `userId` | String | ✅ | UID client |
| `userName` | String | ✅ | |
| `userPhone` | String | ✅ | |
| `restaurantId` | String | ✅ | |
| `restaurantName` | String | ✅ | |
| `restaurantAddress` | String | ✅ | |
| `restaurantLocation` | GeoPoint | ❌ | |
| `deliveryAddress` | String | ✅ | |
| `deliveryLocation` | GeoPoint | ✅ | |
| `items` | Array | ✅ | Liste d'`OrderItem` |
| `subtotal` | Number | ✅ | |
| `deliveryFee` | Number | ✅ | |
| `total` | Number | ✅ | |
| `notes` | String | ❌ | |
| `deliveryDriverId` | String | ❌ | UID livreur assigné |
| `deliveryDriverName` | String | ❌ | |
| `deliveryPhotoUrl` | String | ❌ | Photo preuve de livraison |
| `driverEarnings` | Number | ✅ | 400 FDJ fixé à l'acceptation |
| `assignedAt` | Timestamp | ❌ | |
| `pickedUpAt` | Timestamp | ❌ | |
| `deliveredAt` | Timestamp | ❌ | |
| `cancelledAt` | Timestamp | ❌ | |
| `cancelledBy` | String | ❌ | UID du livreur annulant |
| `cancellationReason` | String | ❌ | |
| `createdAt` | Timestamp | ✅ | |
| `updatedAt` | Timestamp | ✅ | |

---

### Collection `livreurNotifications`
Document ID = auto-généré

| Champ | Type | Obligatoire | Notes |
|---|---|---|---|
| `userId` | String | ✅ | UID livreur destinataire |
| `orderId` | String | ✅ | |
| `type` | String | ✅ | `"food_delivery"` |
| `title` | String | ✅ | |
| `body` | String | ✅ | |
| `read` | Boolean | ✅ | |
| `accepted` | Boolean | ✅ | |
| `rejected` | Boolean | ✅ | |
| `rejectedAt` | Timestamp | ❌ | |
| `createdAt` | Timestamp | ✅ | |
| `data` | Map | ✅ | Clés **snake_case** (voir ci-dessous) |

**Sous-map `data` (snake_case) :**

| Clé | Type |
|---|---|
| `order_type` | String |
| `restaurant_name` | String |
| `pickup_address` | String |
| `delivery_address` | String |
| `delivery_location` | GeoPoint |
| `customer_name` | String |
| `customer_phone` | String |
| `total` | Number |
| `estimated_distance` | String (optionnel) |
| `estimated_time` | String (optionnel) |

---

## 2. Opérations CRUD par collection

### `livreurs`

| Opération | Méthode | Champs écrits |
|---|---|---|
| READ | `getLivreur(uid)` | — lecture complète |
| READ | `observeLivreur(uid)` | — listener temps réel |
| UPDATE | `updateOnlineStatus` | `isOnline`, `updatedAt` |
| UPDATE | `updateAvailability` | `isAvailable`, `updatedAt` |
| UPDATE | `updateLocation` | `currentLocation`, `locationAccuracy`, `updatedAt` |
| UPDATE | `updateFcmToken` | `fcmToken`, `fcmTokenUpdatedAt`, `updatedAt` |
| UPDATE | `updateCurrentOrder` | `currentOrderId`, `updatedAt` |
| UPDATE | `setOfflineOnLogout` | `isOnline=false`, `isAvailable=false`, `currentOrderId=null`, `updatedAt` |
| UPDATE | `updateProfile` | `name`, `phone`, `vehicleType`, `licensePlate`, `vehicleBrand`, `vehicleModel`, `vehicleColor`, `vehicleYear`, `photoUrl`, `updatedAt` |
| CREATE | — | Jamais depuis l'app livreur |
| DELETE | — | Jamais |

### `orders`

| Opération | Méthode | Condition | Champs écrits |
|---|---|---|---|
| READ | `getOrder(orderId)` | `status=="ready"` OU `deliveryDriverId==uid` | — lecture complète |
| READ | `observeOrder(orderId)` | idem | — listener temps réel |
| READ | `observeActiveOrder(uid)` | `deliveryDriverId==uid` AND `status=="delivering"` | — |
| READ | `observeOrderHistory(uid)` | `deliveryDriverId==uid` AND `status=="completed"` | — |
| UPDATE | `acceptOrder` (transaction) | `status=="ready"` AND `deliveryDriverId==null` | `status`, `deliveryDriverId`, `deliveryDriverName`, `driverEarnings`, `assignedAt`, `updatedAt` |
| UPDATE | `markAsPickedUp` | livreur assigné | `deliveryStatus="picked_up"`, `pickedUpAt`, `updatedAt` |
| UPDATE | `completeDelivery` (batch) | livreur assigné | `status="completed"`, `deliveryStatus="delivered"`, `deliveredAt`, `deliveryPhotoUrl`, `updatedAt` |
| UPDATE | `cancelDelivery` (batch) | livreur assigné | `status="ready"`, `deliveryDriverId=null`, `deliveryDriverName=null`, `cancellationReason`, `cancelledBy`, `cancelledAt`, `updatedAt` |
| CREATE | — | Jamais depuis l'app livreur |
| DELETE | — | Jamais |

### `livreurNotifications`

| Opération | Méthode | Condition | Champs écrits |
|---|---|---|---|
| READ | `observeAvailableNotifications` | `userId==uid` AND `accepted==false` | — |
| UPDATE | `markAsRead` | `userId==uid` | `read=true`, `updatedAt` |
| UPDATE | `markAsAccepted` | `userId==uid` | `accepted=true`, `read=true`, `updatedAt` |
| UPDATE | `rejectNotification` | `userId==uid` | `rejected=true`, `rejectedAt`, `read=true`, `updatedAt` |
| CREATE | — | Jamais depuis l'app livreur (créées par Cloud Functions) |
| DELETE | — | Jamais |

---

## 3. Patterns d'accès

| Collection | Anonyme | Authentifié (autre) | Propriétaire |
|---|---|---|---|
| `livreurs` | ❌ | ❌ | ✅ lecture + écriture (champs limités) |
| `orders` | ❌ | ✅ lecture si `status=="ready"` | ✅ lecture + écriture si assigné |
| `livreurNotifications` | ❌ | ❌ | ✅ lecture + mise à jour `read/accepted/rejected` |

---

## 4. Transactions & Batch writes

### Transaction atomique — `acceptOrder()`
Annule si `status != "ready"` ou `deliveryDriverId != null`

```
orders/{orderId}
  status          → "delivering"
  deliveryDriverId → uid
  deliveryDriverName → name
  driverEarnings  → 400
  assignedAt      → now
  updatedAt       → now

livreurNotifications/{notifId}
  accepted        → true
  read            → true
  updatedAt       → now

livreurs/{uid}
  isAvailable     → false
  currentOrderId  → orderId
  updatedAt       → now
```

### Batch write — `completeDelivery()`
```
orders/{orderId}
  status          → "completed"
  deliveryStatus  → "delivered"
  deliveredAt     → now
  deliveryPhotoUrl → url (optionnel)
  updatedAt       → now

livreurs/{uid}
  isAvailable     → true
  currentOrderId  → null
  totalDeliveries → +1
  totalEarnings   → +400
  updatedAt       → now
```

### Batch write — `cancelDelivery()`
```
orders/{orderId}
  status             → "ready"
  deliveryDriverId   → null
  deliveryDriverName → null
  cancellationReason → raison
  cancelledBy        → uid
  cancelledAt        → now
  updatedAt          → now

livreurs/{uid}
  isAvailable     → true
  currentOrderId  → null
  updatedAt       → now
```

---

## 5. Requêtes composites

| Query | Collection | Filtres | Ordre | Limite |
|---|---|---|---|---|
| Notifications disponibles | `livreurNotifications` | `userId==uid` AND `accepted==false` | `createdAt` desc (client) | 20 |
| Commande active | `orders` | `deliveryDriverId==uid` AND `status=="delivering"` | — | 1 (first) |
| Historique | `orders` | `deliveryDriverId==uid` AND `status=="completed"` | `createdAt` desc | 50 |

**Index composites requis dans Firestore :**
- `livreurNotifications` : `userId ASC` + `accepted ASC` + `createdAt DESC`
- `orders` : `deliveryDriverId ASC` + `status ASC` + `createdAt DESC`

---

## 6. Firebase Security Rules — Production

```javascript
rules_version = '2';
service cloud.firestore {
  match /databases/{database}/documents {

    function isAuth() {
      return request.auth != null;
    }

    function uid() {
      return request.auth.uid;
    }

    // ── livreurs ───────────────────────────────────────────────────────────────
    match /livreurs/{livreurId} {
      allow read: if isAuth() && uid() == livreurId;

      allow update: if isAuth()
        && uid() == livreurId
        && request.resource.data.diff(resource.data).affectedKeys().hasOnly([
             'isOnline', 'isAvailable', 'currentLocation', 'locationAccuracy',
             'fcmToken', 'fcmTokenUpdatedAt', 'currentOrderId',
             'name', 'phone', 'vehicleType', 'licensePlate',
             'vehicleBrand', 'vehicleModel', 'vehicleColor', 'vehicleYear',
             'photoUrl', 'updatedAt', 'lastActiveAt',
             'totalDeliveries', 'totalEarnings', 'rating'
           ]);

      allow create, delete: if false;
    }

    // ── orders ─────────────────────────────────────────────────────────────────
    match /orders/{orderId} {
      // Lecture : commande disponible (ready) OU assignée au livreur connecté
      allow read: if isAuth()
        && (resource.data.status == 'ready'
            || resource.data.deliveryDriverId == uid());

      // Écriture : status==ready (acceptation) OU livreur déjà assigné
      allow update: if isAuth()
        && (resource.data.status == 'ready'
            || resource.data.deliveryDriverId == uid())
        && request.resource.data.diff(resource.data).affectedKeys().hasOnly([
             'status', 'deliveryStatus',
             'deliveryDriverId', 'deliveryDriverName', 'driverEarnings',
             'assignedAt', 'pickedUpAt', 'deliveredAt',
             'deliveryPhotoUrl', 'cancellationReason',
             'cancelledBy', 'cancelledAt', 'updatedAt'
           ]);

      allow create, delete: if false;
    }

    // ── livreurNotifications ───────────────────────────────────────────────────
    match /livreurNotifications/{notifId} {
      allow read: if isAuth() && resource.data.userId == uid();

      allow update: if isAuth()
        && resource.data.userId == uid()
        && request.resource.data.diff(resource.data).affectedKeys().hasOnly([
             'read', 'accepted', 'rejected', 'rejectedAt', 'updatedAt'
           ]);

      allow create, delete: if false;
    }

    // ── tout le reste : refusé par défaut ─────────────────────────────────────
    match /{document=**} {
      allow read, write: if false;
    }
  }
}
```

### Déploiement
```bash
# Via Firebase CLI
firebase deploy --only firestore:rules

# Ou manuellement :
# Firebase Console → nomade253-478a9 → Firestore → Rules → Publier
```
