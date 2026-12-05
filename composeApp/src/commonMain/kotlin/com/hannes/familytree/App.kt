package com.hannes.familytree

import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.*
import com.hannes.familytree.ui.navigation.AppRouter
import com.hannes.familytree.ui.navigation.Route
import com.hannes.familytree.ui.screens.LoginScreen
import com.hannes.familytree.ui.tree.FamilyGraph
import com.hannes.familytree.members.GenealogyData
import com.hannes.familytree.members.rememberMemberStorage
import com.hannes.familytree.members.loadGenealogy
import com.hannes.familytree.members.saveGenealogy
import androidx.compose.material3.Text

@Composable
fun App(
    initialRoute: Route = Route.Members,
    persistMembers: Boolean = true,
    onCheckForUpdates: (() -> Unit)? = null
) {
    MaterialTheme {
        val storage = rememberMemberStorage()
        val loadedData = remember {
            runCatching {
                if (persistMembers) storage.loadGenealogy() else GenealogyData.screenshotData()
            }
        }
        var data by remember { mutableStateOf(loadedData.getOrNull() ?: GenealogyData()) }
        var isLoggedIn by remember { mutableStateOf(initialRoute != Route.Login) }
        var importedGraph by remember { mutableStateOf<FamilyGraph?>(null) }
        var currentRoute by remember { mutableStateOf(initialRoute) }
        var currentListing by remember {
            mutableStateOf(
                when (initialRoute) {
                    is Route.Listing -> initialRoute
                    is Route.Detail -> initialRoute.listing
                    else -> Route.Members
                }
            )
        }

        if (loadedData.isFailure) {
            Text("Could not load saved genealogy: ${loadedData.exceptionOrNull()?.message}. " +
                "Restart the app to retry. Existing data has not been overwritten.")
        } else if (!isLoggedIn) {
            LoginScreen(
                onLogin = { username, password ->
                    if (username.isNotBlank() && password.isNotBlank()) {
                        isLoggedIn = true
                        currentListing = Route.Members
                        currentRoute = Route.Members
                    }
                }
            )
        } else {
            AppRouter(
                route = currentRoute,
                data = data,
                onSaveData = { updated ->
                    updated.validate()
                    if (persistMembers) storage.saveGenealogy(updated)
                    data = updated
                },
                onNavigate = {
                    if (it is Route.Listing) currentListing = it
                    currentRoute = it
                },
                returnToListing = currentListing,
                importedGraph = importedGraph,
                onGraphImported = { importedGraph = it },
                onCheckForUpdates = onCheckForUpdates,
                onLogout = if (initialRoute == Route.Login) {
                    {
                        isLoggedIn = false
                        currentRoute = Route.Login
                    }
                } else null
            )
        }
    }
}
