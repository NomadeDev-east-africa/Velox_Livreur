# Corrections après rejets Google Play

> Session du **27–28 juillet 2026**.
> App : **Velox Livreur** (`dj.nomade.velox_livreur`) — branche `fix/release-crash-r8-camera-v1.0.2`.
> Aboutissement : **AAB versionCode 8 uploadée et soumise en revue** le 28 juillet 2026.

---

## 1. Les trois rejets reçus

| # | Intitulé Google | Version visée |
|---|---|---|
| 1 | *Issues with submitted video* | versionCode 4 (1.0.3) |
| 2 | *Missing Prominent Disclosure* | versionCode 4 (1.0.3) |
| 3 | *Invalid Data safety form* | déclaration |

---

## 2. Rejets 1 & 2 — une seule cause racine

### Le diagnostic

`ACCESS_BACKGROUND_LOCATION` était **déclarée dans le manifest mais jamais demandée ni utilisée** :

- `PermissionHelper.kt:11-14` — `locationPermissions` ne contient que `ACCESS_FINE_LOCATION` et
  `ACCESS_COARSE_LOCATION`. La permission background n'était réclamée nulle part à l'exécution,
  donc jamais accordée par Android. Elle était **inerte depuis le début**.
- Le suivi GPS repose sur `LocationForegroundService` (`foregroundServiceType="location"`),
  démarré depuis `HomeViewModel.kt:161` quand le livreur passe DISPONIBLE — donc **depuis le
  premier plan**.

**Point clé** : un foreground service de type `location` lancé alors que l'app est visible
continue de recevoir la position en arrière-plan (écran éteint compris) avec la seule
autorisation « pendant l'utilisation ». `ACCESS_BACKGROUND_LOCATION` n'a jamais été nécessaire.

### Pourquoi ça bloquait

Google voyait la permission déclarée → exigeait une *prominent disclosure* **et** une vidéo la
démontrant → ni l'une ni l'autre ne pouvaient exister, la fonctionnalité n'existant pas. Les deux
mails décrivaient le même mur.

### Le correctif

`AndroidManifest.xml` — permission supprimée, avec garde-fou contre le manifest merger :

```xml
<uses-permission
    android:name="android.permission.ACCESS_BACKGROUND_LOCATION"
    tools:node="remove" />
```

**Aucun changement de comportement** : le suivi GPS démarre, continue en arrière-plan et s'arrête
exactement comme avant.

---

## 3. Rejet 3 — données transmises non déclarées

*« We detected user data transmitted off devices that you have not disclosed. »*
L'analyse de Google est automatisée : elle observe le trafic réseau réel de l'app.

### Ce qui sortait sans être déclaré

| Source | Destinataire | Données |
|---|---|---|
| `DeliveryViewModel.kt:140-143` | `router.project-osrm.org` | **Coordonnées GPS du livreur + coordonnées de livraison du client** |
| `VeloxMap.kt:63-66` | `basemaps.cartocdn.com` | Zone de carte consultée, adresse IP |
| `firebase-analytics` | Google | Advertising ID, App Instance ID, vues d'écran, sessions |

Le cas OSRM est le plus lourd : la position du livreur **et** l'adresse du client partent en clair
vers un serveur tiers à chaque calcul d'itinéraire.

### Le correctif

- **Data safety** : `Precise location` et `Approximate location` passent en **Shared ✅**
  (elles n'étaient déclarées que `Collected`).
- **Politique de confidentialité §4** : ajout d'OSRM et CARTO à la liste des destinataires.

---

## 4. Fichiers modifiés

| Fichier | Modification |
|---|---|
| `app/src/main/AndroidManifest.xml` | `ACCESS_BACKGROUND_LOCATION` retirée (`tools:node="remove"`) · `com.google.android.gms.permission.AD_ID` déclarée explicitement |
| `app/build.gradle.kts` | `versionCode` 4 → 8 · `firebase-analytics` retiré puis réintégré |
| `POLITIQUE_DE_CONFIDENTIALITE.md` | §2.3 (localisation), §2.5 (technique), §3 (base légale), §4 (partage), §6 (permissions) |

La politique annonçait encore `ACCESS_BACKGROUND_LOCATION`, `CAMERA` et `READ_MEDIA_IMAGES` —
trois permissions que l'app n'a plus. Un reviewer qui compare la politique au binaire y voit un
écart, motif de rejet à part entière.

---

## 5. Historique des versions

| versionCode | Contenu | Sort |
|---|---|---|
| 4 (1.0.3) | `BACKGROUND_LOCATION` + Analytics | **Rejetée** |
| 5 (1.0.4) | background retirée, Analytics présent | non uploadée |
| 6 | Analytics retiré | uploadée puis supprimée → numéro grillé |
| 7 | clean rebuild sans Analytics | non uploadée |
| **8** | **Analytics + AD_ID réintégrés** | ✅ **uploadée et soumise** |

**Sur le retour d'Analytics** : le SDK avait été retiré (aucun `logEvent` dans le code, et il
injecte `AD_ID` + alourdit le Data safety). Décision prise en session de le réintégrer pour
débloquer la déclaration « Identifiant publicitaire ». Conséquence assumée : il faut déclarer
l'AD_ID **et** « App activity → App interactions ».

> ⚠️ **Rappel Play** : un versionCode est consommé dès l'upload, même si la release est ensuite
> supprimée. Toujours incrémenter. **Prochain upload = versionCode 9.**

---

## 6. Déclarations Play Console (état soumis)

### Contenu de l'app

