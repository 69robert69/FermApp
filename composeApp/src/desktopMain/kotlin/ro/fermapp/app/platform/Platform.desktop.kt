package ro.fermapp.app.platform

import androidx.compose.runtime.Composable
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.platform.Font
import com.sun.jna.Platform
import com.sun.jna.platform.win32.Crypt32Util
import io.ktor.client.HttpClient
import io.ktor.client.engine.okhttp.OkHttp
import okio.FileSystem
import okio.Path
import okio.Path.Companion.toPath
import ro.fermapp.domain.Position
import java.awt.Desktop
import java.io.File
import java.net.URI
import java.util.Base64
import java.util.prefs.Preferences

/** The API address: -Dfermapp.apiUrl from the Gradle build, then FERMAPP_API_URL, then the local server. */
actual val apiOrigin: String
    get() = System.getProperty("fermapp.apiUrl")?.takeIf { it.isNotBlank() }
        ?: System.getenv("FERMAPP_API_URL")?.takeIf { it.isNotBlank() }
        ?: "http://localhost:4000"

/** The Gemini key is read from the environment only, so it is never packaged with the app. */
actual val geminiApiKey: String
    get() = System.getenv("GEMINI_API_KEY") ?: ""

actual val geminiModel: String
    get() = System.getProperty("fermapp.geminiModel")?.takeIf { it.isNotBlank() } ?: System.getenv("GEMINI_MODEL") ?: "gemini-3.5-flash-lite"

/**
 * Key for Google Map Tiles API on the desktop map (-Dfermapp.mapsKey from the build, or
 * GOOGLE_MAPS_DESKTOP_KEY). Without it, or when Google refuses it, the map shows Esri imagery.
 */
internal val desktopMapsKey: String
    get() = System.getProperty("fermapp.mapsKey")?.takeIf { it.isNotBlank() } ?: System.getenv("GOOGLE_MAPS_DESKTOP_KEY") ?: ""

/** %APPDATA%\FermApp on Windows, ~/.fermapp elsewhere: the offline cache and the outbox. */
actual val appDataDir: Path
    get() {
        val appData = System.getenv("APPDATA")
        val dir = if (appData != null) File(appData, "FermApp") else File(System.getProperty("user.home"), ".fermapp")
        return dir.absolutePath.toPath()
    }

actual val fileSystem: FileSystem get() = FileSystem.SYSTEM

actual fun platformHttpClient(): HttpClient = HttpClient(OkHttp)

/**
 * The session in the user's preferences. On Windows each value is encrypted with DPAPI, so only
 * the same Windows account can read it back; elsewhere the preferences store keeps it as is.
 */
actual object SecureStore {
    private val prefs: Preferences = Preferences.userRoot().node("ro/fermapp/session")
    private val protect = Platform.isWindows()

    actual fun get(key: String): String? {
        val stored = prefs.get(key, null) ?: return null
        if (!protect) return stored
        return runCatching { String(Crypt32Util.cryptUnprotectData(Base64.getDecoder().decode(stored)), Charsets.UTF_8) }.getOrNull()
    }

    actual fun set(key: String, value: String) {
        val stored = if (protect) Base64.getEncoder().encodeToString(Crypt32Util.cryptProtectData(value.toByteArray(Charsets.UTF_8))) else value
        prefs.put(key, stored)
        prefs.flush()
    }

    actual fun remove(key: String) {
        prefs.remove(key)
        prefs.flush()
    }
}

/** A downloaded report opens in the program Windows associates with its type. */
actual fun shareFile(path: Path, mimeType: String) {
    val file = path.toFile()
    if (Desktop.isDesktopSupported() && Desktop.getDesktop().isSupported(Desktop.Action.OPEN)) {
        runCatching { Desktop.getDesktop().open(file) }
    }
}

/** A desktop has no GPS; the map starts from the farm's parcels instead. */
actual suspend fun currentLocation(): Position? = null

actual fun openUrl(url: String) {
    if (Desktop.isDesktopSupported() && Desktop.getDesktop().isSupported(Desktop.Action.BROWSE)) {
        runCatching { Desktop.getDesktop().browse(URI(url)) }
    }
}

/** Windows' "Show animations" setting; loaders stay still when it is off. */
actual fun prefersReducedMotion(): Boolean =
    (java.awt.Toolkit.getDefaultToolkit().getDesktopProperty("win.animation.enabled") as? Boolean)?.not() ?: false

/** Esc is the desktop's back button. */
@Composable
actual fun PlatformBackHandler(enabled: Boolean, onBack: () -> Unit) = OnEscape(enabled, onBack)

@Composable
actual fun DarkSystemBarIcons() = Unit

actual val displayFontFamily: FontFamily = FontFamily(
    Font("font/inter_tight_500.ttf", FontWeight.Medium),
    Font("font/inter_tight_600.ttf", FontWeight.SemiBold),
    Font("font/inter_tight_700.ttf", FontWeight.Bold),
)

actual val bodyFontFamily: FontFamily = FontFamily(
    Font("font/inter_400.ttf", FontWeight.Normal),
    Font("font/inter_500.ttf", FontWeight.Medium),
    Font("font/inter_600.ttf", FontWeight.SemiBold),
    Font("font/inter_700.ttf", FontWeight.Bold),
)
