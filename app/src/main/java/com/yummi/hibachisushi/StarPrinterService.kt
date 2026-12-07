
package com.yummi.hibachisushi

import android.content.Context
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.graphics.Typeface
import com.starmicronics.stario10.InterfaceType
import com.starmicronics.stario10.StarConnectionSettings
import com.starmicronics.stario10.StarPrinter
import com.starmicronics.stario10.starxpandcommand.*
import com.starmicronics.stario10.starxpandcommand.printer.*
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.guava.await
import kotlinx.coroutines.withContext
import android.graphics.BitmapFactory

class StarPrinterService(private val context: Context) {

    companion object {
        const val PRINTER_NAME = "TSP100-L0035"
        const val PRINTER_ADDRESS = "00:11:62:2C:A2:9A"

        private const val PAPER_WIDTH_DOTS = 576
        private const val SIDE_MARGIN = 20f
        private const val TEXT_SIZE = 32f
        private const val LINE_HEIGHT = 42f
    }
    private val appContext = context.applicationContext
    private val settings = StarConnectionSettings(
        InterfaceType.Bluetooth,
        PRINTER_ADDRESS,
        false
    )

    private val printer = StarPrinter(
        settings,
        context.applicationContext
    )

    suspend fun connect(): Result<Unit> =
        withContext(Dispatchers.IO) {
            try {
                printer.openAsync().await()
                Result.success(Unit)
            } catch (e: Exception) {
                Result.failure(e)
            }
        }

    suspend fun printTicket(ticket: String): Result<Unit> =
        withContext(Dispatchers.IO) {
            var bitmap: Bitmap? = null

            try {
                if (ticket.isBlank()) {
                    throw IllegalArgumentException("El ticket está vacío.")
                }

                bitmap = createTicketBitmap(ticket)

                val builder = StarXpandCommandBuilder()

                builder.addDocument(
                    DocumentBuilder()
                        .addPrinter(
                            PrinterBuilder()
                                .actionPrintImage(
                                    ImageParameter(
                                        bitmap,
                                        PAPER_WIDTH_DOTS
                                    )
                                )
                                .actionCut(CutType.Partial)
                        )
                )

                val commands = builder.getCommands()

                printer.printAsync(commands).await()

                Result.success(Unit)

            } catch (e: Exception) {
                Result.failure(e)

            } finally {
                bitmap?.recycle()
            }
        }


    private fun createTicketBitmap(ticket: String): Bitmap {
        val paint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.BLACK
            textSize = TEXT_SIZE
            typeface = Typeface.create(Typeface.MONOSPACE, Typeface.BOLD)
        }

        val maxTextWidth = PAPER_WIDTH_DOTS - (SIDE_MARGIN * 2)
        val lines = mutableListOf<String>()

        val paragraphs = ticket
            .replace("\r\n", "\n")
            .replace('\r', '\n')
            .split('\n')

        for (paragraph in paragraphs) {
            if (paragraph.isEmpty()) {
                lines.add("")
                continue
            }

            // Mantener el agradecimiento completo en una sola línea.
            if (paragraph == "Thank You for Choosing Yummi!") {
                lines.add(paragraph)
                continue
            }

            // Mantener las líneas divisorias en una sola línea.
            if (paragraph.length > 1 &&
                paragraph.all { it == paragraph.first() }
            ) {
                var divider = paragraph
                while (
                    divider.isNotEmpty() &&
                    paint.measureText(divider) > maxTextWidth
                ) {
                    divider = divider.dropLast(1)
                }
                lines.add(divider)
                continue
            }

            var remaining = paragraph

            while (remaining.isNotEmpty()) {
                var end = remaining.length

                while (
                    end > 1 &&
                    paint.measureText(remaining.substring(0, end)) > maxTextWidth
                ) {
                    end--
                }

                // Preferir cortar entre palabras para no dejar signos de
                // puntuación (por ejemplo, "!") aislados en otra línea.
                if (end < remaining.length) {
                    val lastSpace = remaining.lastIndexOf(' ', end - 1)
                    if (lastSpace > 0) {
                        end = lastSpace
                    }
                }

                lines.add(remaining.substring(0, end).trimEnd())
                remaining = remaining.substring(end).trimStart()
            }
        }

        val logo = BitmapFactory.decodeResource(
            appContext.resources,
            R.drawable.yummi_logo
        ) ?: throw IllegalStateException("No se pudo cargar el logo.")

        val logoWidth = PAPER_WIDTH_DOTS - 40
        val logoHeight = (logo.height * (logoWidth.toFloat() / logo.width)).toInt()

        val scaledLogo = Bitmap.createScaledBitmap(
            logo,
            logoWidth,
            logoHeight,
            true
        )

        val fontMetrics = paint.fontMetrics
        val topPadding = 20f
        val logoGap = 15f
        val textStart = topPadding + logoHeight + logoGap
        val bottomPadding = 30f

        val bitmapHeight = (
                textStart + (lines.size * LINE_HEIGHT) + bottomPadding
                ).toInt().coerceAtLeast(100)

        val bitmap = Bitmap.createBitmap(
            PAPER_WIDTH_DOTS,
            bitmapHeight,
            Bitmap.Config.ARGB_8888
        )

        val canvas = Canvas(bitmap)
        canvas.drawColor(Color.WHITE)

        val logoPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            isFilterBitmap = true
        }

        canvas.drawBitmap(
            scaledLogo,
            (PAPER_WIDTH_DOTS - logoWidth) / 2f,
            topPadding,
            logoPaint
        )

        lines.forEachIndexed { index, line ->
            val baseline = textStart - fontMetrics.ascent +
                    (index * LINE_HEIGHT)

            val originalTextSize = paint.textSize
            if (line == "Thank You for Choosing Yummi!") {
                val measuredWidth = paint.measureText(line)
                if (measuredWidth > maxTextWidth) {
                    paint.textSize = originalTextSize * (maxTextWidth / measuredWidth)
                }
            }

            canvas.drawText(
                line,
                SIDE_MARGIN,
                baseline,
                paint
            )
            paint.textSize = originalTextSize
        }

        scaledLogo.recycle()
        logo.recycle()

        return bitmap
    }

    suspend fun disconnect() =
        withContext(Dispatchers.IO) {
            try {
                printer.closeAsync().await()
            } catch (_: Exception) {
                // La conexión ya puede estar cerrada.
            }
        }
}
