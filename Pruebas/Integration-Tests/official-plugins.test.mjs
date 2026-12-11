import assert from "node:assert/strict";
import { createPublicKey, verify } from "node:crypto";
import { readFile } from "node:fs/promises";
import { test } from "node:test";
import vm from "node:vm";

const root = new URL("../../", import.meta.url);
const key = createPublicKey({format:"der",type:"spki", key:await readFile(new URL("app/src/main/assets/catalog-key.der",root))});
async function load(id) {
    const dir = new URL("Plugins/Oficiales/"+id+"/",root);
    const files = await Promise.all(["kino-plugin.json","plugin.js"].map(f=>readFile(new URL(f,dir))));
    const body = Buffer.concat(files.flatMap(data=>{
        const size = Buffer.alloc(4);
        size.writeUInt32BE(data.length);
        return [size,data];
    }));
    const signature = Buffer.from(await readFile(new URL("signature.b64",dir),"utf8"),"base64");
    assert.ok(verify("sha256",body,key,signature));
    assert.equal(verify("sha256",Buffer.concat([body,Buffer.from(" ")]),key,signature),false);
    const functions = new Map();
    vm.runInNewContext(files[1].toString(), { registerDoor:(name,fn)=>functions.set(name,fn) }, {timeout:1000});
    return (name,params={})=>functions.get(name)(params);
}

test("Live lista canales y resuelve el canal seleccionado", async ()=>{
    const call=await load("cuy-live");
    const channels=call("channels.list");
    assert.equal(channels.length,2);
    for(const channel of channels) assert.equal(call("resolve.url",{channelId:channel.id}).videoUrl,channel.videoUrl);
    assert.equal(call("resolve.url",{channelId:"ausente"}),null);
});
test("Social valida comentarios y alterna la reacción", async ()=>{
    const call=await load("cuy-social");
    assert.equal(call("social.postComment",{itemId:"canal",text:"   "}).success,false);
    assert.equal(call("social.postComment",{itemId:"canal",text:" comentario "}).text,"comentario");
    assert.equal(call("social.likeContent",{liked:true}).liked,false);
});
test("Tema rechaza nombres desconocidos",async ()=>{
    const call=await load("cuy-theme");
    assert.equal(call("theme.apply",{name:"otro"}).success,false);
    assert.notEqual(call("theme.getCurrent",{name:"Andino"}).background,call("theme.getCurrent",{name:"Noche"}).background);
});
test("La activación del bot corresponde a la clave pública del APK",async ()=>{
    const key=createPublicKey({format:"der",type:"spki",key:await readFile(new URL("app/src/main/assets/telegram-public.der",root))});
    const [data,sig]=(await readFile(new URL("telegram-bot/activation.txt",root),"utf8")).trim().split(".").map(s=>Buffer.from(s,"base64url"));
    assert.ok(verify("sha256",data,key,sig));
    const claims=JSON.parse(data);
    assert.equal(claims.kind,"bot");
    assert.equal(claims.aud,"com.cuytv.app");
    assert.match(claims.username,/^[a-zA-Z0-9_]+bot$/i);
});
