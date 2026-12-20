# PkFiles File Explorer Implementation Plan

> **For agentic workers:** REQUIRED SUB-SKILL: Use superpowers:subagent-driven-development or superpowers:executing-plans to implement this plan task-by-task. Steps use checkbox (`- [ ]`) syntax for tracking.

**Goal:** Build an installable Spanish-language Android APK for browsing and managing shared device files.

**Architecture:** Kotlin Android app with a small filesystem repository separated from the activity UI. Use Android's all-files access special permission for shared storage; gate filesystem operations on permission and report failures in the UI.

**Tech Stack:** Kotlin, Android SDK, Gradle, Android framework APIs, JVM unit tests.

**Spec:** `docs/superpowers/specs/2026-12-20-pkfiles-design.md`

## Global Constraints

- App Android nativa en Kotlin, interfaz en español.
- Acceso amplio al almacenamiento compartido mediante el permiso especial de Android, con manejo explícito de permiso denegado y errores de acceso.
- Confirmación antes de borrar. Las operaciones se limitan a rutas accesibles para la app.
- No incluir acceso root ni modificación de carpetas privadas de otras apps.
- Entregar el código y la APK compilada dentro del repositorio PkFiles.
- El entorno inspeccionado no tiene `java`, `gradle` ni rutas `ANDROID_HOME`/`ANDROID_SDK_ROOT`; comprobar disponibilidad antes de compilar y no afirmar que existe APK si no se genera.

## Review Focus

- Permiso amplio ausente o revocado: mostrar instrucciones/estado y no iniciar operaciones.
- Ruta inaccesible, borrada o protegida: mostrar error recuperable y conservar la navegación.
- Nombres con espacios, Unicode o extensiones múltiples: listar, buscar y renombrar sin alterar indebidamente el nombre.
- Operaciones de mover/copiar hacia sí mismo o dentro de sí mismo: impedir recursión o pérdida de datos.
- Borrado de carpeta no vacía: confirmación explícita y resultado verificable.

---

### Task 1: Android app shell and permission state

**Files:**
- Create: `settings.gradle.kts`
- Create: `build.gradle.kts`
- Create: `gradle.properties`
- Create: `app/build.gradle.kts`
- Create: `app/src/main/AndroidManifest.xml`
- Create: `app/src/main/java/com/luisjadiel/pkfiles/MainActivity.kt`
- Create: `app/src/main/res/values/strings.xml`
- Create: `app/src/main/res/values/themes.xml`
- Create: `README.md`

**Interfaces:**
- Produces: MainActivity permission gate and Spanish shell; later tasks add browser components.

- [ ] **Step 1: Add app configuration and manifest** with a stable package ID, minimum Android version appropriate for `Environment.isExternalStorageManager()`, `MANAGE_EXTERNAL_STORAGE`, and a launcher activity.
- [ ] **Step 2: Implement permission state UI** with a Spanish explanation and action opening `Settings.ACTION_MANAGE_APP_ALL_FILES_ACCESS_PERMISSION`; re-check permission in `onResume`.
- [ ] **Step 3: Document permission and build requirements** in README, including Android's special-settings step and that root/private app storage are unsupported.
- [ ] **Step 4: Verify project configuration** using Gradle configuration/build if Java, Gradle and Android SDK are available; otherwise record the missing prerequisite and keep configuration reproducible.

### Task 2: File listing, navigation and search

**Files:**
- Create: `app/src/main/java/com/luisjadiel/pkfiles/FileRepository.kt`
- Create: `app/src/main/java/com/luisjadiel/pkfiles/FileEntry.kt`
- Create: `app/src/main/java/com/luisjadiel/pkfiles/FileBrowserViewModel.kt`
- Modify: `app/src/main/java/com/luisjadiel/pkfiles/MainActivity.kt`
- Create: `app/src/test/java/com/luisjadiel/pkfiles/FileRepositoryTest.kt`

**Interfaces:**
- `data class FileEntry(val file: File, val name: String, val isDirectory: Boolean, val size: Long, val modified: Long)`
- `FileRepository.list(directory: File): Result<List<FileEntry>>`
- `FileRepository.search(directory: File, query: String): Result<List<FileEntry>>`
- `FileRepository.createDirectory(parent: File, name: String): Result<File>`

- [ ] **Step 1: Add unit tests** for sorted directory/file listings, case-insensitive name search, empty query, Unicode names and inaccessible directories.
- [ ] **Step 2: Run the unit tests** and verify they fail before implementation.
- [ ] **Step 3: Implement repository listing/search/create-directory** with canonical path checks and readable errors.
- [ ] **Step 4: Run unit tests** and verify all assertions pass.
- [ ] **Step 5: Implement browser UI** with current path, parent navigation, list rows, search field, sort controls and create-folder action; show loading, empty and error states.
- [ ] **Step 6: Verify app compilation** with `./gradlew :app:testDebugUnitTest :app:assembleDebug` where Android tooling is available.

### Task 3: File operations and actions

**Files:**
- Modify: `app/src/main/java/com/luisjadiel/pkfiles/FileRepository.kt`
- Modify: `app/src/main/java/com/luisjadiel/pkfiles/FileBrowserViewModel.kt`
- Modify: `app/src/main/java/com/luisjadiel/pkfiles/MainActivity.kt`
- Modify: `app/src/test/java/com/luisjadiel/pkfiles/FileRepositoryTest.kt`

**Interfaces:**
- `FileRepository.rename(source: File, newName: String): Result<File>`
- `FileRepository.copy(source: File, destinationDirectory: File): Result<File>`
- `FileRepository.move(source: File, destinationDirectory: File): Result<File>`
- `FileRepository.delete(target: File): Result<Unit>`

- [ ] **Step 1: Add tests** for rename, copy, move, delete, collision handling, self/descendant destination rejection and inaccessible targets.
- [ ] **Step 2: Run targeted tests** and verify new operation tests fail before implementation.
- [ ] **Step 3: Implement guarded filesystem operations** with canonical-path validation and clear collision/error outcomes.
- [ ] **Step 4: Run unit tests** and verify all assertions pass, including the review-focus path cases.
- [ ] **Step 5: Add UI actions** for open, share, copy, move, rename and delete; require confirmation before delete and use Android intents for open/share.
- [ ] **Step 6: Verify unit tests and debug build** with `./gradlew :app:testDebugUnitTest :app:assembleDebug`.

### Task 4: APK delivery and final verification

**Files:**
- Create: `artifacts/PkFiles-debug.apk`
- Modify: `README.md`

- [ ] **Step 1: Check build prerequisites** (`java -version`, Android SDK platform/build tools, `local.properties` or SDK environment).
- [ ] **Step 2: Run unit tests and assemble** using `./gradlew :app:testDebugUnitTest :app:assembleDebug`; resolve build issues without claiming success before a successful exit.
- [ ] **Step 3: Copy the generated debug APK** from `app/build/outputs/apk/debug/app-debug.apk` to `artifacts/PkFiles-debug.apk`.
- [ ] **Step 4: Verify the artifact** exists, is non-empty, and is recognized as an Android package; document exact build command and permission setup in README.
- [ ] **Step 5: If Android build tooling cannot be installed or accessed in this environment, do not create a placeholder APK; report the exact blocker and leave the reproducible Gradle project ready to build.**
