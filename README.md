# Cuy TV

Aplicación Android en Kotlin y Jetpack Compose. Cuy TV 0.5.1 incluye bibliotecas de plugins en Inicio, búsqueda, favoritos y listas de TV y radio por M3U.

## Compilación en Windows

Se requiere un JDK 17 o 21 y Android SDK Platform 35. Abre esta carpeta en Android Studio o ejecuta lo siguiente desde PowerShell con `JAVA_HOME` y el SDK configurados.

```powershell
.\gradlew.bat :app:assembleDebug :app:lintDebug
node --test Pruebas/Integration-Tests/catalog.test.mjs
```

El APK de pruebas queda en `app/build/outputs/apk/debug/app-debug.apk`.

La prueba de interfaz comprueba búsqueda, reproducción, favoritos y reanudación en un emulador móvil. Usa el identificador del emulador de `adb devices`.

```powershell
.\Pruebas\Integration-Tests\smoke-android.ps1 -Device emulator-5570
```

## Plugin de catálogo

La aplicación carga la versión de catálogo incluida en `app/src/main/assets/cuy-tv-base`. Antes de ejecutar JavaScript, valida la API 35 y la firma ECDSA del manifiesto, el script y el catálogo. El inicio y la búsqueda llaman respectivamente a `home.getRows` y `catalog.search`. La clave pública fijada se distribuye dentro del APK. El código JavaScript se ejecuta sin acceso a clases Java o Android.

Si cambias los archivos firmados, usa una clave privada de desarrollo fuera del proyecto. En este equipo la clave vigente se conserva en `%LOCALAPPDATA%\CuyTV\keys\catalog-development.pem`. El comando `public` reemplaza la clave pública fijada y exige recompilar el APK.

```powershell
node Codigo/Plugin-SDK/seal.mjs generate C:/ruta-privada/cuy-catalog.pem
node Codigo/Plugin-SDK/seal.mjs public C:/ruta-privada/cuy-catalog.pem app/src/main/assets/bundled-catalog-key.der
node Codigo/Plugin-SDK/seal.mjs sign C:/ruta-privada/cuy-catalog.pem app/src/main/assets/cuy-tv-base
node Codigo/Plugin-SDK/seal.mjs verify app/src/main/assets/bundled-catalog-key.der app/src/main/assets/cuy-tv-base
```

## Plugins de GitHub

En Cuy TV 0.3.0, **Mi servidor** admite catálogos JSON y listas M3U por URL HTTPS, además de archivos M3U locales. Las listas locales requieren direcciones absolutas. Después de importarlas, **En vivo** agrupa los canales y emisoras y permite filtrar por TV o radio. **Enlaces directos** admite HLS, DASH y audio.

En Android, abre **Plugins → Explorar** para buscar, filtrar e instalar desde cada tarjeta. **Comunidad** muestra **Biblia en audio** y **Radio pública de Colombia**. En **Instalados** puedes gestionar tus plugins y buscar actualizaciones de ambos canales firmados en GitHub. El APK incluye los índices iniciales para que el catálogo siga disponible sin conexión.

**Inicio** muestra las bibliotecas instaladas, con filtros de Cine y Audio. Las señales de **Radio pública de Colombia** aparecen en **En vivo → Radio**. Los cortos de demostración están en **Ajustes → Cortos de demostración**.

La opción **Gestionar** permite importar un catálogo personalizado. Los proveedores de catálogo aceptan un JSON HTTPS con una lista `items`. Cada registro requiere `id`, `title`, `kind` y `videoUrl`. Los proveedores de Internet Archive requieren además `credit` y `license`.

El APK guarda la clave pública del canal. El índice firmado selecciona y versiona adaptadores incluidos en la app. Distribuir un nuevo tipo de complemento requiere recompilar el APK. [Repositorio del índice](https://github.com/thevidarthe/cuytv-plugins).

## Créditos

- *Sintel* © Blender Foundation. Fragmento del tráiler y fotograma de portada. [Proyecto Durian](https://durian.blender.org/sharing/), [tráiler W3C](https://media.w3.org/2010/05/sintel/trailer.mp4).
- *Génesis*, Reina-Valera Antigua, narrado por Elsa Gallo. Ocho grabaciones de LibriVox identificadas como dominio público en EE. UU. [Proyecto LibriVox](https://librivox.org/genesis-reina-valera-version/).
- Radio Nacional de Colombia y Radiónica. Señales en vivo de RTVC. [Radio Nacional](https://www.rtvc.gov.co/senal-en-vivo-radio-nacional-de-colombia-rtvc), [Radiónica](https://www.rtvc.gov.co/tags/senal-en-vivo).
- *Big Buck Bunny* © 2008 Blender Foundation / www.bigbuckbunny.org. Fragmento del tráiler y fotograma de portada. [Proyecto Peach](https://peach.blender.org/about/), [tráiler W3C](https://media.w3.org/2010/05/bunny/trailer.mp4).
- *Tears of Steel* (CC) Blender Foundation. Fragmento de la película y fotograma de portada. [Proyecto Mango](https://mango.blender.org/sharing/), [descarga de Blender](https://download.blender.org/demo/movies/ToS/).

Los fragmentos se recortaron, redimensionaron y volvieron a codificar. [Licencia CC BY 3.0](https://creativecommons.org/licenses/by/3.0/).
