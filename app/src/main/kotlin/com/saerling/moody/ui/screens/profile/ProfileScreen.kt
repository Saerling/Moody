// ProfileScreen.kt
// tu perfil como pantalla propia: se abre desde el inicio y desde ajustes. antes solo se llegaba por la tarjeta de la
// página vieja, que ya no existe, así que la foto, el nombre y tus listas habían quedado sin entrada.

package com.saerling.moody.ui.screens.profile

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.Modifier
import androidx.compose.ui.layout.onPlaced
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.navigation.NavController
import com.saerling.moody.R
import com.saerling.moody.constants.ProfileCardNumberKey
import com.saerling.moody.constants.ProfilePicUriKey
import com.saerling.moody.constants.UsernameKey
import com.saerling.moody.ui.screens.moody.RoundIcon
import com.saerling.moody.ui.screens.setup.onboarding.idCardName
import com.saerling.moody.ui.theme.Moody
import com.saerling.moody.utils.rememberPreference
import com.saerling.moody.viewmodels.UserProfileViewModel

@Composable
fun ProfileScreen(navController: NavController, viewModel: UserProfileViewModel = hiltViewModel()) {
    val username by rememberPreference(UsernameKey, defaultValue = "")
    val photo by rememberPreference(ProfilePicUriKey, defaultValue = "")
    val cardNumber by rememberPreference(ProfileCardNumberKey, defaultValue = "00000000000")
    val scope = rememberCoroutineScope()
    val state = remember { ProfileMorphState(scope, startOpen = true) }
    LaunchedEffect(viewModel) { viewModel.keepWarm() }
    BoxWithConstraints(Modifier.fillMaxSize().background(Moody.Night).onPlaced { state.target.root = it }) {
        val nameStyle = rememberProfileNameStyle(idCardName(username), maxWidth - Moody.Edge * 2)
        UserProfilePage(state, username, photo.takeIf { it.isNotBlank() }, cardNumber, nameStyle, navController, viewModel)
        Box(Modifier.statusBarsPadding().padding(start = 12.dp, top = 8.dp)) {
            RoundIcon(R.drawable.arrow_back, stringResource(R.string.back_button_desc)) { navController.navigateUp() }
        }
    }
}
