# Politique de Confidentialité — Velox Livreur

**Application** : Velox Livreur  
**Éditeur** : NomadeDev  
**Contact** : devchirdon@gmail.com  
**Dernière mise à jour** : 17 mai 2026  

---

## 1. Présentation

Velox Livreur est une application mobile Android destinée exclusivement aux livreurs partenaires de la plateforme Velox. Elle permet la gestion des commandes, le suivi GPS en temps réel et la communication avec la plateforme.

Cette politique décrit quelles données personnelles sont collectées, pourquoi, comment elles sont utilisées et quels sont vos droits.

---

## 2. Données collectées

### 2.1 Données d'identification
| Donnée | Finalité |
|---|---|
| Adresse email | Authentification au compte livreur |
| Nom complet | Affichage aux clients et restaurateurs |
| Numéro de téléphone | Contact opérationnel |
| Photo de profil | Identification visuelle |

### 2.2 Données du véhicule
| Donnée | Finalité |
|---|---|
| Type de véhicule (moto / vélo) | Affectation des commandes |
| Immatriculation | Vérification réglementaire |
| Marque, modèle, année, couleur | Identification du véhicule |

### 2.3 Données de localisation
L'application collecte votre **position GPS en temps réel** uniquement lorsque vous êtes connecté et que vous avez activé le statut « Disponible ». La collecte s'effectue via un **service de premier plan** (`foregroundServiceType="location"`), signalé en permanence par une **notification visible** que vous pouvez voir à tout moment.

L'application **ne demande pas** la permission de localisation en arrière-plan (`ACCESS_BACKGROUND_LOCATION`) : la seule autorisation « pendant l'utilisation de l'application » suffit. Le suivi démarre lorsque vous passez « Disponible » et s'arrête dès que vous quittez ce statut ou vous déconnectez.

**Utilisation** : transmission de votre position aux clients et à la plateforme pour le suivi de livraison en temps réel.  
**Conservation en direct** : la position est écrasée à chaque mise à jour (toutes les 10 secondes), seule la dernière position connue est conservée dans Firestore.

### 2.4 Données de livraison
| Donnée | Finalité |
|---|---|
| Historique des commandes livrées | Calcul des gains, statistiques |
| Photo de preuve de livraison | Confirmation de dépôt au client |
| Gains par livraison et total cumulé | Suivi de rémunération |
| Note de satisfaction | Amélioration du service |

### 2.5 Données techniques
| Donnée | Finalité |
|---|---|
| Token FCM (Firebase Cloud Messaging) | Réception des notifications push |
| Données de crash (Crashlytics) | Débogage et amélioration de l'application |
| Données d'utilisation (Firebase Analytics) | Mesure d'audience : écrans consultés, sessions |
| Identifiant publicitaire Android (Advertising ID) | Collecté par Firebase Analytics à des fins de mesure d'audience |

L'application **n'affiche aucune publicité** et ne partage l'identifiant publicitaire avec
aucune régie. Vous pouvez le réinitialiser ou le supprimer à tout moment depuis les paramètres
Android (Paramètres → Google → Annonces).

---

## 3. Base légale du traitement

Le traitement de vos données repose sur :
- **L'exécution du contrat** qui vous lie à Velox en tant que livreur partenaire (localisation, gestion des commandes, rémunération)
- **L'intérêt légitime** de la plateforme pour assurer la qualité et la sécurité du service (Crashlytics, analytics)
- **Votre consentement** explicite pour la collecte de localisation, demandé via la boîte de dialogue système Android lors de la première utilisation, et révocable à tout moment

---

## 4. Partage des données

Vos données sont partagées uniquement dans les cas suivants :

