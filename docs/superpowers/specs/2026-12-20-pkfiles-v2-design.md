# PkFiles v2: rediseño completo

## Intención
PkFiles es hoy una prueba funcional (dos archivos, interfaz armada a mano). Luis quiere convertirla en un explorador de archivos moderno, con muchas opciones y buen diseño, en español. Guía visual: una captura oscura que aportó él (inicio con buscador y micrófono, tarjeta de almacenamiento con anillo y barra de colores, 8 categorías, carpetas principales, botón + flotante, barra inferior).

## Objetivos
- Interfaz moderna con tema oscuro y claro (sigue al sistema, con opción manual).
- Pantallas: Inicio, Categorías, Limpieza, Recientes, Ajustes (barra inferior), más el explorador de carpetas.
- Selección múltiple con copiar, mover, borrar y compartir en lote.
- Papelera propia, deshacer, y resolución de conflictos de nombre (reemplazar, conservar ambos, omitir).
- Operaciones largas en segundo plano con progreso y cancelar.
- Búsqueda que no congela la interfaz y que se puede cancelar; búsqueda por voz.
- Favoritos, archivos ocultos, propiedades, crear archivo de texto, comprimir y descomprimir ZIP.
- Limpieza real: archivos grandes, duplicados, carpetas vacías, APK viejas, papelera.
- Mantener y ampliar las pruebas unitarias existentes.

## No objetivos
Root, nube (Drive, Dropbox), FTP, visor de PDF propio, publicación en Play Store.

## Anti-objetivos
Perder o borrar archivos del usuario por un fallo. Salirse del almacenamiento compartido (se conserva la validación de ruta). Congelar la interfaz en carpetas grandes.

## Restricciones
- Android 11 o superior (minSdk 30), permiso "Administrar todos los archivos" ya usado.
- Solo código en entrega (zip o parche): no hay push a GitHub. Si el entorno no puede compilar, no habrá APK; el workflow de GitHub la genera.
- Textos en español.

## Enfoques considerados
1. **Jetpack Compose + Material 3 (elegido por mi criterio).** Diseño moderno, temas y listas grandes con poco código. Cuesta más dependencias y compilación.
2. Material con vistas XML: menos control de animaciones, más código por pantalla.
3. Pulir las vistas actuales: cada función nueva sería muy pesada.

Luis dejó la decisión del cómo en mis manos; es mi elección, no un acuerdo suyo.

## Diseño (mis decisiones)
- **Arquitectura:** `MainActivity` con Compose, navegación entre pantallas, un `ViewModel` por pantalla. Capa de datos separada de la interfaz.
- **Datos:** `FileRepository` se conserva y amplía (copiar y mover con progreso, conflictos, ZIP). Nuevo `TrashRepository` (carpeta `.PkFiles-trash` con registro de origen para restaurar). `StorageStats` calcula el desglose por categoría con MediaStore y caché. `CleanupScanner` busca grandes, duplicados (tamaño y luego hash), vacías y APK.
- **Tareas largas:** corrutinas con cancelación y un servicio en primer plano para copias grandes.
- **Persistencia:** favoritos y ajustes en SharedPreferences o DataStore.
- **Miniaturas:** carga propia con caché en memoria para imágenes y videos.
- **Voz:** intent del reconocedor de voz del sistema.
- **Barra inferior:** Inicio, Categorías, Limpieza, Recientes, Ajustes.
- **Calidad:** pruebas unitarias para repositorio, papelera, conflictos, ZIP (incluida protección contra rutas maliciosas dentro del ZIP) y limpieza.

## Pendiente del constructor
Colores exactos, iconos, textos finos y límites de caché: quedan a criterio de quien construya, siguiendo la captura.

## Riesgos
Compilar con Compose puede no ser posible en el entorno de trabajo. Mitigación: código verificado con pruebas unitarias donde se pueda y el workflow de GitHub como compilación final.
