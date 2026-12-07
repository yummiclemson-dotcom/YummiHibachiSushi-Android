
package com.yummi.hibachisushi

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.graphics.Typeface
import com.epson.epos2.printer.Printer
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

class EpsonPrinterService(context: Context) {

    companion object {
        const val PRINTER_NAME = "Epson TM-m30III"
        const val PRINTER_IP = "192.168.1.7"

        private const val PAPER_WIDTH_DOTS = 576
        private const val SIDE_MARGIN = 20f
        private const val TEXT_SIZE = 32f
        private const val LINE_HEIGHT = 42f
    }

    private val appContext = context.applicationContext

    private val printer = Printer(
        Printer.TM_M30III,
        Printer.LANG_EN,
        appContext
    )

    @Volatile
    private var connected = false

    @Volatile
    private var connectedIp: String? = null

    suspend fun connect(
        ipAddress: String = PRINTER_IP
    ): Result<Unit> =
        withContext(Dispatchers.IO) {
            try {
                val ip = ipAddress.trim()

                require(ip.isNotBlank()) {
                    "La dirección IP está vacía."
                }

                if (connected && connectedIp != ip) {
                    printer.disconnect()
                    connected = false
                    connectedIp = null
                }

                if (!connected) {
                    printer.connect(
                        "TCP:$ip",
                        Printer.PARAM_DEFAULT
                    )

                    connected = true
                    connectedIp = ip
                }

                Result.success(Unit)

            } catch (e: Exception) {
                connected = false
                connectedIp = null
                Result.failure(e)
            }
        }

    suspend fun printTicket(
        ticket: String,
        ipAddress: String = PRINTER_IP
    ): Result<Unit> =
        withContext(Dispatchers.IO) {

            var bitmap: Bitmap? = null

            try {
                if (ticket.isBlank()) {
                    throw IllegalArgumentException(
                        "El ticket está vacío."
                    )
                }

                val ip = ipAddress.trim()

                require(ip.isNotBlank()) {
                    "La dirección IP está vacía."
                }

                if (!connected || connectedIp != ip) {
                    if (connected) {
                        printer.disconnect()
                    }

                    connected = false
                    connectedIp = null

                    printer.connect(
                        "TCP:$ip",
                        Printer.PARAM_DEFAULT
                    )

                    connected = true
                    connectedIp = ip
                }

                bitmap = createTicketBitmap(ticket)

                printer.addImage(
                    bitmap,
                    0,
                    0,
                    PAPER_WIDTH_DOTS,
                    bitmap.height,
                    Printer.COLOR_1,
                    Printer.MODE_MONO,
                    Printer.HALFTONE_ERROR_DIFFUSION,
                    1.0,
                    Printer.COMPRESS_AUTO
                )

                printer.addCut(Printer.CUT_FEED)

                printer.sendData(Printer.PARAM_DEFAULT)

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
            typeface = Typeface.create(
                Typeface.MONOSPACE,
                Typeface.BOLD
            )
        }

        val maxTextWidth =
            PAPER_WIDTH_DOTS - (SIDE_MARGIN * 2)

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
            if (
                paragraph.length > 1 &&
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
        ) ?: throw IllegalStateException(
            "No se pudo cargar el logo."
        )

        val logoWidth = PAPER_WIDTH_DOTS - 40

        val logoHeight = (
                logo.height *
                        (logoWidth.toFloat() / logo.width)
                ).toInt()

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
                textStart +
                        (lines.size * LINE_HEIGHT) +
                        bottomPadding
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

            val baseline =
                textStart - fontMetrics.ascent +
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
                if (connected) {
                    printer.disconnect()
                }
            } catch (_: Exception) {
                // La conexión puede estar cerrada.
            } finally {
                connected = false
                connectedIp = null
            }
        }
}
