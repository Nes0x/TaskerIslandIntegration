package pl.nes0x.taskerislandintegration.updates

import android.content.Context
import android.content.Intent
import androidx.core.net.toUri
import java.io.Reader
import java.net.URL
import javax.net.ssl.HttpsURLConnection
import org.json.JSONObject

private const val REPOSITORY = "Nes0x/TaskerIslandIntegration"
private val versionPattern = Regex("[0-9]+([.][0-9]+)*")

internal fun Context.installedVersion(): String =
    requireNotNull(packageManager.getPackageInfo(packageName, 0).versionName)

internal fun releaseIntent(version: String): Intent {
    require(versionPattern.matches(version))
    return Intent(Intent.ACTION_VIEW, "https://github.com/$REPOSITORY/releases/tag/v$version".toUri())
}

private fun versionParts(version: String): List<Int> {
    require(versionPattern.matches(version))
    return version.split('.').map(String::toInt)
}

// Missing or malformed release metadata is a failed check, never an "up to date" result.
internal fun newerVersion(installed: String, release: JSONObject): String? {
    require(!release.getBoolean("draft") && !release.getBoolean("prerelease"))
    val tag = release.getString("tag_name")
    require(tag.startsWith("v"))
    val version = tag.drop(1)
    val current = versionParts(installed)
    val candidate = versionParts(version)
    val assets = release.getJSONArray("assets")
    require((0 until assets.length()).any {
        assets.getJSONObject(it).getString("name") == "TaskerIslandIntegration-$version.apk"
    })
    for (index in 0 until maxOf(current.size, candidate.size)) {
        val comparison = candidate.getOrElse(index) { 0 }.compareTo(current.getOrElse(index) { 0 })
        if (comparison != 0) return version.takeIf { comparison > 0 }
    }
    return null
}

// Do not retain an arbitrarily large response from the update endpoint.
internal fun readReleaseMetadata(reader: Reader): String = buildString {
    val buffer = CharArray(8192)
    while (true) {
        val count = reader.read(buffer)
        if (count < 0) break
        require(length + count <= 1_048_576) { "Release metadata is too large" }
        append(buffer, 0, count)
    }
}

internal fun checkForUpdate(installed: String): Result<String?> = runCatching {
    val connection = URL("https://api.github.com/repos/$REPOSITORY/releases/latest")
        .openConnection() as HttpsURLConnection
    try {
        connection.instanceFollowRedirects = false
        connection.connectTimeout = 10_000
        connection.readTimeout = 10_000
        connection.setRequestProperty("User-Agent", "TaskerIslandIntegration")
        check(connection.responseCode == 200)
        val metadata = connection.inputStream.bufferedReader().use(::readReleaseMetadata)
        newerVersion(installed, JSONObject(metadata))
    } finally {
        connection.disconnect()
    }
}
