# ANK Player — Documento maestro del proyecto

> **Documento de referencia obligatorio.** Antes de modificar, crear, borrar, mover o refactorizar cualquier archivo del repositorio, hay que abrir y leer este documento desde la rama actual. No se debe empezar una tarea usando solo recuerdos, conversaciones, README antiguos o planes externos. Después de cada tarea, actualizar aquí los estados y anotar la versión/commit que la implementa.
>
> **Regla permanente:** leer primero `MASTER_PLAN.md` → elegir una tarea pendiente → revisar el código que toca → implementar → ejecutar pruebas y compilación → verificar el resultado → actualizar este documento en el mismo cambio de trabajo. Nunca marcar algo como completado solo porque existe un botón, una maqueta o una compilación.

**Última revisión completa:** 11 de diciembre de 2026  
**Repositorio:** [Alejandrokiriatos/ANK-Playerv](https://github.com/Alejandrokiriatos/ANK-Playerv)  
**Rama principal:** `main`  
**Versión de referencia revisada:** 0.4.6 (`versionCode 21`)  
**Estado general:** base funcional implementada; faltan pruebas físicas, pulido de interfaz y varias funciones avanzadas.

---

## 1. Objetivo del producto

Construir **ANK Player**, un reproductor de vídeo Android gratuito, local-first y sin publicidad, con una experiencia visual premium inspirada en la comodidad y controles de MX Player, pero con identidad propia.

No se pretende copiar literalmente otra aplicación. Se pretende combinar:

- La sencillez y rapidez de uso de MX Player.
- La biblioteca y la amplitud multimedia de VLC.
- Los controles por gestos y las opciones avanzadas de mpv-android.
- La interfaz de reproducción, biblioteca y organización de Just+ Player.

### Principios que no se deben romper

1. **El vídeo es el protagonista.** Los controles no deben tapar más imagen de la necesaria.
2. **Interfaz premium y ordenada.** Iconos vectoriales coherentes, alineación, tamaños y espaciado consistentes. Nada de botones flotantes permanentes ni capas de controles duplicadas.
3. **Controles autoocultables.** Aparecen al tocar y desaparecen después de la inactividad. Al ocultarse, no deben quedar cápsulas, flechas, botones ni menús encima del vídeo.
4. **Primero estabilidad y rendimiento.** La aplicación debe funcionar bien en teléfonos modestos, no solo en móviles potentes.
5. **Privacidad y funcionamiento local.** La reproducción y biblioteca local no deben depender de internet. Las futuras funciones de red serán opcionales.
6. **Sin publicidad ni rastreo.**
7. **No añadir motores, librerías ni códecs enormes sin medir compatibilidad, licencia, tamaño final y consumo de RAM.**
8. **No anunciar una función como disponible hasta que funcione de extremo a extremo.** Los botones de demostración o marcadores de posición no cuentan como funciones implementadas.
9. **Conservar compatibilidad de actualización.** Mantener `applicationId = com.ank.player` y preparar una firma release privada permanente antes de publicar actualizaciones instalables encima de versiones anteriores.

### Dispositivo de referencia

Optimizar primero para Android de gama baja/media, especialmente teléfonos con alrededor de 3 GB de RAM y Android 13. Evitar trabajos pesados en el hilo principal, decodificación de miniaturas en masa y cachés sin límite.

---

## 2. Reglas de seguimiento

### Leyenda

- [x] **COMPLETADO EN CÓDIGO:** existe una implementación real en el repositorio.
- [~] **PARCIAL / PENDIENTE DE VALIDACIÓN:** hay una primera implementación, falta terminarla o probarla.
- [ ] **PENDIENTE:** todavía no está implementado.

La compilación correcta no equivale a una prueba en un teléfono real. Cuando proceda, se mantendrán separados el estado de implementación y el estado de validación física.

### Protocolo obligatorio para cada trabajo futuro

1. Leer `MASTER_PLAN.md` completo antes de tocar el repositorio.
2. Leer los archivos actuales relacionados con la tarea. No trabajar sobre versiones recordadas.
3. Confirmar qué punto pendiente se va a resolver y qué otros puntos podrían verse afectados.
4. No borrar ni sustituir funciones existentes sin comprobar sus dependencias.
5. Implementar una tarea coherente, sin introducir botones ficticios.
6. Añadir o actualizar pruebas cuando sea posible.
7. Ejecutar `testDebugUnitTest` y `assembleDebug` como mínimo.
8. Descargar y verificar el artefacto real antes de entregar un enlace APK.
9. Actualizar este documento: marcar [x] solo lo que quedó implementado, dejar [~] lo que requiera validación y [ ] lo que siga pendiente.
10. Añadir versión, commit y resultado del CI a la bitácora.
11. Si la tarea no se completa, registrar el bloqueo; no maquillar el estado.

---

## 3. Estudio de reproductores de referencia

Revisión de las fichas/documentación pública consultadas el 11-12-2026. Las funciones de terceros son referencias de producto, no funciones que ANK ya tenga.

### 3.1 MX Player — referencia de interacción y controles

Fuente: [MX Player en Google Play](https://play.google.com/store/apps/details?id=com.mxtech.videoplayer.ad)

Funciones que destacan en su ficha:

- Aceleración por hardware y decodificación multinúcleo.
- Zoom, desplazamiento y ampliación con gestos.
- Gestos específicos para subtítulos: sincronización, posición y tamaño.
- Amplia variedad de formatos de subtítulos, incluidos SRT, ASS/SSA, SAMI, VTT, MicroDVD y otros.
- Carpeta privada y bloqueo infantil.

**Qué tomar como referencia para ANK:**

- Controles de reproducción intuitivos y rápidos.
- Gestos que no interfieran entre sí.
- Ajustes de subtítulos directamente accesibles desde el reproductor.
- Controles de zoom y posición comprensibles.

**Qué no copiar:** MX Player incluye anuncios y compras dentro de la aplicación según su ficha. ANK mantendrá el principio de producto sin publicidad.

### 3.2 VLC para Android — referencia de biblioteca y compatibilidad

Fuente: [VideoLAN — VLC para Android](https://www.videolan.org/vlc/download-android.html)

Funciones oficiales destacadas:

- Biblioteca multimedia con búsqueda e historial.
- Exploración de archivos y carpetas.
- Reproducción de archivos locales y transmisiones de red, incluidos HLS y DASH.
- Exploración de recursos NAS y unidades compartidas.
- Selección de múltiples pistas de audio y subtítulos.
- Subtítulos integrados y externos, incluidos ASS y subtítulos de DVD.
- Decodificación multinúcleo y por hardware.
- Gestos, control por auriculares, ecualizador y filtros.
- Compatibilidad con Android TV, Chromebook, pantalla secundaria, vídeo 360 y audio 3D.

**Qué tomar como referencia para ANK:**

- Biblioteca que encuentre y organice el contenido con claridad.
- Historial fiable.
- Selector claro de pistas de audio y subtítulos.
- Ampliar compatibilidad de formatos únicamente con pruebas.

### 3.3 mpv-android — referencia de motor avanzado

Fuente: [mpv-android — GitHub](https://github.com/mpv-android/mpv-android)

Funciones documentadas:

- Decodificación por hardware y software.
- Gestos de búsqueda, volumen y brillo.
- Subtítulos con libass y soporte de doble subtítulo.
- Renderizado avanzado: escaladores, debanding e interpolación.
- Reproducción de URL y transmisiones de red.
- Reproducción en segundo plano y Picture-in-Picture.

**Qué tomar como referencia para ANK:**

- Buenas opciones para imagen y subtítulos.
- PiP y segundo plano correctamente integrados.
- Compatibilidad adicional cuando el motor actual no pueda reproducir archivos reales.

**Precaución:** libmpv no es una dependencia Android ligera que se pueda incorporar como un simple AAR; el proyecto mpv-android indica que requiere integrar sus componentes y código nativo. No se adoptará sin una evaluación separada de tamaño, licencias y consumo.

### 3.4 Just+ Player — referencia de interfaz y organización

Fuente: [Just+ Player — GitHub](https://github.com/just-plus-player/just-plus-player)

Es una referencia especialmente útil porque se presenta como navegador de archivos y reproductor Android basado en Media3.

Funciones documentadas:

- Navegador de archivos con secciones de archivos, red y favoritos.
- Carpetas y vídeos como filas o tarjetas con fotogramas, resolución, tamaño, fecha y progreso.
- La carpeta desde la que se abre un archivo puede convertirse en lista de reproducción.
- Cabecera del reproductor con título y metadatos como resolución, códec, FPS y audio.
- Barra de tiempo interactiva y aceleración temporal al mantener pulsada la imagen.
- Diversos modos de escala, gestos de brillo/volumen y velocidad.
- Menú agrupado para sonido, imagen, ecualizador, temporizador, repetición y ajustes.
- Iluminación ambiental alrededor de la imagen, con varios estilos.
- Ecualizador de 10 bandas y perfiles de sonido.
- Ajuste de retraso de audio.
- Apariencia de subtítulos con vista previa, tamaño, color, negrita, fondo y contorno.
- Segunda línea de subtítulos, búsqueda de subtítulos y carga automática de archivos externos con nombre coincidente.
- Marcado de intros, resúmenes y créditos para saltarlos.
- Media Session, Audio Focus, PiP y reanudación por archivo.

**Qué tomar como referencia para ANK:**

- Organización de archivos y favoritos.
- Cabecera de reproducción limpia con información útil.
- Menú “Más” que agrupe funciones secundarias.
- Biblioteca visual con miniaturas y progreso.
- Paneles separados para imagen, audio y subtítulos.

### 3.5 Decisión de diseño para ANK

La referencia visual aprobada por el usuario es un reproductor oscuro, sobrio y compacto:

- Cabecera superior con botón de regreso, identidad ANK y nombre del vídeo.
- Acciones de subtítulos y menú en la parte superior.
- Controles principales en el centro: anterior, retroceder, pausa/reproducir, avanzar y siguiente.
- Barra de reproducción con tiempo actual y duración.
- Parte inferior con controles rápidos de brillo, volumen, relación de aspecto y subtítulos.
- Menú secundario ordenado para velocidad, audio, subtítulos, modo de imagen y futuras opciones.
- Controles autoocultables y vídeo limpio cuando están ocultos.

No se deben añadir paneles, efectos ni elementos solo por decorar. La prioridad es legibilidad, proporción, consistencia y respuesta táctil.

---

## 4. Estado real de ANK Player — versión 0.4.6

La siguiente lista se verificó contra el código de `main`, no solo contra descripciones antiguas.

### 4.1 Base del proyecto y navegación

- [x] Aplicación Android nativa con Kotlin y Jetpack Compose.
- [x] Identidad de aplicación `com.ank.player`.
- [x] Motor de reproducción AndroidX Media3 / ExoPlayer.
- [x] Pantalla inicial que abre la biblioteca de forma predeterminada.
- [x] Pantalla principal secundaria con accesos para abrir un archivo y ver vídeos recientes.
- [x] Diálogo de bienvenida en la primera ejecución, descartable y guardado como visto.
- [x] Navegación de regreso desde reproducción hacia biblioteca cuando el vídeo se abrió desde ella.
- [x] Estado de navegación básico guardado durante recreación/rotación.
- [x] Apertura de vídeo mediante selector del sistema (Storage Access Framework).
- [x] Recepción de vídeos mediante intentos Android VIEW y SEND, incluso si la actividad ya está abierta.
- [x] Lista local persistente de los 12 vídeos recientes.

### 4.2 Biblioteca local

- [x] Escaneo de vídeos del almacenamiento compartido mediante MediaStore.
- [x] Uso de la ruta relativa original para agrupar por carpeta en Android Q o superior.
- [x] Vista inicial de carpetas en cuadrícula de dos columnas.
- [x] Vista de vídeos en filas con miniatura, nombre, carpeta, duración y tamaño.
- [x] Búsqueda por nombre del vídeo y por carpeta.
- [x] Orden de carpetas por nombre, cantidad de vídeos y fecha reciente.
- [x] Orden de vídeos por fecha, nombre, tamaño y duración.
- [x] Botón de reescaneo manual.
- [x] Gestión de permiso completo o limitado de vídeos en Android 14+.
- [x] Estado de carpeta, pestaña, búsqueda y orden guardado durante recreación.
- [x] Reintento visible si falla el escaneo.
- [x] Manejo de cancelación de consultas MediaStore.
- [x] Miniaturas con MediaStore y extracción de fotograma como alternativa.
- [x] Caché de miniaturas en memoria con límite LRU.
- [x] Miniaturas persistentes en caché interna de disco (`cacheDir`) con límite LRU de 32 MiB; pueden regenerarse si Android limpia la caché.
- [x] Portada de carpeta mediante el fotograma del vídeo más reciente; reutiliza las cachés de miniaturas compartidas con la lista de vídeos.
- [ ] Paginación o carga incremental para bibliotecas grandes.
- [x] Actualización automática al detectar cambios de MediaStore (inserciones, borrados y movimientos), con observador por volumen y resincronización agrupada con debounce; se registra solo mientras la biblioteca está visible y hay permiso.
- [ ] Favoritos de carpetas y vídeos.
- [ ] Historial visual con barra de progreso por vídeo.
- [ ] Acciones de gestión de archivos: compartir, renombrar, borrar y mover, usando las APIs/permisos compatibles con Android.
- [ ] Filtros por duración, tamaño, resolución y tipo de archivo.

### 4.3 Reproductor — motor y controles

- [x] Reproducción local de vídeo con Media3 / ExoPlayer.
- [x] Reproductor a pantalla completa e interfaz del sistema inmersiva.
- [x] Vista Media3 nativa con los controles nativos desactivados para usar la interfaz propia de ANK.
- [x] Cabecera propia con identificación de ANK y nombre de archivo.
- [x] Controles centrales propios para reproducir/pausar y buscar atrás/adelante.
- [x] Barra propia de reproducción con tiempo actual y duración.
- [x] Menú propio para pistas de audio, subtítulos y modos de imagen.
- [x] Desaparición automática de los controles tras un periodo de inactividad.
- [x] Toque para mostrar/ocultar controles.
- [x] Gestos de doble toque para saltar 10 segundos atrás/adelante.
- [x] Gesto vertical en lado izquierdo para brillo.
- [x] Gesto vertical en lado derecho para volumen multimedia.
- [x] Controles deslizantes visibles de brillo y volumen en la capa propia.
- [x] Modos de imagen Fit, Zoom y Fill/Estirar.
- [x] Mantener pantalla encendida durante reproducción.
- [~] El diseño premium 0.4.1 está implementado en código, pero falta validación visual/táctil en el teléfono real y un ciclo de pulido.
- [x] Sincronizar los valores de los sliders de brillo y volumen con los gestos verticales del reproductor.
- [x] Sincronizar también el volumen mostrado con cambios externos del sistema, como teclas físicas, mediante lectura periódica del volumen multimedia; falta validación física de ambos sliders.
- [x] Mostrar estados propios de carga, error recuperable y reproducción terminada, con acciones reales de reintento y repetición; falta validación visual en el teléfono.
- [x] Sustituir los glifos de los controles principales por iconos vectoriales propios (retroceso, menú, subtítulos, play/pause, seek, brillo, volumen, aspecto y ocultar controles).
- [~] Ajuste inicial de hitboxes: acciones rápidas con área interactiva predeterminada de 48 dp; falta calibrar espaciado, tamaños y márgenes en vertical, horizontal y tablet.
- [x] Retirar temporalmente los accesos de favorito y bloqueo que eran marcadores sin funcionalidad; volverán cuando exista la implementación real.
- [x] UI propia para buffering, error recuperable y reproducción terminada con acciones reales; queda pendiente validar visualmente en teléfono y cubrir archivos no compatibles con mensajes específicos.
- [ ] Añadir gesto de pellizcar para zoom de imagen.
- [ ] Añadir búsqueda horizontal por deslizamiento/arrastre, con zonas de gesto que no choquen con la barra de reproducción.
- [ ] Añadir modo de pantalla/rotación con comportamiento compatible con las restricciones de Android.
- [ ] Añadir modo de ajuste avanzado: Fit, Crop, Stretch, 16:9, 4:3 y zoom configurable.
- [ ] Añadir temporizador de apagado.
- [ ] Añadir repetición de vídeo y repetición AB.
- [ ] Añadir capítulos y navegación entre capítulos, cuando el contenedor los proporcione.

### 4.4 Subtítulos y audio de pista

- [x] Selección de pistas de audio integradas.
- [x] Selección/desactivación de subtítulos integrados.
- [x] Carga de subtítulos externos SRT.
- [x] Carga de subtítulos externos WebVTT.
- [x] Carga de subtítulos externos SSA/ASS.
- [x] Carga de subtítulos externos TTML.
- [x] Aviso de subtítulo cargado con retirada automática tras 2,5 segundos para no dejar elementos permanentes sobre el vídeo.
- [ ] Ajustar tamaño, color, negrita, sombra, fondo, contorno y tipografía.
- [ ] Ajustar la posición vertical del subtítulo.
- [ ] Ajustar retraso/sincronización del subtítulo.
- [ ] Vista previa de estilos antes de aplicar.
- [ ] Detectar automáticamente subtítulos locales con el mismo nombre que el vídeo.
- [ ] Recordar idioma preferido de audio/subtítulos.
- [ ] Seleccionar dos pistas de subtítulos simultáneas.
- [ ] Buscar subtítulos en línea, siempre con acción explícita y evitando servicios no confiables.
- [ ] Mostrar información clara cuando una pista esté deshabilitada o el códec no sea compatible.

### 4.5 Reanudación, segundo plano y sesión multimedia

- [x] Servicio MediaSessionService separado del ciclo de vida de la pantalla.
- [x] MediaSession para controles multimedia del sistema.
- [x] Notificación multimedia y controles de pantalla bloqueada habilitados por el servicio.
- [x] Progreso por archivo guardado localmente.
- [x] Guardado periódico durante reproducción y al pausar.
- [x] Diálogo para continuar desde el punto anterior o comenzar desde cero.
- [x] Eliminación del progreso al terminar o cuando quedan 30 segundos o menos.
- [ ] Verificar en teléfono real que la reproducción continúa al salir de la pantalla y que la notificación aparece/desaparece correctamente.
- [ ] Verificar auriculares, desconexión de auriculares, llamadas, interrupciones y audio focus.
- [ ] Verificar que la notificación no permanezca después de detener/cerrar el contenido.
- [ ] Verificar reanudación real después de que Android mate el proceso.
- [ ] Implementar Picture-in-Picture (PiP).
- [ ] Añadir opciones del comportamiento al salir del reproductor: continuar audio, continuar vídeo solo en PiP o pausar.

### 4.6 Listas y colecciones

- [ ] Cola de reproducción.
- [ ] Reproducir carpeta completa en orden.
- [ ] Listas de reproducción manuales.
- [ ] Guardar/recuperar listas de reproducción.
- [ ] Reproducir siguiente/anterior con una lista real, no solo comandos de salto vacíos.
- [ ] Repetir uno, repetir lista y aleatorio.
- [ ] Favoritos con sección propia en biblioteca.
- [ ] Reanudar series o colecciones con progreso por elemento.

### 4.7 Audio avanzado

- [ ] Ecualizador de audio.
- [ ] Presets de ecualizador.
- [ ] Refuerzo de graves y control de agudos, si el dispositivo lo soporta.
- [ ] Control de ganancia/normalización con límites seguros.
- [ ] Modo nocturno o compresión de rango dinámico para equilibrar voces y explosiones.
- [ ] Retraso de audio para sincronizar Bluetooth u otras salidas.
- [ ] Preferencia de idioma de audio.
- [ ] Selección de canales/pistas cuando existan.
- [ ] Verificar el comportamiento con Android Audio Effects y no asumir que todos los fabricantes implementan los mismos efectos.

### 4.8 Compatibilidad de formatos y códecs

- [x] Motor inicial Media3/ExoPlayer.
- [x] Compatibilidad declarada de manera prudente: depende de decodificadores por hardware/software disponibles en el dispositivo y de módulos habilitados.
- [ ] Crear matriz real de formatos, contenedores, códecs, resolución y perfiles probados.
- [ ] Probar MP4/H.264/AAC como línea base.
- [ ] Probar MKV con múltiples pistas y subtítulos.
- [ ] Probar H.265/HEVC, VP9, AV1, WebM, MOV, AVI y vídeos de alta tasa de bits.
- [ ] Probar audio AC-3, E-AC-3, DTS, DTS-HD y TrueHD con muestras legales/de prueba.
- [ ] Detectar códecs no compatibles y mostrar explicación útil al usuario.
- [ ] Estudiar módulos FFmpeg de Media3 y sus límites.
- [ ] Comparar Media3, libVLC y libmpv con muestras reales, tamaño del APK, licencia, NDK, consumo de RAM, calentamiento y rendimiento en el teléfono de referencia.
- [ ] No integrar un motor alternativo hasta que supere una prueba comparativa documentada.

### 4.9 Red y reproducción externa

- [ ] Abrir URL de vídeo/stream.
- [ ] HTTP/HTTPS y HLS/DASH, tras pruebas de compatibilidad y seguridad.
- [ ] Navegador de carpetas SMB.
- [ ] WebDAV.
- [ ] DLNA/UPnP.
- [ ] Reproducción desde NAS o unidad compartida.
- [ ] Chromecast/Cast, si se decide que vale la pena.
- [ ] Mantener todas estas funciones opcionales; la biblioteca local debe funcionar sin conexión.

### 4.10 Ajustes, privacidad y personalización

- [ ] Pantalla de ajustes globales.
- [ ] Tema oscuro, AMOLED y claro.
- [ ] Color de acento configurable.
- [ ] Configuración de gestos y sensibilidad.
- [ ] Preferencias de autoocultación de controles.
- [ ] Configuración de carpeta inicial y comportamiento al abrir la app.
- [ ] Carpeta privada protegida localmente, solo si se define un modelo seguro de cifrado y recuperación.
- [ ] Bloqueo infantil/controles táctiles.
- [ ] Permisos mínimos y explicación clara de su uso.
- [ ] Confirmar que la reproducción local no realiza conexiones de red innecesarias.

### 4.11 Calidad, rendimiento y pruebas

- [x] Workflow GitHub Actions para ejecutar pruebas JVM y compilar el APK debug.
- [x] Cinco pruebas unitarias de reglas de progreso/reanudación.
- [ ] Pruebas unitarias para ordenación, agrupación de carpetas, filtros, formatos de subtítulos y selección de permisos, extrayendo lógica pura cuando sea posible.
- [ ] Pruebas instrumentadas para navegación, biblioteca, reproducción y permisos.
- [ ] Pruebas UI para mostrar/ocultar controles, slider, menú, pausa, seek y cambio de orientación.
- [ ] Pruebas con bibliotecas grandes y miles de vídeos.
- [ ] Comprobar caché y liberación de bitmaps en teléfonos con poca RAM.
- [ ] Medir tiempo de arranque, escaneo, tiempo de apertura, uso de memoria, CPU, batería y temperatura.
- [ ] Probar permisos completos y parciales de Android 14+.
- [ ] Probar almacenamiento externo/SD cuando exista.
- [ ] Probar URI revocadas, archivos movidos o borrados, proveedores externos y errores de lectura.
- [ ] Probar sesiones prolongadas, background, notificaciones y rotación.
- [ ] Prueba física obligatoria en el teléfono de referencia antes de cerrar una fase de UI o reproducción.

### 4.12 Firma, versiones y distribución

- [x] Identificador estable `com.ank.player`.
- [x] Compilación debug descargable mediante GitHub Actions.
- [ ] Crear keystore release privado y hacer copia de seguridad fuera del repositorio.
- [ ] No subir el keystore ni contraseñas a GitHub.
- [ ] Firmar release con la misma clave en todas las versiones.
- [ ] Verificar actualización sobre una instalación existente sin desinstalar.
- [ ] Configurar firma y metadatos para una versión release.
- [ ] Publicar changelog por versión.
- [ ] Verificar APK final, tamaño, firma, checksum y ruta de descarga antes de entregarlo.

---

## 5. Orden de trabajo obligatorio

No saltar fases por querer añadir muchas funciones. El orden se puede modificar solo si un error crítico lo exige; anotar el motivo.

### Fase 1 — Terminar el reproductor premium (PRIORIDAD MÁXIMA)

- [~] Sustituir los controles nativos por una capa Compose propia siguiendo la referencia aprobada (v0.4.1).
- [x] Reemplazar los glifos principales por iconos vectoriales propios.
- [~] Corregir proporciones, espaciado y zonas táctiles; ajuste inicial realizado, falta prueba física.
- [x] Sincronizar sliders de brillo/volumen con los gestos verticales.
- [x] Completar la selección explícita de velocidad, audio, subtítulos y modos de imagen.
- [x] Retirar controles de marcador sin funcionalidad (favorito/bloqueo) y anterior/siguiente sin cola.
- [ ] Probar vertical/horizontal en teléfono real y ajustar.
- [x] Implementar estados visuales propios de buffering, error y vídeo terminado; pendiente validar en dispositivo.
- [~] Confirmar autoocultación y ausencia de elementos permanentes; implementado en código, pendiente validar en dispositivo.

**Criterio de aceptación:** se puede ver un vídeo con controles premium, proporcionados, funcionales y autoocultables; todas las acciones visibles hacen algo real; al ocultar los controles queda la imagen limpia.

### Fase 2 — Consolidar biblioteca

- [x] Caché persistente de miniaturas en disco, con tope de 32 MiB y expulsión de las más antiguas.
- [x] Portadas de carpeta con miniaturas reales de vídeos, reutilizando la caché compartida.
- [~] Observación automática de cambios MediaStore integrada; falta validación física y el escaneo incremental por diferencias sigue pendiente.
- [ ] Paginación y medición en biblioteca grande.
- [ ] Favoritos y vista de historial con progreso.
- [ ] Acciones de archivo seguras.

**Criterio de aceptación:** se pueden localizar vídeos sin retrasos importantes, recordar dónde se estaba y abrir los elementos frecuentes rápidamente.

### Fase 3 — Subtítulos profesionales

- [ ] Panel completo de apariencia y sincronización.
- [ ] Detección automática de archivos junto al vídeo.
- [ ] Idioma preferido y, más adelante, doble subtítulo.
- [ ] Búsqueda en línea opcional.

**Criterio de aceptación:** cargar, elegir, desactivar y personalizar subtítulos sin interrumpir la reproducción ni perder la posición.

### Fase 4 — Cola, listas y progreso

- [ ] Cola de reproducción.
- [ ] Reproducir carpeta completa.
- [ ] Listas guardadas, favoritos y repetición.
- [ ] Capítulos y temporizador.

**Criterio de aceptación:** reproducción continua y predecible de varios vídeos, con progreso individual.

### Fase 5 — Audio avanzado

- [ ] Ecualizador y presets.
- [ ] Modo nocturno/diálogo.
- [ ] Retraso y preferencias de idioma.

**Criterio de aceptación:** controles de audio reales, sin efectos que saturen ni eleven el consumo de forma excesiva.

### Fase 6 — Códecs y compatibilidad

- [ ] Matriz de pruebas.
- [ ] Reproducir muestras de códecs frecuentes y problemáticos.
- [ ] Comparar extensiones de Media3 y motores alternativos.
- [ ] Elegir por evidencia, no por promesas de “reproduce todo”.

**Criterio de aceptación:** compatibilidad probada y explicada con resultados reproducibles; APK y RAM dentro de objetivos acordados.

### Fase 7 — Red y extras

- [ ] URL, HLS/DASH.
- [ ] SMB/WebDAV/DLNA/NAS si el peso y complejidad están justificados.
- [ ] PiP y Cast según utilidad y pruebas.

### Fase 8 — Estabilización y release

- [ ] Automatizar pruebas unitarias/UI apropiadas.
- [ ] Probar en dispositivo real.
- [ ] Crear y asegurar firma release estable.
- [ ] Verificar actualizaciones sin desinstalar.
- [ ] Preparar APK final y changelog.

---

## 6. Versión actual y evidencia

**Versión de código revisada:** 0.4.6  
**versionCode:** 21  
**Build debug:** CI aprobado en Build 144; pruebas JVM, `assembleDebug` y publicación del artefacto completados; APK extraído y verificado (15,497,590 bytes).

- [Build 144 / versión 0.4.6 — GitHub Actions](https://github.com/Alejandrokiriatos/ANK-Playerv/actions/runs/48792476439)
- [Build 142 / versión 0.4.5 — GitHub Actions](https://github.com/Alejandrokiriatos/ANK-Playerv/actions/runs/48791938569)
- [Build 140 / versión 0.4.4 — GitHub Actions](https://github.com/Alejandrokiriatos/ANK-Playerv/actions/runs/48791518633)
- [Build 138 / versión 0.4.3 — GitHub Actions](https://github.com/Alejandrokiriatos/ANK-Playerv/actions/runs/48790832077)
- [Build 137 / versión 0.4.2 — GitHub Actions](https://github.com/Alejandrokiriatos/ANK-Playerv/actions/runs/48789867751)
- [Build 106 / versión 0.4.0 — GitHub Actions](https://github.com/Alejandrokiriatos/ANK-Playerv/actions/runs/48757436080)
- La versión 0.4.1 añadió iconos vectoriales, sincronización de sliders y selector explícito de velocidad. Su CI falló porque `PlayerScreen.kt` no importaba `com.ank.player.R`; el import se corrigió en 0.4.2.
- La versión 0.4.2 contiene la corrección del import `R` y los ajustes iniciales de áreas táctiles y aviso de subtítulo.
- La versión 0.4.3 sincronizó el volumen con cambios externos del sistema y añadió estados visuales propios de buffering, error y reproducción terminada. Build 138: pruebas JVM, `assembleDebug` y publicación de artefacto completados con éxito.
- APK debug 0.4.3 verificado: 15,497,596 bytes; SHA-256 `1844b3b493925aab5951e9323faccfcd7e92d4c0b7cda8dffb330dfaa5993a5e`. La firma release permanente sigue pendiente.
- La versión 0.4.4 incorpora caché persistente de miniaturas en `cacheDir` con límite de 32 MiB y expulsión LRU. Build 140: pruebas JVM, `assembleDebug` y publicación de artefacto completados con éxito.
- APK debug 0.4.4 verificado: 15,497,588 bytes; SHA-256 `8d042e703a27a2990c69c704f4d0628232926a45a98bbff7902f5bb60628339c`. La caché puede regenerarse si Android borra el directorio temporal de la aplicación.
- La versión 0.4.5 muestra fotogramas reales como portadas de carpetas y comparte la caché de miniaturas con las filas de vídeo. Build 142: pruebas JVM, `assembleDebug` y publicación del artefacto completados con éxito.
- APK debug 0.4.5 verificado: 15,497,606 bytes; SHA-256 `4c4caf46ac98c2e5e461a9df9e27e44b837fbb25ad6b9075c39809c575ec3c0d`. La apariencia y desplazamiento de las tarjetas aún requieren prueba en el teléfono.
- La versión 0.4.6 añade observación de MediaStore y resincronización automática agrupada para mantener la biblioteca al día. Build 144: pruebas JVM, `assembleDebug` y publicación del artefacto completados con éxito.
- APK debug 0.4.6 verificado: 15,497,590 bytes; SHA-256 `684ee247be8e7dafeb99b1ff66ce1c62739fd763ccfb1012130534bd73c99c39`. Falta validar en el teléfono que los cambios de carpetas/ficheros disparen una actualización sin reescaneos repetitivos.
- [Repositorio ANK-Playerv](https://github.com/Alejandrokiriatos/ANK-Playerv)

**No consta prueba física documentada.** Por tanto, no se considera verificada en un teléfono real la apariencia de 0.4.1, la interacción de los controles, rotación, gestos, permisos o funcionamiento prolongado del servicio.

---

## 7. Bitácora de cambios

| Fecha | Versión/commit | Trabajo | Estado |
|---|---|---|---|
| 11-12-2026 | 0.4.6 | Observador MediaStore con resincronización automática agrupada; versionCode 21 | [x] Build 144: pruebas JVM, assembleDebug y APK verificados; validación física pendiente |
| 11-12-2026 | 0.4.5 | Portadas con fotogramas reales en las tarjetas de carpeta; versionCode 20 | [x] Build 142: pruebas JVM, assembleDebug y APK verificados |
| 11-12-2026 | 0.4.4 | Caché interna persistente de miniaturas con tope de 32 MiB y expulsión LRU; versionCode 19 | [x] Build 140: pruebas JVM, assembleDebug y APK verificados |
| 11-12-2026 | 0.4.3 | Sincronización del slider con volumen externo; estados propios de buffering, error recuperable y vídeo terminado; versionCode 18 | [x] Pruebas JVM, assembleDebug y artefacto APK verificados en Build 138 |
| 11-12-2026 | 0.4.2 | Corrección del import `com.ank.player.R`; hitboxes rápidos de 48 dp; aviso de subtítulo temporal (2,5 s) para evitar overlays permanentes; versionCode 17 | [x] CI Build 137 aprobado |
| 11-12-2026 | 0.4.1 | Iconos vectoriales propios, sliders sincronizados con gestos, selector explícito de velocidad y retirada de acciones ficticias/controles sin cola real | [x] Código integrado; CI fallido por import faltante, corregido en 0.4.2 |
| 11-12-2026 | Proyecto | Estudio comparativo de MX Player, VLC, mpv-android y Just+; creación de MASTER_PLAN.md y AGENTS.md; regla obligatoria de lectura antes de cambiar el repositorio | [x] Guardado en main |
| 11-12-2026 | 0.4.0 | Primera interfaz propia Compose, controles centrales, barra de progreso, menú, sliders de brillo/volumen y autoocultación | [~] Implementada; falta validar/pulir en dispositivo |
| 11-12-2026 | 0.3.1 | Estado de navegación, reintento de escaneo, gestión de intents y guardado de progreso por eventos; pruebas unitarias | [x] Compilado y pruebas JVM aprobadas |
| 11-12-2026 | 0.3.0 | Correcciones de biblioteca, brillo, búsqueda global, caché LRU de miniaturas y apertura compartida | [x] Compilado |
| 11-12-2026 | 0.2.9 | Rediseño inicial de biblioteca y agrupación del menú de audio/subtítulos | [x] Código integrado |
| 11-12-2026 | 0.2.8 | MediaSessionService, audio en segundo plano y controles del sistema | [x] Código integrado; prueba física pendiente |
| 11-12-2026 | 0.2.7 | Gestos verticales de brillo y volumen | [x] Código integrado |
| 11-12-2026 | 0.2.6 | Progreso de reproducción y reanudar/empezar de cero | [x] Código integrado |
| 11-12-2026 | 0.2.5 | Extracción de fotograma como alternativa a miniaturas MediaStore | [x] Código integrado |
| 11-12-2026 | 0.2.0 | Biblioteca MediaStore por carpetas, miniaturas, búsqueda y pantalla completa | [x] Código integrado |
| 11-12-2026 | 0.1.x | Reproducción local, pistas de audio/subtítulos y subtítulos externos | [x] Código integrado |

**Regla de bitácora:** cada nuevo trabajo que cambie el estado del producto debe añadir una fila y actualizar las casillas correspondientes. Si una fase requiere prueba física, mantenerla [~] o [ ] hasta que esa prueba exista.

---

## 8. Fuentes de referencia

- [MX Player — Google Play](https://play.google.com/store/apps/details?id=com.mxtech.videoplayer.ad)
- [VLC para Android — VideoLAN](https://www.videolan.org/vlc/download-android.html)
- [mpv-android — GitHub](https://github.com/mpv-android/mpv-android)
- [Just+ Player — GitHub](https://github.com/just-plus-player/just-plus-player)
- [Media3 — documentación oficial de Android](https://developer.android.com/media/media3)



---

## 9. ANK Shadow — aplicación independiente en el mismo repositorio

ANK Shadow se desarrolla en el módulo `:shadow`, separado de `:app` (ANK Player). La separación conserva el identificador `com.ank.player` y evita sustituir la aplicación de vídeo.

### Primera base técnica (rama `feature/ank-shadow-foundation`)

- [x] Crear el módulo Android independiente `:shadow` con `applicationId = com.ank.shadow`.
- [x] Mantener intacto el módulo `:app` y su identificador `com.ank.player`.
- [x] Crear la interfaz inicial con Kotlin y Jetpack Compose, marca ANK y paleta blanca/azul con rojo de acento.
- [x] Integrar Android System WebView (Chromium) para navegación básica.
- [x] Añadir barra de direcciones que acepta URL o texto de búsqueda.
- [x] Añadir Google, Bing, DuckDuckGo, Brave Search y Startpage como buscadores seleccionables.
- [x] Añadir controles funcionales de atrás, adelante, inicio y recarga.
- [x] Implementar perfil Normal con cookies y sin historial propio persistente de la aplicación.
- [x] Implementar perfil Sombra en proceso y directorio de datos WebView separados, con limpieza de cookies, caché y almacenamiento web al cerrar y al iniciar otra sesión.
- [x] Desactivar cookies de terceros; restringir acceso a archivos/contenido local y contenido mixto; mantener Safe Browsing activo cuando el sistema lo soporte.
- [x] Añadir pruebas unitarias del resolvedor de direcciones y la codificación de búsquedas.
- [x] Workflow CI ampliado para probar ambos módulos y compilar los dos APK debug; GitHub Actions Run 51063412155 completó las pruebas JVM y `assembleDebug` con éxito.
- [~] Escudo inicial de anuncios/rastreadores por dominio integrado en WebView: reglas locales sin conexión, interruptor activo por defecto, contador de solicitudes bloqueadas y actualización manual de la lista StevenBlack (MIT). Añadidos parser y tests; falta validar compilación, compatibilidad de sitios y rendimiento en dispositivo.
- [~] Pestañas múltiples básicas: abrir hasta 8, cambiar entre pestañas, cerrar y conservar la URL de cada una mediante estado restaurable. La implementación usa un único WebView; al cambiar se vuelve a cargar la URL y se limpia la pila de atrás para no mezclar navegación entre pestañas. No conserva páginas vivas ni historial independiente por pestaña. Tests JVM cubren límite, selección, cierre y serialización/restauración. Descargas y permisos web explícitos siguen pendientes.
- [x] Marcadores e historial local persistentes en el perfil Normal, con límite de 200 entradas cada uno, apertura desde las listas, eliminación individual de marcadores y borrado del historial. El modo Sombra no consulta ni escribe esta biblioteca.
- [~] Descargas HTTP/HTTPS en el perfil Normal mediante Android DownloadManager, con aviso del sistema, nombre de archivo saneado, lista local de las 100 solicitudes recientes y acceso a Descargas de Android. Se bloquean en Sombra para evitar guardar archivos fuera de la sesión; quedan pendientes CI y prueba real de descarga.
- [~] Pruebas visuales y funcionales en dispositivo Android real, incluido el cierre/limpieza de Sombra, persistencia al rotar y comportamiento del escudo. Captura de usuario detectó pantalla inicial mal dibujada; WebView se oculta mientras se muestra HomeLanding para evitar superposición blanca. CI y repetición de prueba física pendientes.
- [ ] Medir tamaño final, RAM, consumo y rendimiento en teléfono de gama baja/media.

**Límites declarados:** el escudo filtra solicitudes a dominios conocidos de anuncios y rastreadores; no elimina elementos visuales y puede dejar pasar anuncios servidos desde el mismo dominio que la página. La actualización de listas es manual. Sombra elimina datos del perfil WebView al cerrar y al iniciar una sesión nueva; no garantiza borrado forense del almacenamiento físico ni anonimato frente a IP, fingerprinting o vigilancia de red.

**Estado:** la base, el escudo por dominios y la restauración de página/rotación cuentan con CI aprobado. El run 51066233649 (commit `607161a9fa460da0f1baf553de8dc000a18fe306`) ejecutó pruebas JVM, compiló ambos APK y publicó el artefacto. El ZIP y ambos APK se descargaron y verificaron; la prueba física en Android sigue pendiente.

## 10. Bitácora de ANK Shadow

| Fecha | Versión/rama | Trabajo | Estado |
|---|---|---|---|
| 22-12-2026 | 0.3.1 | Corregir primera pantalla: WebView invisible mientras se muestra la portada Compose, visible al navegar; evita que el WebView vacío tape el inicio | [~] Corrección añadida tras captura real; CI y repetición en el Tecno pendientes |
| 22-12-2026 | 0.3.0 | Descargas normales con DownloadManager, limpieza/saneado de nombres y lista local reciente; descargas desactivadas en Sombra | [~] Código añadido; CI y prueba de descarga real pendientes |
| 22-12-2026 | 0.2.0 | Marcadores e historial local persistentes del perfil Normal; modo Sombra sin escritura de historial; 7 pruebas nuevas | [x] CI 51199218909 aprobado; ambos APK compilados y ZIP íntegro/verificado. Prueba física pendiente |
| 22-12-2026 | 0.1.0 / `feature/ank-shadow-foundation` | Módulo independiente, Compose/WebView, cinco buscadores, perfiles Normal/Sombra y primera base funcional | [x] Run 51063412155: pruebas JVM y APKs de la base inicial verificados. Prueba física pendiente |
| 22-12-2026 | commit `8f8ca76a` → corrección `8ff8192` | Escudo por dominios con lista StevenBlack MIT, reglas offline, actualización manual, interruptor/contador; tests nuevos; restauración URL y conservación de sesión Sombra al rotar | [~] Primer CI detectó import y padding inválidos; corregidos en `8ff8192`. Validación del commit posterior pendiente |
| 22-12-2026 | CI de ANK Shadow | Evitar compilaciones duplicadas por cada push de la rama y por el evento PR; la rama feature se valida mediante el workflow del PR, main conserva el build por push | [x] Run 51066233649 aprobado; artefacto publicado y verificado |
| 22-12-2026 | ANK Shadow — pestañas | Añadir apertura, selección y cierre de hasta 8 pestañas; persistir la URL por pestaña y aislar la pila de atrás al cambiar | [x] CI 51196563704 aprobado tras corregir el ámbito de `Saver.save` en `d7bcb216`; pruebas JVM y compilación de ambos APK completadas. Prueba física y validación de páginas vivas/historial independiente pendientes |

### Evidencia de compilación y artefactos (22-12-2026)

- GitHub Actions: [Run 51063412155 — base inicial](https://github.com/Alejandrokiriatos/ANK-Playerv/actions/runs/51063412155) — [x] finalizado correctamente.
- Iteración del escudo y restauración de página/rotación: commit `8ff81926dd8dc1f36ce5043781c7b44333e8d212`; la ejecución final consolidada y la deduplicación de CI quedaron en el commit `607161a9fa460da0f1baf553de8dc000a18fe306`. [Run 51066233649](https://github.com/Alejandrokiriatos/ANK-Playerv/actions/runs/51066233649): [x] pruebas JVM, compilación de ambos APK y publicación del artefacto completadas correctamente.
- Artefacto actualizado `ank-android-debug-apks` (24,696,568 bytes), SHA-256 ZIP `136b3450a79325e59033226d5d7b9cbefaba2848a91c7285c82b9b2e5e041ea6`; ZIP íntegro y ambos APK extraídos y comprobados.
- ANK Shadow debug APK actualizado: 28,225,025 bytes; SHA-256 `040e729b7922ccbd5bcf023e1453d09874c3a872df6c51d6f843d1d267c08e2d`.
- ANK Player debug APK actualizado: 15,497,587 bytes; SHA-256 `96b4d1c3da3e44bfc34352499699f04f210b5fc509b76e24611e9d519fcd6dc0`.
- Ambos APK se extrajeron del ZIP sin errores; se comprobó la estructura ZIP de cada APK. No se ha probado instalación ni navegación en un dispositivo físico.
- La interfaz de pestañas se añadió en `4f451ee8cf0389918ba5e2505f534e1b761608b4`; cierre activo corregido en `0c6434009091bed95f7ecdcd67850d157f54466c`. El modelo `BrowserTabsState`, Saver restaurable y tests JVM se añadieron en `d84019a5`, `396af689`, `6b456b24` y `c64ab544`. El run `51192395225` falló al compilar por tipos del Saver y por tratar `BrowserTab` como `String` en la interfaz; correcciones en `16cff5cd`, `e5de991` y `a4a005a`. El último error del test de serialización se corrigió en `d7bcb216ecb2fa333c0928c95d9fa109c5e800d8`. [Run 51196563704](https://github.com/Alejandrokiriatos/ANK-Playerv/actions/runs/51196563704): [x] pruebas JVM, compilación de `:app` y `:shadow`, y publicación del artefacto completadas correctamente. Artefacto `ank-android-debug-apks` (24,711,247 bytes), SHA-256 ZIP `7542b2b2320bdcd1d603ada46d23c1205f3c180b3bb74fb2a0a2169532f2c059`; APK Shadow 28,257,793 bytes, SHA-256 `424409903910ac9cd8f965e0d57608e9f96c434ad8362d9a7e9b1efa8d3abc6a`; APK Player 15,497,587 bytes, SHA-256 `c2d5d9a0ce4e13e76ec76ebc8bb439e8c3d9e88f024cb598a782960dedea4f48`. ZIP y ambos APK se extrajeron y comprobaron sin errores. No se ha probado instalación ni navegación en un dispositivo físico.

- ANK Shadow 0.2.0 / commit de código `8cd06952b3163d9fa73d2cf9e3307f7703ac445c`. [GitHub Actions Run 51199218909](https://github.com/Alejandrokiriatos/ANK-Playerv/actions/runs/51199218909): [x] pruebas JVM, `:app:assembleDebug`, `:shadow:assembleDebug` y publicación de artefacto completados correctamente.
- Artefacto `ank-android-debug-apks`, ID `17607346189`, ZIP 24,736,362 bytes; SHA-256 `f3d0854f8a27822efa960205ccf043fd61c60129674fedb82999a073cf6cd094`. ZIP probado con `unzip -t`, sin errores.
- APK ANK Shadow 0.2.0: 28,323,329 bytes; SHA-256 `6c8e654b618fe9a3088094f03f87f33f1c024f6e3484a4a90eaf6ecaf20e7183`.
- APK ANK Player: 15,497,589 bytes; SHA-256 `3181d7ee1cd8a50919a18ed7702e12e08581fc8714ba62e23bc680869fd4a671`.
- Ambos APK se extrajeron del ZIP validado. No hay evidencia de instalación, navegación ni prueba de limpieza Sombra en un dispositivo físico; esas validaciones siguen pendientes.
