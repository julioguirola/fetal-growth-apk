package com.example.helloapp

import kotlin.math.exp
import kotlin.math.pow

/**
 * Porte directo de `src/lib/percentile-curve.ts` del proyecto fetal-growth.
 * Mantiene exactamente los mismos coeficientes, centiles y forma de cálculo.
 */
object PercentileCurve {

    private val coefficients: Map<String, Map<String, DoubleArray>> = mapOf(
        "F" to mapOf(
            "0.01" to doubleArrayOf(
                -1.89823055117316e+0, 6.94217690139681e-1, -2.49755007746458e-2,
                5.33634489533981e-4, -4.7692763424938e-6
            ),
            "0.025" to doubleArrayOf(
                -9.15523725804273e-1, 5.29374415518249e-1, -1.47446585943781e-2,
                2.69201219853759e-4, -2.3537061714461e-6
            ),
            "0.05" to doubleArrayOf(
                -3.56552265566936e-2, 3.76064209229977e-1, -4.96950115937874e-3,
                1.00880399508847e-5, 8.87897379966417e-8
            ),
            "0.1" to doubleArrayOf(
                1.55170122624531e-1, 3.56594762998776e-1, -4.01282727802378e-3,
                -1.14891004630409e-5, 2.91905926442287e-7
            ),
            "0.25" to doubleArrayOf(
                -6.17926685323766e-3, 3.91489315579454e-1, -5.83983363713264e-3,
                2.74701265932854e-5, 1.25218741602196e-8
            ),
            "0.5" to doubleArrayOf(
                2.47277418113423e-1, 3.70440200280727e-1, -5.07278668575342e-3,
                1.79658724333519e-5, 3.17102018612384e-8
            ),
            "0.75" to doubleArrayOf(
                3.76784712355285e-1, 3.61976162764535e-1, -4.63535949504953e-3,
                8.51326693543256e-6, 1.04436638183705e-7
            ),
            "0.9" to doubleArrayOf(
                2.86538459425835e-1, 3.87048945293849e-1, -6.06592437416756e-3,
                4.19335923075893e-5, -1.64397771502855e-7
            ),
            "0.95" to doubleArrayOf(
                3.81320788764689e-1, 3.76613696575359e-1, -5.28117982372732e-3,
                1.81818929490566e-5, 7.60085577423407e-8
            ),
            "0.975" to doubleArrayOf(
                3.2551154984358e-1, 4.0214557617585e-1, -7.4145176202411e-3,
                8.8196644838898e-5, -7.1015932637436e-7
            ),
            "0.99" to doubleArrayOf(
                5.179331809046e-1, 3.8992943582849e-1, -7.0512841081792e-3,
                8.0249588088078e-5, -5.8757835323298e-7
            ),
        ),
        "M" to mapOf(
            "0.01" to doubleArrayOf(
                1.0676868754174e+0, 1.8916289014035e-1, 5.7574178248425e-3,
                -2.5890835282806e-4, 2.5773765651089e-6
            ),
            "0.025" to doubleArrayOf(
                -5.2610096513854e-1, 4.4906549056954e-1, -8.9009550762548e-3,
                9.868293523919e-5, -6.1862373692705e-7
            ),
            "0.05" to doubleArrayOf(
                -2.64562353403465e-1, 4.12210701662848e-1, -6.59353966698675e-3,
                3.87085414793403e-5, -5.92167006518022e-8
            ),
            "0.1" to doubleArrayOf(
                -6.31025226657407e-2, 3.90993877846881e-1, -5.60764189001381e-3,
                1.90944627895524e-5, 8.84241803692905e-8
            ),
            "0.25" to doubleArrayOf(
                -1.36872920737678e-1, 4.11385471212291e-1, -6.62710457053528e-3,
                4.01078967104191e-5, -6.09266544869339e-8
            ),
            "0.5" to doubleArrayOf(
                2.22999048464601e-1, 3.72888830200871e-1, -4.82835487505679e-3,
                5.38927935557086e-6, 1.72630247811947e-7
            ),
            "0.75" to doubleArrayOf(
                2.74568726691847e-1, 3.81231662554576e-1, -5.57248890309729e-3,
                2.934934995138e-5, -8.27628809790136e-8
            ),
            "0.9" to doubleArrayOf(
                2.40213697127957e-1, 3.91178494734445e-1, -5.79538706713982e-3,
                2.75733050639858e-5, -1.90970772277149e-8
            ),
            "0.95" to doubleArrayOf(
                2.38080920038937e-1, 3.94765675971259e-1, -5.81267491399174e-3,
                2.31531669574572e-5, 6.85345268671191e-8
            ),
            "0.975" to doubleArrayOf(
                7.9018076483077e-1, 3.2585025131141e-1, -2.5559098706069e-3,
                -4.2038969571238e-5, 5.4228420412733e-7
            ),
            "0.99" to doubleArrayOf(
                -6.3894706453018e-1, 5.9827236973175e-1, -2.0501971506261e-2,
                4.566509905005e-4, -4.407018817356e-6
            ),
        ),
    )

