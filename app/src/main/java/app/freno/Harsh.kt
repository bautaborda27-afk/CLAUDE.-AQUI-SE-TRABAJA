package app.freno

/** Frases duras. La idea es que pegue, no que quede lindo. */
object Harsh {
    val gate = listOf(
        "nadie se hizo grande scrolleando.",
        "instagram no te va a pagar las cuentas.",
        "eso que tenés que hacer no se va a hacer solo.",
        "el algoritmo gana. vos perdés.",
        "otra vez acá. en serio.",
        "dentro de una hora no te vas a acordar de nada de lo que viste.",
        "mientras vos mirás, otros están haciendo.",
    )
    val time = listOf(
        "cada minuto acá es un minuto que le regalás a otro.",
        "los que admirás no están scrolleando ahora.",
        "cerralo. ya.",
        "¿esto es lo que querías hacer hoy?",
        "nadie va a hacer tus cosas por vos.",
    )
    fun pick(l: List<String>) = l.random()
}