| Déclaration | Réponse |
|---|---|
| Politique de confidentialité | `https://veloxdj.com/confidentialite-livreur` |
| Identifiant publicitaire | **Yes** → raison **Analytics** |
| Foreground service permissions | **User-initiated location sharing** + vidéo de démo |
| Localisation en arrière-plan | plus détectée — déclaration disparue |

**Ne jamais cocher « Background location updates »** dans la déclaration FGS : ce libellé
relance l'examen de la localisation en arrière-plan.

### Data safety — étape 2

| Question | Réponse |
|---|---|
| Collecte ou partage de données | Yes |
| Chiffrement en transit | Yes |
| Méthode de création de compte | **« My app does not allow users to create an account »** |
| Connexion avec comptes créés hors app | Yes → **Through employment or enterprise accounts** |
| Moyen de demander la suppression | Yes → `https://veloxdj.com/suppression-donnees-livreur` |

L'app n'a qu'un `LoginScreen.kt` et n'appelle que `signInWithEmailAndPassword` — jamais
`createUserWithEmailAndPassword`. Les comptes sont provisionnés côté plateforme.

### Data safety — étapes 3 & 4

| Type de donnée | Collected | Shared | Requis | Finalités |
|---|---|---|---|---|
| Name, Email, Phone | ✅ | — | Requis | App functionality + Account management |
| Other info *(véhicule)* | ✅ | — | Requis | App functionality |
| **Approximate location** | ✅ | **✅** | Requis | App functionality |
| **Precise location** | ✅ | **✅** | Requis | App functionality |
| Other financial info *(gains)* | ✅ | — | Requis | App functionality |
| Photos | ✅ | — | **Optionnel** | App functionality + Account management |
| Crash logs, Diagnostics | ✅ | — | Requis | Analytics |
| **App activity → App interactions** | ✅ | — | Requis | Analytics |
| Device or other IDs | ✅ | — | Requis | App functionality + Analytics |

Jamais coché : *Advertising or marketing*, *Personalisation*, *Fraud prevention*,
*Developer communications*. Les notifications FCM concernent les commandes = **App functionality**.

---

## 7. Site web — pages créées

Projet **Next.js 15** (App Router, React 19, Tailwind v4) :
`C:\Users\PC\Desktop\FINAL 253 NOMADE\client app\SCREEN\Site Velox`

| Page | Rôle |
|---|---|
| `/confidentialite-livreur` | Politique dédiée à l'app livreur |
| `/suppression-donnees-livreur` | Procédure de suppression des données |

`veloxdj.com/confidentialite` ne couvre que l'**app client** (`dj.velox.client`) : ni données
véhicule, ni gains, ni suivi GPS livreur. La réutiliser aurait recréé l'écart déclaratif.

La page de suppression doit satisfaire trois critères Play : nommer l'app et l'éditeur tels
qu'affichés sur la fiche, présenter les étapes **en évidence**, préciser les données supprimées
**et** conservées avec leurs durées.

Prompts de génération conservés :
`PROMPT-pages-livreur.md` et `PROMPT-complement-osrm-carto.md`.

---

## 8. Dette technique restante

### Serveur OSRM public — à traiter

`router.project-osrm.org` est le serveur de **démonstration** du projet OSRM :

- Conditions d'usage : tests et développement uniquement, **pas de production**
- Aucun contrat de sous-traitance → les coordonnées clients partent chez un tiers (sujet RGPD)
- Aucune garantie de disponibilité : coupure possible en pleine livraison
- Tant que le routing sort vers un tiers, la localisation doit rester déclarée `Shared`

**Piste recommandée** : auto-héberger `osrm-backend` (Docker) sur le VPS existant avec l'extrait
OSM de Djibouti — quelques Mo, le pays est minuscule. Une seule URL à changer dans
`DeliveryViewModel.kt:140`. Bénéfice : plus aucune donnée ne sort, et `Shared` repasse à `No`.

Alternatives : proxy via Firebase Functions (déjà dans les dépendances) ou fournisseur
commercial avec DPA (Mapbox, HERE).

Même raisonnement pour les tuiles CARTO, moins urgent : une tuile ne révèle qu'une zone, pas un
point de livraison précis.

### Autres

- [ ] **Commiter la session** — `AndroidManifest.xml`, `build.gradle.kts`,
      `POLITIQUE_DE_CONFIDENTIALITE.md` non commités, en plus du travail de la session
      précédente (FCM, pop-up commande, TTL 5h)
- [ ] Vérifier que `/confidentialite-livreur` en ligne mentionne bien Firebase Analytics et
      l'Advertising ID (le SDK a été réintégré après la première génération de la page)
- [ ] Changer le mot de passe du compte de test `livreur22@live.fr` (actuellement `123456789`)
- [ ] Vidéo FGS : vérifier qu'elle reste **accessible sans connexion** (un des rejets portait sur
      une vidéo non visionnable)

---

## 9. Enseignements

1. **Une permission déclarée sans usage coûte deux rejets.** Auditer le manifest avant chaque
   soumission : toute permission non demandée à l'exécution doit disparaître.
2. **Google lit le trafic réseau, pas les intentions.** Tout appel sortant vers un domaine tiers
   doit apparaître dans le Data safety et dans la politique de confidentialité.
3. **Quatre sources doivent raconter la même histoire** : le binaire, le formulaire Data safety,
   les déclarations Contenu de l'app, et la politique en ligne. Tout écart est un rejet.
4. **Une app = une politique.** Client et livreur collectent des données différentes.
5. **Remplir un formulaire ne le soumet pas.** Il faut aller jusqu'à *Submit* à la dernière
   étape, puis cliquer **Envoyer les modifications pour examen** sur Publishing overview.
6. Le bandeau « Some recent changes were rejected » est **historique** : il ne disparaît qu'après
   l'approbation d'une nouvelle soumission.
