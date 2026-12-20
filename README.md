# PkFiles

Explorador de archivos nativo para Android, en español. Permite navegar por el almacenamiento compartido, buscar nombres en subcarpetas, crear carpetas, abrir y compartir archivos, copiarlos, moverlos, renombrarlos y borrarlos con confirmación.

## Acceso

Android exige habilitar el permiso especial **Administrar todos los archivos** desde los ajustes que abre la aplicación. PkFiles no usa root ni puede entrar en las carpetas privadas de otras aplicaciones. Android puede restringir algunas carpetas aunque el permiso esté activo.

## Compilar

Requisitos: JDK 17, Android SDK Platform 35, Build Tools 35.0.0 y Android Gradle Plugin 8.7.3 o compatible.

```sh
./gradlew :app:testDebugUnitTest :app:assembleDebug
```

La APK de depuración se genera en `app/build/outputs/apk/debug/app-debug.apk`. No está firmada para distribución en Play Store.
