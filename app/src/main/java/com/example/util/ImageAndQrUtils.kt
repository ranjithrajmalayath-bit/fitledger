package com.example.util

import android.content.ContentValues
import android.content.Context
import android.content.Intent
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Matrix
import android.graphics.Paint
import android.graphics.PorterDuff
import android.graphics.PorterDuffXfermode
import android.graphics.Rect
import android.graphics.RectF
import android.graphics.Typeface
import android.media.ExifInterface
import android.net.Uri
import android.os.Build
import android.os.Environment
import android.provider.MediaStore
import android.util.Base64
import androidx.core.content.FileProvider
import androidx.print.PrintHelper
import com.example.data.Member
import com.google.zxing.BarcodeFormat
import com.google.zxing.EncodeHintType
import com.google.zxing.qrcode.QRCodeWriter
import java.io.ByteArrayOutputStream
import java.io.File
import java.io.FileOutputStream
import kotlin.math.max
import kotlin.math.min

fun compressImageUriToBase64(
    context: Context,
    uri: Uri,
    targetSizePx: Int = 160
): String? {
    return try {
        val resolver = context.contentResolver
        val boundsOpts = BitmapFactory.Options().apply { inJustDecodeBounds = true }
        resolver.openInputStream(uri)?.use { stream ->
            BitmapFactory.decodeStream(stream, null, boundsOpts)
        }
        if (boundsOpts.outWidth <= 0 || boundsOpts.outHeight <= 0) return null

        var sampleSize = 1
        while (boundsOpts.outWidth / sampleSize > targetSizePx * 2 &&
            boundsOpts.outHeight / sampleSize > targetSizePx * 2
        ) {
            sampleSize *= 2
        }

        val decodeOpts = BitmapFactory.Options().apply { inSampleSize = sampleSize }
        val rawBitmap = resolver.openInputStream(uri)?.use { stream ->
            BitmapFactory.decodeStream(stream, null, decodeOpts)
        } ?: return null

        val orientation = resolver.openInputStream(uri)?.use { stream ->
            ExifInterface(stream).getAttributeInt(
                ExifInterface.TAG_ORIENTATION,
                ExifInterface.ORIENTATION_NORMAL
            )
        } ?: ExifInterface.ORIENTATION_NORMAL

        val rotated = rotateBitmapIfNeeded(rawBitmap, orientation)
        if (rotated !== rawBitmap) rawBitmap.recycle()

        val side = min(rotated.width, rotated.height)
        val xOffset = (rotated.width - side) / 2
        val yOffset = (rotated.height - side) / 2
        val square = Bitmap.createBitmap(rotated, xOffset, yOffset, side, side)
        if (square !== rotated) rotated.recycle()

        val scaled = Bitmap.createScaledBitmap(square, targetSizePx, targetSizePx, true)
        if (scaled !== square) square.recycle()

        var quality = 76
        var bytes: ByteArray
        do {
            val baos = ByteArrayOutputStream()
            scaled.compress(Bitmap.CompressFormat.JPEG, quality, baos)
            bytes = baos.toByteArray()
            quality -= 10
        } while (bytes.size > 28_000 && quality >= 30)

        scaled.recycle()
        Base64.encodeToString(bytes, Base64.NO_WRAP)
    } catch (_: Exception) {
        null
    }
}

private fun rotateBitmapIfNeeded(bitmap: Bitmap, orientation: Int): Bitmap {
    val degrees = when (orientation) {
        ExifInterface.ORIENTATION_ROTATE_90 -> 90f
        ExifInterface.ORIENTATION_ROTATE_180 -> 180f
        ExifInterface.ORIENTATION_ROTATE_270 -> 270f
        else -> 0f
    }
    if (degrees == 0f) return bitmap
    val matrix = Matrix().apply { postRotate(degrees) }
    return Bitmap.createBitmap(bitmap, 0, 0, bitmap.width, bitmap.height, matrix, true)
}

fun decodeBase64Bitmap(base64: String?): Bitmap? {
    if (base64.isNullOrBlank()) return null
    return try {
        val bytes = Base64.decode(base64, Base64.DEFAULT)
        BitmapFactory.decodeByteArray(bytes, 0, bytes.size)
    } catch (_: Exception) {
        null
    }
}

