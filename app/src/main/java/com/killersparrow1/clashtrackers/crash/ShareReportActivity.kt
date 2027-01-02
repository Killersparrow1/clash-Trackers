package com.killersparrow1.clashtrackers.crash

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.lifecycle.lifecycleScope
import com.killersparrow1.clashtrackers.data.StateRepository
import com.killersparrow1.clashtrackers.ui.DiagnosticReport
import com.killersparrow1.clashtrackers.ui.shareReport
import com.killersparrow1.clashtrackers.widget.WidgetUpdater
import kotlinx.coroutines.NonCancellable
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

/**
 * Invisible screen behind the "Share report" icon shortcut and the notification after a bad exit: builds the
 * diagnostic report and opens the share sheet without loading the main screen, so it works even if the main
 * screen freezes.
 */
class ShareReportActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        val app = applicationContext
        lifecycleScope.launch {
            val text = withContext(NonCancellable) {
                runCatching {
                    val repo = StateRepository(app)
                    val state = repo.currentState()
                    val model = WidgetUpdater.modelFor(app, -1).first
                    val log = repo.syncLog.first()
                    DiagnosticReport.build(app, state, model, log, System.currentTimeMillis() / 1000)
                }.getOrElse { "Could not build the full report: ${it.javaClass.simpleName}: ${it.message}\n\n" + ExitReasons.lines(app).joinToString("\n") }
            }
            shareReport(this@ShareReportActivity, text)
            finish()
        }
    }
}
