# ANK Android — Player + Shadow

Este repositorio contiene dos aplicaciones Android independientes bajo la marca ANK. Cada una tiene su propio módulo e identificador de paquete para que sus instalaciones y actualizaciones no se mezclen.

## Aplicaciones

### ANK Player
Reproductor Android local basado en Kotlin, Jetpack Compose y AndroidX Media3.

- Application ID: `com.ank.player`
- Versión de referencia: 0.4.6
- Android mínimo: 6.0 (API 23)
- Reproducción local, biblioteca por carpetas, subtítulos y controles propios.
- Sin publicidad; la biblioteca y la reproducción local no dependen de internet.

El identificador `com.ank.player` se conserva para no romper sus actualizaciones.

### ANK Shadow
Navegador Android en desarrollo, basado en Kotlin, Jetpack Compose y Android System WebView (Chromium).

- Application ID: `com.ank.shadow`
- Versión inicial: 0.1.0
- Android mínimo: 9.0 (API 28)
- Buscadores seleccionables: Google, Bing, DuckDuckGo, Brave Search y Startpage.
- Perfil Normal: conserva cookies para mantener las sesiones de los sitios.
- Perfil Sombra: proceso y directorio de datos WebView separados; se limpian cookies, caché y almacenamiento web al cerrar y también al iniciar una nueva sesión.
- Cookies de terceros desactivadas, Safe Browsing habilitado cuando está disponible, acceso a archivos locales y contenido mixto bloqueados.

**Límites de esta primera base:** todavía no incluye bloqueo completo de anuncios/rastreadores, pestañas múltiples, historial persistente, marcadores ni gestor de descargas. No se anuncia anonimato ni protección absoluta frente a fingerprinting. La limpieza de Sombra es una medida de privacidad del perfil WebView, no una garantía de borrado forense del almacenamiento físico.

## Estructura
- `:app` — ANK Player (se conserva).
- `:shadow` — ANK Shadow (aplicación independiente).

## Compilación y pruebas
El proyecto utiliza Gradle 8.13, Android Gradle Plugin 8.13.2, Kotlin 2.2.10, JDK 17 y compile SDK 36.

```bash
gradle --no-daemon testDebugUnitTest assembleDebug
```

Artefactos:
- Player: `app/build/outputs/apk/debug/app-debug.apk`
- Shadow: `shadow/build/outputs/apk/debug/shadow-debug.apk`

GitHub Actions prueba y compila ambos módulos en pushes a `main` o a ramas `feature/ank-shadow-*`, además de las solicitudes de integración a `main`.

## Firma y actualizaciones
Las compilaciones debug son para pruebas. No hay keystore release incluido. Cada aplicación necesita una clave de firma privada y permanente antes de distribuir versiones release. Nunca se deben subir keystores ni contraseñas a GitHub.
