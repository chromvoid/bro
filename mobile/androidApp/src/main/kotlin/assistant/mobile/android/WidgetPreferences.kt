package assistant.mobile.android

import android.content.Context
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.platform.LocalContext
import assistant.mobile.core.AccountNamespace
import assistant.mobile.core.today.WidgetLayoutStore
import java.security.MessageDigest

@Composable
internal fun rememberWidgets(namespace: AccountNamespace): WidgetLayoutStore {
    val context = LocalContext.current.applicationContext
    return remember(context, namespace) {
        val preferences = context.getSharedPreferences("widget_layouts", Context.MODE_PRIVATE)
        fun digest(key: String) = MessageDigest.getInstance("SHA-256").digest(key.toByteArray())
            .joinToString("") { "%02x".format(it) }
        WidgetLayoutStore(namespace, { preferences.getString(digest(it), null) }) { key, ids ->
            preferences.edit().putString(digest(key), ids).apply()
        }
    }
}
