package ru.dcampfire

import android.Manifest
import android.content.pm.PackageManager
import android.graphics.Color as PlatformColor
import android.os.Build
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.SystemBarStyle
import androidx.activity.compose.BackHandler
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.contract.ActivityResultContracts
import androidx.activity.viewModels
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.SnackbarHostState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import androidx.core.content.ContextCompat
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LifecycleEventEffect
import ru.dcampfire.ui.CampfireTheme
import ru.dcampfire.ui.ChatScreen
import ru.dcampfire.ui.EditScreen
import ru.dcampfire.ui.HomeScreen
import ru.dcampfire.ui.LoginScreen
import ru.dcampfire.ui.MembersScreen
import ru.dcampfire.ui.NightBackground
import ru.dcampfire.ui.ProfileScreen
import ru.dcampfire.ui.RegisterScreen
import ru.dcampfire.ui.ReportDialog
import ru.dcampfire.ui.TopicScreen
import ru.dcampfire.ui.VerifyScreen

class MainActivity : ComponentActivity() {
    private val campfire by viewModels<CampfireViewModel>()
    private val requestLocalNetwork =
        registerForActivityResult(ActivityResultContracts.RequestPermission()) { granted ->
            if (granted) campfire.refresh()
        }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge(
            statusBarStyle = SystemBarStyle.dark(PlatformColor.TRANSPARENT),
            navigationBarStyle = SystemBarStyle.dark(PlatformColor.TRANSPARENT),
        )
        setContent {
            LifecycleEventEffect(Lifecycle.Event.ON_START) { campfire.refresh() }
            BackHandler(campfire.state.screen !in ScreensWithoutAppBackHandler, campfire::back)
            CampfireApp(campfire, ::retryConnection)
        }
        if (savedInstanceState == null && needsLocalNetworkPermission()) retryConnection()
    }

    private fun retryConnection() {
        if (needsLocalNetworkPermission()) {
            requestLocalNetwork.launch(Manifest.permission.ACCESS_LOCAL_NETWORK)
        } else {
            campfire.refresh()
        }
    }

    private fun needsLocalNetworkPermission(): Boolean = BuildConfig.DEBUG &&
        BackendUrl.value.startsWith("http://") &&
        Build.VERSION.SDK_INT >= Build.VERSION_CODES.CINNAMON_BUN &&
        ContextCompat.checkSelfPermission(this, Manifest.permission.ACCESS_LOCAL_NETWORK) !=
        PackageManager.PERMISSION_GRANTED
}

private val ScreensWithoutAppBackHandler =
    setOf(Screen.LOADING, Screen.LOGIN, Screen.REGISTER, Screen.HOME, Screen.EDIT)

@Composable
private fun CampfireApp(vm: CampfireViewModel, retryConnection: () -> Unit, modifier: Modifier = Modifier) {
    val state = vm.state
    CampfireFrame(state, retryConnection, vm::dismissAnnouncement, vm.moderation, modifier) { snackbarHostState ->
        when (state.screen) {
            Screen.LOADING -> CircularProgressIndicator(Modifier.align(Alignment.Center))

            Screen.LOGIN -> LoginScreen(state, vm.session::login, onRegister = { vm.navigate(Screen.REGISTER) })

            Screen.REGISTER -> RegisterScreen(
                state,
                vm.session::register,
                vm::validation,
                onLogin = { vm.navigate(Screen.LOGIN) },
            )

            Screen.VERIFY -> VerifyScreen(state, vm.session::verify, vm.session::resend, vm::back)

            Screen.TOPICS -> TopicScreen(state, { vm.profile.setTopics(it) }, vm::back, vm::refresh)

            Screen.HOME -> HomeScreen(
                state = state,
                api = vm.api,
                snackbarHostState = snackbarHostState,
                onProfile = { vm.navigate(Screen.PROFILE) },
                onTopics = { vm.navigate(Screen.TOPICS) },
                onRefresh = vm::refresh,
                onJoin = vm.bonfires::join,
                onDecline = vm.bonfires::decline,
                onOpen = vm.bonfires::openBonfire,
                onCreate = { vm.bonfires.editBonfire(true) },
                moderation = vm.moderation,
            )

            Screen.CHAT -> ChatScreen(
                state = state,
                api = vm.api,
                onBack = vm::back,
                onMembers = { vm.navigate(Screen.MEMBERS) },
                onEdit = { vm.bonfires.editBonfire(false) },
                onLoadOlder = vm.chat::loadOlder,
                onSend = vm.chat::sendMessage,
                moderation = vm.moderation,
            )

            Screen.MEMBERS -> MembersScreen(
                state,
                vm.api,
                vm::back,
                { vm.bonfires.editBonfire(false) },
                vm.bonfires::removeMember,
                vm.moderation,
            )

            Screen.EDIT -> EditScreen(
                state, vm.api, vm::back, vm.bonfires::lookupAlbum, vm.bonfires::saveBonfire, vm::validation,
                vm.bonfires::invite, vm.bonfires::cancelInvitation,
                vm.bonfires::deleteBonfire, vm.bonfires::removeMember,
            )

            Screen.PROFILE -> ProfileScreen(
                state, vm.api, vm::back, vm.profile::uploadAvatar, vm.profile::deleteAvatar,
                vm.profile::updateNickname, vm.profile::changePassword,
                vm::validation, vm.session::logout, vm.profile::deleteAccount, vm.moderation::toggleBlock,
            )
        }
    }
}

@Composable
private fun CampfireFrame(
    state: AppState,
    onRetry: () -> Unit,
    onDismiss: (String) -> Unit,
    moderation: ModerationActions,
    modifier: Modifier = Modifier,
    content: @Composable BoxScope.(SnackbarHostState) -> Unit,
) {
    val snackbarHostState = remember { SnackbarHostState() }
    val inChat = state.screen == Screen.CHAT || state.screen == Screen.MEMBERS
    val moonX = when (state.screen) {
        Screen.LOGIN, Screen.PROFILE -> .86f
        Screen.CHAT, Screen.MEMBERS -> .78f
        else -> .66f
    }
    CampfireTheme {
        NightBackground(modifier, moonX = moonX, moonY = if (inChat) .25f else .055f, embers = !inChat) {
            Box(Modifier.fillMaxSize().safeDrawingPadding()) {
                Box(Modifier.matchParentSize()) { content(snackbarHostState) }
                if (state.busy || state.refreshing) {
                    LinearProgressIndicator(Modifier.align(Alignment.TopCenter).fillMaxWidth())
                }
                AppFeedback(
                    state,
                    snackbarHostState,
                    onRetry,
                    onDismiss,
                    Modifier.align(Alignment.TopCenter).padding(horizontal = 12.dp, vertical = 8.dp),
                )
                state.reporting?.let { subject ->
                    ReportDialog(subject, state.busy, moderation::closeReport, moderation::submitReport)
                }
            }
        }
    }
}
