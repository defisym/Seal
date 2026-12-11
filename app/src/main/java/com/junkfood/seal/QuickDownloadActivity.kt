package com.junkfood.seal

import android.Manifest
import android.content.pm.PackageManager
import android.os.Build
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.result.contract.ActivityResultContracts
import com.junkfood.seal.ui.page.downloadv2.configure.DownloadDialogViewModel
import com.junkfood.seal.util.PreferenceUtil
import com.junkfood.seal.util.makeToast
import com.junkfood.seal.util.sharedLinks
import org.koin.androidx.viewmodel.ext.android.viewModel

class QuickDownloadActivity : ComponentActivity() {
    private val viewModel: DownloadDialogViewModel by viewModel()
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
                App.startService()
                viewModel.downloadAutomatically(links)
                closeWithMessage(R.string.task_added)
            }
        }
    }

    private fun closeWithMessage(message: Int) {
        makeToast(message)
        finish()
    }
}
