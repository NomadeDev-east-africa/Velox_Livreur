# Travaux Session 2 — Velox Livreur

Date : 2026-05-01

---

## 1. Résolution des erreurs de compilation Gradle

### Problème initial
Toutes les aliases du version catalog (`serialization`, `ksp`, `hilt`, `google`, `firebase`, `viewmodel`, `compose`, `material`, `navigation`, `room`, `datastore`, `workmanager`, `kotlinx`, `mockk`, `turbine`, `coil`, `maps`, `play`) marquées "Unresolved reference" dans l'IDE. Cause réelle : Gradle sync échoué → accessors type-safe jamais générés.

### Corrections apportées dans `gradle/libs.versions.toml`

| Clé | Ancienne valeur | Nouvelle valeur | Raison |
|-----|----------------|-----------------|--------|
| `kotlin` | `"2.2.10"` | `"2.3.20"` | Version inexistante → erreur de résolution |
| `ksp` | `"2.2.10-1.0.31"` | `"2.3.7"` | Format KSP 2.3.0+ découplé de Kotlin |
| `hilt` | `"2.52"` | `"2.59.2"` | 2.52 incompatible AGP 9.x (`BaseExtension` supprimé) |
| `desugar` | *(absent)* | `"2.1.5"` | Ajouté pour supprimer le hardcode warning |

Ajout dans `[libraries]` :
```toml
desugar-jdk-libs = { group = "com.android.tools", name = "desugar_jdk_libs", version.ref = "desugar" }
```

Suppression dans `[plugins]` :
```toml
# SUPPRIMÉ :
kotlin-android = { id = "org.jetbrains.kotlin.android", version.ref = "kotlin" }
```

### Corrections dans `app/build.gradle.kts`

- Supprimé `alias(libs.plugins.kotlin.android)` du bloc `plugins { }`
- Remplacé `coreLibraryDesugaring("com.android.tools:desugar_jdk_libs:2.1.4")` par `coreLibraryDesugaring(libs.desugar.jdk.libs)`

### Corrections dans `build.gradle.kts` (root)

- Supprimé `alias(libs.plugins.kotlin.android) apply false`

### Bloc `plugins` final — `app/build.gradle.kts`
```kotlin
plugins {
    alias(libs.plugins.android.application)
    alias(libs.plugins.kotlin.compose)
    alias(libs.plugins.kotlin.serialization)
    alias(libs.plugins.ksp)
    alias(libs.plugins.hilt)
    alias(libs.plugins.google.services)
    alias(libs.plugins.firebase.crashlytics)
}
```

### Erreurs intermédiaires rencontrées et résolues

