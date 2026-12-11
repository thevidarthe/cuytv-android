import assert from "node:assert/strict";
import { spawnSync } from "node:child_process";
import { mkdtemp, readFile, writeFile, rm, rmdir } from "node:fs/promises";
import { tmpdir } from "node:os";
import { join } from "node:path";
import { fileURLToPath } from "node:url";
import { test } from "node:test";
import { runInNewContext } from "node:vm";

const project = fileURLToPath(new URL("../../", import.meta.url));
const plugin = join(project, "app", "src", "main", "assets", "cuy-tv-base");
const key = join(project, "app", "src", "main", "assets", "bundled-catalog-key.der");
const sealTool = join(project, "Codigo", "Plugin-SDK", "seal.mjs");

function verify(directory) {
    return spawnSync(process.execPath, [sealTool, "verify", key, directory], { encoding: "utf8" });
}

test("el plugin base anuncia API 35 y devuelve su catálogo y resultados", async () => {
    const manifest = JSON.parse((await readFile(join(plugin, "kino-plugin.json"), "utf8")).replace(/^\uFEFF/, ""));
    const catalog = (await readFile(join(plugin, "catalog.json"), "utf8")).replace(/^\uFEFF/, "");
    const script = await readFile(join(plugin, manifest.entry), "utf8");
    const scope = { catalog };
    assert.equal(manifest.apiVersion, 35);
    assert.ok(manifest.provides.home.calls.getRows);
    assert.ok(manifest.provides.catalog.calls.search);
    const doors = runInNewContext(script + "\nPlugin.onLoad(JSON.parse(catalog))", scope);
    assert.equal(doors["home.getRows"]()[0].items.length, 3);
    assert.equal(doors["catalog.search"]({ query: " SINTEL " })[0].id, "sintel");
    assert.equal(doors["catalog.search"]({ query: "animación" })[0].id, "big-buck-bunny");
    assert.equal(doors["catalog.search"]({ query: "inexistente" }).length, 0);
    assert.throws(() => doors["catalog.search"]({}), /consulta de texto/);
    for (const { id, ref, kind, videoUrl } of doors["home.getRows"]()[0].items) {
        assert.equal(ref, "cuy-tv-base/" + id);
        assert.equal(kind, "movie");
        assert.match(videoUrl, /^asset:\/\/\/[a-z]+\.mp4$/);
        assert.ok((await readFile(join(project, "app", "src", "main", "assets", videoUrl.slice(9)))).length > 0);
    }
});

test("firma válida y modificación del script detectada", async () => {
    assert.equal(verify(plugin).status, 0);
    const directory = await mkdtemp(join(tmpdir(), "cuytv-signature-"));
    const files = ["kino-plugin.json", "plugin.js", "catalog.json", "signature.b64"];
    try {
        for (const file of files) {
            const bytes = await readFile(join(plugin, file));
            await writeFile(join(directory, file), file === "plugin.js"
                ? Buffer.concat([bytes, Buffer.from("\n// modificación")])
                : bytes);
        }
        const modified = verify(directory);
        assert.equal(modified.status, 1, modified.stderr);
        assert.match(modified.stdout, /Firma inválida/);
    } finally {
        await Promise.all(files.map((file) => rm(join(directory, file), { force: true })));
        await rmdir(directory);
    }
});
