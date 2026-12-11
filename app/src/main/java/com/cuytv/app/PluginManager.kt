package com.cuytv.app

import android.content.Context as AndroidContext
import android.util.Base64
import org.json.JSONArray
import org.json.JSONObject
import org.mozilla.javascript.Context
import org.mozilla.javascript.ContextFactory
import org.mozilla.javascript.ScriptableObject
import java.nio.ByteBuffer
import java.security.KeyFactory
import java.security.Signature
import java.security.spec.X509EncodedKeySpec

internal class PluginManager(context: AndroidContext) {
    private val assets = context.assets

    private val files by lazy {
        val signedFiles = listOf("kino-plugin.json", "plugin.js", "catalog.json").map { name ->
            assets.open("cuy-tv-base/$name").use { it.readBytes() }
        }
        val keyBytes = assets.open("bundled-catalog-key.der").use { it.readBytes() }
        val key = KeyFactory.getInstance("EC").generatePublic(X509EncodedKeySpec(keyBytes))
        val signature = assets.open("cuy-tv-base/signature.b64")
            .bufferedReader().use { Base64.decode(it.readText(), Base64.DEFAULT) }
        val verifier = Signature.getInstance("SHA256withECDSA")
        verifier.initVerify(key)
        signedFiles.forEach { bytes ->
            verifier.update(ByteBuffer.allocate(4).putInt(bytes.size).array())
            verifier.update(bytes)
        }
        require(verifier.verify(signature)) { "Firma de catálogo inválida" }

        val manifest = JSONObject(signedFiles[0].utf8())
        require(manifest.getString("id") == "cuy-tv-base")
        require(manifest.getInt("apiVersion") == 35 && manifest.getString("entry") == "plugin.js")
        signedFiles
    }

    fun home(): JSONArray {
        val rows = runGate("home.getRows")
        return JSONArray().apply {
            for (index in 0 until rows.length()) {
                val items = rows.getJSONObject(index).getJSONArray("items")
                for (itemIndex in 0 until items.length()) put(items.getJSONObject(itemIndex))
            }
        }
    }

    fun search(query: String): JSONArray = runGate("catalog.search", query)

    private fun runGate(gate: String, query: String = ""): JSONArray {
        val script = files[1].utf8()
        val catalog = files[2].utf8()
        val result = CatalogRuntime().call { runtime ->
            val scope = runtime.initSafeStandardObjects()
            ScriptableObject.putProperty(scope, "catalogInput", catalog)
            ScriptableObject.putProperty(scope, "catalogGate", gate)
            ScriptableObject.putProperty(scope, "catalogQuery", query)
            runtime.evaluateString(scope, script, "plugin.js", 1, null)
            runtime.evaluateString(
                scope,
                "JSON.stringify(Plugin.onLoad(JSON.parse(catalogInput))[catalogGate]({query: catalogQuery}))",
                "catalog",
                1,
                null
            ).toString()
        }
        return JSONArray(result)
    }

    private fun ByteArray.utf8() = toString(Charsets.UTF_8).removePrefix("\uFEFF")
}

private class CatalogRuntime : ContextFactory() {
    private val deadline = System.nanoTime() + 1_000_000_000L

    override fun makeContext(): Context = super.makeContext().apply {
        optimizationLevel = -1
        instructionObserverThreshold = 5_000
        setClassShutter { false }
    }

    override fun observeInstructionCount(context: Context, instructionCount: Int) {
        check(System.nanoTime() < deadline) { "El catálogo excedió el tiempo de ejecución" }
    }
}
