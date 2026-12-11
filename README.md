# Cuy TV

Aplicación Android y Android TV en Kotlin y Jetpack Compose. Inicio, Buscar, En vivo y Mi lista muestran el contenido de las bibliotecas instaladas.

## Tienda de plugins

- **Explorar** busca por nombre, categoría y alias. Cada ficha permite instalar en un toque.
- **Comunidad** ofrece Biblia en audio, Radio pública de Colombia, Televisión pública, Documentales de archivo y Audio cultural.
- **Instalados** consulta GitHub y muestra el filtro **Pendientes** con las actualizaciones disponibles.

El APK fija la clave pública ECDSA y lleva un índice inicial. Las fichas comunitarias nuevas vinculan la versión a un catálogo mediante SHA-256. El catálogo se descarga desde GitHub. La app comprueba sus bytes y valida los medios antes de sustituir la biblioteca instalada. Una actualización fallida conserva la versión anterior. [Índices y desarrollo de proveedores](https://github.com/thevidarthe/cuytv-plugins).

**Mi servidor** admite catálogos JSON y listas M3U de TV y radio. **Enlaces directos** admite HTTPS con MP4, WebM, HLS, DASH y formatos de audio. Se usan desde **Gestionar** para fuentes personales.

## Compilación en Windows

Abre el proyecto en Android Studio o configura un JDK 17 o 21 y Android SDK Platform 35.

```powershell
.\gradlew.bat :app:testDebugUnitTest :app:assembleDebug :app:lintDebug
node --test Pruebas/Integration-Tests/catalog.test.mjs
.\Pruebas\Integration-Tests\smoke-android.ps1 -Device emulator-5570
```

El APK de depuración queda en `app/build/outputs/apk/debug/app-debug.apk`.

## Fuentes de los catálogos

- Génesis, narrado por Elsa Gallo. [LibriVox](https://librivox.org/genesis-reina-valera-version/).
- Cuentos de la selva, de Horacio Quiroga, narrados por voluntarios. [LibriVox](https://librivox.org/cuentos-de-la-selva-para-los-ninos-by-horacio-quiroga/).
- Señal Colombia, Canal Institucional, Radio Nacional y Radiónica. [RTVC](https://www.rtvc.gov.co/).
- San Francisco antes del terremoto, de Miles Brothers. [Prelinger Archives](https://archive.org/details/TripDown1905) · [Biblioteca del Congreso](https://www.loc.gov/item/00694408/).
