package com.hannes.familytree

import androidx.compose.ui.window.ComposeUIViewController
import com.hannes.familytree.ui.navigation.Route
import kotlin.experimental.ExperimentalNativeApi
import kotlin.native.Platform
import platform.Foundation.NSProcessInfo

@OptIn(ExperimentalNativeApi::class)
fun MainViewController() = ComposeUIViewController {
    val route = if (Platform.isDebugBinary) {
        when (NSProcessInfo.processInfo.environment["SCREENSHOT_ROUTE"]) {
            "login" -> Route.Login
            "members" -> Route.Members
            "familygroup" -> Route.FamilyGroup
            "trees" -> Route.Trees
            "settings" -> Route.Settings
            "detail" -> Route.Detail(1)
            "familygroupdetail" -> Route.Detail(1, Route.FamilyGroup)
            "treedetail" -> Route.Detail(1, Route.Trees)
            "familytree" -> Route.FamilyTree
            else -> null
        }
    } else {
        null
    }
    if (route == null) {
        App()
    } else {
        App(initialRoute = route, persistMembers = false)
    }
}
