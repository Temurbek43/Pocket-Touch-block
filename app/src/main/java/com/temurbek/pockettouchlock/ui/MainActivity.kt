package com.temurbek.pockettouchlock.ui

import android.Manifest
import android.annotation.SuppressLint
import android.app.StatusBarManager
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.graphics.drawable.Icon
import android.net.Uri
import android.os.Build
import android.os.Bundle
import android.os.PowerManager
import android.provider.Settings
import android.view.View
import android.widget.Toast
import androidx.activity.result.contract.ActivityResultContracts
import androidx.appcompat.app.AppCompatActivity
import androidx.core.content.ContextCompat
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.lifecycleScope
import androidx.lifecycle.repeatOnLifecycle
import com.temurbek.pockettouchlock.R
import com.temurbek.pockettouchlock.data.OverlayStateHolder
import com.temurbek.pockettouchlock.data.PreferencesManager
import com.temurbek.pockettouchlock.data.UnlockMode
import com.temurbek.pockettouchlock.databinding.ActivityMainBinding
import com.temurbek.pockettouchlock.service.BlackScreenService
import com.temurbek.pockettouchlock.service.BlackScreenTileService
import kotlinx.coroutines.launch

class MainActivity : AppCompatActivity() {

    private lateinit var binding: ActivityMainBinding
    private lateinit var prefs: PreferencesManager

    private val notificationPermissionLauncher = registerForActivityResult(
        ActivityResultContracts.RequestPermission()
    ) {
        refreshPermissionUi()
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        binding = ActivityMainBinding.inflate(layoutInflater)
        setContentView(binding.root)

        prefs = PreferencesManager(this)
        setupControls()
        observeOverlayState()
    }

    override fun onResume() {
        super.onResume()
        refreshPermissionUi()
    }

    private fun setupControls() {
        // Asosiy yoqish/o'chirish tugmasi
        binding.btnToggleBlackScreen.setOnClickListener {
            if (!Settings.canDrawOverlays(this)) {
                Toast.makeText(this, R.string.toast_grant_overlay_first, Toast.LENGTH_SHORT).show()
                openOverlayPermissionSettings()
                return@setOnClickListener
            }
            BlackScreenService.startWithAction(this, BlackScreenService.ACTION_TOGGLE_OVERLAY)
        }

        // Ruxsatnomalar tugmalari
        binding.btnOverlayPermission.setOnClickListener {
            openOverlayPermissionSettings()
        }

        binding.btnNotificationPermission.setOnClickListener {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                notificationPermissionLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
            }
        }

        binding.btnBatteryOptimization.setOnClickListener {
            requestIgnoreBatteryOptimizations()
        }

