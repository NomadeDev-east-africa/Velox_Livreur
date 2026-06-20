# Velox Livreur — Checklist Prêt pour Production

**Projet** : Velox Livreur (app livreur Android)  
**Firebase Project ID** : `nomade253-478a9`  
**Application ID** : `dj.nomade.velox_livreur`  
**Date de revue** : 2026-05-17  

---

## COMMANDES À EXÉCUTER (dans l'ordre)

### 1. Nettoyer l'historique git (clé API exposée)
```powershell
git add .gitignore
git commit --amend --no-edit
git push --force origin master
```

### 2. Committer les corrections de code
```powershell
git add app/build.gradle.kts `
  app/src/main/java/com/example/velox_livreur/data/remote/NotificationRepositoryImpl.kt `
  app/src/main/java/com/example/velox_livreur/data/remote/OrderRepositoryImpl.kt `
  app/src/main/java/com/example/velox_livreur/data/remote/StorageRepositoryImpl.kt `
  app/src/main/java/com/example/velox_livreur/domain/repository/StorageRepository.kt `
  app/src/main/java/com/example/velox_livreur/ui/active/DeliveryViewModel.kt
git commit -m "fix: security and atomicity corrections from code review"
git push origin master
```

---

## CORRECTIONS APPLIQUÉES (code)

| Fichier | Correction |
|---|---|
| `.gitignore` | `google-services.json` exclu définitivement |
| `OrderRepositoryImpl.kt` | Double `trySend` supprimé dans `observeOrder` |
| `OrderRepositoryImpl.kt` | `completeDelivery` : batch → **transaction** avec vérification du statut |
| `OrderRepositoryImpl.kt` | `cancelDelivery` : batch → **transaction** avec vérification du driver |
| `NotificationRepositoryImpl.kt` | Filtre `rejected=false` déplacé côté Firestore (moins de lectures) |
| `build.gradle.kts` | `signingConfigs` protégé si `keystore.properties` absent (fix CI) |
| `StorageRepository.kt` | Ajout de `deletePhoto()` dans l'interface |
| `StorageRepositoryImpl.kt` | Implémentation de `deletePhoto()` via Firebase Storage |
| `DeliveryViewModel.kt` | Nettoyage de la photo orpheline si la transaction Firestore échoue |

---

## ACTIONS MANUELLES OBLIGATOIRES

### Sécurité Firebase (URGENT — clé déjà exposée sur GitHub)
1. Aller sur [Firebase Console](https://console.firebase.google.com) → Project Settings → General
2. Sous **Your apps** → API key → **Restrict key** → limiter au package `dj.nomade.velox_livreur`
3. Ou régénérer complètement la clé si le dépôt est public

### Firestore Security Rules (OBLIGATOIRE avant production)
Déployer les règles suivantes dans la console Firebase → Firestore → Rules :

```javascript
rules_version = '2';
service cloud.firestore {
  match /databases/{database}/documents {

    // Livreurs : lecture/écriture uniquement sur son propre document
    match /livreurs/{livreurId} {
      allow read, write: if request.auth != null && request.auth.uid == livreurId;
    }

    // Commandes : lecture si livreur authentifié, écriture uniquement sur ses propres champs
    match /orders/{orderId} {
      allow read: if request.auth != null;
      allow update: if request.auth != null
        && request.auth.uid == resource.data.deliveryDriverId;
    }

    // Notifications : lecture/écriture uniquement sur ses propres notifications
    match /livreurNotifications/{notifId} {
      allow read, write: if request.auth != null
        && request.auth.uid == resource.data.userId;
    }
  }
}
```

### Firebase Storage Rules
```javascript
rules_version = '2';
service firebase.storage {
  match /b/{bucket}/o {
    // Photos de profil : livreur peut lire/écrire son dossier
    match /livreurs/{livreurId}/{allPaths=**} {
      allow read, write: if request.auth != null && request.auth.uid == livreurId;
    }
    // Photos de livraison : tout livreur authentifié peut écrire
    match /delivery_photos/{allPaths=**} {
      allow read: if request.auth != null;
      allow write: if request.auth != null;
    }
  }
}
```

### Keystore de signature
- Créer `keystore.properties` à la racine (ne pas committer) :
```
storeFile=chemin/vers/velox.keystore
storePassword=MOT_DE_PASSE
keyAlias=velox_key
keyPassword=MOT_DE_PASSE_CLE
```

### Serveur de routing (OSRM)
- Remplacer `router.project-osrm.org` (serveur de démo, sans garantie) par :
  - Une instance OSRM auto-hébergée, ou
  - L'API Google Maps Directions (nécessite clé), ou
  - L'API GraphHopper

---

## POINTS RESTANTS (non bloquants pour V1)

| Priorité | Action |
|---|---|
| Moyen terme | Distinguer erreurs retryables vs non-retryables dans `withRetry` |
| Moyen terme | Remplacer `HttpURLConnection` dans `DeliveryViewModel` par un repository dédié |
| Moyen terme | Supprimer la lecture Firestore inutile dans `updateFcmToken` |
| Long terme | Écrire des tests unitaires (`acceptOrder`, `resolvePhase`, `withRetry`) |
| Long terme | Aligner le package source `com.example.velox_livreur` avec l'`applicationId` `dj.nomade.velox_livreur` |

---

## CHECKLIST FINALE AVANT RELEASE

- [ ] Clé API Firebase restreinte ou régénérée
- [ ] `google-services.json` retiré de l'historique git (`git push --force`)
- [ ] Firestore Security Rules déployées
- [ ] Firebase Storage Rules déployées
- [ ] `keystore.properties` créé et `keystore` signé
- [ ] Build release testé (`./gradlew assembleRelease`)
- [ ] App testée sur device physique (GPS, notifications FCM, photos)
- [ ] Crashlytics vérifié (aucun crash au démarrage)
