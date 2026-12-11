import { createPrivateKey, createPublicKey, sign } from "node:crypto";
import { readFileSync, writeFileSync } from "node:fs";
import { setTimeout as delay } from "node:timers/promises";

const token = process.env.TELEGRAM_BOT_TOKEN;
if (!token || !process.env.CUYTV_TELEGRAM_KEY) throw Error("Configura TELEGRAM_BOT_TOKEN y CUYTV_TELEGRAM_KEY.");
const key = createPrivateKey(readFileSync(process.env.CUYTV_TELEGRAM_KEY));
const expected = readFileSync(new URL("../app/src/main/assets/telegram-public.der", import.meta.url));
if (!createPublicKey(key).export({format:"der",type:"spki"}).equals(expected)) throw Error("Clave de firma incompatible con Android.");
function receipt(kind, claims) {
    const body = Buffer.from(JSON.stringify({kind,aud:"com.cuytv.app",...claims}));
    return body.toString("base64url") + "." + sign("sha256",body,key).toString("base64url");
}
async function api(method, args={}) {
    const response = await fetch("https://api.telegram.org/bot"+token+"/"+method, {
        method:"POST",headers:{"Content-Type":"application/json"},body:JSON.stringify(args),signal:AbortSignal.timeout(40000)
    });
    if (!response.ok) throw Error("Telegram HTTP "+response.status);
    const result = await response.json();
    if (!result.ok) throw Error("Telegram rechazó "+method);
    return result.result;
}
const bot = await api("getMe");
writeFileSync(new URL("./activation.txt",import.meta.url), receipt("bot",{username:bot.username})+"\n");
console.log("Bot verificado: @"+bot.username+". Publica telegram-bot/activation.txt en el repositorio de la app.");
let offset;
while (true) {
    try {
        for (const update of await api("getUpdates",{timeout:25,offset,allowed_updates:["message"]})) {
            const msg=update.message;
            if (msg?.chat.type==="private" && !msg.from.is_bot && msg.from.id===msg.chat.id) {
                const command=/^\/(?:start|linkaccount) ([A-Za-z0-9_-]{32})$/.exec(msg.text||"");
                const text=command ? "Copia este comprobante en Ajustes de tu Cuy TV. Caduca en diez minutos.\n\n<code>"+
                    receipt("link",{nonce:command[1],id:String(msg.from.id),username:msg.from.username||"",expires:Date.now()+600000})+
                    "</code>" : "Para vincular tu cuenta abre Cuy TV → Ajustes → Vincular Telegram.";
                await api("sendMessage",{chat_id:msg.chat.id,text,parse_mode:"HTML",protect_content:true});
            }
            offset=update.update_id+1;
        }
    } catch { console.error("Telegram no respondió. Reintentando en cinco segundos."); await delay(5000); }
}

