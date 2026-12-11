# Bot de vinculación de Cuy TV

El bot recibe mensajes privados mediante la Bot API de Telegram. Al abrirlo desde Ajustes, el teléfono envía un desafío aleatorio. El bot devuelve un comprobante firmado para ese desafío y esa cuenta. El usuario lo copia en Ajustes y confirma. Caduca a los diez minutos y se consume una vez. El bot requiere acceso a Internet y un proceso en ejecución.

Ejecuta `node telegram-bot/bot.mjs` con Node 22 o posterior. La variable TELEGRAM_BOT_TOKEN contiene el token de BotFather y CUYTV_TELEGRAM_KEY apunta a la clave privada EC correspondiente a app/src/main/assets/telegram-public.der. El arranque verifica la clave, llama a getMe y escribe activation.txt con el nombre firmado del bot. Publica únicamente ese archivo de activación cuando cambie el nombre. Utiliza una sola instancia de polling por token.

En la instalación de Windows de Cuy TV, el token queda cifrado con DPAPI para el usuario de Windows y la clave queda en el directorio de claves local de Cuy TV. Para trasladarlo a un servidor permanente, aprovisiona allí ambas credenciales y detén la instancia anterior antes de iniciar la nueva.
