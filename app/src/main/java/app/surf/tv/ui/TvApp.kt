package app.surf.tv.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LifecycleEventEffect
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.tv.material3.Text
import app.surf.tv.R
import app.surf.tv.ui.player.PlayerScreen
import app.surf.tv.ui.playlists.PlaylistsScreen
import app.surf.tv.ui.theme.SurfColors
import app.surf.tv.ui.theme.SurfTheme

@Composable
fun TvApp(modifier: Modifier = Modifier, viewModel: TvViewModel = hiltViewModel()) {
    val state by viewModel.state.collectAsStateWithLifecycle()
    val actions: TvActions = viewModel
    LifecycleEventEffect(Lifecycle.Event.ON_START) { viewModel.onStart() }
    LifecycleEventEffect(Lifecycle.Event.ON_STOP) { viewModel.onStop() }

    SurfTheme {
        when {
            !state.ready -> Box(modifier.fillMaxSize().background(SurfColors.Background))
            state.playlists.isEmpty() && state.busy != null -> FirstRun(state.busy.orEmpty(), modifier)
            state.playlists.isEmpty() || state.screen == Screen.Playlists -> PlaylistsScreen(state, actions, modifier)
            else -> PlayerScreen(state, viewModel.player, actions, modifier)
        }
    }
}

@Composable
private fun FirstRun(progress: String, modifier: Modifier = Modifier) {
    Column(
        modifier.fillMaxSize().background(SurfColors.Background),
        verticalArrangement = Arrangement.spacedBy(12.dp, Alignment.CenterVertically),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Text(stringResource(R.string.app_name), fontSize = 64.sp, fontWeight = FontWeight.ExtraBold)
        Text(progress, color = SurfColors.AccentSoft, fontSize = 20.sp)
        Text(stringResource(R.string.first_run_note), color = SurfColors.Dim)
    }
}
