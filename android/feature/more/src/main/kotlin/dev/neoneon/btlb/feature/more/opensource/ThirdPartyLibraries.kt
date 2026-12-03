package dev.neoneon.btlb.feature.more.opensource

import org.json.JSONException
import org.json.JSONObject

/** A licence of a third-party library, for example "Apache License 2.0" */
data class ThirdPartyLicense(val name: String, val url: String?)

/**
 * A library BTLB is built with, and its licences.
 *
 * @property id the library's Maven coordinates, for example `androidx.work:work-runtime`
 * @property website where to read more, `null` if the library names none
 */
data class ThirdPartyLibrary(
    val id: String,
    val name: String,
    val version: String?,
    val website: String?,
    val licenses: List<ThirdPartyLicense>,
)

/**
 * Reads the list of third-party libraries that the AboutLibraries Gradle plugin writes when the app
 * is built (`aboutlibraries.json`): an object with `libraries`, each with `uniqueId`, `name`,
 * `artifactVersion`, `website` and the keys of its `licenses`, and `licenses` by key, each with
 * `name` and `url`. It is read with Android's `org.json`, so the app needs no other library and no
 * Google Play services to show it.
 */
object ThirdPartyLibraries {

    /** paper, built from the shared submodule (ADR 0005), which isn't a Maven library */
    val paper = ThirdPartyLibrary(
        id = "dev.neoneon:paper",
        name = "paper",
        version = null,
        website = "https://github.com/q231950/paper",
        licenses = listOf(ThirdPartyLicense("GNU General Public License v3.0", "https://opensource.org/license/gpl-3-0")),
    )

    /**
     * The libraries in the JSON, by name, empty if it can't be read. Fields that are missing are
     * left out rather than failing the whole list.
     */
    fun parse(json: String): List<ThirdPartyLibrary> = try {
        val root = JSONObject(json)
        val licenses = root.optJSONObject("licenses")
        val libraries = root.optJSONArray("libraries") ?: return emptyList()
        (0 until libraries.length())
            .mapNotNull { libraries.optJSONObject(it) }
            .map { library ->
                val id = library.optString("uniqueId")
                val keys = library.optJSONArray("licenses")
                ThirdPartyLibrary(
                    id = id,
                    name = library.optString("name").ifBlank { id },
                    version = library.optString("artifactVersion").ifBlank { null },
                    website = library.optString("website").ifBlank { null },
                    licenses = (0 until (keys?.length() ?: 0))
                        .mapNotNull { keys?.optString(it)?.ifBlank { null } }
                        .map { key ->
                            val license = licenses?.optJSONObject(key)
                            ThirdPartyLicense(
                                name = license?.optString("name")?.ifBlank { null } ?: key,
                                url = license?.optString("url")?.ifBlank { null },
                            )
                        },
                )
            }
            .sortedBy { it.name.lowercase() }
    } catch (e: JSONException) {
        emptyList()
    }
}
