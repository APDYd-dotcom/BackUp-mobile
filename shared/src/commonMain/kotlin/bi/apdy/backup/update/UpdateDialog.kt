package bi.apdy.backup.update

import androidx.compose.foundation.layout.*
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import bi.apdy.backup.ui.components.Banner
import bi.apdy.backup.ui.components.DarkDialog
import bi.apdy.backup.ui.components.OutlineButton
import bi.apdy.backup.ui.components.PrimaryButton
import bi.apdy.backup.ui.theme.Tw
import kotlinx.coroutines.launch
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LifecycleEventEffect

/** "Update available" prompt: downloads the new build in the app and opens the system installer. */
@Composable
fun UpdateDialog(controller: AppUpdateController) {
    val scope = rememberCoroutineScope()
    LifecycleEventEffect(Lifecycle.Event.ON_RESUME) { scope.launch { controller.onResume() } }
    val state = controller.state
    val release = when (state) {
        is UpdateState.Available -> state.release
        is UpdateState.Downloading -> state.release
        is UpdateState.Installing -> state.release
        is UpdateState.Failed -> state.release
        UpdateState.None -> return
    }
    val busy = state is UpdateState.Downloading || state is UpdateState.Installing
    val size = if (release.size > 0) " · ${(release.size * 10 / (1024 * 1024)) / 10.0} MB" else ""

    DarkDialog(
        title = "Update available",
        onDismiss = { if (!busy) controller.later() },
        description = "Vault ${release.versionName}$size is ready. Tap Update, then Install on the next screen. " +
            "Your accounts and sign-in stay as they are."
    ) {
        when (state) {
            is UpdateState.Downloading -> {
                Text("Downloading… ${(state.progress * 100).toInt()}%", color = Tw.Slate300, fontSize = 13.sp)
                LinearProgressIndicator(
                    progress = { state.progress },
                    modifier = Modifier.fillMaxWidth().height(6.dp).clip(RoundedCornerShape(3.dp)),
                    color = Tw.Indigo400,
                    trackColor = Tw.Slate700
                )
            }
            is UpdateState.Installing -> Text(
                "Confirm on the Android screen. The first time, Android asks you to allow installs from Vault: " +
                    "turn it on, then go back.",
                color = Tw.Slate300, fontSize = 13.sp, lineHeight = 18.sp
            )
            is UpdateState.Failed -> Banner(state.message)
            else -> Unit
        }
        Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
            OutlineButton("Later", onClick = controller::later, modifier = Modifier.weight(1f), enabled = !busy)
            PrimaryButton(
                if (state is UpdateState.Failed) "Try again" else "Update",
                onClick = { scope.launch { controller.update() } },
                modifier = Modifier.weight(1f),
                loading = busy,
                height = 44.dp
            )
        }
    }
}
