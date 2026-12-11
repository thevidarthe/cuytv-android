package com.cuytv.app

import android.content.Context
import android.content.res.AssetManager
import android.util.Base64
import org.json.JSONArray
import org.json.JSONObject
import org.mozilla.javascript.Context as JsContext
import org.mozilla.javascript.ContextFactory
import org.mozilla.javascript.Function
import org.json.JSONTokener
import org.mozilla.javascript.Scriptable
import org.mozilla.javascript.ScriptableObject
import java.nio.ByteBuffer
import java.security.KeyFactory
import java.security.Signature
import java.security.spec.X509EncodedKeySpec

data class PluginInfo(
    val id: String,
    val name: String,
    val version: String,
    val apiVersion: Int,
    val entry: String,
    val capabilities: List<String>,
    val categories: List<String>,
    val provides: Map<String, Any>,
    val signatureAuthorKey: String?,
    val isValid: Boolean
)

data class DoorResult(
    val door: String,
    val success: Boolean,
    val data: Any?,
    val error: String?
)

internal class PluginManager(private val context: Context) {

    private val assets: AssetManager = context.assets
    private val loadedPlugins = mutableMapOf<String, PluginRuntime>()

    private val publicKey: java.security.PublicKey by lazy {
        val keyBytes = assets.open("catalog-key.der").use { it.readBytes() }
        KeyFactory.getInstance("EC").generatePublic(X509EncodedKeySpec(keyBytes))
    }

    fun initialize() {
        listOf("cuy-live", "cuy-social", "cuy-theme").forEach(::loadPlugin)
    }

    fun loadPlugin(pluginId: String): Boolean {
        if (loadedPlugins.containsKey(pluginId)) return true

        return try {
            require(pluginId.matches(Regex("[a-zA-Z0-9_-]+")))
            val pluginDir = pluginId
            val manifestJson = assets.open("$pluginDir/kino-plugin.json").use { it.readBytes() }
            val manifest = JSONObject(String(manifestJson, charset("UTF-8")))

            val id = manifest.getString("id")
            val name = manifest.optString("name", id)
            val version = manifest.optString("version", "1.0.0")
            val apiVersion = manifest.optInt("apiVersion", 30)
            val entry = manifest.optString("entry", "plugin.js")

            val capabilities = mutableListOf<String>()
            if (manifest.has("capabilities")) {
                val caps = manifest.getJSONArray("capabilities")
                for (i in 0 until caps.length()) capabilities.add(caps.getString(i))
            }

            val categories = mutableListOf<String>()
            if (manifest.has("categories")) {
                val cats = manifest.getJSONArray("categories")
                for (i in 0 until cats.length()) categories.add(cats.getString(i))
            }

            val provides = mutableMapOf<String, Any>()
            if (manifest.has("provides")) {
                val providesObj = manifest.getJSONObject("provides")
                val keys = providesObj.keys()
                while (keys.hasNext()) {
                    val key = keys.next()
                    provides[key] = providesObj.get(key)
                }
            }

            val signatureAuthorKey = manifest.optJSONObject("signature")?.optString("authorKey")?.takeIf(String::isNotBlank)
            require(id == pluginId && entry.matches(Regex("[a-zA-Z0-9_.-]+[.]js")))
            val pluginJs = assets.open("$pluginDir/$entry").use { it.readBytes() }

            if (!verifyPluginSignature(pluginDir, listOf("kino-plugin.json", entry))) return false
            val info = PluginInfo(id, name, version, apiVersion, entry, capabilities, categories, provides, signatureAuthorKey, true)
            val hosts = manifest.optJSONArray("hosts")
            val allowed = (0 until (hosts?.length() ?: 0)).map { hosts!!.getString(it).lowercase() }.toSet()
            val runtime = PluginRuntime(info, pluginJs.toString(Charsets.UTF_8), context, allowed)
            runtime.initialize()
            loadedPlugins[pluginId] = runtime
            true
        } catch (e: Exception) {
            e.printStackTrace()
            false
        }
    }

    fun getPlugin(pluginId: String): PluginRuntime? = loadedPlugins[pluginId]

    fun getAllPlugins(): List<PluginRuntime> = loadedPlugins.values.toList()

    fun callDoor(pluginId: String, door: String, params: Map<String, Any>? = null): DoorResult {
        val plugin = loadedPlugins[pluginId] ?: return DoorResult(door, false, null, "Plugin no encontrado: $pluginId")
        return plugin.callDoor(door, params)
    }

    fun callDoorAnyPlugin(door: String, params: Map<String, Any>? = null): DoorResult {
        for (plugin in loadedPlugins.values) {
            if (door in plugin.info.provides.keys) {
                return plugin.callDoor(door, params)
            }
        }
        return DoorResult(door, false, null, "Door $door no disponible en ningún plugin")
    }

    private fun verifyPluginSignature(pluginDir: String, files: List<String>): Boolean {
        try {
            val signatureFile = assets.open("$pluginDir/signature.b64").bufferedReader().use { it.readText() }
            val signature = Base64.decode(signatureFile.trim(), Base64.DEFAULT)
            val verifier = Signature.getInstance("SHA256withECDSA")
            verifier.initVerify(publicKey)
            for (file in files) {
                val bytes = assets.open("$pluginDir/$file").use { it.readBytes() }
                val length = ByteBuffer.allocate(4)
                length.putInt(bytes.size)
                verifier.update(length.array())
                verifier.update(bytes)
            }
            return verifier.verify(signature)
        } catch (e: Exception) {
            e.printStackTrace()
            return false
        }
    }

