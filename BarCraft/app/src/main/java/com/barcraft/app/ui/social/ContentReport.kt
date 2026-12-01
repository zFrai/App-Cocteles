package com.barcraft.app.ui.social

import androidx.compose.material3.SnackbarHostState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.res.stringResource
import androidx.lifecycle.ViewModel
import com.barcraft.app.AppContainer
import com.barcraft.app.R
import com.barcraft.app.model.Post
import com.barcraft.app.model.ReportReason
import com.barcraft.app.model.ReportSubject
import com.barcraft.app.model.ReportTarget
import com.barcraft.app.model.UserProfile
import com.barcraft.app.ui.components.ReportDialog
import com.barcraft.app.ui.components.rememberLoginPrompt
import com.barcraft.app.ui.navigation.LocalAppSession
import com.barcraft.app.utils.Txt
import com.barcraft.app.utils.appViewModel
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.SharedFlow

/** Envía denuncias de cualquier contenido (#116). */
class ContentReportViewModel(private val container: AppContainer) : ViewModel() {
    private val _messages = MutableSharedFlow<String>()
    val messages: SharedFlow<String> = _messages

    fun send(me: UserProfile, subject: ReportSubject, reason: ReportReason, details: String) =
        launchSafely(_messages, Txt.get(R.string.msg_report_failed)) {
            container.reportRepository.report(me, subject, reason, details)
            _messages.emit(Txt.get(R.string.msg_report_sent))
        }
}

/**
 * Botón "Denunciar" de cualquier pantalla: devuelve una función que abre el diálogo de motivos
 * para [ReportSubject]. Sin cuenta pide iniciar sesión; lo propio no se puede denunciar.
 */
@Composable
fun rememberContentReport(snackbar: SnackbarHostState, onLogin: () -> Unit): (ReportSubject) -> Unit {
    val me = LocalAppSession.current.profile
    val vm = appViewModel(key = "content_report") { ContentReportViewModel(it) }
    LaunchedEffect(vm) { vm.messages.collect { snackbar.showSnackbar(it) } }
    val askLogin = rememberLoginPrompt(onLogin)
    val reportAction = stringResource(R.string.login_action_report)
    var subject by remember { mutableStateOf<ReportSubject?>(null) }

    subject?.let { s ->
        ReportDialog(
            title = stringResource(s.target.titleRes, s.reportedName),
            reportedName = s.reportedName,
            quoted = s.preview.takeIf { it.isNotBlank() },
            onDismiss = { subject = null },
            onSend = { reason, details ->
                me?.let { vm.send(it, s, reason, details) }
                subject = null
            }
        )
    }
    return { s ->
        when {
            me == null -> askLogin(reportAction)
            s.reportedId != me.uid -> subject = s
        }
    }
}

private val ReportTarget.titleRes: Int
    get() = when (this) {
        ReportTarget.USER -> R.string.report_title_user
        ReportTarget.MESSAGE -> R.string.chat_report_message
        ReportTarget.POST -> R.string.report_title_post
        ReportTarget.COMMENT -> R.string.report_title_comment
        ReportTarget.RECIPE -> R.string.report_title_recipe
    }

/** Lo que se denuncia al denunciar una publicación. */
fun Post.reportSubject(): ReportSubject =
    ReportSubject(ReportTarget.POST, id, authorId, authorName, preview = text.ifBlank { cocktailName })
