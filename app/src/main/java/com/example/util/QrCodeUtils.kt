package com.example.util

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Canvas
import android.graphics.Paint
import android.graphics.RectF
import android.graphics.Typeface
import android.net.Uri
import android.text.Layout
import android.text.StaticLayout
import android.text.TextPaint
import androidx.camera.core.ImageProxy
import androidx.core.content.FileProvider
import com.google.zxing.BarcodeFormat
import com.google.zxing.BinaryBitmap
import com.google.zxing.DecodeHintType
import com.google.zxing.EncodeHintType
import com.google.zxing.MultiFormatReader
import com.google.zxing.PlanarYUVLuminanceSource
import com.google.zxing.RGBLuminanceSource
import com.google.zxing.common.HybridBinarizer
import com.google.zxing.qrcode.QRCodeWriter
import com.google.zxing.qrcode.decoder.ErrorCorrectionLevel
import java.io.File
import java.io.FileOutputStream

object QrCodeUtils {

    private const val CAMPAIGN_WEB_BASE =
        "https://zabaldu-crowdfunding-solidario-sin-comisiones.ai.studio/campaign/"
    private const val CAMPAIGN_SCHEME_PREFIX = "zabaldu://campaign/"
    private val VALID_ID_REGEX = Regex("^[a-zA-Z0-9_\\-]{6,128}$")

    fun buildCampaignQrUrl(campaignId: String): String = "$CAMPAIGN_WEB_BASE$campaignId"

    fun extractCampaignIdFromQr(rawText: String?): String? {
        val text = rawText?.trim()?.takeIf { it.isNotEmpty() } ?: return null
        val candidate = when {
            text.startsWith(CAMPAIGN_WEB_BASE) -> text.removePrefix(CAMPAIGN_WEB_BASE)
            text.startsWith(CAMPAIGN_SCHEME_PREFIX) -> text.removePrefix(CAMPAIGN_SCHEME_PREFIX)
            text.startsWith("http://") || text.startsWith("https://") || text.startsWith("zabaldu://") -> {
                val uri = runCatching { Uri.parse(text) }.getOrNull() ?: return null
                val segments = uri.pathSegments
                when {
                    uri.scheme == "zabaldu" && uri.host == "campaign" -> segments.firstOrNull()
                    segments.size >= 2 && segments[segments.size - 2] == "campaign" -> segments.lastOrNull()
                    else -> null
                }
            }
            else -> text
        }?.substringBefore('?')?.substringBefore('#')?.trim('/') ?: return null

        return candidate.takeIf { VALID_ID_REGEX.matches(it) }
    }

    fun generateQrBitmap(
        content: String,
        sizePx: Int = 720,
        darkColor: Int = 0xFF0E6B5E.toInt(),
        lightColor: Int = 0xFFFFFFFF.toInt()
    ): Bitmap {
        val hints = mapOf(
            EncodeHintType.ERROR_CORRECTION to ErrorCorrectionLevel.M,
            EncodeHintType.CHARACTER_SET to "UTF-8",
            EncodeHintType.MARGIN to 1
        )
        val bitMatrix = QRCodeWriter().encode(content, BarcodeFormat.QR_CODE, sizePx, sizePx, hints)
        val width = bitMatrix.width
        val height = bitMatrix.height
        val pixels = IntArray(width * height)
        for (y in 0 until height) {
            val offset = y * width
            for (x in 0 until width) {
                pixels[offset + x] = if (bitMatrix.get(x, y)) darkColor else lightColor
            }
        }
        return Bitmap.createBitmap(width, height, Bitmap.Config.ARGB_8888).apply {
            setPixels(pixels, 0, width, 0, 0, width, height)
        }
    }

    fun createShareableQrPosterUri(
        context: Context,
        campaignId: String,
        campaignTitle: String,
        goalFormatted: String,
        qrBitmap: Bitmap
    ): Uri? {
        return runCatching {
            val width = 960
            val height = 1240
            val poster = Bitmap.createBitmap(width, height, Bitmap.Config.ARGB_8888)
            val canvas = Canvas(poster)

            // Warm Alabaster background
            canvas.drawColor(0xFFFAF8F4.toInt())

            // Top Zabaldu Teal header band
            val headerPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = 0xFF0E6B5E.toInt() }
            canvas.drawRect(0f, 0f, width.toFloat(), 210f, headerPaint)

            val brandPaint = TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
                color = 0xFFFFFFFF.toInt()
                textSize = 56f
                typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
            }
            canvas.drawText("Zabaldu", 64f, 108f, brandPaint)

