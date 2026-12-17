package com.example.ui.share

import android.content.Context
import android.content.Intent
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.LinearGradient
import android.graphics.Paint
import android.graphics.RectF
import android.graphics.Shader
import android.graphics.Typeface
import androidx.core.content.FileProvider
import com.example.ui.ReportModalData
import java.io.File
import java.io.FileOutputStream
import java.util.Locale

/**
 * Generates clean shareable Eco-Impact PNG cards using Android Canvas + FileProvider.
 */
object EcoShareCardRenderer {

    fun buildShareSummaryText(data: ReportModalData): String = String.format(
        Locale.US,
        "EcoTread AI · %s (%s) — Eco %d/100 · Road %d/100 · %.1f km · %.1f mg non-exhaust PM",
        data.title,
        data.vehicleLabel.substringBefore("•").trim(),
        data.report.tripSummary.ecoDrivingScore,
        data.report.tripSummary.roadQualityIndex,
        data.distanceKm,
        data.report.nonExhaustEmissionsMg.totalPmMg
    )

    fun renderImpactCardBitmap(data: ReportModalData): Bitmap {
        val width = 1080
        val height = 600
        val bmp = Bitmap.createBitmap(width, height, Bitmap.Config.ARGB_8888)
        val canvas = Canvas(bmp)

        val bgPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            shader = LinearGradient(
                0f, 0f, width.toFloat(), height.toFloat(),
                intArrayOf(
                    Color.parseColor("#081B16"),
                    Color.parseColor("#0E2D24"),
                    Color.parseColor("#0A161F")
                ),
                null,
                Shader.TileMode.CLAMP
            )
        }
        canvas.drawRect(0f, 0f, width.toFloat(), height.toFloat(), bgPaint)

        val borderPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            style = Paint.Style.STROKE
            strokeWidth = 4f
            color = Color.parseColor("#2E8B6E")
        }
        canvas.drawRoundRect(RectF(24f, 24f, width - 24f, height - 24f), 32f, 32f, borderPaint)

        val badgePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.parseColor("#1D4E3E")
        }
        canvas.drawRoundRect(RectF(56f, 52f, 430f, 100f), 24f, 24f, badgePaint)

        val labelPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.parseColor("#7FFFD4")
            textSize = 24f
            typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
        }
        canvas.drawText("ECOTREAD AI · EN2-37 TELEMETRY", 78f, 85f, labelPaint)

        val titlePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.WHITE
            textSize = 44f
            typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
        }
        canvas.drawText(data.title.take(32), 56f, 168f, titlePaint)

        val subPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.parseColor("#B6D7CA")
            textSize = 28f
        }
        canvas.drawText(
            "${data.vehicleLabel.substringBefore("•").trim().take(34)} · ${String.format(Locale.US, "%.1f km", data.distanceKm)}",
            56f,
            214f,
            subPaint
        )

        val report = data.report
        val metrics = listOf(
            Triple("ECO SCORE", "${report.tripSummary.ecoDrivingScore}/100", Color.parseColor("#6CF2B8")),
            Triple("ROAD INDEX", "${report.tripSummary.roadQualityIndex}/100", Color.parseColor("#79D4FF")),
            Triple("TOTAL PM", String.format(Locale.US, "%.1f mg", report.nonExhaustEmissionsMg.totalPmMg), Color.parseColor("#FFD166"))
        )

        val boxPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.parseColor("#14352B")
        }
        val boxStroke = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            style = Paint.Style.STROKE
            strokeWidth = 2f
            color = Color.parseColor("#2A6F58")
        }
        val metricTitlePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.parseColor("#9AC2B3")
            textSize = 22f
            typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
        }
        val metricValuePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            textSize = 46f
            typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
        }

        metrics.forEachIndexed { idx, (k, v, accent) ->
            val left = 56f + idx * 332f
            val rect = RectF(left, 260f, left + 306f, 430f)
            canvas.drawRoundRect(rect, 24f, 24f, boxPaint)
            canvas.drawRoundRect(rect, 24f, 24f, boxStroke)
            canvas.drawText(k, left + 24f, 312f, metricTitlePaint)
            metricValuePaint.color = accent
            canvas.drawText(v, left + 24f, 384f, metricValuePaint)
        }

        val wearPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.parseColor("#D9EFE6")
            textSize = 26f
        }
        canvas.drawText(
            String.format(
                Locale.US,
                "Trip Wear: Brake +%.2f%% · Tire +%.2f%% · %d Hazard Ticket(s) Flagged",
                report.vehicleWearAndMaintenance.tripBrakeWearPercent,
                report.vehicleWearAndMaintenance.tripTireWearPercent,
                report.municipalAuthorityRiskMatrix.size
            ),
            56f,
            495f,
            wearPaint
        )

        val footerPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.parseColor("#7AA896")
            textSize = 22f
        }
        canvas.drawText(
            "OpenStreetMap Telemetry · Non-Exhaust Brake & Tire PM Tracker",
            56f,
            544f,
            footerPaint
        )

        return bmp
    }

    fun shareEcoImpactCard(
        context: Context,
        data: ReportModalData,
        onError: (String) -> Unit = {}
    ) {
        runCatching {
            val dir = File(context.cacheDir, "shared_cards").apply { mkdirs() }
            val imageFile = File(dir, "ecotread_impact_${System.currentTimeMillis()}.png")
            val bitmap = renderImpactCardBitmap(data)
            FileOutputStream(imageFile).use { out ->
                bitmap.compress(Bitmap.CompressFormat.PNG, 96, out)
            }
            val uri = FileProvider.getUriForFile(
                context,
                "${context.packageName}.fileprovider",
                imageFile
            )
            val shareIntent = Intent(Intent.ACTION_SEND).apply {
                type = "image/png"
                putExtra(Intent.EXTRA_STREAM, uri)
                putExtra(Intent.EXTRA_TEXT, buildShareSummaryText(data))
                addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
            }
            context.startActivity(
                Intent.createChooser(shareIntent, "Share EcoTread Impact Card")
                    .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            )
        }.onFailure { err ->
            onError("Unable to share Eco-Card: ${err.localizedMessage ?: "error"}")
        }
    }
}
