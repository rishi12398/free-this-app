package com.freethisapp

import androidx.compose.animation.AnimatedContent
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.GridItemSpan
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material3.Button
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.unit.dp
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.rememberNavController
import com.freethisapp.core.designsystem.FreeCard
import com.freethisapp.core.designsystem.FreeThemeExtras
import com.freethisapp.core.designsystem.IconBadge
import com.freethisapp.core.designsystem.Motion
import com.freethisapp.core.featureapi.AppProfile
import com.freethisapp.core.featureapi.FeatureEntry
import com.freethisapp.expenses.core.logic.UserNames

@Composable
fun AppRoot() {
    val profile = AppProfile.get(LocalContext.current)
    Box(Modifier.fillMaxSize().background(MaterialTheme.colorScheme.background)) {
        AnimatedContent(profile.userName == null, transitionSpec = { Motion.tabSwitch() }, label = "root") { needsName ->
            if (needsName) Onboarding(onDone = profile::chooseUserName) else Shell(profile.userName.orEmpty())
        }
    }
}

@Composable
private fun Shell(userName: String) {
    val nav = rememberNavController()
    NavHost(
        nav,
        startDestination = "home",
        enterTransition = { Motion.screenEnter() },
        exitTransition = { Motion.screenExit() },
        popEnterTransition = { Motion.screenPopEnter() },
        popExitTransition = { Motion.screenPopExit() },
    ) {
        composable("home") { Home(userName, FreeApp.features) { nav.navigate("feature/${it.id}") } }
        composable("feature/{id}") { entry ->
            val feature = FreeApp.features.first { it.id == entry.arguments?.getString("id") }
            feature.Content(onExit = { nav.popBackStack() })
        }
    }
}

@Composable
private fun Home(userName: String, features: List<FeatureEntry>, open: (FeatureEntry) -> Unit) {
    LazyVerticalGrid(
        columns = GridCells.Fixed(2),
        modifier = Modifier.fillMaxSize().statusBarsPadding(),
        contentPadding = PaddingValues(20.dp),
        horizontalArrangement = Arrangement.spacedBy(12.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        item(span = { GridItemSpan(2) }) {
            Column(Modifier.padding(top = 24.dp, bottom = 12.dp)) {
                Text("Hi, $userName", style = MaterialTheme.typography.headlineMedium)
                Text("What are we looking at today?", color = FreeThemeExtras.colors.muted)
            }
        }
        items(features, key = { it.id }) { feature ->
            FreeCard(Modifier.aspectRatio(0.95f), onClick = { open(feature) }) {
                IconBadge(feature.icon, feature.accent)
                Spacer(Modifier.weight(1f))
                Text(feature.title, style = MaterialTheme.typography.titleMedium)
                feature.HomeSummary()
            }
        }
        item {
            FreeCard(Modifier.aspectRatio(0.95f)) {
                IconBadge(Icons.Rounded.AutoAwesome, FreeThemeExtras.colors.muted)
                Spacer(Modifier.weight(1f))
                Text("More soon", style = MaterialTheme.typography.titleMedium, color = FreeThemeExtras.colors.muted)
                Text("Cardbook, Fitness", style = MaterialTheme.typography.bodySmall, color = FreeThemeExtras.colors.muted)
            }
        }
    }
}

@Composable
private fun Onboarding(onDone: (String) -> Unit) {
    var name by rememberSaveable { mutableStateOf("") }
    var touched by rememberSaveable { mutableStateOf(false) }
    val problem = UserNames.problem(name)
    val submit = { touched = true; if (problem == null) onDone(UserNames.normalize(name)) }
    Column(
        Modifier.fillMaxSize().statusBarsPadding().navigationBarsPadding().imePadding().padding(24.dp),
        verticalArrangement = Arrangement.Center,
    ) {
        IconBadge(Icons.Rounded.AutoAwesome, MaterialTheme.colorScheme.primary, size = 56.dp)
        Spacer(Modifier.height(24.dp))
        Text("Pick your user name", style = MaterialTheme.typography.headlineMedium)
        Spacer(Modifier.height(8.dp))
        Text(
            "Family members use it to share expenses with you. Each person needs their own, and it can't be changed later.",
            color = FreeThemeExtras.colors.muted,
        )
        Spacer(Modifier.height(24.dp))
        OutlinedTextField(
            value = name,
            onValueChange = { name = it.lowercase().filter { c -> !c.isWhitespace() }.take(20) },
            modifier = Modifier.fillMaxWidth(),
            singleLine = true,
            placeholder = { Text("e.g. akanksha") },
            isError = touched && problem != null,
            supportingText = { if (touched && problem != null) Text(problem) },
            keyboardOptions = KeyboardOptions(capitalization = KeyboardCapitalization.None, imeAction = ImeAction.Done),
            keyboardActions = KeyboardActions(onDone = { submit() }),
            shape = MaterialTheme.shapes.small,
        )
        Spacer(Modifier.height(16.dp))
        Button(onClick = submit, modifier = Modifier.fillMaxWidth().height(52.dp), shape = MaterialTheme.shapes.small) {
            Text("Continue")
        }
    }
}