            val subtitlePaint = TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
                color = 0xFFC8EFE6.toInt()
                textSize = 30f
                typeface = Typeface.create(Typeface.DEFAULT, Typeface.NORMAL)
            }
            canvas.drawText("Crowdfunding solidario · 0% comisiones", 64f, 160f, subtitlePaint)

            // White QR card
            val cardPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = 0xFFFFFFFF.toInt() }
            val cardRect = RectF(64f, 254f, width - 64f, height - 150f)
            canvas.drawRoundRect(cardRect, 40f, 40f, cardPaint)

            val borderPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                color = 0xFFD4CEC2.toInt()
                style = Paint.Style.STROKE
                strokeWidth = 3f
            }
            canvas.drawRoundRect(cardRect, 40f, 40f, borderPaint)

            // Campaign title wrapped nicely
            val titlePaint = TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
                color = 0xFF191E1C.toInt()
                textSize = 42f
                typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
            }
            val titleLayout = StaticLayout.Builder
                .obtain(campaignTitle, 0, campaignTitle.length, titlePaint, width - 208)
                .setAlignment(Layout.Alignment.ALIGN_CENTER)
                .setMaxLines(2)
                .build()
            canvas.save()
            canvas.translate(104f, 298f)
            titleLayout.draw(canvas)
            canvas.restore()

            // Centered QR bitmap
            val qrTargetSize = 540
            val scaledQr = Bitmap.createScaledBitmap(qrBitmap, qrTargetSize, qrTargetSize, false)
            val qrLeft = (width - qrTargetSize) / 2f
            canvas.drawBitmap(scaledQr, qrLeft, 435f, null)

            // Goal + 0% fee footer inside card
            val pillPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = 0xFFFFE0D6.toInt() }
            val pillRect = RectF(180f, 1005f, width - 180f, 1065f)
            canvas.drawRoundRect(pillRect, 30f, 30f, pillPaint)

            val pillTextPaint = TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
                color = 0xFF4A180B.toInt()
                textSize = 28f
                typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
                textAlign = Paint.Align.CENTER
            }
            canvas.drawText("0% comisión · Meta $goalFormatted", width / 2f, 1045f, pillTextPaint)

            val footerPaint = TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
                color = 0xFF4C5753.toInt()
                textSize = 27f
                textAlign = Paint.Align.CENTER
            }
            canvas.drawText(
                "Escanea este QR con la app Zabaldu para apoyar esta causa",
                width / 2f,
                height - 76f,
                footerPaint
            )

            val dir = File(context.cacheDir, "qr_shares").apply { mkdirs() }
            val outFile = File(dir, "zabaldu_qr_$campaignId.png")
            FileOutputStream(outFile).use { stream ->
                poster.compress(Bitmap.CompressFormat.PNG, 100, stream)
            }
            FileProvider.getUriForFile(
                context,
                "${context.packageName}.fileprovider",
                outFile
            )
        }.getOrNull()
    }

    fun decodeQrFromYuvImageProxy(imageProxy: ImageProxy): String? {
        val plane = imageProxy.planes.firstOrNull() ?: return null
        val buffer = plane.buffer
        val data = ByteArray(buffer.remaining())
        buffer.get(data)
        val width = imageProxy.width
        val height = imageProxy.height
        val rowStride = plane.rowStride

        val luminanceData = if (rowStride == width) {
            data
        } else {
            val tight = ByteArray(width * height)
            for (y in 0 until height) {
                val srcOffset = y * rowStride
                val copyLen = minOf(width, data.size - srcOffset)
                if (copyLen > 0) {
                    System.arraycopy(data, srcOffset, tight, y * width, copyLen)
                }
            }
            tight
        }

        val source = PlanarYUVLuminanceSource(
            luminanceData,
            width,
            height,
            0,
            0,
            width,
            height,
            false
        )
        return decodeBinaryBitmap(BinaryBitmap(HybridBinarizer(source)))
    }

    fun decodeQrFromImageUri(context: Context, uri: Uri): String? {
        return runCatching {
            val rawBitmap = context.contentResolver.openInputStream(uri)?.use { stream ->
                BitmapFactory.decodeStream(stream)
            } ?: return null

            val maxDim = 1024
            val bitmap = if (rawBitmap.width > maxDim || rawBitmap.height > maxDim) {
                val scale = minOf(maxDim.toFloat() / rawBitmap.width, maxDim.toFloat() / rawBitmap.height)
                Bitmap.createScaledBitmap(
                    rawBitmap,
                    (rawBitmap.width * scale).toInt().coerceAtLeast(1),
                    (rawBitmap.height * scale).toInt().coerceAtLeast(1),
                    true
                )
            } else {
                rawBitmap
            }

            val width = bitmap.width
            val height = bitmap.height
            val pixels = IntArray(width * height)
            bitmap.getPixels(pixels, 0, width, 0, 0, width, height)
            val source = RGBLuminanceSource(width, height, pixels)
            decodeBinaryBitmap(BinaryBitmap(HybridBinarizer(source)))
        }.getOrNull()
    }

    private fun decodeBinaryBitmap(binaryBitmap: BinaryBitmap): String? {
        val reader = MultiFormatReader().apply {
            setHints(
                mapOf(
                    DecodeHintType.POSSIBLE_FORMATS to listOf(BarcodeFormat.QR_CODE),
                    DecodeHintType.TRY_HARDER to true
                )
            )
        }
        return runCatching { reader.decode(binaryBitmap).text }.getOrNull()
    }
}
