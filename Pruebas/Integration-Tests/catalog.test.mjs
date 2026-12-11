import assert from "node:assert/strict";
import { createHash, createPublicKey, verify } from "node:crypto";
import { readdir, readFile } from "node:fs/promises";
import { test } from "node:test";

const assets = new URL("../../app/src/main/assets/", import.meta.url);
const readAsset = (relative) => readFile(new URL(relative, assets));
const key = createPublicKey({
    key: await readAsset("android-channel-key.der"),
    type: "spki",
    format: "der"
});

async function readIndex(name) {
    const envelope = JSON.parse(await readAsset(name));
    const bytes = Buffer.from(envelope.payload, "base64");
    const signature = Buffer.from(envelope.signature, "base64");
    assert.ok(verify("sha256", bytes, key, signature));
    const altered = Buffer.concat([bytes, Buffer.from(" ")]);
    assert.equal(verify("sha256", altered, key, signature), false);
    const index = JSON.parse(bytes);
    assert.equal(index.apiVersion, 35);
    return index;
}

test("los índices publicados con el APK tienen firma válida", async () => {
    const official = await readIndex("bundled-store-index.json");
    const community = await readIndex("bundled-community-index.json");
    assert.equal(official.plugins.length, 4);
    assert.ok(community.plugins.filter(p => p.kind === "worldBroadcast").length >= 200);
});

test("los catálogos comunitarios incluidos corresponden a su versión firmada", async () => {
    const { plugins } = await readIndex("bundled-community-index.json");
    for (const plugin of plugins) {
        const bytes = await readAsset(`community-catalogs/${plugin.id}/${plugin.version}.json`);
        assert.equal(createHash("sha256").update(bytes).digest("hex"), plugin.catalogSha256);
        const { items } = JSON.parse(bytes);
        assert.ok(items.length > 0);
        assert.equal(new Set(items.map(item => item.id)).size, items.length);
        for (const item of items) {
            const url = new URL(item.videoUrl);
            assert.equal(url.protocol, "https:");
            if (["liveCatalog", "vampiTv", "premiumTv"].includes(plugin.kind)) assert.ok(url.pathname.endsWith(".m3u8"));
            else if (plugin.kind === "verpelis") assert.equal(url.hostname, "verpelis.gratis");
            else if (plugin.kind === "worldBroadcast") assert.ok(["channel", "radio"].includes(item.kind));
            else assert.ok(["archive.org", "streaming.rtvc.gov.co"].includes(url.hostname));
            assert.ok(item.credit && item.title);
        }
    }
});

test("los recursos activos no contienen los cortos retirados", async () => {
    const files = await readdir(assets);
    assert.equal(files.some(file => /\.mp4$|cuy-tv-base/i.test(file)), false);
});