fun createTempCameraPhotoUri(context: Context): Uri {
    val dir = File(context.cacheDir, "camera_captures").apply { mkdirs() }
    val file = File(dir, "member_${System.currentTimeMillis()}.jpg")
    return FileProvider.getUriForFile(context, "${context.packageName}.fileprovider", file)
}

fun generateQrBitmap(content: String, sizePx: Int = 512): Bitmap? {
    if (content.isBlank()) return null
    return try {
        val hints = mapOf(EncodeHintType.MARGIN to 1)
        val matrix = QRCodeWriter().encode(content, BarcodeFormat.QR_CODE, sizePx, sizePx, hints)
        val pixels = IntArray(sizePx * sizePx)
        for (y in 0 until sizePx) {
            val offset = y * sizePx
            for (x in 0 until sizePx) {
                pixels[offset + x] = if (matrix.get(x, y)) Color.BLACK else Color.WHITE
            }
        }
        Bitmap.createBitmap(sizePx, sizePx, Bitmap.Config.ARGB_8888).apply {
            setPixels(pixels, 0, sizePx, 0, 0, sizePx, sizePx)
        }
    } catch (_: Exception) {
        null
    }
}

fun renderIdCardBitmap(context: Context, member: Member): Bitmap {
    val width = 1080
    val height = 640
    val bitmap = Bitmap.createBitmap(width, height, Bitmap.Config.ARGB_8888)
    val canvas = Canvas(bitmap)

    // Background card
    val bgPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = Color.parseColor("#0F172A") }
    canvas.drawRoundRect(RectF(0f, 0f, width.toFloat(), height.toFloat()), 36f, 36f, bgPaint)

    // Top emerald stripe
    val stripePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = Color.parseColor("#10B981") }
    canvas.drawRect(0f, 0f, width.toFloat(), 16f, stripePaint)

    // Header text
    val brandPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = Color.parseColor("#10B981")
        textSize = 30f
        typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
        letterSpacing = 0.08f
    }
    canvas.drawText("FITLEDGER GYM  •  MEMBER PASS", 56f, 84f, brandPaint)

    // Avatar circle
    val avatarCenterX = 146f
    val avatarCenterY = 230f
    val avatarRadius = 84f
    val photoBitmap = decodeBase64Bitmap(member.photoBase64)
    if (photoBitmap != null) {
        val circular = getCircularCroppedBitmap(photoBitmap, (avatarRadius * 2).toInt())
        canvas.drawBitmap(circular, avatarCenterX - avatarRadius, avatarCenterY - avatarRadius, null)
        circular.recycle()
    } else {
        val circlePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = Color.parseColor("#059669") }
        canvas.drawCircle(avatarCenterX, avatarCenterY, avatarRadius, circlePaint)
        val initialsPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.WHITE
            textSize = 56f
            typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
            textAlign = Paint.Align.CENTER
        }
        val textBounds = Rect()
        val initials = member.initials()
        initialsPaint.getTextBounds(initials, 0, initials.length, textBounds)
        canvas.drawText(initials, avatarCenterX, avatarCenterY + textBounds.height() / 2f, initialsPaint)
    }

    val ringPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        style = Paint.Style.STROKE
        strokeWidth = 5f
        color = Color.parseColor("#10B981")
    }
    canvas.drawCircle(avatarCenterX, avatarCenterY, avatarRadius, ringPaint)

    // Name & Member Code
    val namePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = Color.WHITE
        textSize = 44f
        typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
    }
    canvas.drawText(member.fullName.take(24), 266f, 206f, namePaint)

    val codePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = Color.parseColor("#94A3B8")
        textSize = 28f
        typeface = Typeface.MONOSPACE
    }
    canvas.drawText("ID: ${member.memberCode}", 266f, 254f, codePaint)

    // Status pill
    val isActive = member.isActive()
    val badgeBg = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = if (isActive) Color.parseColor("#064E3B") else Color.parseColor("#7F1D1D")
    }
    val badgeTextPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = if (isActive) Color.parseColor("#34D399") else Color.parseColor("#FCA5A5")
        textSize = 24f
        typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
    }
    val statusLabel = if (isActive) "ACTIVE MEMBER" else "EXPIRED"
    canvas.drawRoundRect(RectF(266f, 276f, 520f, 326f), 25f, 25f, badgeBg)
    canvas.drawText(statusLabel, 292f, 309f, badgeTextPaint)

    // Plan & Expiry footer details
    val labelPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = Color.parseColor("#94A3B8")
        textSize = 24f
    }
    val valuePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = Color.WHITE
        textSize = 30f
        typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
    }
    canvas.drawText("PLAN", 56f, 430f, labelPaint)
    canvas.drawText(member.planEnum().label, 56f, 470f, valuePaint)

    canvas.drawText("EXPIRES ON", 56f, 536f, labelPaint)
    canvas.drawText(formatDateShort(member.expiryDateEpochMs), 56f, 576f, valuePaint)

    // QR Code white card on right
    val qrCardRect = RectF(710f, 130f, 1020f, 485f)
    val qrCardPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = Color.WHITE }
    canvas.drawRoundRect(qrCardRect, 24f, 24f, qrCardPaint)

    val qrBitmap = generateQrBitmap("FITLEDGER:${member.id}", 270)
    if (qrBitmap != null) {
        canvas.drawBitmap(qrBitmap, 730f, 148f, null)
        qrBitmap.recycle()
    }
    val scanPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = Color.parseColor("#334155")
        textSize = 22f
        typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
        textAlign = Paint.Align.CENTER
    }
    canvas.drawText("SCAN AT CHECK-IN", 865f, 458f, scanPaint)

    return bitmap
}

