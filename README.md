# Biblioteca Particular

App Android de libros gratis y legales, sin anuncios, sin cuentas y sin registros.

Fuentes (solo dominio público / textos completos gratuitos):
- **Project Gutenberg** vía Gutendex (https://gutendex.com) — ePub y PDF.
- **Open Library** (https://openlibrary.org) — búsqueda; descarga solo con texto
  completo gratuito en archive.org; si no, abre la ficha en el navegador.
- **Standard Ebooks** (https://standardebooks.org) — se abre su web en la app.

Funciones v1.0.0: Inicio con Libro del día y Populares, Buscar (Gutenberg +
Open Library), ficha con Descargar ePub/PDF, lector ePub propio (WebView),
lector PDF (PdfRenderer), Mis libros con progreso, modo claro/oscuro,
tamaño de letra del lector.

Build solo en GitHub Actions (`release.yml`, tag `v*`): tests unitarios +
APK release firmado con el keystore `biblioteca`.
