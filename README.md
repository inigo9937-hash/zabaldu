# Zabaldu

> **Crowdfunding solidario sin comisiones** — el 100% de lo recaudado llega íntegro a la causa.

**Zabaldu** («abrir / difundir» en euskera) es una aplicación Android de crowdfunding solidario
pensada para impulsar proyectos comunitarios, causas sociales y apoyo mutuo **sin intermediarios
ni comisiones**: la plataforma cobra 0 %, algo que no es solo una promesa comercial, sino una
regla garantizada técnicamente en el backend (`platformFeeCents == 0` verificado en las reglas
de Firestore).

---

## Índice

- [Características](#características)
- [Arquitectura](#arquitectura)
- [Estructura del proyecto](#estructura-del-proyecto)
- [Modelo de datos](#modelo-de-datos)
- [Seguridad](#seguridad)
- [Deep links y códigos QR](#deep-links-y-códigos-qr)
- [Puesta en marcha](#puesta-en-marcha)
- [Tests](#tests)
- [Stack tecnológico](#stack-tecnológico)

---

## Características

- **Inicio de sesión con Google** mediante Credential Manager + Firebase Auth, con
  autoinicio de sesión silencioso para usuarios que ya han entrado antes.
- **Modo invitado**: navegación de solo lectura con acceso a la propuesta de valor de la
  plataforma antes de registrarse.
- **Explorar campañas**: listado en tiempo real de campañas públicas, con búsqueda por texto
  (título, resumen, ubicación u organizador) y filtro por categoría.
- **Lanzar causa**: creación de campañas con título, resumen, historia, categoría, ubicación,
  portada predefinida y meta de recaudación en euros.
- **Detalle de campaña**: barra de progreso, recuento de apoyos, muro de donaciones y
  formulario de aportación (con importe, mensaje y opción de **donación anónima**).
- **Mi impacto**: panel personal con estadísticas (total aportado, número de apoyos, causas
  propias) e histórico de *mis aportaciones* y *mis campañas*.
- **Gestión de campañas**: el organizador puede editar, pausar, reactivar o cerrar sus
  campañas.
- **Códigos QR**: generación de un QR por campaña para compartirla (ZXing) y **escáner QR**
  integrado (CameraX + ZXing) para abrir campañas al instante.
- **Deep links**: las campañas se abren desde enlaces web o `zabaldu://` (ver más abajo).
- **Diseño adaptativo**: navegación inferior en móvil y raíl lateral en pantallas anchas
  (tablets/plegables), tipografías propias (Outfit + Plus Jakarta Sans) y tema Material 3.
- **Categorías de causa**: Comunidad, Salud, Educación, Ecología, Emergencia y Cultura.
- **Estados de campaña**: `Activa` → `Meta alcanzada` → `Finalizada`, con visibilidad
  `Pública` / `Pausada`.

## Arquitectura

Aplicación nativa Android con **Kotlin + Jetpack Compose** siguiendo un patrón **MVVM** con
capas bien separadas:

```
UI (Compose + Navigation)  →  ViewModel (StateFlow/Flow)  →  Repository  →  Firebase
```

- **`data/model`** — modelos de dominio (`Campaign`, `Donation`, `Contribution`,
  `UserProfile`) mapeados a documentos de Firestore, con importes en **céntimos** y
  formateo en euros (`es-ES`).
- **`data/repository`** — `ZabalduRepository` expone streams reactivos (`Flow`) sobre
  Firestore y operaciones de escritura con manejo de errores tipificado
  (`FirestoreErrorHandler`).
- **`ui/viewmodel`** — `ZabalduViewModel` combina flujos reactivos (búsqueda + filtro +
  campañas) y expone un único `State` inmutable por pantalla (`UiState.Loading/Success/Error`).
- **`ui/screens`** — pantallas funcionales: Explore, Create, CampaignDetail, MyImpact,
  QrScanner, Auth y la variante Guest.

## Estructura del proyecto

```
Zabalduu/
├── app/
│   ├── build.gradle.kts              # Configuración del módulo (SDK 24–36, Compose, Firebase)
│   └── src/
│       ├── main/java/com/example/
│       │   ├── MainActivity.kt       # Entry point + manejo de deep links
│       │   ├── data/
│       │   │   ├── model/            # ZabalduModels.kt (campañas, donaciones, usuarios)
│       │   │   ├── repository/       # ZabalduRepository.kt (Firestore + Auth)
│       │   │   └── firestore/        # Manejo de errores de Firestore
│       │   ├── ui/
│       │   │   ├── ZabalduApp.kt     # Navegación principal (Explore/Create/Impact)
│       │   │   ├── auth/             # AuthScreen + GoogleSignInHelper
│       │   │   ├── screens/          # Explore, Create, Detail, MyImpact, QrScanner, Guest
│       │   │   ├── components/       # Componentes reutilizables + QR dialog
│       │   │   ├── viewmodel/        # ZabalduViewModel
│       │   │   └── theme/            # Color, Theme, Type (Material 3)
│       │   └── util/QrCodeUtils.kt   # Generación/lectura de QR y deep links
│       ├── test/                     # Tests unitarios (JUnit, Robolectric)
│       └── androidTest/              # Tests instrumentados (Espresso, Compose UI)
├── gradle/libs.versions.toml         # Catálogo de versiones
├── firebase.json                     # Config Firebase (Firestore + emulador)
├── firebase-blueprint.json
├── firestore.rules                   # Reglas de seguridad de Firestore
├── firestore.test.js                 # Tests de las reglas (emulador)
├── .env.example                      # Variables de entorno (p. ej. GEMINI_API_KEY)
└── build.gradle.kts / settings.gradle.kts
```

## Modelo de datos

Base de datos **Cloud Firestore** con cuatro entidades principales:

| Colección | Descripción |
|---|---|
| `users/{userId}` | Perfil público del usuario (nombre, foto, biografía). |
| `users/{userId}/contributions/{id}` | Aportaciones del propio usuario (histórico privado). |
| `campaigns/{id}` | Campañas: título, historia, categoría, meta (`goalCents`), recaudado (`raisedCents`), apoyos, estado y visibilidad. |
| `campaigns/{id}/donations/{id}` | Donaciones recibidas por una campaña (visibles en campañas públicas). |

Las donaciones y las campañas se mantienen sincronizadas **atómicamente**: cada donación
incrementa `raisedCents` y `supportersCount` de la campaña en la misma escritura, y cuando se
alcanza la meta el estado pasa automáticamente a `FUNDED`.

## Seguridad

Las reglas de [`firestore.rules`](firestore.rules) aplican un modelo de **denegación por
defecto** con validación estricta de todos los campos:

- Autenticación obligatoria para cualquier operación; cada usuario solo accede a sus
  propios datos privados.
- Los documentos de donación/aportación son **inmutables** (sin edición ni borrado).
- Las donaciones solo se aceptan en campañas `PUBLIC` y no `CLOSED`, con importes entre
  1 € y 100 000 € y **comisión de plataforma forzada a 0 céntimos**.
- Las campañas solo pueden ser editadas por su organizador, y solo pueden borrarse si aún
  no han recaudado nada.
- Todas las escrituras verifican tipos, longitudes y claves exactas de cada documento
  (`hasOnly`/`hasAll`), evitando inyección de campos.

## Deep links y códigos QR

Cada campaña tiene un identificador que se puede compartir como:

- **Enlace web**: `https://zabaldu-crowdfunding-solidario-sin-comisiones.ai.studio/campaign/{id}`
- **Esquema nativo**: `zabaldu://campaign/{id}`
- **Código QR**: generado desde la propia app (ZXing) y escaneable con la cámara integrada
  (CameraX + ZXing), que extrae el ID y abre la campaña directamente.

La app registra ambos esquemas en el `AndroidManifest`, por lo que los enlaces abren la
campaña correspondiente aunque la app esté cerrada.

## Puesta en marcha

### Requisitos

- **Android Studio** (Hedgehog o superior recomendado) con **JDK 11+**
- Dispositivo o emulador con **Android 7.0 (API 24)** o superior
- Un proyecto de **Firebase** con **Authentication** (Proveedor Google) y **Cloud Firestore**
  habilitados

### 1. Clonar el repositorio

```bash
git clone https://github.com/inigo9937-hash/Zabalduu.git
cd Zabalduu
```

### 2. Configurar Firebase

1. Crea un proyecto en la [consola de Firebase](https://console.firebase.google.com/) y
   añade una app Android con el `applicationId` `com.aistudio.zabaldu.krmvqt`.
2. Habilita **Authentication → Google** y **Cloud Firestore**.
3. Descarga el archivo `google-services.json` y colócalo en la raíz del módulo `app/`.
4. Despliega las reglas de seguridad:

```bash
firebase deploy --only firestore:rules
```

### 3. Variables de entorno

Copia `.env.example` a `.env` y configura las claves necesarias (el plugin *Secrets* de
Gradle las inyecta en tiempo de compilación):

```bash
cp .env.example .env
```

### 4. Compilar y ejecutar

Desde Android Studio, o por línea de comandos:

```bash
./gradlew assembleDebug      # compilar
./gradlew installDebug       # instalar en el dispositivo/emulador
```

> **Nota sobre firmas:** la configuración de *signing* del `build.gradle.kts` está pensada
> para entornos de AI Studio (keystore de subida vía variables de entorno
> `KEYSTORE_PATH`, `STORE_PASSWORD`, `KEY_PASSWORD`). Para desarrollo local basta con la
> variante `debug`, ya configurada.

## Tests

- **Tests de reglas de Firestore** — `firestore.test.js` usa
  `@firebase/rules-unit-testing` contra el **emulador de Firestore** (puerto `8085`):

  ```bash
  # Terminal 1: emulador de Firestore
  firebase emulators:start --only firestore

  # Terminal 2: tests
  node --test firestore.test.js
  ```

- **Tests unitarios** — JUnit + Robolectric + `kotlinx-coroutines-test`:

  ```bash
  ./gradlew testDebugUnitTest
  ```

- **Tests instrumentados** — Espresso y Compose UI Testing (requieren dispositivo/emulador):

  ```bash
  ./gradlew connectedDebugAndroidTest
  ```

## Stack tecnológico

| Capa | Tecnología |
|---|---|
| UI | Jetpack Compose, Material 3, Navigation Compose |
| Arquitectura | MVVM, Kotlin Coroutines, Flow/StateFlow |
| Backend | Firebase Authentication, Cloud Firestore |
| Identidad | Credential Manager, Sign in with Google (`googleid`) |
| Cámara / QR | CameraX (camera2, core, lifecycle, view), ZXing |
| Imágenes | Coil |
| Build | Gradle (Kotlin DSL), Version Catalog, Secrets Plugin, Google Services Plugin |
| Tests | JUnit, Robolectric, Espresso, Compose UI Test, Firebase Rules Unit Testing |

---

*Plataforma de crowdfunding solidario 100 % sin comisiones para impulsar causas sociales y
proyectos comunitarios.*
