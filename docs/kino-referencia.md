# Kino en el Xiaomi y en GitHub

Inspección del 11 de diciembre de 2026. El Xiaomi tenía Kino 0.9.96, paquete `com.arkiv.player.light`, compilación 1382. El APK de referencia de CUYTV también declara 0.9.96, compilación 1389. Su SHA-256 es `353a0e6f7a2e4fb57164b99944e5db4d97c753f0f3557d7f7d88d90dd34bcdbe`. Se contrastaron los textos del APK, las pantallas del teléfono, la pantalla inicial del emulador y las revisiones públicas enlazadas abajo. No se entró a ninguna cuenta de Kino ni se cambió la selección de red del usuario en Kino.

## Acceso, perfil, emparejamiento y sincronización

| Función de Kino | Evidencia y alcance | Situación en Cuy TV |
|---|---|---|
| Validar el aparato | En el emulador, la pantalla inicial indicaba que requiere pertenecer al grupo de Telegram y que el servidor estaba inaccesible. El APK contiene instrucciones para abrir el bot por QR o pedirle un código con /codigo. Los textos especifican cinco dígitos, diez minutos y un solo uso por aparato. No se probó ese canje contra el servidor de Kino. | El bot propio verifica la identidad mediante desafío y firma. La pertenencia a un grupo, el QR y el canje de códigos numéricos requerirían decisiones de producto e implementación propias. |
| Volver a verificar Telegram | En el Xiaomi aparece Ajustes → App → Cuenta de Telegram → Reautenticar Telegram. La documentación ofrece una acción para que un plugin pida abrir esa pantalla. | Cuy TV vincula desde Ajustes y conserva el perfil verificado. |
| Permitir identidad a un plugin | La API entrega un seudónimo distinto por plugin. Puede firmar un desafío con una clave del Android Keystore propia de esa instalación y plugin. El token de cuenta está reservado a autores de confianza. La concesión requiere una acción del usuario. [Contrato de identidad](https://github.com/kinotvapp/kino-plugins/blob/b4dab928476820c671bcb8470bc01936c2367522/docs/identity.md) | El comprobante de Cuy TV autentica al usuario ante su app. Faltan consentimiento por plugin, seudónimos y atestación del cliente para autenticar servidores de plugins. |
| Perfiles locales | Ajustes → App ofrece crear, cambiar y editar perfiles. Los ajustes globales tienen su propia pantalla. | Hay perfil local invitado e identidad Telegram. Falta un selector de varios perfiles con biblioteca independiente. |
| Controlar la TV | En Ajustes → Conectar, el Xiaomi busca aparatos de la red Wi-Fi. También ofrece IP y código mostrado por el otro aparato. En Sincronización se seleccionan los perfiles que viajan. | Falta verificar un segundo aparato físico e implementar emparejamiento y sincronización por perfil. |
| Google Drive, Telegram o servidor personal | Los repositorios documentan copias de sincronización. Drive usa autorización de Google por código. Sync-Gram usa un bot. Sync-Gram Cuenta guarda una copia cifrada en Mensajes guardados de la cuenta de Telegram. Sync Servidor incluye un servidor independiente. [Drive](https://github.com/kinotvapp/kino-plugin-sync-gdrive/blob/8bd76be1f188e0d73bcd097c27efb8008266c79e/README.md) · [Cuenta de Telegram](https://github.com/kinotvapp/kino-plugin-sync-gram-account/blob/649575043826a9a92cca2a378f80a48449fef442/README.md) · [Servidor](https://github.com/kinotvapp/kino-plugin-sync-server/blob/55a7e171b70179062a8a42fe23671e55e9f68ab1/README.md) | Cuy TV guarda progreso en SQLite local. Estas referencias sirven para desarrollar sincronización. La investigación no encontró evidencia de que Drive sirva para entrar a la app principal de Kino. |
| Otros códigos | El Xiaomi muestra la pantalla global «Código» con «Aplicar código». El APK también contiene textos de PIN parental. El README del proxy OAuth de GitHub lo asigna al creador web de temas. [Proxy del creador](https://github.com/kinotvapp/kino-plugins/blob/b4dab928476820c671bcb8470bc01936c2367522/github-oauth-worker/README.md) | Cada flujo necesita propósito y permisos independientes. La pantalla «Aplicar código» por sí sola no identifica qué derecho otorga cada código. |

## DNS seguro

En el Xiaomi, Ajustes → Ajustes de todos los perfiles → Red mostraba OpenDNS seleccionado. El menú ofrecía Automático (predeterminado), Cloudflare, Google, Quad9, OpenDNS, AdGuard y Ninguno (el del dispositivo). La observación confirma los nombres y el ámbito global. El orden de intentos del modo automático y el transporte de cada ruta interna de Kino no se verificaron.

Cuy TV implementa DNS sobre HTTPS con OkHttp para los catálogos, la activación del bot y Media3. Conserva la validación TLS de los servidores y las comprobaciones de firma y huella de los catálogos. Automático prueba Cloudflare y después Google si falla la resolución de un dominio público. Delega los nombres de red local al sistema. La elección «Del dispositivo» usa la configuración de Android. El navegador y Telegram usan sus respectivas configuraciones de red. [Integración de red de Media3](https://developer.android.com/media/media3/exoplayer/network-stacks) · [DNS sobre HTTPS](https://developers.cloudflare.com/1.1.1.1/encryption/dns-over-https/)

## Qué código proporciona Kino

- **Aplicación.** El README de kino-light describe una demo con datos de muestra. kino-tv publica la licencia y una oferta de entrega del código correspondiente a quien haya recibido el programa. No se obtuvo ese código por correo. La demo y la oferta tienen alcances distintos. [Demo](https://github.com/kinotvapp/kino-light/blob/8f5d71a16b12ff17ad8f6f259ef63dba92765a0a/README.md) · [Oferta del código](https://github.com/kinotvapp/kino-tv/blob/cdc17509c5365092582ca258a28e31d3ad7bfead/NOTICE)
- **Tienda.** El APK de referencia incluye los manifiestos de la tienda y el tema en assets/builtin, además de un índice inicial. La tienda oficial implementa pluginStore y entrega entradas al host, que decide cómo mostrarlas, solicita consentimiento y controla la instalación. Cuy TV usa su propio índice firmado. Quedan pendientes permisos por capacidad y varias tiendas. [Tienda oficial](https://github.com/kinotvapp/kino-plugin-store/blob/b017c70bb830e0ec391711221166c1b23a553065/README.md) · [Contrato de tiendas](https://github.com/kinotvapp/kino-plugins/blob/b4dab928476820c671bcb8470bc01936c2367522/docs/plugin-stores.md)
- **SDK.** El kit público permite comprobar manifiestos y ejecutar los proveedores en Node con los límites del host. Depender de fetch, temporizadores globales o módulos Node en un plugin no es portable. Un caso concreto en Cuy TV fue el código original de Live y Social, que esperaba un fetch global inexistente. [Kit](https://github.com/kinotvapp/kino-plugin-sdk/blob/edf41ba551871b61432e0090b92595b8a760a660/README.md)
- **Social.** El plugin de Kino tiene perfiles, publicaciones, comentarios, comunidades y moderación. El servidor público de referencia tiene pruebas separadas de autenticación y feed, y documenta PostgreSQL y Redis. El comentario, el «Me gusta» local y compartir de Cuy TV no constituyen por sí solos una red multiusuario. Para llegar allí hacen falta un backend propio, sesiones verificadas, moderación y pruebas con dos cuentas. [Plugin](https://github.com/kinotvapp/kino-social/blob/d844927df7be77378577f6dbc8df610476c6d38a/README.md) · [Servidor](https://github.com/kinotvapp/kino-social-backend/blob/7c6bc74d12685923e94f9f3cb06625ad03d8587e/README.md)
- **Live y tema.** Los contratos publicados describen cómo enumerar y resolver canales y cómo declarar colores y secciones. Para Live, la prueba de aceptación debe incluir entrega de segmentos y fotogramas en el aparato. Para Tema, debe comprobarse contraste y persistencia tras reiniciar. [Canales](https://github.com/kinotvapp/kino-plugins/blob/b4dab928476820c671bcb8470bc01936c2367522/docs/live-channels.md) · [Temas](https://github.com/kinotvapp/kino-plugins/blob/b4dab928476820c671bcb8470bc01936c2367522/docs/section-theme.md)

## Referencias para continuar el desarrollo

Para cada incorporación, registra la revisión del repositorio, el contrato del host, una acción visible y un criterio verificable en un dispositivo. Empieza por la tienda y el consentimiento, luego el emparejamiento entre dos aparatos y finalmente el servicio social con dos cuentas. Marca las discrepancias entre una maqueta, el README y una compilación instalada antes de trasladar la función.

## Inventario de la cuenta pública kinotvapp

Se consultaron los 57 repositorios públicos enumerados por GitHub, su rama predeterminada y su revisión. Se recuperaron 56 README.md de raíz y 42 manifiestos kino-plugin.json de raíz. Un guion en la columna API significa que no se identificó una versión en esa ruta. Algunos proyectos, como Sync Servidor, guardan el manifiesto en una subcarpeta. El inventario describe la cobertura documental, no una auditoría de todas las líneas, ramas o commits.

| Repositorio y revisión | README de raíz | API del manifiesto de raíz | Capacidades declaradas |
|---|---|---:|---|
| [cloudflare-quick-tunnel-kotlin](https://github.com/kinotvapp/cloudflare-quick-tunnel-kotlin/tree/22a00aeb58393fd36df1148ad296d8c096b1e70b) | Sí | — | — |
| [kino-cloudstream-bridge](https://github.com/kinotvapp/kino-cloudstream-bridge/tree/62e73063938fe5beb363799c56ba5f405b8ac83b) | Sí | — | — |
| [kino-light](https://github.com/kinotvapp/kino-light/tree/8f5d71a16b12ff17ad8f6f259ef63dba92765a0a) | Sí | — | — |
| [kino-mangatrack](https://github.com/kinotvapp/kino-mangatrack/tree/0f695be5519326fd4f8fe52967387d824f0deb2a) | Sí | 19 | screen, shared, home |
| [kino-plugin-archive](https://github.com/kinotvapp/kino-plugin-archive/tree/16f3bf9083912f201c8584118ddd6f3873a0206c) | Sí | 3 | search, home, browse, episodes, resolve, download |
| [kino-plugin-archive-audio](https://github.com/kinotvapp/kino-plugin-archive-audio/tree/7bc70d711c803924c8d0fc256aca2ddd85c839bb) | Sí | 8 | search, home, browse, episodes, resolve, download |
| [kino-plugin-audio-test](https://github.com/kinotvapp/kino-plugin-audio-test/tree/4eab4e08f08734e5bf411cc31b7cd64048fbb3e2) | Sí | 8 | home, search, episodes, resolve |
| [kino-plugin-cine-trivia](https://github.com/kinotvapp/kino-plugin-cine-trivia/tree/6aa429e37066e7224a5429e59f71380fa31e049c) | Sí | 20 | screen |
| [kino-plugin-crunchyroll-catalogo](https://github.com/kinotvapp/kino-plugin-crunchyroll-catalogo/tree/9c9862e927b57700bd7fab8037ff13da3d926b75) | Sí | 23 | home, browse, search, episodes, screen, catalog, schedule, notifications, shared, library |
| [kino-plugin-lyrics-lrclib](https://github.com/kinotvapp/kino-plugin-lyrics-lrclib/tree/3b1e3c72e25d4713918e84f18d9669f8ef7cb772) | Sí | 19 | lyrics |
| [kino-plugin-lyrics-ytmusic](https://github.com/kinotvapp/kino-plugin-lyrics-ytmusic/tree/927954431e7c6ca3e4c51e53c3d69e39b218d49e) | Sí | 19 | lyrics |
| [kino-plugin-mega-catalogo](https://github.com/kinotvapp/kino-plugin-mega-catalogo/tree/4a6add4d848e74d4ce8416d5fdab4e85d17702ab) | Sí | 23 | home, browse, search, episodes, meta, screen, catalog, schedule, notifications, shared, library |
| [kino-plugin-news](https://github.com/kinotvapp/kino-plugin-news/tree/bcb4043cc2513a4a86cae87e3e2650a5424f5673) | Sí | 14 | screen, library, schedule, shared, ai |
| [kino-plugin-oleada](https://github.com/kinotvapp/kino-plugin-oleada/tree/) | — | — | — |
| [kino-plugin-own-server](https://github.com/kinotvapp/kino-plugin-own-server/tree/763ae69dbf19f54bce41d61a42ef7296c343d498) | Sí | 7 | search, home, browse, episodes, resolve, download, channels, scopedSearch, migrate, meta, subtitles, tracking, segments |
| [kino-plugin-player-clock](https://github.com/kinotvapp/kino-plugin-player-clock/tree/df301596b290d71a94835941c21ed493d5fa96d2) | Sí | 23 | playerSlot |
| [kino-plugin-poster-pro](https://github.com/kinotvapp/kino-plugin-poster-pro/tree/5fc689d8b4bd520c929a3525141b21f0b6036307) | Sí | 9 | meta |
| [kino-plugin-sdk](https://github.com/kinotvapp/kino-plugin-sdk/tree/edf41ba551871b61432e0090b92595b8a760a660) | Sí | — | — |
| [kino-plugin-seenr](https://github.com/kinotvapp/kino-plugin-seenr/tree/726ec7346773c2dd2bd5a480e79e3174fe035561) | Sí | 7 | tracking |
| [kino-plugin-share-test](https://github.com/kinotvapp/kino-plugin-share-test/tree/717fcd04457e5fe081f5ef46eebbc701f1197fca) | Sí | — | — |
| [kino-plugin-store](https://github.com/kinotvapp/kino-plugin-store/tree/b017c70bb830e0ec391711221166c1b23a553065) | Sí | 15 | pluginStore |
| [kino-plugin-subtitlecat](https://github.com/kinotvapp/kino-plugin-subtitlecat/tree/29f8c7116a3ca9f2da4c2ebc1fa4dcc0e65eb229) | Sí | 6 | subtitles |
| [kino-plugin-sync-gdrive](https://github.com/kinotvapp/kino-plugin-sync-gdrive/tree/8bd76be1f188e0d73bcd097c27efb8008266c79e) | Sí | 14 | syncProvider, screen |
| [kino-plugin-sync-gram](https://github.com/kinotvapp/kino-plugin-sync-gram/tree/af1d4dcfc4248defd8108742d061bdba39a4f90a) | Sí | 14 | syncProvider, screen |
| [kino-plugin-sync-gram-account](https://github.com/kinotvapp/kino-plugin-sync-gram-account/tree/649575043826a9a92cca2a378f80a48449fef442) | Sí | 14 | syncProvider, socket, storageLarge, screen |
| [kino-plugin-sync-server](https://github.com/kinotvapp/kino-plugin-sync-server/tree/55a7e171b70179062a8a42fe23671e55e9f68ab1) | Sí | — | — |
| [kino-plugin-theme-crimson](https://github.com/kinotvapp/kino-plugin-theme-crimson/tree/13fdc22289d0443df77e9d1157dd7ad0ba418912) | Sí | 26 | — |
| [kino-plugin-tmdb](https://github.com/kinotvapp/kino-plugin-tmdb/tree/6f359af654e60e30ceb35f3131a6bd4faf8c92d0) | Sí | 7 | search, home, browse, episodes, resolve, meta |
| [kino-plugin-tu-mes](https://github.com/kinotvapp/kino-plugin-tu-mes/tree/252e6848a328c2a69cf44e50b0b8c4c8d0d933b0) | Sí | 17 | screen, library, ai, schedule, shared |
| [kino-plugin-ui-gallery](https://github.com/kinotvapp/kino-plugin-ui-gallery/tree/b959254ad052e979405f12dde2569430dbc095d8) | Sí | 14 | screen |
| [kino-plugin-vault-demo](https://github.com/kinotvapp/kino-plugin-vault-demo/tree/dd3f3642a9473a6b318827a31e8366b1f9bd6fbb) | Sí | 28 | screen, identity, vault |
| [kino-plugin-video-gram](https://github.com/kinotvapp/kino-plugin-video-gram/tree/7905bdcfc66c3918934bc3f0958b03c3a908a352) | Sí | 14 | home, search, browse, scopedSearch, resolve, socket, byteSource, catalog, imageSource, screen |
| [kino-plugin-watch-party](https://github.com/kinotvapp/kino-plugin-watch-party/tree/33791ab50c51eaecb5a2d6a897938da4054d6bd4) | Sí | 14 | playerPanelTab, room, qrScan, playerControl |
| [kino-plugins](https://github.com/kinotvapp/kino-plugins/tree/b4dab928476820c671bcb8470bc01936c2367522) | Sí | — | — |
| [kino-receiver-lg](https://github.com/kinotvapp/kino-receiver-lg/tree/101455bba9fbef4d687b1dde04170fff6706d55a) | Sí | — | — |
| [kino-resolver-example](https://github.com/kinotvapp/kino-resolver-example/tree/01ed0bfbc6c93addc97d1a6813a2256ee0ec8234) | Sí | — | — |
| [kino-resolver-example-plugin](https://github.com/kinotvapp/kino-resolver-example-plugin/tree/b220a9bda8a0b31b9bec7489cbddaf7d15de802b) | Sí | 11 | search, home, resolve, externalResolve |
| [kino-social](https://github.com/kinotvapp/kino-social/tree/d844927df7be77378577f6dbc8df610476c6d38a) | Sí | 16 | screen, library, tracking, identity, ai, schedule, notifications, playerPanelTab, coins |
| [kino-social-backend](https://github.com/kinotvapp/kino-social-backend/tree/7c6bc74d12685923e94f9f3cb06625ad03d8587e) | Sí | — | — |
| [kino-theme](https://github.com/kinotvapp/kino-theme/tree/7309f746e7239efcbbf57f0ffc072b61acdd44cd) | Sí | 18 | — |
| [kino-theme-aguijon-de-acero](https://github.com/kinotvapp/kino-theme-aguijon-de-acero/tree/e365e44da582d8027f6349eb1f4c27375a6c4f60) | Sí | 18 | screen |
| [kino-theme-cine-negro](https://github.com/kinotvapp/kino-theme-cine-negro/tree/617ef14147cd6de06c5b749e86bdfb9251363455) | Sí | 18 | screen |
| [kino-theme-freezer](https://github.com/kinotvapp/kino-theme-freezer/tree/ed778dc119087173eb99f45ea3d45adf683006af) | Sí | 18 | screen |
| [kino-theme-gala-vampirica](https://github.com/kinotvapp/kino-theme-gala-vampirica/tree/84bd85d8b97d3b26e2e8cc557b20cdedcb1385b1) | Sí | 18 | screen |
| [kino-theme-gran-tesoro](https://github.com/kinotvapp/kino-theme-gran-tesoro/tree/5ee0235c81f1bc3663da35e9b885180defc48fa2) | Sí | 18 | screen |
| [kino-theme-hechizo-boreal](https://github.com/kinotvapp/kino-theme-hechizo-boreal/tree/41a87663e3c251ecf670becb5fa676d278b4434d) | Sí | 18 | screen |
| [kino-theme-hueso](https://github.com/kinotvapp/kino-theme-hueso/tree/3e24d261d1afc084bd5366c509b2af970fbe2067) | Sí | 18 | screen |
| [kino-theme-justiciero-nocturno](https://github.com/kinotvapp/kino-theme-justiciero-nocturno/tree/97815452cd3a450dd0a4bde79ab08394c2b941d9) | Sí | 18 | screen |
| [kino-theme-ki-desatado](https://github.com/kinotvapp/kino-theme-ki-desatado/tree/f2a14e2b98553b0678436365721eb74fe0704d61) | Sí | 18 | screen |
| [kino-theme-lluvia-de-codigo](https://github.com/kinotvapp/kino-theme-lluvia-de-codigo/tree/d07da604ac227f40c7471da9c0479591e8a8a814) | Sí | 18 | screen |
| [kino-theme-navidad](https://github.com/kinotvapp/kino-theme-navidad/tree/ca7da648f725b21a43f3a45eaaea90a17c828be3) | Sí | 18 | screen |
| [kino-theme-reactor-escarlata](https://github.com/kinotvapp/kino-theme-reactor-escarlata/tree/3a6f2f3e6e3f02289875d15dd0b90b4b0c0ea467) | Sí | 18 | screen |
| [kino-tv](https://github.com/kinotvapp/kino-tv/tree/cdc17509c5365092582ca258a28e31d3ad7bfead) | Sí | — | — |
| [kinotvapp.github.io](https://github.com/kinotvapp/kinotvapp.github.io/tree/e26de193a587e356cea87a188fcb65c723fc1855) | Sí | — | — |
| [kinoverse-webos](https://github.com/kinotvapp/kinoverse-webos/tree/684fff6ad4b2fafbe424ec1af4e6aeb5993c81e9) | Sí | — | — |
| [winget-pkgs](https://github.com/kinotvapp/winget-pkgs/tree/32ba6b4791bac2f898089af7c5014aa68339d82d) | Sí | — | — |
| [YTMusic_plugin](https://github.com/kinotvapp/YTMusic_plugin/tree/bad2cdbea3e6d94d6ad5a5830259121d2c7c82de) | Sí | 8 | search, home, browse, episodes, resolve, scopedSearch, download, migrate |

## Cómo llega Xuper a la tienda de Kino

El analizador de APK de Android Studio identificó el paquete com.arkiv.player.light, versión 0.9.96, compilación 1389, con tres archivos DEX y bibliotecas QuickJS para cuatro arquitecturas. En assets/builtin están la tienda y el tema con sus propios manifiestos y programas JavaScript. El manifiesto de la tienda indica versión 1.0.9, API 15 y capacidad pluginStore en modo local.

El archivo plugin-catalog-seed.json contiene 41 recomendaciones iniciales. Dieciocho remiten a repositorios y veintitrés a manifiestos Stremio. El JavaScript empaquetado de la tienda incluye además un índice con 110 direcciones de repositorio distintas, 35 del propietario xuper-plugin. Esta segunda lista explica por qué se ven proveedores que no figuran en el primer JSON.

En el primer arranque storeSync devuelve el índice y el catálogo empaquetados. Una recarga puede consultar el índice, las recomendaciones y los datos de fiabilidad remotos. Para los cambios incrementales consulta GitHub por el tema kino-plugin, descarta forks, filtra por fecha y lee kino-plugin.json de la raíz de los candidatos. Convierte los manifiestos admitidos en fichas, infiere categorías a partir de las capacidades, elimina duplicados por id y excluye discoverable=false. La ficha permite descubrir el plugin. La implementación funcional viene del archivo entry y de los servicios que le proporciona el anfitrión. [Tiendas de plugins](https://github.com/kinotvapp/kino-plugins/blob/main/docs/plugin-stores.md) · [Manifiesto](https://github.com/kinotvapp/kino-plugins/blob/main/docs/manifest.md)

### Lectura completa de los manifiestos de Xuper

Se enumeraron los 75 repositorios públicos del propietario y se recorrió el árbol de su revisión exacta, incluidas las subcarpetas. Se leyeron 144 archivos kino-plugin.json y 49 contract.json. Hay 74 manifiestos principales, 69 ejemplos de prueba del SDK y un consumidor de ejemplo del resolver. El repositorio ultrahd-data aporta datos. Se encontró el archivo entry de los 144 manifiestos. Las 74 declaraciones principales cubren 14 versiones de API entre 4 y 35. Siete declaran discoverable=false. Cuarenta y dos declaran un valor de firma; la auditoría de metadatos no autentica esas firmas.

| Campo o capacidad | Cómo lo usa Kino | Implementación en Cuy TV 0.8.0 |
|---|---|---|
| id, version, entry, apiVersion | Identifican el paquete, su versión, el programa que ejecuta y el contrato que espera. | Índices de Cuy TV firmados, catálogos por versión y huella de contenido. Los programas JavaScript integrados usan Rhino. |
| name, categories, tags, section, panel, screen, settings | Determinan el nombre, la clasificación y las pantallas o controles del proveedor. | Fichas buscables de Xuper y biblioteca para las adaptaciones. Faltan el intérprete de pantallas y formularios arbitrarios de Kino. |
| search, home, browse, episodes, channels | El anfitrión llama al programa para pedir filas, búsquedas, episodios o canales en tiempo de ejecución. | Bibliotecas y canales para los catálogos adaptados. Las respuestas dinámicas de los sitios de cine y series requieren el contrato de ejecución. |
| hosts, fetchHosts, browser, streamHosts | Distinguen las solicitudes del plugin, las páginas de navegador y los servidores que entregan medios. | El resolver admite enlaces directos y fuentes HTML5. Ofrece el navegador del usuario para páginas interactivas. |
| provides, consumes, recommends | Un proveedor declara una puerta con métodos y tipos. El consumidor declara la dependencia o la recomienda. | Puente para resolver/resolve en plugins integrados. Los otros métodos y los veinte extractores de la referencia siguen sin validación en Cuy TV. |
| drm, byteSource, storageLarge, jobs | Algunos plugins necesitan licencias de reproducción, lectura por bloques, persistencia ampliada o trabajos en segundo plano. | Requieren adaptadores específicos. La tienda identifica como pendientes a los proveedores sin adaptación. |

En los manifiestos principales, 72 declaran resolve, 69 home, 63 search, 39 screen y 30 channels. Veintiséis declaran expresamente al resolver como dependencia bajo consumes.resolver, incluidos Latino, AnimES, SeriesKao, SoloLatino y HDFull. El recuento excluye llamadas que solo aparezcan en JavaScript. Cada repositorio, commit, punto de entrada, capacidad, ajuste y puerta declarada se puede comprobar en el inventario. [Inventario por repositorio](xuper-manifiestos.json) · [Auditor reproducible](../Pruebas/Integration-Tests/auditar-xuper.mjs) · [Resolver de referencia](https://github.com/xuper-plugin/kino-plugin-kino-resolver)

Cuy TV incluye 67 proveedores visibles en Plugins → Xuper. La búsqueda en esa pestaña utiliza la instantánea de esta auditoría. La instalación y la actualización de los adaptados utilizan el canal público de Cuy TV. El tipo liveCatalog permite publicar nuevos proveedores HLS en el índice firmado sin recompilar el APK. La ejecución de módulos arbitrarios de Kino sigue pendiente.

[Tabla de capacidades, versiones y dependencias de los 75 repositorios](xuper-por-proveedor.md)
