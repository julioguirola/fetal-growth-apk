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
    private lateinit var chartView: GrowthChartView
    private lateinit var inputWeeks: EditText
    private lateinit var inputDays: EditText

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

        val spinnerSex = findViewById<Spinner>(R.id.spinnerSex)
        val inputWeight = findViewById<EditText>(R.id.inputWeight)
        val buttonCalculate = findViewById<Button>(R.id.buttonCalculate)
        textResult = findViewById(R.id.textResult)
        chartView = findViewById(R.id.chartView)
        inputWeeks = findViewById(R.id.inputWeeks)
        inputDays = findViewById(R.id.inputDays)

        val minWeeks = PercentileCurve.semanas.first()
        val maxWeeks = PercentileCurve.semanas.last()
        val minDays = 0
        val maxDays = 6

        spinnerSex.adapter = ArrayAdapter(
            this,
            android.R.layout.simple_spinner_item,
            listOf(getString(R.string.sex_male), getString(R.string.sex_female))
        ).apply {
            setDropDownViewResource(android.R.layout.simple_spinner_dropdown_item)
        }
        spinnerSex.setSelection(0)
        spinnerSex.onItemSelectedListener = object : AdapterView.OnItemSelectedListener {
            override fun onItemSelected(parent: AdapterView<*>?, view: View?, position: Int, id: Long) {
                sex = if (position == 0) "M" else "F"
                clearResult()
            }

            override fun onNothingSelected(parent: AdapterView<*>?) = Unit
        }

        inputWeeks.setText(weeks.toString())
        inputDays.setText(days.toString())

        inputWeeks.addTextChangedListener(object : TextWatcher {
            override fun beforeTextChanged(s: CharSequence?, start: Int, count: Int, after: Int) = Unit
            override fun onTextChanged(s: CharSequence?, start: Int, before: Int, count: Int) = Unit
            override fun afterTextChanged(s: Editable?) {
                val value = s?.toString()?.toIntOrNull()
                if (value != null && value in minWeeks..maxWeeks) {
                    weeks = value
                    inputWeeks.error = null
                }
                clearResult()
            }
        })

        inputDays.addTextChangedListener(object : TextWatcher {
            override fun beforeTextChanged(s: CharSequence?, start: Int, count: Int, after: Int) = Unit
            override fun onTextChanged(s: CharSequence?, start: Int, before: Int, count: Int) = Unit
            override fun afterTextChanged(s: Editable?) {
                val value = s?.toString()?.toIntOrNull()
                if (value != null && value in minDays..maxDays) {
                    days = value
                    inputDays.error = null
                }
                clearResult()
            }
        })

        inputWeight.addTextChangedListener(object : TextWatcher {
            override fun beforeTextChanged(s: CharSequence?, start: Int, count: Int, after: Int) = Unit
            override fun onTextChanged(s: CharSequence?, start: Int, before: Int, count: Int) = Unit
            override fun afterTextChanged(s: Editable?) {
                weight = s?.toString()?.toDoubleOrNull() ?: 0.0
                clearResult()
            }
        })

        buttonCalculate.setOnClickListener {
            if (!validateInputs()) {
                percentile = null
                updateUi()
                return@setOnClickListener
            }
            percentile = PercentileCurve.calcPercentile(sex, weight, weeks, days)
            updateUi()
        }

        updateUi()
    }

    private fun validateInputs(): Boolean {
        val minWeeks = PercentileCurve.semanas.first()
        val maxWeeks = PercentileCurve.semanas.last()
        var valid = true

        val parsedWeeks = inputWeeks.text.toString().toIntOrNull()
        if (parsedWeeks == null || parsedWeeks !in minWeeks..maxWeeks) {
            inputWeeks.error = getString(R.string.error_weeks)
            valid = false
        } else {
            inputWeeks.error = null
            weeks = parsedWeeks
        }

        val parsedDays = inputDays.text.toString().toIntOrNull()
        if (parsedDays == null || parsedDays !in 0..6) {
            inputDays.error = getString(R.string.error_days)
            valid = false
        } else {
            inputDays.error = null
            days = parsedDays
        }

        return valid
    }

    private fun clearResult() {
        if (percentile != null) {
            percentile = null
            updateUi()
        } else {
            chartView.setData(sex, weeks, days, weight, percentile)
        }
    }

    private fun updateUi() {
        val percentileText = percentile?.let {
            "${PercentileCurve.formatPercentile(it)}%"
        } ?: getString(R.string.not_available)
        textResult.text = getString(R.string.result_label, percentileText)
        chartView.setData(sex, weeks, days, weight, percentile)
    }
}
