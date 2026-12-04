package com.sharpscan.app

import android.app.Activity
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.compose.setContent
import androidx.activity.result.IntentSenderRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.activity.viewModels
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.SnackbarResult
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import com.google.mlkit.vision.documentscanner.GmsDocumentScannerOptions
import com.google.mlkit.vision.documentscanner.GmsDocumentScanning
import com.sharpscan.app.ui.HomeScreen
import com.sharpscan.app.ui.ResultScreen
import com.sharpscan.app.ui.SharpScanTheme

class MainActivity : ComponentActivity() {
    private val viewModel: ScanViewModel by viewModels()

    private val scannerLauncher = registerForActivityResult(ActivityResultContracts.StartIntentSenderForResult()) { result ->
        if (result.resultCode == Activity.RESULT_OK && result.data != null) {
            viewModel.onScanResult(result.data!!)
        } else {
            viewModel.onScanCancelled()
        }
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContent {
            SharpScanTheme {
                SharpScanApp(viewModel = viewModel, onScan = ::startScanner)
            }
        }
    }

    private fun startScanner() {
        val options = GmsDocumentScannerOptions.Builder()
            .setGalleryImportAllowed(false)
            .setPageLimit(50)
            .setScannerMode(GmsDocumentScannerOptions.SCANNER_MODE_FULL)
            .setResultFormats(
                GmsDocumentScannerOptions.RESULT_FORMAT_JPEG,
                GmsDocumentScannerOptions.RESULT_FORMAT_PDF,
            )
            .build()

        GmsDocumentScanning.getClient(options)
            .getStartScanIntent(this)
            .addOnSuccessListener { intentSender ->
                scannerLauncher.launch(IntentSenderRequest.Builder(intentSender).build())
            }
            .addOnFailureListener { viewModel.onScannerError() }
    }
}

@Composable
private fun SharpScanApp(viewModel: ScanViewModel, onScan: () -> Unit) {
    val state by viewModel.state.collectAsState()
    val snackbar = remember { SnackbarHostState() }

    LaunchedEffect(state.message) {
        val message = state.message ?: return@LaunchedEffect
        val result = snackbar.showSnackbar(
            message = message,
            actionLabel = if (state.openUri != null) "Buka" else null,
            withDismissAction = true,
        )
        if (result == SnackbarResult.ActionPerformed) viewModel.openSaved()
        viewModel.clearMessage()
    }

    Box(Modifier.fillMaxSize()) {
        val current = state.current
        if (current == null) {
            HomeScreen(
                history = state.history,
                working = state.working,
                onScan = onScan,
                onOpen = viewModel::open,
                onExport = viewModel::export,
                onRename = viewModel::rename,
                onDelete = viewModel::delete,
                onClearAll = viewModel::clearAll,
            )
        } else {
            ResultScreen(
                record = current,
                working = state.working,
                onPdf = { viewModel.export(com.sharpscan.app.data.ExportFormat.PDF) },
                onJpg = { viewModel.export(com.sharpscan.app.data.ExportFormat.JPG) },
                onDone = viewModel::closeResult,
            )
            BackHandler(enabled = !state.working) { viewModel.closeResult() }
        }
        SnackbarHost(snackbar, Modifier.align(Alignment.BottomCenter))
    }
}
