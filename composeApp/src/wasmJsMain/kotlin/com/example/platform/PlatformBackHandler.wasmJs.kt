package com.example.platform

import androidx.compose.runtime.Composable

@Composable
actual fun PlatformBackHandler(onBack: () -> Unit) {
    // Browser navigation uses the top-bar back button.
}
