import { readFile, writeFile, access } from "node:fs/promises";
import { createPublicKey, generateKeyPairSync, sign, verify } from "node:crypto";
import { join } from "node:path";
import { fileURLToPath } from "node:url";
import { constants as fsConstants } from "node:fs";

const [action, keyPath, pluginArgument, ...extraFiles] = process.argv.slice(2);
if (action === "generate" && keyPath) {
    const { privateKey } = generateKeyPairSync("ec", { namedCurve: "prime256v1" });
    await writeFile(keyPath, privateKey.export({ type: "pkcs8", format: "pem" }),
        { flag: "wx", mode: 0o600 });
    process.exit(0);
}
if (action === "public" && keyPath && pluginArgument) {
    const publicKey = createPublicKey(await readFile(keyPath));
    await writeFile(pluginArgument, publicKey.export({ type: "spki", format: "der" }));
    process.exit(0);
}
if (!["sign", "verify"].includes(action) || !keyPath) {
    console.error("Uso: node seal.mjs generate <privada.pem>\n" +
        "     node seal.mjs public <privada.pem> <publica.der>\n" +
        "     node seal.mjs <sign|verify> <clave PEM/DER> [carpeta del plugin] [archivos...]");
    process.exit(2);
}

const plugin = pluginArgument ??
    fileURLToPath(new URL("../../Plugins/Base/cuy-tv-base/", import.meta.url));
const defaultFiles = ["kino-plugin.json", "plugin.js", "catalog.json"];
const files = extraFiles.length > 0 ? extraFiles : defaultFiles;

const existingFiles = await Promise.all(files.map(async (file) => {
    try {
        await access(join(plugin, file), fsConstants.R_OK);
        return file;
    } catch (_) {
        return null;
    }
})).then(results => results.filter(f => f !== null));

const payload = Buffer.concat(await Promise.all(existingFiles.map(async (file) => {
    const bytes = await readFile(join(plugin, file));
    const length = Buffer.alloc(4);
    length.writeUInt32BE(bytes.length);
    return Buffer.concat([length, bytes]);
})));
const key = await readFile(keyPath);
const signaturePath = join(plugin, "signature.b64");

if (action === "sign") {
    const signature = sign("sha256", payload, key);
    await writeFile(signaturePath, signature.toString("base64") + "\n");
} else {
    const signature = await readFile(signaturePath, "ascii");
    const valid = verify("sha256", payload, { key, format: "der", type: "spki" },
        Buffer.from(signature.trim(), "base64"));
    console.log(valid ? "Firma válida" : "Firma inválida");
    process.exitCode = valid ? 0 : 1;
}
