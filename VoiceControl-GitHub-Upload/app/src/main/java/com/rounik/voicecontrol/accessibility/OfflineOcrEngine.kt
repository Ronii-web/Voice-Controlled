package com.rounik.voicecontrol.accessibility

import android.graphics.Bitmap
import android.graphics.ColorSpace
import android.hardware.HardwareBuffer
import android.os.Build
import androidx.annotation.RequiresApi
import com.google.mlkit.vision.common.InputImage
import com.google.mlkit.vision.text.TextRecognition
import com.google.mlkit.vision.text.TextRecognizer
import com.google.mlkit.vision.text.latin.TextRecognizerOptions
import kotlinx.coroutines.suspendCancellableCoroutine
import kotlin.coroutines.resume

class OfflineOcrEngine {

    private val recognizer: TextRecognizer by lazy {
        TextRecognition.getClient(TextRecognizerOptions.DEFAULT_OPTIONS)
    }

    @RequiresApi(Build.VERSION_CODES.R)
    suspend fun findTextInHardwareBuffer(
        hardwareBuffer: HardwareBuffer,
        colorSpace: ColorSpace?,
        query: String,
        activePackage: String?
    ): List<ScreenTextMatch> {
        var wrappedBitmap: Bitmap? = null
        var softwareBitmap: Bitmap? = null
        return try {
            wrappedBitmap = Bitmap.wrapHardwareBuffer(hardwareBuffer, colorSpace)
            if (wrappedBitmap == null) return emptyList()
            softwareBitmap = wrappedBitmap.copy(Bitmap.Config.ARGB_8888, false)
            if (softwareBitmap == null) return emptyList()
            findTextInBitmap(softwareBitmap, query, activePackage)
        } catch (_: Throwable) {
            emptyList()
        } finally {
            try {
                hardwareBuffer.close()
            } catch (_: Throwable) {
            }
            wrappedBitmap?.recycle()
            softwareBitmap?.recycle()
        }
    }

    suspend fun findTextInBitmap(
        bitmap: Bitmap,
        query: String,
        activePackage: String?
    ): List<ScreenTextMatch> = suspendCancellableCoroutine { cont ->
        val inputImage = InputImage.fromBitmap(bitmap, 0)
        recognizer.process(inputImage)
            .addOnSuccessListener { visionText ->
                val matches = mutableListOf<ScreenTextMatch>()
                for (block in visionText.textBlocks) {
                    for (line in block.lines) {
                        val lineScore = MatchOrdering.scoreTextMatch(line.text, query)
                        val lineBox = line.boundingBox
                        if (lineScore > 0 && lineBox != null) {
                            val bounds = SimpleBounds(
                                left = lineBox.left,
                                top = lineBox.top,
                                right = lineBox.right,
                                bottom = lineBox.bottom
                            )
                            matches.add(
                                ScreenTextMatch(
                                    label = line.text.trim(),
                                    bounds = bounds,
                                    clickBounds = bounds,
                                    source = MatchSource.OCR,
                                    textMatchQuality = lineScore,
                                    isDirectlyClickable = false,
                                    packageName = activePackage
                                )
                            )
                        } else {
                            for (element in line.elements) {
                                val elScore = MatchOrdering.scoreTextMatch(element.text, query)
                                val elBox = element.boundingBox
                                if (elScore > 0 && elBox != null) {
                                    val bounds = SimpleBounds(
                                        left = elBox.left,
                                        top = elBox.top,
                                        right = elBox.right,
                                        bottom = elBox.bottom
                                    )
                                    matches.add(
                                        ScreenTextMatch(
                                            label = element.text.trim(),
                                            bounds = bounds,
                                            clickBounds = bounds,
                                            source = MatchSource.OCR,
                                            textMatchQuality = elScore,
                                            isDirectlyClickable = false,
                                            packageName = activePackage
                                        )
                                    )
                                }
                            }
                        }
                    }
                }
                if (cont.isActive) cont.resume(matches)
            }
            .addOnFailureListener {
                if (cont.isActive) cont.resume(emptyList())
            }
    }

    fun close() {
        try {
            recognizer.close()
        } catch (_: Throwable) {
        }
    }
}