        // Android 13+ da Quick Settings paneliga 1 bosishda qo'shish
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            binding.btnAddQuickTile.visibility = View.VISIBLE
            binding.btnAddQuickTile.setOnClickListener { requestAddQuickSettingsTile() }
        } else {
            binding.btnAddQuickTile.visibility = View.GONE
        }

        // Sozlamalarni yuklash
        when (prefs.unlockMode) {
            UnlockMode.DOUBLE_TAP -> binding.radioDoubleTap.isChecked = true
            UnlockMode.LONG_PRESS -> binding.radioLongPress.isChecked = true
        }
        binding.radioGroupUnlockMode.setOnCheckedChangeListener { _, checkedId ->
            prefs.unlockMode = if (checkedId == R.id.radioLongPress) {
                UnlockMode.LONG_PRESS
            } else {
                UnlockMode.DOUBLE_TAP
            }
        }

        binding.switchDimBrightness.isChecked = prefs.dimBrightness
        binding.switchDimBrightness.setOnCheckedChangeListener { _, isChecked ->
            prefs.dimBrightness = isChecked
        }

        binding.switchKeepScreenOn.isChecked = prefs.keepScreenOn
        binding.switchKeepScreenOn.setOnCheckedChangeListener { _, isChecked ->
            prefs.keepScreenOn = isChecked
        }

        binding.switchShowClock.isChecked = prefs.showClockOnTouch
        binding.switchShowClock.setOnCheckedChangeListener { _, isChecked ->
            prefs.showClockOnTouch = isChecked
        }

        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
            binding.switchAutoUnlockCall.visibility = View.VISIBLE
            binding.switchAutoUnlockCall.isChecked = prefs.autoUnlockOnCall
            binding.switchAutoUnlockCall.setOnCheckedChangeListener { _, isChecked ->
                prefs.autoUnlockOnCall = isChecked
            }
        } else {
            binding.switchAutoUnlockCall.visibility = View.GONE
        }
    }

    private fun observeOverlayState() {
        lifecycleScope.launch {
            repeatOnLifecycle(Lifecycle.State.STARTED) {
                OverlayStateHolder.isOverlayVisible.collect { isLocked ->
                    binding.tvStatusText.text = if (isLocked) {
                        getString(R.string.status_active)
                    } else {
                        getString(R.string.status_inactive)
                    }
                    binding.btnToggleBlackScreen.text = if (isLocked) {
                        getString(R.string.action_unlock_screen)
                    } else {
                        getString(R.string.action_lock_screen)
                    }
                }
            }
        }
    }

    private fun refreshPermissionUi() {
        val overlayGranted = Settings.canDrawOverlays(this)
        binding.tvOverlayStatus.text = getString(
            if (overlayGranted) R.string.perm_granted else R.string.perm_required
        )
        binding.tvOverlayStatus.setTextColor(
            ContextCompat.getColor(this, if (overlayGranted) R.color.status_ok else R.color.status_warn)
        )
        binding.btnOverlayPermission.isEnabled = !overlayGranted

        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            binding.rowNotificationPermission.visibility = View.VISIBLE
            val notifGranted = ContextCompat.checkSelfPermission(
                this,
                Manifest.permission.POST_NOTIFICATIONS
            ) == PackageManager.PERMISSION_GRANTED
            binding.tvNotificationStatus.text = getString(
                if (notifGranted) R.string.perm_granted else R.string.perm_required
            )
            binding.tvNotificationStatus.setTextColor(
                ContextCompat.getColor(this, if (notifGranted) R.color.status_ok else R.color.status_warn)
            )
            binding.btnNotificationPermission.isEnabled = !notifGranted
        } else {
            binding.rowNotificationPermission.visibility = View.GONE
        }

        val pm = getSystemService(Context.POWER_SERVICE) as PowerManager
        val batteryIgnored = pm.isIgnoringBatteryOptimizations(packageName)
        binding.tvBatteryStatus.text = getString(
            if (batteryIgnored) R.string.perm_granted else R.string.perm_recommended
        )
        binding.tvBatteryStatus.setTextColor(
            ContextCompat.getColor(this, if (batteryIgnored) R.color.status_ok else R.color.text_secondary)
        )
        binding.btnBatteryOptimization.isEnabled = !batteryIgnored
    }

    private fun openOverlayPermissionSettings() {
        val intent = Intent(
            Settings.ACTION_MANAGE_OVERLAY_PERMISSION,
            Uri.parse("package:$packageName")
        )
        startActivity(intent)
    }

    @SuppressLint("BatteryLife")
    private fun requestIgnoreBatteryOptimizations() {
        val intent = Intent(Settings.ACTION_REQUEST_IGNORE_BATTERY_OPTIMIZATIONS).apply {
            data = Uri.parse("package:$packageName")
        }
        runCatching { startActivity(intent) }.onFailure {
            startActivity(Intent(Settings.ACTION_IGNORE_BATTERY_OPTIMIZATION_SETTINGS))
        }
    }

    private fun requestAddQuickSettingsTile() {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.TIRAMISU) return
        val statusBarManager = getSystemService(StatusBarManager::class.java) ?: return
        statusBarManager.requestAddTileService(
            ComponentName(this, BlackScreenTileService::class.java),
            getString(R.string.tile_label),
            Icon.createWithResource(this, R.drawable.ic_black_screen_tile),
            ContextCompat.getMainExecutor(this)
        ) { result ->
            val msgRes = when (result) {
                StatusBarManager.TILE_ADD_REQUEST_RESULT_TILE_ADDED -> R.string.toast_tile_added
                StatusBarManager.TILE_ADD_REQUEST_RESULT_TILE_ALREADY_ADDED -> R.string.toast_tile_already_added
                else -> R.string.toast_tile_manual_hint
            }
            Toast.makeText(this, msgRes, Toast.LENGTH_SHORT).show()
        }
    }
}
