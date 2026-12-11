package com.junkfood.seal

import android.Manifest
import android.content.pm.PackageManager
import android.os.Build
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.result.contract.ActivityResultContracts
import com.junkfood.seal.util.PreferenceUtil
import com.junkfood.seal.util.DownloadUtil
import com.junkfood.seal.util.ToastUtil
import com.junkfood.seal.util.sharedLinks

class QuickDownloadActivity : ComponentActivity() {
    private val storagePermission =
        registerForActivityResult(ActivityResultContracts.RequestPermission()) { granted ->
            if (granted) download()
            else closeWithMessage(R.string.permission_denied)
        }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        if (savedInstanceState != null) return

        if (Build.VERSION.SDK_INT <= 29 &&
            checkSelfPermission(Manifest.permission.WRITE_EXTERNAL_STORAGE) !=
                PackageManager.PERMISSION_GRANTED
        ) {
            storagePermission.launch(Manifest.permission.WRITE_EXTERNAL_STORAGE)
        } else {
            download()
        }
    }

    private fun download() {
        val links = intent.sharedLinks()
        when {
            links.isEmpty() -> closeWithMessage(R.string.share_fail_msg)
            !PreferenceUtil.isNetworkAvailableForDownload() ->
                closeWithMessage(R.string.download_disabled_with_cellular)
            else -> {
                val preferences = DownloadUtil.DownloadPreferences(
                    extractAudio = false, downloadPlaylist = false, automaticFormat = true
                )
                links.forEach { Downloader.quickDownload(it, preferences) }
                finish()
            }
        }
    }

    private fun closeWithMessage(message: Int) {
        ToastUtil.makeToast(message)
        finish()
    }
}
