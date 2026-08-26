# Prompt — Nettoyage `livreurNotifications` + fiabilisation des offres (Velox Corp)

> À coller dans une session Claude Code ouverte sur **ce projet** (`Velox_Livreur`).
> Contexte produit : app de livraison food, projet Firebase `nomade253-478a9`, partagé
> avec l'app client (`nomade_client`) et l'app restaurant (`Velox_Restaurant`).

---

## Résumé — ce qui a été fait côté resto aujourd'hui, et ce qu'il reste à toi

Côté app **restaurant**, terminé et déployé aujourd'hui : un bouton « Relancer
vers les livreurs », visible sur une commande `ready` sans livreur assigné.
Il appelle une nouvelle Cloud Function `resendOrderToDrivers` (Admin SDK) qui
renvoie une notification push aux livreurs actuellement en ligne, sans toucher
au statut de la commande ni aux stats du restaurant. Une première version avait
un bug (elle sautait les livreurs déjà notifiés au lieu de leur renvoyer le
push) — corrigé et redéployé, ce n'est **plus** le problème.

**Symptôme observé pendant les tests, qui EST de ton ressort :** la toute
première notification d'une commande (`sendOrderReadyNotifications`, inchangée
aujourd'hui) fonctionne bien — le livreur reçoit le push **et** voit la
commande s'afficher dans l'app. Mais pour une **relance** (`resendOrderToDrivers`),
le livreur reçoit bien le push sur son téléphone, **mais la commande n'apparaît
jamais à l'écran de l'app livreur.**

On a tracé la cause côté toi, pas côté resto (détails complets plus bas) :
`livreurNotifications` accumule des dizaines de vieux documents jamais
supprimés, et la requête qui alimente l'écran livreur (`.limit(20)` sans
`.orderBy()`) peut renvoyer 20 vieux documents au lieu des plus récents — la
commande relancée existe bien en base, mais n'est jamais lue par le client.

**Résultat attendu une fois ton correctif fait :** un clic sur « Relancer »
côté resto doit faire apparaître la commande dans l'app livreur exactement
comme la première notification — push reçu **et** commande visible à l'écran,
de façon fiable même après des semaines d'accumulation de vieilles offres.

---

## ⚠️ Avant de commencer

`git status` montre déjà de nombreux fichiers modifiés non commités dans ce repo,
dont **`NotificationRepositoryImpl.kt`** — celui-là même que tu vas devoir modifier.
**Lis `git diff` sur ces fichiers avant de toucher quoi que ce soit** : il y a
peut-être un chantier en cours qu'il ne faut pas écraser ou dont il faut tenir compte.

---

## Contexte du bug (diagnostiqué depuis une session sur l'app restaurant)

Le restaurant vient d'obtenir un bouton « Relancer vers les livreurs » (commande
bloquée en `ready` sans livreur). En le testant sur un livreur réel (Kassim,
`Tm6gPoGzFJYxMyIInD8DwgCDL923`), on a découvert un bug **indépendant et pré-existant**,
bien plus grave : **les nouvelles commandes n'apparaissent plus du tout dans l'app
livreur**, alors que la notification push arrive bien sur le téléphone.

### Preuve (requête directe sur Firestore, pas via l'app)

Le livreur Kassim a **70 documents** dans la collection `livreurNotifications`,
dont plus de 30 avec `accepted == false` (certains refusés il y a des semaines,
dès le 6 juillet, jamais supprimés). Extrait :

```
9fyGyR46ITcxkROimstj | accepted=false | rejected=false | createdAt=2026-07-29T18:19
jLalvqJBqepWnJOkdULn | accepted=false | rejected=false | createdAt=2026-07-31T15:02  ← commande du jour
tegF4b6FxJJ3j5FydFsX | accepted=false | rejected=false | createdAt=2026-07-31T14:59  ← commande du jour
... (une trentaine d'autres accumulées depuis début juillet)
```

### Cause racine — deux bugs qui se combinent

**1. `NotificationRepositoryImpl.kt` — requête sans tri, avec limite**

```kotlin
// data/remote/NotificationRepositoryImpl.kt, observeAvailableNotifications()
collection()
    .whereEqualTo(FirebaseFields.USER_ID, livreurId)
    .whereEqualTo(FirebaseFields.ACCEPTED, false)
    .limit(AppConfig.NOTIFICATION_LIMIT.toLong())   // = 20, SANS orderBy avant
```

