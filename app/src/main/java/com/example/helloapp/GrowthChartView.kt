package com.example.helloapp

import android.content.Context
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.graphics.Path
import android.graphics.Typeface
import android.util.AttributeSet
import android.util.TypedValue
import android.view.MotionEvent
import android.view.ScaleGestureDetector
import android.view.View
import kotlin.math.ceil
import kotlin.math.max

/**
 * Gráfica de curvas de crecimiento fetal equivalente a `components/grafica.tsx`.
 * Dibuja las curvas de los centiles para el sexo seleccionado, la cuadrícula,
 * los ejes, la leyenda y el punto de referencia con el percentil calculado.
 */
class GrowthChartView @JvmOverloads constructor(
    context: Context,
    attrs: AttributeSet? = null,
    defStyleAttr: Int = 0,
) : View(context, attrs, defStyleAttr) {

    private val density = resources.displayMetrics.density

    private val lineColors = intArrayOf(
        Color.parseColor("#007ebc"),
        Color.parseColor("#ff0000"),
        Color.parseColor("#e66633"),
        Color.parseColor("#0a7500"),
        Color.parseColor("#74c0fc"),
        Color.parseColor("#0a7500"),
        Color.parseColor("#e66633"),
        Color.parseColor("#ff0000"),
        Color.parseColor("#007ebc"),
    )

    private val gridPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = Color.parseColor("#E5E7EB")
        strokeWidth = dp(1f)
        style = Paint.Style.STROKE
    }

    private val axisTextPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = Color.parseColor("#6B7280")
        textSize = sp(10f)
        textAlign = Paint.Align.CENTER
    }

    private val yTextPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = Color.parseColor("#6B7280")
        textSize = sp(10f)
        textAlign = Paint.Align.RIGHT
    }

    private val legendTextPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = Color.parseColor("#374151")
        textSize = sp(11f)
        textAlign = Paint.Align.LEFT
    }

    private val curvePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        style = Paint.Style.STROKE
        strokeWidth = dp(2f)
        strokeCap = Paint.Cap.ROUND
        strokeJoin = Paint.Join.ROUND
    }

    private val dotFillPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = Color.BLACK
        style = Paint.Style.FILL
    }

    private val dotStrokePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = Color.WHITE
        style = Paint.Style.FILL
    }

    private val swatchPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        style = Paint.Style.FILL
    }

    private val pointLabelPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = Color.BLACK
        textSize = sp(12f)
        textAlign = Paint.Align.CENTER
        typeface = Typeface.create(Typeface.DEFAULT, Typeface.NORMAL)
    }

    private var sex: String = "M"
    private var weeks: Int = 14
    private var days: Int = 0
    private var weight: Double = 0.0
    private var percentile: Double? = null

    /** curves[i][j] = peso (g) del centil i en la semana j (14..40). */
    private var curves: List<DoubleArray> = emptyList()
    private var maxY: Double = 5000.0

    private var zoom = 1f
    private var panX = 0f
    private var panY = 0f
    private var plotLeft = 0f
    private var plotRight = 0f
    private var plotTop = 0f
    private var plotBottom = 0f
    private var lastTouchX = 0f
    private var lastTouchY = 0f

    private val scaleDetector = ScaleGestureDetector(
        context,
        object : ScaleGestureDetector.SimpleOnScaleGestureListener() {
            override fun onScale(detector: ScaleGestureDetector): Boolean {
                val oldZoom = zoom
                val newZoom = (oldZoom * detector.scaleFactor).coerceIn(MIN_ZOOM, MAX_ZOOM)
                if (newZoom == oldZoom) return true

                val centerX = (plotLeft + plotRight) / 2f
                val centerY = (plotTop + plotBottom) / 2f
                val ratio = newZoom / oldZoom
                // Mantiene fijo el punto de las curvas que está bajo los dedos.
                panX = detector.focusX - centerX - (detector.focusX - centerX - panX) * ratio
                panY = detector.focusY - centerY - (detector.focusY - centerY - panY) * ratio
                zoom = newZoom
                clampPan()
                invalidate()
                return true
            }
        },
    )

    init {
        computeCurves()
    }

    override fun onTouchEvent(event: MotionEvent): Boolean {
        scaleDetector.onTouchEvent(event)
        when (event.actionMasked) {
            MotionEvent.ACTION_DOWN -> {
                lastTouchX = event.x
                lastTouchY = event.y
                if (zoom > MIN_ZOOM) parent?.requestDisallowInterceptTouchEvent(true)
            }

            MotionEvent.ACTION_POINTER_DOWN -> {
                parent?.requestDisallowInterceptTouchEvent(true)
            }

            MotionEvent.ACTION_POINTER_UP -> {
                // Al levantar un dedo continúa el otro; evita un salto de paneo.
                if (event.pointerCount > 1) {
                    val remainingIndex = if (event.actionIndex == 0) 1 else 0
                    lastTouchX = event.getX(remainingIndex)
                    lastTouchY = event.getY(remainingIndex)
                }
            }

            MotionEvent.ACTION_MOVE -> {
                if (!scaleDetector.isInProgress && event.pointerCount == 1 && zoom > MIN_ZOOM) {
                    panX += event.x - lastTouchX
                    panY += event.y - lastTouchY
                    clampPan()
                    invalidate()
                }
                lastTouchX = event.x
                lastTouchY = event.y
            }

            MotionEvent.ACTION_UP, MotionEvent.ACTION_CANCEL -> {
                parent?.requestDisallowInterceptTouchEvent(false)
                performClick()
            }
        }
        return true
    }

    override fun performClick(): Boolean = super.performClick()

    private fun clampPan() {
        if (zoom <= MIN_ZOOM) {
            zoom = MIN_ZOOM
            panX = 0f
            panY = 0f
            return
        }
        val maxPanX = (plotRight - plotLeft) / 2f * (zoom - 1f)
        val maxPanY = (plotBottom - plotTop) / 2f * (zoom - 1f)
        panX = panX.coerceIn(-maxPanX, maxPanX)
        panY = panY.coerceIn(-maxPanY, maxPanY)
    }

    fun setData(sex: String, weeks: Int, days: Int, weight: Double, percentile: Double?) {
        val sexChanged = sex != this.sex
        this.sex = sex
        this.weeks = weeks
        this.days = days
        this.weight = weight
        this.percentile = percentile
        if (sexChanged) {
            computeCurves()
        }
        invalidate()
    }

    private fun computeCurves() {
        curves = PercentileCurve.centiles.map { centile ->
            val fn = PercentileCurve.curveBuilder(sex, centile)
            DoubleArray(PercentileCurve.semanas.size) { index ->
                fn(PercentileCurve.semanas[index].toDouble())
            }
        }
        // El eje Y toma como referencia la curva del centil 99 (igual que el
        // YAxis dataKey="EFW_0_99" de la gráfica original).
        val topCurve = curves.firstOrNull()
        val maxValue = topCurve?.maxOrNull() ?: 0.0
        maxY = max(500.0, ceil(maxValue / 500.0) * 500.0)
    }

    override fun onDraw(canvas: Canvas) {
        super.onDraw(canvas)
        canvas.drawColor(Color.WHITE)

        val width = width.toFloat()
        val height = height.toFloat()
        if (width <= 0f || height <= 0f) return

        val left = dp(50f)
        val right = width - dp(14f)
        val top = dp(14f)

        // Leyenda en la parte inferior, con ajuste de línea.
        val legendItems = PercentileCurve.centiles.mapIndexed { index, centile ->
            LegendItem(PercentileCurve.centileLabel(centile), lineColors[index])
        }
        val legendRows = layoutLegendRows(legendItems, width)
        val legendRowHeight = dp(19f)
        val legendHeight = legendRows.size * legendRowHeight
        val legendTop = height - dp(6f) - legendHeight

        val xLabelHeight = dp(20f)
        val bottom = legendTop - xLabelHeight - dp(4f)
        val plotWidth = right - left
        val plotHeight = bottom - top
        if (plotWidth <= 0f || plotHeight <= 0f) return

        plotLeft = left
        plotRight = right
        plotTop = top
        plotBottom = bottom

        val firstWeek = PercentileCurve.semanas.first().toDouble()
        val lastWeek = PercentileCurve.semanas.last().toDouble()
        val centerX = (left + right) / 2f
        val centerY = (top + bottom) / 2f

        fun baseXForWeek(week: Double): Float {
            return left + ((week - firstWeek) / (lastWeek - firstWeek)).toFloat() * plotWidth
        }

        fun baseYForWeight(value: Double): Float {
            return bottom - (value / maxY).toFloat() * plotHeight
        }

        fun xForWeek(week: Double): Float {
            return centerX + (baseXForWeek(week) - centerX) * zoom + panX
        }

        fun yForWeight(value: Double): Float {
            return centerY + (baseYForWeight(value) - centerY) * zoom + panY
        }

        val yStep = 500.0
        val firstTick = 0.0
        val lastTick = kotlin.math.floor(maxY / yStep) * yStep

        // Todo lo que se dibuja dentro de la gráfica se recorta al área del plot,
        // de modo que al hacer zoom o paneo no invada los ejes ni la leyenda.
        canvas.save()
        canvas.clipRect(left, top, right, bottom)

        // Cuadrícula horizontal.
        var tick = firstTick
        while (tick <= lastTick + 0.001) {
            val y = yForWeight(tick)
            if (y in top..bottom) canvas.drawLine(left, y, right, y, gridPaint)
            tick += yStep
        }

        // Cuadrícula vertical.
        var week = PercentileCurve.semanas.first()
        while (week <= PercentileCurve.semanas.last()) {
            val x = xForWeek(week.toDouble())
            if (x in left..right) canvas.drawLine(x, top, x, bottom, gridPaint)
            week++
        }

        // Curvas de los centiles.
        for (i in curves.indices) {
            val values = curves[i]
            val path = Path()
            for (j in values.indices) {
                val x = xForWeek(PercentileCurve.semanas[j].toDouble())
                val y = yForWeight(values[j])
                if (j == 0) path.moveTo(x, y) else path.lineTo(x, y)
            }
            curvePaint.color = lineColors[i % lineColors.size]
            canvas.drawPath(path, curvePaint)
        }

        // Punto de referencia del cálculo.
        percentile?.let { value ->
            val dotX = xForWeek(weeks + days / 7.0).coerceIn(left + dp(5f), right - dp(5f))
            val dotY = yForWeight(weight).coerceIn(top + dp(5f), bottom - dp(5f))

            canvas.drawCircle(dotX, dotY, dp(6.5f), dotStrokePaint)
            canvas.drawCircle(dotX, dotY, dp(4.5f), dotFillPaint)

            val label = "${PercentileCurve.formatPercentile(value)}%"
            val textWidth = pointLabelPaint.measureText(label)
            val labelX = dotX.coerceIn(
                textWidth / 2f + dp(2f),
                width - textWidth / 2f - dp(2f),
            )
            val aboveY = dotY - dp(11f)
            val labelBaseline = if (aboveY - pointLabelPaint.textSize >= top) {
                aboveY
            } else {
                dotY + dp(18f)
            }
            canvas.drawText(label, labelX, labelBaseline, pointLabelPaint)
        }

        canvas.restore()

        // Etiquetas del eje Y.
        tick = firstTick
        while (tick <= lastTick + 0.001) {
            val y = yForWeight(tick)
            if (y in top..bottom) {
                val label = if (tick == kotlin.math.floor(tick)) tick.toLong().toString() else tick.toString()
                val textOffset = (yTextPaint.descent() + yTextPaint.ascent()) / 2f
                canvas.drawText(label, left - dp(8f), y - textOffset, yTextPaint)
            }
            tick += yStep
        }

        // Etiquetas del eje X (cada 2 semanas; cada una al acercar).
        val weekLabelStep = if (zoom >= 2f) 1 else 2
        week = PercentileCurve.semanas.first()
        while (week <= PercentileCurve.semanas.last()) {
            val x = xForWeek(week.toDouble())
            if (x in left..right && (week - firstWeek.toInt()) % weekLabelStep == 0) {
                canvas.drawText(week.toString(), x, bottom + dp(15f), axisTextPaint)
            }
            week++
        }

        // Leyenda.
        val swatch = dp(8f)
        val swatchGap = dp(4f)
        val rowSpacing = dp(14f)
        legendRows.forEachIndexed { rowIndex, row ->
            val totalWidth = row.sumOf { item ->
                (swatch + swatchGap + legendTextPaint.measureText(item.label)).toDouble()
            }.toFloat() + rowSpacing * (row.size - 1)
            var x = (width - totalWidth) / 2f
            val centerY = legendTop + rowIndex * legendRowHeight + legendRowHeight / 2f
            for (item in row) {
                val textBaseline = centerY - (legendTextPaint.descent() + legendTextPaint.ascent()) / 2f
                val topLeft = centerY - swatch / 2f
                swatchPaint.color = item.color
                canvas.drawRect(x, topLeft, x + swatch, topLeft + swatch, swatchPaint)
                canvas.drawText(item.label, x + swatch + swatchGap, textBaseline, legendTextPaint)
                x += swatch + swatchGap + legendTextPaint.measureText(item.label) + rowSpacing
            }
        }
    }

    private data class LegendItem(val label: String, val color: Int)

    private fun layoutLegendRows(items: List<LegendItem>, availableWidth: Float): List<List<LegendItem>> {
        val swatch = dp(8f)
        val swatchGap = dp(4f)
        val itemSpacing = dp(14f)
        val maxWidth = availableWidth - dp(12f)
        val rows = mutableListOf<MutableList<LegendItem>>()
        var currentRow = mutableListOf<LegendItem>()
        var currentWidth = 0f
        for (item in items) {
            val itemWidth = swatch + swatchGap + legendTextPaint.measureText(item.label)
            val required = if (currentRow.isEmpty()) itemWidth else currentWidth + itemSpacing + itemWidth
            if (currentRow.isNotEmpty() && required > maxWidth) {
                rows.add(currentRow)
                currentRow = mutableListOf()
                currentWidth = itemWidth
            } else {
                currentWidth = required
            }
            currentRow.add(item)
        }
        if (currentRow.isNotEmpty()) rows.add(currentRow)
        return rows
    }

    private fun dp(value: Float): Float = value * density

    private fun sp(value: Float): Float =
        TypedValue.applyDimension(TypedValue.COMPLEX_UNIT_SP, value, resources.displayMetrics)

    private companion object {
        const val MIN_ZOOM = 1f
        const val MAX_ZOOM = 6f
    }
}
