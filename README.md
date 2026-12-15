# Zabaldu — Crowdfunding Solidario Sin Comisiones

Aplicación Android nativa construida con **Kotlin** y **Jetpack Compose (Material 3)** para **Zabaldu**, una plataforma de financiación colectiva solidaria donde el **100 % de cada aportación llega íntegro a la causa** (**0 % de comisiones de plataforma**).

---

## Características principales

- **Entrada directa sin registro previo**: Acceso inmediato a la interfaz principal (`Explorar`, filtros por categoría y escáner QR) con inicio de sesión contextual en un toque mediante **Google Sign-In (Jetpack Credential Manager)** cuando se sincronizan campañas, se publican causas o se registran aportaciones en la nube.
- **Explorar causas en tiempo real**: Búsqueda por título, resumen, localidad o promotor, junto con filtros por categoría (`Comunidad`, `Salud`, `Educación`, `Ecología`, `Emergencia`, `Cultura`) y diseño adaptativo (`NavigationBar` en móvil / `NavigationRail` y cuadrícula en pantallas amplias).
- **Aportaciones atómicas con 0 % de comisión**: Hoja modal de aportación con importes rápidos (`5 €`, `10 €`, `25 €`, `50 €`, `100 €`) o personalizados, desglose transparente (`Comisión Zabaldu: 0 €`), mensaje solidario opcional y modo anónimo. Cada donación ejecuta un `WriteBatch` atómico validado por reglas de seguridad.
- **Publicación y gestión de campañas**: Creación y edición de causas con plantillas rápidas opcionales, selección de ilustraciones o imagen desde la galería mediante **Android Photo Picker** (sin permisos amplios de almacenamiento), pausa/reactivación, cierre definitivo y eliminación (cuando tiene `0 €` recaudados).
- **Códigos QR solidarios y enlaces profundos**:
  - Generación de código QR por campaña (`ZXing`) con copia de enlace y exportación de cartel PNG compartible (`FileProvider`).
  - Escáner QR integrado con **CameraX** + **ZXing** y lectura alternativa de imágenes QR desde la galería.
  - Soporte de *deep links* para `zabaldu://campaign/{id}` y `https://zabaldu-crowdfunding-solidario-sin-comisiones.ai.studio/campaign/{id}`.
- **Mi impacto**: Panel personal con perfil editable, resumen total aportado sin comisiones, historial de aportaciones y listado de campañas propias.

---

## Stack tecnológico

- **Lenguaje y UI**: Kotlin, Jetpack Compose, Material Design 3, Navigation Compose, tipografías locales (`Outfit` y `Plus Jakarta Sans`), Coil.
- **Arquitectura**: MVVM (`ZabalduViewModel` + `StateFlow` / `Flow` + `ZabalduRepository`).
- **Backend en la nube**: Firebase Authentication (Google Sign-In vía `androidx.credentials`) y Cloud Firestore (base de datos nombrada configurada en `R.string.firestore_database_id`).
- **Cámara y QR**: CameraX (`camera-core`, `camera-camera2`, `camera-lifecycle`, `camera-view`) y ZXing Core (`3.5.3`).
- **Compatibilidad Android**: `minSdk = 24`, `targetSdk = 36`, `compileSdk = 36`.

---

## Estructura del proyecto

```text
.
├── app/
│   ├── google-services.json
│   ├── build.gradle.kts
│   └── src/main/
│       ├── AndroidManifest.xml
│       ├── res/
│       │   ├── drawable/          # Icono adaptativo e ilustraciones editoriales
│       │   ├── font/              # outfit.ttf y plus_jakarta_sans.ttf
│       │   ├── values/            # strings.xml y firebase_applet_config.xml
│       │   └── xml/               # file_paths.xml para FileProvider
│       └── java/com/example/
│           ├── MainActivity.kt
│           ├── data/
│           │   ├── firestore/FirestoreErrorHandler.kt
│           │   ├── model/ZabalduModels.kt
│           │   └── repository/ZabalduRepository.kt
│           ├── ui/
│           │   ├── ZabalduApp.kt
│           │   ├── auth/
│           │   │   ├── AuthScreen.kt
│           │   │   └── GoogleSignInHelper.kt
│           │   ├── components/
│           │   │   ├── CampaignQrDialog.kt
│           │   │   └── ZabalduComponents.kt
│           │   ├── screens/
│           │   │   ├── CampaignDetailScreen.kt
│           │   │   ├── CreateCampaignScreen.kt
│           │   │   ├── ExploreScreen.kt
│           │   │   ├── GuestZabalduApp.kt
│           │   │   ├── MyImpactScreen.kt
│           │   │   └── QrScannerScreen.kt
│           │   ├── theme/
│           │   │   ├── Color.kt
│           │   │   ├── Theme.kt
│           │   │   └── Type.kt
│           │   └── viewmodel/ZabalduViewModel.kt
│           └── util/QrCodeUtils.kt
├── firebase-blueprint.json
├── firebase.json
├── firestore.rules
├── firestore.test.js
└── gradle/libs.versions.toml
Modelo de datos y seguridad en Firestore
El esquema está definido en firebase-blueprint.json y protegido en firestore.rules:
Colección	Propósito	Regla clave de seguridad
/users/{userId}	Perfil privado del usuario	Lectura y escritura restringidas al propietario (request.auth.uid == userId).
/users/{userId}/contributions/{contributionId}	Recibos personales de aportaciones	Inmutable; exige creación atómica junto a la actualización de la campaña (getAfter).
/campaigns/{campaignId}	Campañas solidarias	Lectura alineada con visibility == 'PUBLIC' u ownerId; bloqueo de estado terminal CLOSED.
/campaigns/{campaignId}/donations/{donationId}	Muro público de solidaridad	Inmutable; valida platformFeeCents == 0 y sincronía atómica con raisedCents y supportersCount.
Requisitos y configuración
Android Studio (o JDK 11+ con Android SDK 36).
Firebase:
app/google-services.json configurado con el applicationId (com.aistudio.zabaldu.krmvqt) y las huellas SHA-1/SHA-256 de firma.
app/src/main/res/values/firebase_applet_config.xml con el identificador firestore_database_id.
Permisos:
INTERNET (conexión con Firebase).
CAMERA (solicitado en tiempo de ejecución únicamente al abrir el escáner QR; opcional gracias al selector de imágenes con Photo Picker).
Compilación y pruebas
Compilar la app Android
Bash
./gradlew :app:assembleDebug
Ejecutar pruebas de reglas de seguridad de Firestore
Requiere tener instalado Firebase CLI y Node.js con @firebase/rules-unit-testing:
Bash
# Iniciar el emulador de Firestore en el puerto 8085
firebase emulators:start --only firestore --project demo-no-project

# En otra terminal, ejecutar la suite de reglas
FIRESTORE_EMULATOR_HOST="127.0.0.1:8085" node --test firestore.test.js