private fun getCircularCroppedBitmap(source: Bitmap, size: Int): Bitmap {
    val scaled = Bitmap.createScaledBitmap(source, size, size, true)
    val output = Bitmap.createBitmap(size, size, Bitmap.Config.ARGB_8888)
    val canvas = Canvas(output)
    val paint = Paint(Paint.ANTI_ALIAS_FLAG)
    val rect = Rect(0, 0, size, size)
    canvas.drawARGB(0, 0, 0, 0)
    canvas.drawCircle(size / 2f, size / 2f, size / 2f, paint)
    paint.xfermode = PorterDuffXfermode(PorterDuff.Mode.SRC_IN)
    canvas.drawBitmap(scaled, rect, rect, paint)
    if (scaled !== source) scaled.recycle()
    return output
}

fun downloadOrShareIdCard(context: Context, member: Member): String {
    val bitmap = renderIdCardBitmap(context, member)
    val fileName = "FitLedger_${member.memberCode.replace(" ", "_")}.png"
    return try {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            val values = ContentValues().apply {
                put(MediaStore.Images.Media.DISPLAY_NAME, fileName)
                put(MediaStore.Images.Media.MIME_TYPE, "image/png")
                put(MediaStore.Images.Media.RELATIVE_PATH, "${Environment.DIRECTORY_PICTURES}/FitLedger")
                put(MediaStore.Images.Media.IS_PENDING, 1)
            }
            val uri = context.contentResolver.insert(MediaStore.Images.Media.EXTERNAL_CONTENT_URI, values)
            if (uri != null) {
                context.contentResolver.openOutputStream(uri)?.use { out ->
                    bitmap.compress(Bitmap.CompressFormat.PNG, 100, out)
                }
                values.clear()
                values.put(MediaStore.Images.Media.IS_PENDING, 0)
                context.contentResolver.update(uri, values, null, null)
                bitmap.recycle()
                return "Saved ID card to Pictures/FitLedger/$fileName"
            }
        }
        val cacheDir = File(context.cacheDir, "id_cards").apply { mkdirs() }
        val file = File(cacheDir, fileName)
        FileOutputStream(file).use { out ->
            bitmap.compress(Bitmap.CompressFormat.PNG, 100, out)
        }
        bitmap.recycle()
        val uri = FileProvider.getUriForFile(context, "${context.packageName}.fileprovider", file)
        val shareIntent = Intent(Intent.ACTION_SEND).apply {
            type = "image/png"
            putExtra(Intent.EXTRA_STREAM, uri)
            addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
        }
        context.startActivity(Intent.createChooser(shareIntent, "Save or Share Member ID Card"))
        "Opened share sheet for $fileName"
    } catch (e: Exception) {
        bitmap.recycle()
        "Could not save ID card: ${e.localizedMessage ?: "Unknown error"}"
    }
}

fun printMemberIdCard(context: Context, member: Member) {
    val bitmap = renderIdCardBitmap(context, member)
    val printHelper = PrintHelper(context).apply {
        scaleMode = PrintHelper.SCALE_MODE_FIT
    }
    printHelper.printBitmap("FitLedger_ID_${member.memberCode}", bitmap)
}
