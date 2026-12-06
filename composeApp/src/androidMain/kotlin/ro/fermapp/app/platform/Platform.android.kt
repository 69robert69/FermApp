package ro.fermapp.app.platform

import android.annotation.SuppressLint
import android.content.Context
import android.content.Intent
import android.content.SharedPreferences
import androidx.core.content.FileProvider
import androidx.security.crypto.EncryptedSharedPreferences
import androidx.security.crypto.MasterKey
import com.google.android.gms.location.LocationServices
import com.google.android.gms.location.Priority
import com.google.android.gms.tasks.CancellationTokenSource
import io.ktor.client.HttpClient
import io.ktor.client.engine.okhttp.OkHttp
import kotlinx.coroutines.suspendCancellableCoroutine
import okio.FileSystem
import okio.Path
import okio.Path.Companion.toOkioPath
import ro.fermapp.domain.Position
import ro.fermapp.mobile.BuildConfig
import kotlin.coroutines.resume

/** Set once by FermApplication. */
@SuppressLint("StaticFieldLeak")
object AndroidContext {
    lateinit var app: Context
}

actual val apiOrigin: String get() = BuildConfig.API_URL

actual val geminiApiKey: String get() = BuildConfig.GEMINI_KEY

actual val geminiModel: String get() = BuildConfig.GEMINI_MODEL

actual val appDataDir: Path get() = (AndroidContext.app.filesDir.toOkioPath() / "fermapp")

actual val fileSystem: FileSystem get() = FileSystem.SYSTEM

actual fun platformHttpClient(): HttpClient = HttpClient(OkHttp)

actual object SecureStore {
    private val prefs: SharedPreferences by lazy {
        val key = MasterKey.Builder(AndroidContext.app).setKeyScheme(MasterKey.KeyScheme.AES256_GCM).build()
        EncryptedSharedPreferences.create(
            AndroidContext.app,
            "fermapp.secure",
            key,
            EncryptedSharedPreferences.PrefKeyEncryptionScheme.AES256_SIV,
            EncryptedSharedPreferences.PrefValueEncryptionScheme.AES256_GCM,
        )
    }

    actual fun get(key: String): String? = prefs.getString(key, null)
    actual fun set(key: String, value: String) {
        prefs.edit().putString(key, value).apply()
    }
    actual fun remove(key: String) {
        prefs.edit().remove(key).apply()
    }
}

actual fun shareFile(path: Path, mimeType: String) {
    val context = AndroidContext.app
    val uri = FileProvider.getUriForFile(context, "${context.packageName}.files", path.toFile())
    val send = Intent(Intent.ACTION_SEND).apply {
        type = mimeType
        putExtra(Intent.EXTRA_STREAM, uri)
        addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
    }
    context.startActivity(Intent.createChooser(send, null).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
}

@SuppressLint("MissingPermission")
actual suspend fun currentLocation(): Position? {
    val context = AndroidContext.app
    val granted = context.checkSelfPermission(android.Manifest.permission.ACCESS_FINE_LOCATION) == android.content.pm.PackageManager.PERMISSION_GRANTED ||
        context.checkSelfPermission(android.Manifest.permission.ACCESS_COARSE_LOCATION) == android.content.pm.PackageManager.PERMISSION_GRANTED
    if (!granted) return null
    val client = LocationServices.getFusedLocationProviderClient(context)
    return suspendCancellableCoroutine { continuation ->
        val cancel = CancellationTokenSource()
        client.getCurrentLocation(Priority.PRIORITY_BALANCED_POWER_ACCURACY, cancel.token)
            .addOnSuccessListener { location -> continuation.resume(location?.let { Position(it.longitude, it.latitude) }) }
            .addOnFailureListener { continuation.resume(null) }
        continuation.invokeOnCancellation { cancel.cancel() }
    }
}

actual fun prefersReducedMotion(): Boolean = runCatching {
    android.provider.Settings.Global.getFloat(
        AndroidContext.app.contentResolver,
        android.provider.Settings.Global.ANIMATOR_DURATION_SCALE,
        1f,
    ) == 0f
}.getOrDefault(false)

@androidx.compose.runtime.Composable
actual fun PlatformBackHandler(enabled: Boolean, onBack: () -> Unit) = androidx.activity.compose.BackHandler(enabled, onBack)

@androidx.compose.runtime.Composable
actual fun DarkSystemBarIcons() {
    val view = androidx.compose.ui.platform.LocalView.current
    androidx.compose.runtime.DisposableEffect(view) {
        val window = (view.context as? android.app.Activity)?.window
        val controller = window?.let { androidx.core.view.WindowCompat.getInsetsController(it, view) }
        val status = controller?.isAppearanceLightStatusBars
        val navigation = controller?.isAppearanceLightNavigationBars
        controller?.isAppearanceLightStatusBars = true
        controller?.isAppearanceLightNavigationBars = true
        onDispose {
            // Back to the app's own light-on-dark icons once the light screen is gone.
            status?.let { controller.isAppearanceLightStatusBars = it }
            navigation?.let { controller.isAppearanceLightNavigationBars = it }
        }
    }
}

actual val displayFontFamily: androidx.compose.ui.text.font.FontFamily = androidx.compose.ui.text.font.FontFamily(
    androidx.compose.ui.text.font.Font(ro.fermapp.mobile.R.font.inter_tight_500, androidx.compose.ui.text.font.FontWeight.Medium),
    androidx.compose.ui.text.font.Font(ro.fermapp.mobile.R.font.inter_tight_600, androidx.compose.ui.text.font.FontWeight.SemiBold),
    androidx.compose.ui.text.font.Font(ro.fermapp.mobile.R.font.inter_tight_700, androidx.compose.ui.text.font.FontWeight.Bold),
)

actual val bodyFontFamily: androidx.compose.ui.text.font.FontFamily = androidx.compose.ui.text.font.FontFamily(
    androidx.compose.ui.text.font.Font(ro.fermapp.mobile.R.font.inter_400, androidx.compose.ui.text.font.FontWeight.Normal),
    androidx.compose.ui.text.font.Font(ro.fermapp.mobile.R.font.inter_500, androidx.compose.ui.text.font.FontWeight.Medium),
    androidx.compose.ui.text.font.Font(ro.fermapp.mobile.R.font.inter_600, androidx.compose.ui.text.font.FontWeight.SemiBold),
    androidx.compose.ui.text.font.Font(ro.fermapp.mobile.R.font.inter_700, androidx.compose.ui.text.font.FontWeight.Bold),
)