| Destinataire | Données partagées | Raison |
|---|---|---|
| Client ayant passé commande | Nom, localisation en temps réel | Suivi de la livraison |
| Restaurateur | Nom, statut de la livraison | Coordination de la préparation |
| Firebase (Google) | Toutes les données listées | Infrastructure technique (hébergement, auth, notifications) |
| Firebase Crashlytics | Données techniques anonymisées | Correction de bugs |
| **OSRM** (`router.project-osrm.org`) | Coordonnées GPS du livreur et coordonnées du point de livraison | Calcul de l'itinéraire routier affiché sur la carte |
| **CARTO** (`basemaps.cartocdn.com`) | Coordonnées de la zone de carte affichée, adresse IP | Fourniture des fonds de carte |

**Précision sur les services cartographiques** : le calcul d'itinéraire transmet à OSRM la
position du livreur et le point de destination, sans nom ni identifiant de compte. L'affichage
de la carte transmet à CARTO la zone géographique consultée. Aucune de ces requêtes ne contient
d'identité, de numéro de téléphone ou d'identifiant de commande.

Vos données ne sont **jamais vendues** à des tiers.

---

## 5. Conservation des données

| Donnée | Durée de conservation |
|---|---|
| Données du compte livreur | Durée de l'activité + 1 an après désactivation |
| Historique des livraisons | 3 ans (obligations comptables) |
| Photos de preuve de livraison | 90 jours |
| Position GPS (dernière connue) | Effacée à la déconnexion |
| Token FCM | Effacé à la déconnexion, renouvelé à la connexion |
| Données Crashlytics | 90 jours (politique Firebase) |

---

## 6. Permissions Android requises

| Permission | Raison |
|---|---|
| `ACCESS_FINE_LOCATION` | Localisation GPS précise pour le suivi de livraison |
| `ACCESS_COARSE_LOCATION` | Localisation approximative (fallback) |
| `FOREGROUND_SERVICE` / `FOREGROUND_SERVICE_LOCATION` | Service de localisation avec notification visible |
| `POST_NOTIFICATIONS` | Affichage des notifications de nouvelles commandes |
| `INTERNET` / `ACCESS_NETWORK_STATE` | Synchronisation avec les serveurs Velox |
| `WAKE_LOCK` / `USE_FULL_SCREEN_INTENT` | Affichage des alertes de nouvelle commande |

L'application **ne demande aucune** des permissions suivantes : `ACCESS_BACKGROUND_LOCATION`,
`CAMERA`, `READ_MEDIA_IMAGES`. La photo de profil est prise via l'application appareil-photo
du système, qui ne requiert aucune permission côté Velox Livreur.

Vous pouvez révoquer chaque permission depuis les paramètres Android de votre appareil. La révocation de la permission de localisation désactivera le suivi en temps réel.

---

## 7. Sécurité des données

- Toutes les communications sont chiffrées en transit via HTTPS/TLS
- L'authentification repose sur Firebase Auth (email + mot de passe)
- Les données sont hébergées sur les serveurs Firebase (Google Cloud) en conformité avec les standards de sécurité ISO 27001
- L'accès à chaque document Firestore est restreint à son propriétaire via les Security Rules Firebase
- Le token FCM est effacé des serveurs à chaque déconnexion

---

## 8. Vos droits

Conformément à la réglementation applicable, vous disposez des droits suivants :

- **Droit d'accès** : demander une copie de vos données personnelles
- **Droit de rectification** : corriger des données inexactes directement dans l'application (profil)
- **Droit à l'effacement** : demander la suppression de votre compte et de vos données
- **Droit d'opposition** : vous opposer au traitement de vos données à des fins d'analytics
- **Droit à la portabilité** : recevoir vos données dans un format structuré

Pour exercer vos droits, contactez : **devchirdon@gmail.com**  
Réponse garantie sous **30 jours**.

---

## 9. Données des mineurs

L'application Velox Livreur est réservée aux personnes majeures (18 ans et plus). Aucune donnée relative à des mineurs n'est collectée intentionnellement.

---

## 10. Modifications de cette politique

Toute modification substantielle de cette politique vous sera notifiée via une notification dans l'application. La date de dernière mise à jour est indiquée en haut de ce document.

---

## 11. Contact

**NomadeDev**  
Email : devchirdon@gmail.com  
GitHub : https://github.com/NomadeDev-east-africa
