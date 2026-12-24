package com.saerling.moody.i18n

import java.util.Locale

/** un texto suelto en el idioma de la app, para los avisos que se arman lejos de una pantalla */
internal fun dicho(es: String, en: String): String = if (Locale.getDefault().language == "es") es else en
