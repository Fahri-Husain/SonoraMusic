package com.fahrii.musicapp

import android.Manifest
import android.content.Intent
import android.content.pm.PackageManager
import android.content.res.Configuration
import android.os.Build
import android.os.Bundle
import android.view.HapticFeedbackConstants
import androidx.activity.ComponentActivity
import androidx.activity.SystemBarStyle
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.contract.ActivityResultContracts
import androidx.activity.viewModels
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.ui.graphics.Color
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.core.content.ContextCompat
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.lifecycleScope
import androidx.lifecycle.repeatOnLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import com.fahrii.musicapp.data.ArtistNames
import com.fahrii.musicapp.data.SettingsRepository
import com.fahrii.musicapp.ui.AppRoot
import com.fahrii.musicapp.ui.BottomTab
import com.fahrii.musicapp.ui.sonoraTypography
import com.fahrii.musicapp.ui.LibraryViewModel
import com.fahrii.musicapp.ui.PlayerViewModel
import com.fahrii.musicapp.ui.Sonora
import com.fahrii.musicapp.ui.sonoraColorScheme
import com.fahrii.musicapp.ui.UpdatePrompt
import com.fahrii.musicapp.ui.UpdateViewModel
import kotlinx.coroutines.awaitCancellation
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.launch
import com.fahrii.musicapp.data.getInstance
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.remember
import androidx.compose.ui.platform.LocalContext
import com.fahrii.musicapp.ui.AndroidDominantColorResolver
import com.fahrii.musicapp.ui.LocalDominantColorResolver

class MainActivity : ComponentActivity() {

    // Instance yang sama dengan yang dipakai Compose, karena pemiliknya sama-sama Activity ini
    private val playerViewModel: PlayerViewModel by viewModels()

    private val shakeDetector by lazy {
        ShakeDetector(this) {
            val s = playerViewModel.state.value
            // Hanya saat musik sedang diputar dan masih ada lagu berikutnya; goyang tidak boleh
            // menyalakan musik yang sedang dijeda
            if (s.isPlaying && s.hasNext) {
                playerViewModel.next()
                window.decorView.performHapticFeedback(HapticFeedbackConstants.LONG_PRESS)
            }
        }
    }

    private val notificationPermissionLauncher =
        registerForActivityResult(ActivityResultContracts.RequestPermission()) { }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        // Tema awal ditentukan sebelum layar pertama tampil, supaya tidak ada kedipan gelap/terang
        val initialSettings = SettingsRepository.getInstance(applicationContext)
        val systemDarkNow = (resources.configuration.uiMode and Configuration.UI_MODE_NIGHT_MASK) ==
                Configuration.UI_MODE_NIGHT_YES
        val initialDark = initialSettings.themeMode.value.resolveDark(systemDarkNow)
        Sonora.isDark = initialDark
        Sonora.customAccent = initialSettings.accentColor.value?.let { Color(0xFF000000.toInt() or it) }
        applyEdgeToEdge(initialDark)
        requestNotificationPermissionIfNeeded()
        // Muat nama artis kolaborasi dari file sebelum layar pertama tampil, supaya tidak ada delay
        ArtistNames.init(applicationContext.filesDir)

        // Sensor hanya aktif selagi aplikasi terbuka (RESUMED) dan pengaturannya menyala.
        // collectLatest membatalkan blok lama saat pengaturan berubah, jadi sensor ikut berhenti.
        val settings = SettingsRepository.getInstance(applicationContext)
        lifecycleScope.launch {
            repeatOnLifecycle(Lifecycle.State.RESUMED) {
                settings.shakeToSkip.collectLatest { enabled ->
                    if (enabled && shakeDetector.isSupported) {
                        shakeDetector.start()
                        try {
                            awaitCancellation()
                        } finally {
                            shakeDetector.stop()
                        }
                    }
                }
            }
        }

        // Tab tujuan dari shortcut ikon aplikasi. Hanya dibaca saat Activity baru dibuat, bukan saat
        // dibuat ulang (mis. ganti tema atau rotasi), supaya pengguna tidak dilempar balik ke tab itu.
        val startTab = if (savedInstanceState == null) tabFromIntent(intent) else null

        setContent {
            val themeMode by settings.themeMode.collectAsState()
            val dark = themeMode.resolveDark(isSystemInDarkTheme())
            // Diatur sebelum layar di bawahnya digambar, jadi semua Sonora.* langsung memakai tema baru
            Sonora.isDark = dark
            val accentRgb by settings.accentColor.collectAsState()
            Sonora.customAccent = accentRgb?.let { Color(0xFF000000.toInt() or it) }
            DisposableEffect(dark) {
                applyEdgeToEdge(dark)
                onDispose { }
            }
            MaterialTheme(
                colorScheme = sonoraColorScheme(dark),
                typography = sonoraTypography()
            ) {
                val libraryViewModel: LibraryViewModel = viewModel()
                val appContext = LocalContext.current.applicationContext
                val colorResolver = remember(appContext) { AndroidDominantColorResolver(appContext) }
                CompositionLocalProvider(LocalDominantColorResolver provides colorResolver) {
                    AppRoot(playerViewModel, libraryViewModel, startTab)
                }
                // Muncul kalau ada rilis baru di GitHub yang lebih baru dari versi terpasang
                val updateViewModel: UpdateViewModel = viewModel()
                UpdatePrompt(updateViewModel)
            }
        }
    }

    private fun tabFromIntent(intent: Intent?): BottomTab? = when (intent?.action) {
        ACTION_OPEN_SEARCH -> BottomTab.SEARCH
        ACTION_OPEN_HOME -> BottomTab.HOME
        ACTION_OPEN_LIBRARY -> BottomTab.COLLECTION
        else -> null
    }

    companion object {
        // Harus sama dengan action di res/xml/shortcuts.xml
        const val ACTION_OPEN_SEARCH = "com.fahrii.musicapp.action.OPEN_SEARCH"
        const val ACTION_OPEN_HOME = "com.fahrii.musicapp.action.OPEN_HOME"
        const val ACTION_OPEN_LIBRARY = "com.fahrii.musicapp.action.OPEN_LIBRARY"
    }

    /** Bar status dan navigasi transparan; ikonnya putih di tema gelap, gelap di tema terang. */
    private fun applyEdgeToEdge(dark: Boolean) {
        val transparent = android.graphics.Color.TRANSPARENT
        enableEdgeToEdge(
            statusBarStyle = if (dark) SystemBarStyle.dark(transparent) else SystemBarStyle.light(transparent, transparent),
            navigationBarStyle = if (dark) SystemBarStyle.dark(transparent) else SystemBarStyle.light(transparent, transparent)
        )
    }

    private fun requestNotificationPermissionIfNeeded() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU &&
            ContextCompat.checkSelfPermission(this, Manifest.permission.POST_NOTIFICATIONS)
            != PackageManager.PERMISSION_GRANTED
        ) {
            notificationPermissionLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
        }
    }
}