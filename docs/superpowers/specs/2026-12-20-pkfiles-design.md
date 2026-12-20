# PkFiles — diseño

## Intención

Crear una APK Android instalable que permita explorar y administrar archivos del almacenamiento compartido del teléfono desde una interfaz clara en español.

## Objetivos

- Navegar por carpetas y archivos mediante ruta y listado.
- Buscar por nombre, ordenar y crear carpetas.
- Abrir y compartir archivos; copiar, mover, renombrar y borrar con confirmación.
- Usar el permiso especial de administración de archivos de Android y explicar al usuario cómo habilitarlo.
- Entregar el código y la APK compilada dentro del repositorio PkFiles.

## Fuera de alcance

- Acceso root o modificación de carpetas privadas de otras aplicaciones.
- Acceso a recursos protegidos del sistema.
- Sincronización en la nube.

## Restricciones y decisiones

- Repositorio existente vacío; no hay tecnología previa que conservar.
- App Android nativa en Kotlin, interfaz en español.
- Acceso amplio al almacenamiento compartido mediante el permiso especial de Android, con manejo explícito de permiso denegado y errores de acceso.
- Confirmación antes de borrar. Las operaciones se limitan a rutas accesibles para la app.
- El estilo visual queda al criterio de implementación: claro, táctil y adaptable a móvil.

## Enfoques considerados

- **Nativo con acceso amplio (elegido):** proporciona operaciones locales de administración y búsqueda más cercanas a un explorador tradicional, a cambio de requerir habilitar el permiso especial.
- **Nativo con carpetas elegidas:** más limitado y con autorización granular; no coincide con la preferencia expresada de explorar almacenamiento interno ampliamente.
- **Web empaquetada:** descartada porque la integración con permisos y operaciones de archivos Android sería menos directa.

## Por definir durante la implementación

El constructor elegirá versiones compatibles de Android/Gradle y componentes de interfaz disponibles en el entorno, manteniendo una APK de depuración instalable. No se promete firma de publicación.