    private fun charset(name: String): java.nio.charset.Charset = java.nio.charset.Charset.forName(name)

    class PluginRuntime(val info: PluginInfo, private val source: String, private val context: Context, private val hosts: Set<String>) {
        val id get() = info.id
        private lateinit var scope: Scriptable
        private val doors = mutableMapOf<String, Function>()
        private val jobs = mutableMapOf<String, Function>()

        @Synchronized
        fun initialize() = PluginContextFactory().call<Unit> { cx ->
            scope = cx.initSafeStandardObjects()
            val kino = cx.newObject(scope)
            val plugins = cx.newObject(scope)
            val call = object : org.mozilla.javascript.BaseFunction() {
                override fun call(cx: JsContext, scope: Scriptable, receiver: Scriptable, args: Array<out Any>): Any {
                    val result = when {
                        args.getOrNull(0) != "resolver" || args.getOrNull(1) != "resolve" || !PlaybackResolver.installed ->
                            JSONObject().put("error", "provider_missing")
                        else -> {
                            val payload = args.getOrNull(2) as? Scriptable
                            val address = payload?.let { ScriptableObject.getProperty(it, "url") } as? String ?: ""
                            val host = runCatching { validHttpsUri(address).host.lowercase() }.getOrNull()
                            val permitted = host != null && hosts.any { it == host || (it.startsWith("*.") && host.endsWith(it.drop(1))) }
                            PlaybackResolver.resolve(context, address, permitted)
                        }
                    }
                    val json = ScriptableObject.getProperty(scope, "JSON") as Scriptable
                    val parse = ScriptableObject.getProperty(json, "parse") as Function
                    return parse.call(cx, scope, json, arrayOf(result.toString()))
                }
            }
            ScriptableObject.putProperty(plugins, "call", call)
            ScriptableObject.putProperty(kino, "plugins", plugins)
            ScriptableObject.putProperty(scope, "kino", kino)
            val bridge = cx.newObject(scope)
            for (name in listOf("registerDoor", "registerJob", "log")) {
                val callback = object : org.mozilla.javascript.BaseFunction() {
                    override fun call(cx: JsContext, scope: Scriptable, receiver: Scriptable, args: Array<out Any>): Any {
                        if (name == "log") {
                            android.util.Log.d("CuyTV", info.id + ": " + args.joinToString(" ").take(256))
                        } else if (args.size >= 2 && args[0] is String) {
                            val descriptor = args[1]
                            val handler = if (descriptor is Function) descriptor else
                                (descriptor as? Scriptable)?.let { ScriptableObject.getProperty(it, "handler") } as? Function
                            val registry = if (name == "registerDoor") doors else jobs
                            if (handler != null) registry[args[0] as String] = handler
                        }
                        return JsContext.getUndefinedValue()
                    }
                }
                ScriptableObject.putProperty(bridge, name, callback)
                ScriptableObject.putProperty(scope, name, callback)
            }
            ScriptableObject.putProperty(scope, "cinoplugin", bridge)
            ScriptableObject.putProperty(scope, "apiVersion", info.apiVersion)
            cx.evaluateString(scope, source, info.entry, 1, null)
            val plugin = ScriptableObject.getProperty(scope, "Plugin") as? Scriptable
            if (plugin != null) {
                val load = ScriptableObject.getProperty(plugin, "onLoad") as? Function
                load?.call(cx, scope, plugin, emptyArray())
            }
            Unit
        }

        @Synchronized
        fun callDoor(door: String, params: Map<String, Any>?): DoorResult {
            return try {
                PluginContextFactory().call<DoorResult> { cx ->
                    val handler = doors[door] ?: return@call DoorResult(door, false, null, "Función no registrada")
                    val json = ScriptableObject.getProperty(scope, "JSON") as Scriptable
                    val parse = ScriptableObject.getProperty(json, "parse") as Function
                    val stringify = ScriptableObject.getProperty(json, "stringify") as Function
                    val arguments = parse.call(cx, scope, json, arrayOf(JSONObject(params.orEmpty()).toString()))
                    val result = handler.call(cx, scope, scope, arrayOf(arguments))
                    val encoded = stringify.call(cx, scope, json, arrayOf(result))
                    DoorResult(door, true, JSONTokener(JsContext.toString(encoded)).nextValue(), null)
                }
            } catch (error: Exception) {
                DoorResult(door, false, null, error.message)
            }
        }
    }
}

private class PluginContextFactory : ContextFactory() {
    private val start = System.nanoTime()
    override fun makeContext(): JsContext = super.makeContext().apply {
        optimizationLevel = -1
        languageVersion = JsContext.VERSION_ES6
        instructionObserverThreshold = 10000
        setClassShutter { false }
    }
    override fun observeInstructionCount(cx: JsContext, count: Int) {
        check(System.nanoTime() - start < 5_000_000_000L) { "El plugin excedió su tiempo de ejecución" }
    }
}
