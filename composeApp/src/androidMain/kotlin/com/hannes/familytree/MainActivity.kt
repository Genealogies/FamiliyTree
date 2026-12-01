package com.hannes.familytree

import android.os.Bundle
import androidx.activity.compose.setContent
import androidx.appcompat.app.AppCompatActivity
import android.widget.Toast
import info.hannes.github.AppUpdateHelper
import kotlinx.coroutines.Job

class MainActivity : AppCompatActivity() {
    private var updateCheck: Job? = null

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContent {
            App(onCheckForUpdates = { checkForUpdates(manual = true) })
        }
        if (savedInstanceState == null) checkForUpdates()
    }

    private fun checkForUpdates(manual: Boolean = false) {
        if (updateCheck?.isActive == true) {
            if (manual) message("An update check is already running.")
            return
        }
        if (manual) message("Checking for updates...")
        updateCheck = AppUpdateHelper.checkWithDialog(
            activity = this,
            gitRepoUrl = "https://github.com/${BuildConfig.UPDATE_REPOSITORY}",
            callback = {
                if (manual) message("FamilyTree is up to date (${BuildConfig.VERSION_NAME}).")
            },
            force = true
        )
    }

    private fun message(text: String) {
        Toast.makeText(this, text, Toast.LENGTH_LONG).show()
    }
}
