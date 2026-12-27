package com.mux.carz.update

import android.content.Context
import android.os.Handler
import android.os.Looper
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import com.mux.carz.BuildConfig
import java.io.IOException

enum class UpdateStage { IDLE, CHECKING, CURRENT, AVAILABLE, DOWNLOADING, READY, FAILED }

/** What the screens show about updates. Network work runs on its own thread. */
class UpdateController(private val context: Context) {
    var stage by mutableStateOf(UpdateStage.IDLE)
        private set
    var update by mutableStateOf<Update?>(null)
        private set
    var progress by mutableFloatStateOf(0f)
        private set
    /** Set by LATER, so the pop-up stays away until the next launch. */
    var dismissed by mutableStateOf(false)

    private val main = Handler(Looper.getMainLooper())

    fun check() {
        if (stage == UpdateStage.CHECKING || stage == UpdateStage.DOWNLOADING) return
        stage = UpdateStage.CHECKING
        Thread {
            val found = try {
                Result.success(ReleaseFeed.newerThan(BuildConfig.VERSION_NAME))
            } catch (e: IOException) {
                Result.failure(e)
            }
            main.post {
                found.onSuccess {
                    update = it
                    stage = if (it == null) UpdateStage.CURRENT else UpdateStage.AVAILABLE
                }.onFailure { stage = UpdateStage.FAILED }
            }
        }.start()
    }

    /** Downloads the release and opens Android's installer, asking for permission first if needed. */
    fun install() {
        val wanted = update ?: return
        if (stage == UpdateStage.DOWNLOADING) return
        if (!UpdateInstaller.canInstall(context)) {
            context.startActivity(
                UpdateInstaller.permissionIntent(context).addFlags(android.content.Intent.FLAG_ACTIVITY_NEW_TASK)
            )
            return
        }
        stage = UpdateStage.DOWNLOADING
        progress = 0f
        Thread {
            val done = try {
                var shown = 0f
                val apk = UpdateInstaller.download(context, wanted) {
                    if (it - shown >= 0.02f || it == 1f) {
                        shown = it
                        main.post { progress = it }
                    }
                }
                UpdateInstaller.install(context, apk)
                true
            } catch (_: IOException) {
                false
            } catch (_: SecurityException) {
                false
            }
            main.post { stage = if (done) UpdateStage.READY else UpdateStage.FAILED }
        }.start()
    }
}
