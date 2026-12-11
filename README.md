# Cuy TV

Aplicación Android y Android TV en Kotlin y Jetpack Compose. Inicio, Buscar, En vivo y Mi lista muestran el contenido de las bibliotecas instaladas.

## Tienda de plugins

- **Explorar** busca por nombre, categoría y alias. Cada ficha permite instalar en un toque.
- **Comunidad** ofrece Biblia en audio, Radio pública de Colombia, Televisión pública, Documentales de archivo, Audio cultural, Vampi TV y Premium TV.
- **Instalados** consulta GitHub y muestra el filtro **Pendientes** con las actualizaciones disponibles.

El APK fija la clave pública ECDSA y lleva un índice inicial. Las fichas comunitarias nuevas vinculan la versión a un catálogo mediante SHA-256. El catálogo se descarga desde GitHub. La app comprueba sus bytes y valida los medios antes de sustituir la biblioteca instalada. Una actualización fallida conserva la versión anterior. [Índices y desarrollo de proveedores](https://github.com/thevidarthe/cuytv-plugins).

**Mi servidor** admite catálogos JSON y listas M3U de TV y radio. **Enlaces directos** admite HTTPS con MP4, WebM, HLS, DASH y formatos de audio. Se usan desde **Gestionar** para fuentes personales.

## Compilación en Windows

Abre el proyecto en Android Studio o configura un JDK 17 o 21 y Android SDK Platform 35.

```powershell
.\gradlew.bat :app:testDebugUnitTest :app:assembleDebug :app:lintDebug
node --test Pruebas/Integration-Tests/*.test.mjs
.\Pruebas\Integration-Tests\smoke-android.ps1 -Device emulator-5570
```

El APK de depuración queda en `app/build/outputs/apk/debug/app-debug.apk`.

## Fuentes de los catálogos

- Génesis, narrado por Elsa Gallo. [LibriVox](https://librivox.org/genesis-reina-valera-version/).
- Cuentos de la selva, de Horacio Quiroga, narrados por voluntarios. [LibriVox](https://librivox.org/cuentos-de-la-selva-para-los-ninos-by-horacio-quiroga/).
- Señal Colombia, Canal Institucional, Radio Nacional y Radiónica. [RTVC](https://www.rtvc.gov.co/).
- San Francisco antes del terremoto, de Miles Brothers. [Prelinger Archives](https://archive.org/details/TripDown1905) · [Biblioteca del Congreso](https://www.loc.gov/item/00694408/).

## Ajustes y funciones oficiales

En Ajustes puedes cambiar el DNS, probar la resolución de api.github.com, elegir la paleta y vincular tu cuenta mediante el bot de Cuy TV. Live integra las señales públicas de RTVC. Social guarda tu comentario y reacción en el dispositivo y permite compartir mediante Android. Los tres proveedores oficiales se distribuyen con el APK. [Funcionamiento del bot](telegram-bot/README.md) · [Investigación de Kino y diferencias verificadas](docs/kino-referencia.md)

En Plugins → Xuper puedes buscar los proveedores del inventario público. Las adaptaciones disponibles se instalan desde sus fichas. Los demás indican su versión de API y su estado. [Manifiestos y contratos revisados](docs/xuper-manifiestos.json)

## Cuy TV 0.9.0

En **En vivo → Añadir TV y radio por país** se pueden buscar países y añadir sus emisoras y canales. La colección inicial reúne 11.978 entradas de TV HLS y 18.030 de radio de 235 países y territorios, según las selecciones de IPTV-org y Radio Browser. La disponibilidad depende del emisor y del territorio.

**Plugins → Xuper → VerPelis** instala el catálogo de películas. Al iniciar una película la app ofrece instalar el resolver si falta, muestra los servidores que devuelve el sitio y admite medios HTML5 o el reproductor interactivo del proveedor. Las fichas muestran las imágenes publicadas por la fuente cuando están disponibles.

El reproductor nativo usa controles superpuestos, ajuste de imagen, subtítulos según pista, estado de carga y reintento. La revisión gráfica de Kino cubrió los 815 PNG del APK 0.9.96 build 1389. La tabla Android identifica 813 entradas y otras dos son iconos de plugins en assets. Hay 735 huellas distintas. Los archivos incluyen varias densidades y estados de controles, Cast y componentes de Android. [Inventario de imágenes](docs/kino-png.csv)
