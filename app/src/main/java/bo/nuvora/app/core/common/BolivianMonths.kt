package bo.nuvora.app.core.common

object BolivianMonths {
    val months: List<Pair<Int, String>> = listOf(
        1 to "Enero",
        2 to "Febrero",
        3 to "Marzo",
        4 to "Abril",
        5 to "Mayo",
        6 to "Junio",
        7 to "Julio",
        8 to "Agosto",
        9 to "Septiembre",
        10 to "Octubre",
        11 to "Noviembre",
        12 to "Diciembre"
    )

    fun nameOf(month: Int): String =
        months.firstOrNull { it.first == month }?.second ?: "Mes $month"

    fun shortNameOf(month: Int): String =
        nameOf(month).take(3)
}
