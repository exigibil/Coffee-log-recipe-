package com.example.ui

import android.net.Uri
import com.example.data.lens.OcrScanPage
import com.example.data.lens.ParsedLensResult
import com.example.ui.dialogs.LensMode

enum class LensSide {
    SIDE_1,
    SIDE_2
}

enum class LensSideStatus {
    IDLE,
    QUEUED,
    ANALYZING,
    DONE,
    FAILED
}

data class LensSideScanState(
    val uri: Uri? = null,
    val status: LensSideStatus = LensSideStatus.IDLE,
    val page: OcrScanPage? = null,
    val errorMessage: String? = null
)

data class LensQueueState(
    val mode: LensMode = LensMode.ADD_NEW,
    val selectedCoffeeId: String? = null,
    val side1: LensSideScanState = LensSideScanState(),
    val side2: LensSideScanState = LensSideScanState(),
    val rawText: String = "",
    val scannedResult: ParsedLensResult? = null,
    val parsedResult: ParsedLensResult = ParsedLensResult(),
    val scanStatusMessage: String? = null,
    val scanErrorDetail: String? = null,
    val isGeminiRunning: Boolean = false
) {
    val hasAnySideLoaded: Boolean
        get() = side1.uri != null || side2.uri != null
    val loadedSidesCount: Int
        get() = listOfNotNull(side1.uri, side2.uri).size
    val isScanningAny: Boolean
        get() = side1.status == LensSideStatus.QUEUED ||
            side1.status == LensSideStatus.ANALYZING ||
            side2.status == LensSideStatus.QUEUED ||
            side2.status == LensSideStatus.ANALYZING ||
            isGeminiRunning
}
