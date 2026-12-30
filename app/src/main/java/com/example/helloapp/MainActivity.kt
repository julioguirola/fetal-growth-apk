package com.example.helloapp

import android.os.Bundle
import android.text.Editable
import android.text.TextWatcher
import android.view.View
import android.widget.AdapterView
import android.widget.ArrayAdapter
import android.widget.Button
import android.widget.EditText
import android.widget.Spinner
import android.widget.TextView
import androidx.appcompat.app.AppCompatActivity
import androidx.appcompat.widget.SwitchCompat
import androidx.core.view.ViewCompat
import androidx.core.view.WindowCompat
import androidx.core.view.WindowInsetsCompat

class MainActivity : AppCompatActivity() {

    private var sex: String = "M"
    private var weeks: Int = 14
    private var days: Int = 0
    private var weight: Double = 0.0
    private var percentile: Double? = null

    private lateinit var textResult: TextView
    private lateinit var textSex: TextView
    private lateinit var chartView: GrowthChartView

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContentView(R.layout.activity_main)

        WindowCompat.getInsetsController(window, window.decorView).apply {
            isAppearanceLightStatusBars = true
            isAppearanceLightNavigationBars = true
        }

        // Evita que el contenido quede debajo de las barras del sistema.
        val root = findViewById<View>(R.id.root)
        ViewCompat.setOnApplyWindowInsetsListener(root) { view, insets ->
            val bars = insets.getInsets(WindowInsetsCompat.Type.systemBars())
            view.setPadding(bars.left, bars.top, bars.right, bars.bottom)
            insets
        }

        val spinnerWeeks = findViewById<Spinner>(R.id.spinnerWeeks)
        val spinnerDays = findViewById<Spinner>(R.id.spinnerDays)
        val switchSex = findViewById<SwitchCompat>(R.id.switchSex)
        val inputWeight = findViewById<EditText>(R.id.inputWeight)
        val buttonCalculate = findViewById<Button>(R.id.buttonCalculate)
        textResult = findViewById(R.id.textResult)
        textSex = findViewById(R.id.textSex)
        chartView = findViewById(R.id.chartView)

        spinnerWeeks.adapter = ArrayAdapter(
            this,
            android.R.layout.simple_spinner_item,
            PercentileCurve.semanas.map { getString(R.string.weeks_format, it) }
        ).apply {
            setDropDownViewResource(android.R.layout.simple_spinner_dropdown_item)
        }
        spinnerWeeks.setSelection(PercentileCurve.semanas.indexOf(14))

        spinnerDays.adapter = ArrayAdapter(
            this,
            android.R.layout.simple_spinner_item,
            (0..7).map { getString(R.string.days_format, it) }
        ).apply {
            setDropDownViewResource(android.R.layout.simple_spinner_dropdown_item)
        }
        spinnerDays.setSelection(0)

        spinnerWeeks.onItemSelectedListener = object : AdapterView.OnItemSelectedListener {
            override fun onItemSelected(parent: AdapterView<*>?, view: View?, position: Int, id: Long) {
                weeks = PercentileCurve.semanas[position]
                clearResult()
            }

            override fun onNothingSelected(parent: AdapterView<*>?) = Unit
        }

        spinnerDays.onItemSelectedListener = object : AdapterView.OnItemSelectedListener {
            override fun onItemSelected(parent: AdapterView<*>?, view: View?, position: Int, id: Long) {
                days = position
                clearResult()
            }

            override fun onNothingSelected(parent: AdapterView<*>?) = Unit
        }

        switchSex.setOnCheckedChangeListener { _, isChecked ->
            sex = if (isChecked) "F" else "M"
            textSex.setText(if (isChecked) R.string.sex_female else R.string.sex_male)
            clearResult()
        }

        inputWeight.addTextChangedListener(object : TextWatcher {
            override fun beforeTextChanged(s: CharSequence?, start: Int, count: Int, after: Int) = Unit
            override fun onTextChanged(s: CharSequence?, start: Int, before: Int, count: Int) = Unit
            override fun afterTextChanged(s: Editable?) {
                weight = s?.toString()?.toDoubleOrNull() ?: 0.0
                clearResult()
            }
        })

        buttonCalculate.setOnClickListener {
            percentile = PercentileCurve.calcPercentile(sex, weight, weeks, days)
            updateUi()
        }

        updateUi()
    }

    private fun clearResult() {
        if (percentile != null) {
            percentile = null
            updateUi()
        } else {
            chartView.setData(sex, weeks, weight, percentile)
        }
    }

    private fun updateUi() {
        val percentileText = percentile?.let {
            "${PercentileCurve.formatPercentile(it)}%"
        } ?: getString(R.string.not_available)
        textResult.text = getString(R.string.result_label, percentileText)
        chartView.setData(sex, weeks, weight, percentile)
    }
}
