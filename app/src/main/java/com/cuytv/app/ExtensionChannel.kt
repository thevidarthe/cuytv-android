package com.cuytv.app

import org.json.JSONObject
import java.security.KeyFactory
import java.security.Signature
import java.security.spec.X509EncodedKeySpec
import android.util.Base64

internal val defaultArchiveLicenses = setOf("CC0-1.0", "PDM-1.0", "CC-BY-4.0", "CC-BY-SA-4.0", "CC-BY-3.0")
private val supportedArchiveLicenses = defaultArchiveLicenses + "CC-BY-SA-3.0"

internal enum class ExtensionKind(val id: String, val wireName: String) {
    ARCHIVE_VIDEO("cuytv-plugin-archive", "archiveVideo"),
    ARCHIVE_AUDIO("cuytv-plugin-archive-audio", "archiveAudio"),
    OWN_SERVER("cuytv-plugin-own-server", "ownServer"),
    RESOLVER("cuytv-plugin-resolver", "resolver"),
    BIBLE_AUDIO("cuytv-plugin-biblia-audio", "bibleAudio"),
    PUBLIC_RADIO("cuytv-plugin-radio-publica", "publicRadio");

    val community get() = this == BIBLE_AUDIO || this == PUBLIC_RADIO
}

internal data class ExtensionVersion(val major: Int, val minor: Int, val patch: Int) : Comparable<ExtensionVersion> {
    override fun compareTo(other: ExtensionVersion): Int =
        compareValuesBy(this, other, ExtensionVersion::major, ExtensionVersion::minor, ExtensionVersion::patch)

    override fun toString() = "$major.$minor.$patch"

    companion object {
        private val release = Regex("""(0|[1-9]\d{0,8})\.(0|[1-9]\d{0,8})\.(0|[1-9]\d{0,8})""")

        fun parse(text: String): ExtensionVersion {
            require(release.matches(text)) { "Versión de plugin inválida" }
            val (major, minor, patch) = text.split('.').map(String::toInt)
            return ExtensionVersion(major, minor, patch)
        }
    }
}

internal data class Extension(
    val kind: ExtensionKind,
    val version: ExtensionVersion,
    val name: String,
    val description: String,
    val licenses: Set<String>
) {
    fun json() = JSONObject()
        .put("id", kind.id).put("kind", kind.wireName).put("version", version.toString())
        .put("name", name).put("description", description).put("licenses", org.json.JSONArray(licenses))

    companion object {
        fun parse(json: JSONObject): Extension {
            val kind = ExtensionKind.entries.firstOrNull { it.id == json.getString("id") }
                ?: error("Identificador desconocido")
            require(json.getString("kind") == kind.wireName) { "Tipo de plugin incompatible" }
            val name = json.getString("name")
            val description = json.getString("description")
            require(name.isNotBlank() && name.length <= 80 && description.isNotBlank() && description.length <= 300)
            val licenses = if (kind in setOf(ExtensionKind.ARCHIVE_VIDEO, ExtensionKind.ARCHIVE_AUDIO,
                    ExtensionKind.BIBLE_AUDIO)) {
                val array = json.optJSONArray("licenses")
                val configured = array?.let { (0 until it.length()).map(it::getString).toSet() }
                    ?: defaultArchiveLicenses
                require(configured.isNotEmpty() && supportedArchiveLicenses.containsAll(configured)) {
                    "Lista de licencias incompatible"
                }
                configured
            } else emptySet()
            return Extension(kind, ExtensionVersion.parse(json.getString("version")), name, description, licenses)
        }
    }
}

internal data class ExtensionChannel(val revision: Long, val extensions: List<Extension>) {
    companion object {
        fun read(envelope: String, derKey: ByteArray): ExtensionChannel {
            val signed = JSONObject(envelope)
            val payload = Base64.decode(signed.getString("payload"), Base64.NO_WRAP)
            val signature = Base64.decode(signed.getString("signature"), Base64.NO_WRAP)
            val key = KeyFactory.getInstance("EC").generatePublic(X509EncodedKeySpec(derKey))
            val verified = Signature.getInstance("SHA256withECDSA").apply {
                initVerify(key)
                update(payload)
            }.verify(signature)
            require(verified) { "La firma del índice no coincide" }

            val index = JSONObject(payload.toString(Charsets.UTF_8))
            require(index.getInt("apiVersion") == 35) { "API de plugins incompatible" }
            val revision = index.getLong("revision")
            val plugins = index.getJSONArray("plugins")
            require(revision in 1..9_007_199_254_740_991L && plugins.length() in 1..ExtensionKind.entries.size)
            val extensions = List(plugins.length()) { Extension.parse(plugins.getJSONObject(it)) }
            require(extensions.map { it.kind }.distinct().size == extensions.size) { "Plugins duplicados" }
            return ExtensionChannel(revision, extensions)
        }
    }
}
