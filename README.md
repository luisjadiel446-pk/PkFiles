# PkFiles

Explorador de archivos nativo para Android, en español, con diseño moderno (Jetpack Compose y Material 3, tema claro y oscuro).

## Qué puede hacer

- **Inicio:** buscador con voz, tarjeta de almacenamiento (fotos, videos, audio, documentos, sistema y libre), ocho categorías rápidas y carpetas principales.
- **Explorador de carpetas:** ruta tocable, vista de lista o cuadrícula, miniaturas de fotos y videos, búsqueda en subcarpetas que se puede cancelar, archivos ocultos opcionales.
- **Selección múltiple:** copiar, mover, compartir, comprimir y enviar a la papelera varios elementos a la vez.
- **Seguridad de los datos:** borrar envía a una papelera propia (se vacía sola tras 7, 15, 30 o 60 días), botón *Deshacer* tras borrar, copiar o mover, y aviso cuando un nombre ya existe (conservar ambos, reemplazar u omitir).
- **Operaciones en segundo plano:** copias, movimientos y ZIP con progreso, notificación y botón de cancelar. Cancelar no deja archivos a medias.
- **ZIP:** comprimir y extraer, con protección contra rutas maliciosas dentro del archivo.
- **Limpieza:** archivos grandes, duplicados (por contenido), carpetas vacías e instaladores APK. Todo pasa primero por la papelera.
- **Recientes, favoritos, propiedades y archivos de texto nuevos.**
- **Visores integrados:** imágenes (deslizar y ampliar), video y audio, texto y código (colores, búsqueda) y ZIP sin extraerlo.
- **Tarjetas SD y USB:** se detectan solas y tienen su propia papelera.
- **Abrir con PkFiles:** fotos, video, audio, texto, ZIP y PDF desde otras apps.
- **Más:** lector de PDF, editor de texto, ordenar, renombrar en lote, SHA-256 y accesos directos a carpetas.
- **Cargas rápidas:** índice guardado en el teléfono, carpetas precargadas y miniaturas en caché.

## Acceso

Android exige habilitar el permiso especial **Administrar todos los archivos** desde los ajustes que abre la aplicación. PkFiles no usa root ni puede entrar en las carpetas privadas de otras aplicaciones. Android puede restringir algunas carpetas aunque el permiso esté activo.

## Compilar

Requisitos: JDK 17, Android SDK Platform 35, Build Tools 35.0.0 y Android Gradle Plugin 8.7.3 o compatible.

```sh
./gradlew :app:testDebugUnitTest :app:assembleDebug
```

La APK optimizada se genera en `app/build/outputs/apk/debug/app-debug.apk`. No está firmada para distribución en Play Store. El workflow de GitHub (`.github/workflows/android.yml`) hace lo mismo en cada push.

## Estructura

- `data/`: lógica de archivos en Kotlin puro (repositorio, ZIP, papelera, limpieza, estadísticas, deshacer). Es lo que cubren las pruebas unitarias.
- `browser/`: controlador del explorador (también en Kotlin puro y con pruebas).
- `ops/`: operaciones largas con progreso y servicio en primer plano.
- `ui/`: pantallas de Compose.

## Novedades 2.3
- Android/data y Android/obb con [Shizuku](https://shizuku.rikka.app/download/) (se activa con depuración inalámbrica, sin root).
- Un icono distinto por tipo de archivo y carpeta, e icono propio de la app.
- Avisos: progreso de copias/ZIP, poco espacio libre y descargas nuevas.

## Novedades 2.4
- Con Shizuku se pueden modificar Android/data y obb: editar texto, copiar, mover, renombrar, crear carpetas y borrar.
- Antes de editar, reemplazar o borrar se guarda una copia en `PkFiles-Copias` (al borrar se puede desmarcar).
