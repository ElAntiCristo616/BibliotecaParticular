package com.elanticristo616.bibliotecaparticular.data

object DownloadNames {
    /** Nombre de archivo seguro para una descarga: sin caracteres raros ni espacios. */
    fun safeFileName(bookKey: String, format: String): String {
        val clean = bookKey.lowercase()
            .replace(Regex("[^a-z0-9]+"), "_")
            .trim('_')
            .ifBlank { "libro" }
        val ext = when (format.lowercase()) {
            "epub" -> "epub"
            "pdf" -> "pdf"
            else -> "bin"
        }
        return "$clean.$ext"
    }

    fun extensionOf(url: String): String =
        if (url.lowercase().contains(".pdf")) "pdf" else "epub"
}
