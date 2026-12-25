package com.cortex.deutschscanner.tile

import android.annotation.SuppressLint
import android.app.PendingIntent
import android.content.Intent
import android.os.Build
import android.provider.Settings
import android.service.quicksettings.Tile
import android.service.quicksettings.TileService
import com.cortex.deutschscanner.MainActivity
import com.cortex.deutschscanner.service.ScannerOverlayService
import com.cortex.deutschscanner.util.LicenseManager

class DeutschScannerTileService : TileService() {

    override fun onStartListening() {
        super.onStartListening()
        qsTile?.apply {
            state = Tile.STATE_INACTIVE
            label = "Deutsch Scanner"
            updateTile()
        }
    }

    @SuppressLint("StartActivityAndCollapseDeprecated")
    override fun onClick() {
        super.onClick()

        // If Trial locked or missing overlay permission -> open MainActivity
        if (!LicenseManager.isProUnlocked(this) || !Settings.canDrawOverlays(this)) {
            val intent = Intent(this, MainActivity::class.java).apply {
                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP)
                putExtra(MainActivity.EXTRA_SHOW_PRO, !LicenseManager.isProUnlocked(this))
            }
            launchActivitySafe(intent)
            return
        }

        // Launch non-blocking Liquid Glass Corner Dock (⋮) so user can scroll freely!
        val dockIntent = Intent(this, ScannerOverlayService::class.java).apply {
            action = ScannerOverlayService.ACTION_SHOW_DOCK
        }
        startService(dockIntent)

        // Collapse shade cleanly by launching transparent no-op or letting system close
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.UPSIDE_DOWN_CAKE) {
            // Keep shade smooth without interrupting current app
        }
    }

    @SuppressLint("StartActivityAndCollapseDeprecated")
    private fun launchActivitySafe(intent: Intent) {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.UPSIDE_DOWN_CAKE) {
            val pi = PendingIntent.getActivity(
                this,
                1001,
                intent,
                PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
            )
            startActivityAndCollapse(pi)
        } else {
            @Suppress("DEPRECATION")
            startActivityAndCollapse(intent)
        }
    }
}
