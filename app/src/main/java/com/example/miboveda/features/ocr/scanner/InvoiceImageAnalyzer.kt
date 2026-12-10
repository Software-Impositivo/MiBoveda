package com.example.miboveda.features.ocr.scanner

import android.content.Context
import android.graphics.BitmapFactory
import android.media.ExifInterface
import android.net.Uri
import com.example.miboveda.features.ocr.parser.OcrLine
import com.google.android.gms.tasks.Task
import com.google.mlkit.vision.barcode.BarcodeScanner
import com.google.mlkit.vision.barcode.BarcodeScannerOptions
import com.google.mlkit.vision.barcode.BarcodeScanning
import com.google.mlkit.vision.barcode.common.Barcode
import com.google.mlkit.vision.common.InputImage
import com.google.mlkit.vision.text.Text
import com.google.mlkit.vision.text.TextRecognition
import com.google.mlkit.vision.text.TextRecognizer
import com.google.mlkit.vision.text.latin.TextRecognizerOptions
import java.io.File
import kotlin.coroutines.resume
import kotlin.coroutines.resumeWithException
import kotlinx.coroutines.suspendCancellableCoroutine

/** Resultado crudo del análisis de la foto: líneas con posición y contenido de los QR. */
data class ImageAnalysis(val lines: List<OcrLine>, val qrPayloads: List<String>)

/**
 * Corre ML Kit sobre la foto: reconocimiento de texto (con coordenadas) y lectura de QR.
 * Todo ocurre en el teléfono; la imagen no sale del dispositivo en este paso.
 */
class InvoiceImageAnalyzer(
    private val textRecognizer: TextRecognizer =
        TextRecognition.getClient(TextRecognizerOptions.DEFAULT_OPTIONS),
    private val barcodeScanner: BarcodeScanner = BarcodeScanning.getClient(
        BarcodeScannerOptions.Builder().setBarcodeFormats(Barcode.FORMAT_QR_CODE).build(),
    ),
) : AutoCloseable {

    suspend fun analyze(context: Context, file: File): ImageAnalysis {
        val image = InputImage.fromFilePath(context, Uri.fromFile(file))
        val text = textRecognizer.process(image).awaitTask()
        val qr = readQr(image).ifEmpty { readQrDownscaled(file) }
        return ImageAnalysis(lines = text.toOcrLines(), qrPayloads = qr)
    }

    override fun close() {
        textRecognizer.close()
        barcodeScanner.close()
    }

    private suspend fun readQr(image: InputImage): List<String> =
        barcodeScanner.process(image).awaitTask().mapNotNull { it.rawValue }

    /**
     * Segundo intento con la imagen a la mitad de resolución: en las pruebas con
     * fotos reales, un QR que no se leía a resolución completa sí se leyó reducido.
     */
    private suspend fun readQrDownscaled(file: File): List<String> {
        val options = BitmapFactory.Options().apply { inSampleSize = 2 }
        val bitmap = BitmapFactory.decodeFile(file.absolutePath, options) ?: return emptyList()
        return try {
            readQr(InputImage.fromBitmap(bitmap, exifRotation(file)))
        } finally {
            bitmap.recycle()
        }
    }

    private fun exifRotation(file: File): Int =
        when (ExifInterface(file.absolutePath).getAttributeInt(ExifInterface.TAG_ORIENTATION, ExifInterface.ORIENTATION_NORMAL)) {
            ExifInterface.ORIENTATION_ROTATE_90 -> 90
            ExifInterface.ORIENTATION_ROTATE_180 -> 180
            ExifInterface.ORIENTATION_ROTATE_270 -> 270
            else -> 0
        }

    private fun Text.toOcrLines(): List<OcrLine> =
        textBlocks.flatMap { block ->
            block.lines.mapNotNull { line ->
                val box = line.boundingBox ?: return@mapNotNull null
                OcrLine(
                    text = line.text,
                    left = box.left,
                    top = box.top,
                    right = box.right,
                    bottom = box.bottom,
                    angleDegrees = line.angle,
                )
            }
        }
}

private suspend fun <T> Task<T>.awaitTask(): T = suspendCancellableCoroutine { continuation ->
    addOnSuccessListener { continuation.resume(it) }
    addOnFailureListener { continuation.resumeWithException(it) }
    addOnCanceledListener { continuation.cancel() }
}
