@file:OptIn(ExperimentalComposeUiApi::class, ExperimentalWasmJsInterop::class)

package com.example

import androidx.compose.runtime.LaunchedEffect
import androidx.compose.ui.ExperimentalComposeUiApi
import androidx.compose.ui.window.ComposeViewport
import com.example.audio.WebParlorSoundEngine
import com.example.data.BrowserSettingsStore
import com.example.viewmodel.ParlorViewModel
import kotlin.js.ExperimentalWasmJsInterop

private fun jsHideLoader(): Unit = js(
    """
    (() => {
        const el = document.getElementById('parlor-loader');
        if (el) {
            el.classList.add('hidden');
            setTimeout(() => { if (el.parentNode) el.parentNode.removeChild(el); }, 400);
        }
    })()
    """
)

private fun jsAddVisibilityListener(onChange: (Boolean) -> Unit): Unit = js(
    """
    (() => {
        document.addEventListener('visibilitychange', () => {
            onChange(!document.hidden);
        });
    })()
    """
)

private fun jsAddUnlockListeners(onUnlock: () -> Unit): Unit = js(
    """
    (() => {
        const handler = () => { onUnlock(); };
        window.addEventListener('pointerdown', handler, { passive: true });
        window.addEventListener('keydown', handler, { passive: true });
    })()
    """
)

fun main() {
    val settingsStore = BrowserSettingsStore()
    val soundEngine = WebParlorSoundEngine()
    val viewModel = ParlorViewModel(
        preferencesRepository = settingsStore,
        soundEngine = soundEngine
    )

    jsAddVisibilityListener { visible ->
        viewModel.onAppForegroundChanged(visible)
    }
    jsAddUnlockListeners {
        soundEngine.unlockAudio()
    }

    ComposeViewport(viewportContainerId = "compose-root") {
        LaunchedEffect(Unit) {
            jsHideLoader()
        }
        ParlorClassicsApp(viewModel = viewModel)
    }
}