    // Centiles que se grafican y se usan para interpolar (de mayor a menor,
    // como en el proyecto web).
    val centiles: List<String> = listOf(
        "0.99", "0.95", "0.9", "0.75", "0.5", "0.25", "0.1", "0.05", "0.01"
    )

    // Los mismos centiles ordenados de menor a mayor para interpolar por
    // tramos entre curvas consecutivas.
    private val centilesInterpolacion: List<String> = centiles.asReversed()

    val semanas: List<Int> = (14..40).toList()

    private fun curve(b0: Double, b1: Double, b2: Double, b3: Double, b4: Double): (Double) -> Double {
        return { t ->
            exp(b0 + b1 * t.pow(1) + b2 * t.pow(2) + b3 * t.pow(3) + b4 * t.pow(4))
        }
    }

    fun curveBuilder(sex: String, centile: String): (Double) -> Double {
        val c = coefficients.getValue(sex).getValue(centile)
        return curve(c[0], c[1], c[2], c[3], c[4])
    }

    fun calcPercentile(sex: String, peso: Double, weeks: Int, days: Int): Double {
        val t = weeks + days / 7.0
        // Cada curva aporta su valor de percentil y su peso en esta edad
        // gestacional. Están ordenadas de menor a mayor percentil/peso.
        val puntos = centilesInterpolacion.map { centile ->
            centile.toDouble() * 100.0 to curveBuilder(sex, centile)(t)
        }

        val (percentilMinimo, pesoMinimo) = puntos.first()
        val (percentilMaximo, pesoMaximo) = puntos.last()

        // Fuera del rango de curvas el resultado se limita a los extremos.
        if (peso <= pesoMinimo) return percentilMinimo
        if (peso >= pesoMaximo) return percentilMaximo

        // Busca el tramo entre dos curvas adyacentes que contiene el peso.
        for (i in 0 until puntos.lastIndex) {
            val (valorInferior, curvaInferior) = puntos[i]
            val (valorSuperior, curvaSuperior) = puntos[i + 1]
            if (peso <= curvaSuperior) {
                val fraccion = ((peso - curvaInferior) / (curvaSuperior - curvaInferior))
                    .coerceIn(0.0, 1.0)
                return valorInferior + (valorSuperior - valorInferior) * fraccion
            }
        }

        return percentilMaximo
    }

    fun formatPercentile(percentile: Double): String {
        return Math.round(percentile).toString()
    }

    fun centileLabel(centile: String): String {
        return when (centile) {
            "0.99" -> "99%"
            "0.975" -> "97.5%"
            "0.95" -> "95%"
            "0.9" -> "90%"
            "0.75" -> "75%"
            "0.5" -> "50%"
            "0.25" -> "25%"
            "0.1" -> "10%"
            "0.05" -> "5%"
            "0.025" -> "2.5%"
            "0.01" -> "1%"
            else -> centile
        }
    }
}
