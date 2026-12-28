package io.github.l2hyunwoo.ait.sample.android

import android.content.Intent
import android.content.SharedPreferences
import android.os.Bundle
import android.provider.Settings
import androidx.activity.ComponentActivity
import androidx.activity.compose.BackHandler
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.listSaver
import androidx.compose.runtime.saveable.rememberSaveable
import io.github.l2hyunwoo.ait.sample.DraftStorage
import io.github.l2hyunwoo.ait.sample.ServiceApp
import io.github.l2hyunwoo.ait.sample.ServiceNavigation

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        setContent {
            val navigation = rememberSaveable(
                saver = listSaver(
                    save = { listOf(it.openId, it.expanded) },
                    restore = { ServiceNavigation(it[0] as String?, it[1] as Boolean) },
                ),
            ) { ServiceNavigation() }
            val storage = remember {
                PreferencesDraftStorage(getSharedPreferences("drafts", MODE_PRIVATE))
            }
            BackHandler(enabled = navigation.expanded) { navigation.back() }
            val reduceMotion = remember { Settings.Global.getFloat(contentResolver, Settings.Global.ANIMATOR_DURATION_SCALE, 1f) == 0f }
            ServiceApp(navigation = navigation, storage = storage, reduceMotion = reduceMotion, onShare = { text ->
                val send = Intent(Intent.ACTION_SEND).apply {
                    type = "text/plain"
                    putExtra(Intent.EXTRA_TEXT, text)
                }
                startActivity(Intent.createChooser(send, "공유"))
            })
        }
    }
}

private class PreferencesDraftStorage(
    private val preferences: SharedPreferences,
) : DraftStorage {
    override fun read(id: String): String? = preferences.getString("draft:$id", null)

    override fun write(
        id: String,
        body: String,
    ) {
        preferences.edit().putString("draft:$id", body).apply()
    }
}