Sans `.orderBy()`, Firestore renvoie ses 20 premiers résultats dans un ordre non
garanti (souvent lié à l'ID interne du document, pas à la date). Comme les vieux
documents refusés (`rejected == true`) restent éligibles au filtre
`accepted == false` **pour toujours**, ils continuent à occuper des places dans
ce quota de 20. Avec 30+ documents accumulés, les commandes du jour peuvent tomber
en dehors des 20 renvoyés → **le document n'atteint jamais le client**, alors que
le push FCM (indépendant de Firestore) part bien.

**2. Aucun nettoyage n'existe pour `livreurNotifications`**

Cloud Functions (`nomade_client/functions/index.js`) : la fonction planifiée
`cleanupExpiredOffers` (toutes les minutes) ne traite que la collection
**`taxiRides`** (courses VTC). Rien ne supprime jamais un document
`livreurNotifications`, qu'il soit accepté, refusé ou juste ignoré pendant des
semaines. Le commentaire de doc existant (« l'app livreur supprime côté client
les notifications de plus de 5 heures ») décrit un TTL qui **ne filtre que
l'affichage local de la pop-up** (`HomeViewModel.refreshPendingNewOrder()`) —
il ne supprime jamais rien en base.

### Schéma du document (pour référence)

```json
{
  "userId": "...", "type": "food_delivery", "orderId": "...",
  "title": "...", "body": "...", "data": { ... },
  "createdAt": Timestamp, "read": false, "accepted": false, "rejected": false,
  "rejectedAt": Timestamp  // optionnel, présent si rejected == true
}
```

---

## TÂCHE 1 — Purge immédiate (urgent, débloque les tests en cours)

Le restaurant est en train de tester activement — Kassim doit pouvoir recevoir
des commandes **maintenant**, pas seulement après le déploiement d'un futur job.

Écris un script ponctuel (Node.js + firebase-admin, ou via la console Firebase)
qui supprime, dans `livreurNotifications`, tout document où :
- `rejected == true` (décision déjà prise, aucune raison de le garder), **OU**
- `accepted == false` **ET** `createdAt` vieux de plus de 24h (une offre non
  traitée après 24h n'a plus de valeur opérationnelle — la commande a de toute
  façon évolué ou a été relancée entre-temps).

**Ne touche pas** aux documents `accepted == true` : ce sont un historique de
livraisons réellement effectuées, à conserver.

Applique-le d'abord sur Kassim (`Tm6gPoGzFJYxMyIInD8DwgCDL923`) pour débloquer
le test en cours, puis sur l'ensemble de la collection si le volume le permet
(vérifie le nombre total de documents avant de lancer une purge globale — batch
par tranches de 400/500 comme le fait déjà `MenuRepositoryImpl` côté resto).

## TÂCHE 2 — Corriger la requête pour ne plus jamais reproduire le bug

Dans `NotificationRepositoryImpl.kt`, `observeAvailableNotifications()` :

```kotlin
collection()
    .whereEqualTo(FirebaseFields.USER_ID, livreurId)
    .whereEqualTo(FirebaseFields.ACCEPTED, false)
    .orderBy(FirebaseFields.CREATED_AT, Query.Direction.DESCENDING)  // ← à ajouter
    .limit(AppConfig.NOTIFICATION_LIMIT.toLong())
```

Ça garantit que **même si de vieux documents traînent**, ce sont toujours les
20 plus récents qui sont renvoyés en priorité — la commande du jour ne peut
plus jamais être noyée.

⚠️ Cette requête (égalité sur 2 champs + tri sur un 3ᵉ) nécessitera presque
certainement un **index composite Firestore** (`userId` ASC, `accepted` ASC,
`createdAt` DESC). Le SDK Firestore Android affiche un lien de création directe
dans l'erreur/le log au premier lancement si l'index manque — **utilise ce lien**,
ne déploie pas d'index à l'aveugle (ce projet n'a pas de `firestore.indexes.json`
géré, cf. note similaire côté resto : un déploiement à l'aveugle risquerait de
proposer de supprimer des index existants qui font tourner d'autres écrans).

## TÂCHE 3 — Nettoyage automatique récurrent (Cloud Function)

Dans `nomade_client/functions/index.js`, ajoute une fonction planifiée dédiée
(ne modifie **pas** `cleanupExpiredOffers`, qui est spécifique aux taxis — garde
les deux chantiers séparés, même si techniquement rien n'empêcherait de les
fusionner). Style à suivre : celui de `cleanupExpiredOffers` (`onSchedule`,
`Promise.allSettled`, logs `console.log`/`console.error`).

Politique de suppression : la même que la Tâche 1 (`rejected == true` OU
`accepted == false` + `createdAt` > 24h). Fréquence suggérée : toutes les heures
(pas besoin de la cadence 1 minute des taxis — ce n'est pas un système temps réel).

```js
exports.cleanupOldLivreurNotifications = onSchedule("every 1 hours", async () => {
  // Requête 1 : rejected == true, peu importe l'âge
  // Requête 2 : accepted == false && createdAt < (now - 24h)
  //   (attention : cette 2e requête filtre sur accepted ET createdAt — vérifie
  //   si un index composite est nécessaire ici aussi)
  // Batch delete par tranches de 400, comme le fait le resto pour optionGroups.
});
```

Après écriture : `node --check index.js`, puis **signale le déploiement à
faire** (`firebase deploy --only functions:cleanupOldLivreurNotifications`) —
ne déploie pas toi-même sans validation explicite du propriétaire, la CF est
partagée par plusieurs apps en production.

---

## Ce qu'il ne faut PAS toucher

- `sendOrderReadyNotifications`, `onOrderCreated`, `resendOrderToDrivers` (déjà
  traités côté session resto — ce dernier vient d'être corrigé pour renvoyer le
  push même si une offre existait déjà, mais son déploiement est peut-être
  encore en attente selon où en est l'autre session).
- La collection `taxiRides` et tout ce qui touche au système de courses VTC
  (`cleanupExpiredOffers`, `assignDriverToRide`, etc.) — hors sujet.
- Les documents `accepted == true` de `livreurNotifications` — historique à
  préserver.
- N'écris jamais un champ `id` dans un document, respecte le camelCase strict
  sur les noms de champs Firestore (mêmes règles que côté resto).

## Livrable attendu

1. Confirmation du nombre de documents purgés en Tâche 1 (au moins pour Kassim).
2. Le `.orderBy()` ajouté + confirmation que l'app compile et que l'index
   composite a été créé (ou le lien de création fourni si tu ne peux pas
   cliquer dessus toi-même).
3. La nouvelle Cloud Function de nettoyage, testée avec `node --check`, non
   déployée tant que validation explicite n'est pas donnée.
