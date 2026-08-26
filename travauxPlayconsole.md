# Travaux — Publication Play Console & correction crash AAB

> Récapitulatif de la session du 30 juin → 2 juillet 2026.
> App : **Velox Livreur** (`dj.nomade.velox_livreur`).

---

## 1. Problème initial

L'AAB uploadé en test (Play Console) **crashait systématiquement au lancement**, alors que la version debug fonctionnait. Symptôme classique « ça marche en debug, l'AAB crashe ».

### Cause racine (reproduite et prouvée sur appareil réel)

```
FATAL EXCEPTION: main
java.lang.RuntimeException: Unable to create application com.pairip.application.Application:
java.lang.NullPointerException: FirebaseCrashlytics component is not present.
   at com.example.velox_livreur.VeloxApp.onCreate(VeloxApp.kt:12)
```

- **AGP 9.1.1** active **R8 en full mode** par défaut (minification très agressive).
- R8 supprimait les `ComponentRegistrar` de Firebase (instanciés par réflexion via le manifest).
  Warning révélateur : `NoSuchMethodException: CrashlyticsRegistrar.<init> []`.
- Résultat : `FirebaseCrashlytics.getInstance()` ne trouve plus le composant → NPE → crash avant tout affichage.
- Le `proguard-rules.pro` ne couvrait que MapLibre.
- **PairIP** (`com.pairip.application.Application`) est juste l'enveloppe de protection ajoutée
  automatiquement par Google Play — **pas** la cause (crash reproduit sans PairIP en local).

---

## 2. Corrections appliquées

### a) `app/proguard-rules.pro` — règles R8 manquantes
```proguard
# Firebase — garder les ComponentRegistrar (sinon "component is not present")
-keep class * implements com.google.firebase.components.ComponentRegistrar { <init>(); }
-keep class com.google.firebase.components.ComponentRegistrar
-keep class com.google.firebase.crashlytics.** { *; }
-dontwarn com.google.firebase.**

# kotlinx.serialization — OrderItem @Serializable (dé)sérialisé via Json dans OrderEntity/Room
-keepattributes *Annotation*, InnerClasses
-dontnote kotlinx.serialization.**
-keepclassmembers class com.example.velox_livreur.** { *** Companion; }
-keepclasseswithmembers class com.example.velox_livreur.** {
    kotlinx.serialization.KSerializer serializer(...);
}
-keep class com.example.velox_livreur.data.model.**$$serializer { *; }
```

### b) Suppression de la permission CAMERA (risque Google + prompt inutile)
- `AndroidManifest.xml` : retrait de `<uses-permission android:name="android.permission.CAMERA" />`.
- `PermissionHelper.kt` : `CAMERA` retirée de `allRequired` (plus demandée au démarrage) ; `hasCameraPermission` supprimée.
- **Pourquoi c'est safe** : la prise de photo (profil) passe par `ActivityResultContracts.TakePicture()`,
  qui délègue à l'appli appareil-photo du **système** → aucune permission caméra nécessaire côté app.
  La photo de livraison (`completeDelivery(photoFile: File? = null)`) est optionnelle et non câblée en UI.

### c) `app/build.gradle.kts` — version
- `versionCode = 3` (le 1 crashait, le 2 était déjà utilisé sur Play)
- `versionName = "1.0.2"`

---

## 3. Vérifications faites (preuves)

- **Build release** local (`assembleRelease`) OK avec les nouvelles règles.
- **Reproduction** du crash exact avec l'ancien binaire (versionCode 1) sur appareil réel `172.20.10.6:5555`.
- **Après fix** : app se lance, `MainActivity` au premier plan, aucun crash, aucun registrar manquant.
- **Test fidèle de l'AAB** via **bundletool** (splits installés comme Play les livre) : versionCode 3, lancement OK.
- **Dump manifest de l'AAB** : `versionCode=3`, `versionName=1.0.2`, **aucune permission CAMERA**.
- **Signature** de l'AAB : `jar verified` (keystore `velox_release.keystore`).

Artefact final : `app/build/outputs/bundle/release/app-release.aab` (signé, versionCode 3).

---

## 4. Git

- Branche : **`fix/release-crash-r8-camera-v1.0.2`**
- Commit : `61638e9` — *Fix crash release/AAB au lancement + suppression permission CAMERA*
- Fichiers : `build.gradle.kts`, `proguard-rules.pro`, `AndroidManifest.xml`, `PermissionHelper.kt`
- **À décider** : fusion dans `master` et/ou `git push` (remote à confirmer).

---

## 5. Play Console — état & étapes

### Piste : alpha (test fermé) — passe par revue Google

**Check bloquant rencontré : « Missing sign-in details »**
- Cause : l'app est derrière un login (email + mot de passe) ; les reviewers doivent pouvoir se connecter.
- ✅ Fix : **Contenu de l'app → Accès à l'application (Sign-in details)** → « Yes » → fournir un compte de test.

**Compte de test fourni aux reviewers** (vérifié valide côté Firebase) :
- Email : `livreur22@live.fr`
- Mot de passe : `123456789`  ⚠️ *à changer après validation (mot de passe faible)*
- UID Firebase Auth : `ZJRNvXoNi1hrrxP37Mi452ag9SQ2` (compte actif, `disabled:false`)
- Doc `livreurs/ZJRNvXoNi1hrrxP37Mi452ag9SQ2` : `isActive:true`, profil complet ✅
- **Ne pas supprimer / ne pas désactiver ce compte** tant que l'app est en revue/publiée.

Instruction reviewer conseillée : app livreur (UI FR), se connecter avec les identifiants,
autoriser Localisation + Notifications, passer le statut « En ligne » ; liste de commandes vide = normal.

### Prochaine étape
→ **Envoyer la release en revue** (vérifier qu'aucun check rouge ne reste). Délai revue : quelques heures à ~2 jours.

---

## 6. Exigences compte personnel (à retenir)

- **Accès production** = **≥ 12 testeurs** opt-in au test fermé pendant **14 jours consécutifs**,
  puis bouton « Postuler pour la production » se débloque.
  - Le compteur démarre quand les 12 testeurs sont actifs, pas à l'upload.
  - Ne s'applique **pas** aux comptes organisation.
  - Ne bloque **que** la production ; le test interne/fermé fonctionne dès la revue passée.

- **Email vérification développeur Android** (reçu le 1er juil.) : purement informatif.
  Les 4 apps Play ont été enregistrées automatiquement. Actions supplémentaires seulement si
  distribution **hors** Play ou clés de signature externes. Deadline sept. 2026. **Sans rapport avec le crash.**

---

## 7. Checklist restante

- [ ] Fusionner `fix/release-crash-r8-camera-v1.0.2` dans `master` (+ push si remote)
- [ ] Envoyer la release alpha (versionCode 3) en revue
- [ ] Une fois approuvée : inscrire ≥ 12 testeurs au test fermé
- [ ] Laisser tourner 14 jours consécutifs
- [ ] Postuler pour la production
- [ ] Changer le mot de passe du compte de test `livreur22@live.fr`
- [ ] Toujours incrémenter `versionCode` (+1) à chaque upload (prochain = 4)