1. **KSP `2.2.10-1.0.31` introuvable** → `ksp = "2.3.7"`
2. **`kotlin-android` plugin non autorisé avec AGP 9.0** → plugin supprimé (AGP 9.x l'intègre nativement)
3. **Hilt 2.52 `Android BaseExtension not found`** → `hilt = "2.59.2"`
4. **KSP 2.2.21-2.0.5 incompatible avec built-in Kotlin AGP** → Kotlin 2.3.20 + KSP 2.3.7
5. **`coil.compose.AsyncImage` unresolved** → `import coil3.compose.AsyncImage` (Coil 3.x)

### Stack technique validée (BUILD SUCCESSFUL)
- Kotlin **2.3.20**
- KSP **2.3.7**
- AGP **9.1.1**
- Hilt **2.59.2**
- Compose BOM **2025.05.00**
- Coil **3.x** (`coil3.compose`)

---

## 2. Intégration de la nouvelle UI "Neon Cockpit"

### Source des maquettes
```
C:\Users\PC\Desktop\FINAL 253 NOMADE\LIVREUR APP\NEW UI\stitch_neon_delivery_cockpit\
├── cockpit_narrative\DESIGN.md          ← Design system complet
├── cockpit_navigation_tactique\code.html ← Écran Home
├── dossier_pilote\code.html             ← Écran Profil
└── gains_de_mission\code.html           ← Écran Historique/Stats
```

### Design system appliqué

**Palette :**
| Token | Valeur |
|-------|--------|
| Background | `#0A0A0A` |
| Surface | `#1A1A1A` |
| SurfaceMid | `#1F2020` |
| SurfaceHigh | `#2A2A2A` |
| NeonGreen (Primary) | `#39FF14` |
| NeonGreenDim | `#2AE500` |
| NeonOrange | `#FF8C00` |
| OnSurface | `#E4E2E1` |
| SubText | `#626161` |

**Typographie :**
- `Space Grotesk` → headlines, données numériques, labels caps
- `Inter` → body text, adresses, descriptions

**Style :** Glassmorphism + High-Tech Minimalism, fond noir OLED, lueurs neon vertes, backdrop-blur 20px

### Fichiers réécrits

#### `ui/theme/Color.kt`
- Nouvelle palette Cockpit complète
- Alias legacy préservés (`OrangeNomade`, `BleuNomade`, `ColorSuccess`, `ColorWarning`, `ColorError`, `TextSecondary`, `BackgroundLight/Dark`, `SurfaceWhite`, `SurfaceDark`, `Divider`)

#### `ui/theme/Theme.kt`
- Thème dark-only, signature : `fun VeloxTheme(content: @Composable () -> Unit)`
- `darkColorScheme` avec tokens Material 3 mappés sur palette Cockpit

#### `ui/theme/Type.kt`
- `SpaceGrotesk = FontFamily.SansSerif`
- `Inter = FontFamily.Default`
- Typography M3 complète (headlineLarge/Medium/Small, titleLarge/Medium/Small, bodyLarge/Medium/Small, labelLarge/Medium/Small)

#### `ui/home/HomeScreen.kt`
- `CockpitTopAppBar` : fond dark, photo profil avec bordure neon, label "PILOT_01", nom livreur, icône WiFi
- `CockpitBottomNav` : 3 onglets (GridView / BarChart / AccountCircle), actif = fond neon 10%
- `Scaffold containerColor = CockpitBackground`
- Logique conservée : crash recovery, snackbar erreur, navigation onglets

#### `ui/home/tabs/HomeTab.kt`
- Même signature : `fun HomeTab(uiState, onToggleOnline, onToggleAvailable, onViewAvailableOrders, onNavigateToDelivery)`
- Sections : SYSTÈME STATUT (2 toggle cards glass), RADAR DE ZONE (Canvas), COMMANDES DISPONIBLES (bordure neon pulsée), MISSION EN COURS, TÉLÉMÉTRIE PILOTE (grille stats)

#### `ui/history/HistoryTab.kt`
- Même signature : `fun HistoryTab(livreur: Livreur?, viewModel: HistoryViewModel = hiltViewModel())`
- Sélecteur de période (Aujourd'hui / Semaine / Mois) avec filtrage client-side sur `deliveredAt`
- Sections : hero GAINS TOTAUX, sous-cartes stats, graphique PERFORMANCE FLUX, liste historique

#### `ui/profile/ProfileTab.kt`
- Même signature : `fun ProfileTab(onLogout: () -> Unit, viewModel: ProfileViewModel = hiltViewModel())`
- Logique préservée : upload photo, save profil, dirty tracking, dialog logout, LaunchedEffect toasts
- Anneau dégradé neon autour de la photo, grille stats, liste infos cockpit

### Corrections post-implémentation

Deux deprecation warnings supprimées :

| Fichier | Ancienne icône | Nouvelle icône |
|---------|---------------|----------------|
| `HomeTab.kt:320` | `Icons.Default.NavigateNext` | `Icons.AutoMirrored.Filled.NavigateNext` |
| `ProfileTab.kt:441` | `Icons.Default.DirectionsBike` | `Icons.AutoMirrored.Filled.DirectionsBike` |

Imports mis à jour :
```kotlin
// HomeTab.kt
import androidx.compose.material.icons.automirrored.filled.NavigateNext

// ProfileTab.kt
import androidx.compose.material.icons.automirrored.filled.DirectionsBike
```

---

## 3. Résultat final

```
BUILD SUCCESSFUL
Task :app:compileDebugKotlin
0 erreurs — 0 warnings
```

---

## 4. Reste à faire

| Tâche | Priorité |
|-------|----------|
| Remplacer `MAPS_API_KEY=placeholder` dans `local.properties` | Obligatoire avant lancement |
| Gradle Sync dans Android Studio (résoudre accessors IDE) | Obligatoire |
| `assembleDebug` + install sur device/émulateur | Test fonctionnel |
| Firestore indexes composites (`orders`: `deliveryDriverId` + `status` + `createdAt`) | Backend |
| Firestore Security Rules + Storage Rules | Backend |
| FCM Cloud Function | Backend |
| Tests intégration `acceptOrder()` (transaction atomique) | QA |
| Keystore + ProGuard + Play Store assets | Production |
