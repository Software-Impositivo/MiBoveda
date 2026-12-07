# Mi Bóveda

App Android para digitalizar recibos y facturas electrónicas colombianas. Tomas una foto del recibo (o eliges una de la galería), la app lee los datos con OCR y con el código QR de la DIAN, los revisas y quedan guardados en el teléfono. Si conectas Google Drive, las fotos se respaldan en tu Drive.

## Funciones

- **Inicio de sesión con Google** (Credential Manager). La sesión se guarda en el teléfono con DataStore.
- **Escaneo** con CameraX (linterna, enfoque al tocar) o desde la galería.
- **Lectura de la factura**: primero el QR de la DIAN (datos exactos) y luego el texto con ML Kit. Extrae vendedor, NIT, número, fecha, comprador, forma y medio de pago, impuestos (IVA, INC, bolsas), ítems y CUFE, y marca los campos dudosos.
- **Revisión y edición** de los datos antes de guardar, con aviso orientativo sobre la deducción del 1 %.
- **Detección de duplicados** por CUFE o por NIT + número + total.
- **Recibos**: búsqueda, filtro por categoría, edición y eliminación.
- **Reportes** por mes y por categoría.
- **Perfil**: conectar o desconectar Google Drive, exportar e importar respaldos, restaurar desde Drive, editar categorías y cerrar sesión.
- **Respaldo en Google Drive** (permiso `drive.file`), en segundo plano con WorkManager:
  - Las fotos se suben a `Mi Bóveda/AAAA/MM`.
  - Cada año tiene una hoja de cálculo de Google, `Mi Bóveda/Mi Bóveda AAAA`, con una pestaña **Resumen** (totales por mes con fórmulas) y una pestaña por mes (`01 - Enero` … `12 - Diciembre`), con una fila por factura. Al editar una factura se actualiza su fila, y al borrarla se quita.
  - La última columna, **Respaldo (no editar)**, guarda la factura completa. Con ella la app restaura las facturas en un teléfono nuevo (automático al iniciar sesión, o con **Restaurar desde Google Drive** en Perfil). Las fotos se descargan de Drive.
  - Si algo falla se reintenta solo.
- **Exportar datos**: un ZIP en Descargas con `excel/Mi Bóveda AAAA.xlsx` (un Excel por año, igual a la hoja de Google), `imagenes/` y `facturas.json`.
- **Importar ZIP**: recupera las facturas de un ZIP exportado, incluso de otro teléfono o cuenta. No duplica las que ya están.

## Tecnologías

Kotlin, Jetpack Compose (Material 3), Navigation Compose con rutas tipadas, Room, DataStore, WorkManager, CameraX, ML Kit (texto y códigos de barras), Coil, OkHttp y Google Identity Services.

## Estructura

```
app/src/main/java/com/example/miboveda/
├── features/
│   ├── login/      # Inicio de sesión con Google y permiso de Drive (domain / data / presentation)
│   ├── scan/       # Cámara
│   ├── ocr/        # Lectura de la factura (parser en Kotlin puro) y pantalla de revisión
│   ├── receipts/   # Base de datos Room, repositorio, lista de recibos y categorías
│   ├── home/       # Pantalla de inicio
│   ├── reports/    # Reportes
│   ├── profile/    # Perfil y editor de categorías
│   ├── drive/      # Google Drive (API REST v3): carpetas, fotos, hojas
│   ├── sheets/     # Hoja de cálculo anual en Google Sheets (API REST v4)
│   ├── backup/     # Formato de respaldo, restauración desde Drive e importación de ZIP
│   ├── sync/       # Workers de sincronización y restauración
│   └── export/     # Exportación a ZIP y escritor de Excel (.xlsx)
├── ui/theme/       # Colores, tipografía y tema
└── utils/          # Rutas de navegación y utilidades de formato
```

## Cómo ejecutarlo

1. Abre el proyecto en Android Studio (minSdk 24).
2. Crea un cliente OAuth de tipo **Aplicación web** en Google Cloud Console y uno de tipo **Android** con el nombre de paquete `com.example.miboveda` y la huella SHA-1 de tu clave de depuración.
3. Agrega el ID del cliente web a `local.properties` (este archivo no se sube al repositorio):

   ```properties
   GOOGLE_WEB_CLIENT_ID=xxxxxxxx.apps.googleusercontent.com
   ```

4. Si vas a usar Drive, habilita la **Google Drive API** y la **Google Sheets API** en el mismo proyecto de Google Cloud. Sin la Sheets API las fotos se suben igual, pero la hoja del año no se crea.
5. Ejecuta la app en un dispositivo o emulador con Google Play Services.

## Pruebas

El parser de facturas y el formato de respaldo (hoja, Excel y JSON) tienen pruebas unitarias:

```bash
./gradlew testDebugUnitTest
```

## Documentación

- [Modelo Canvas y mockups](docs/Modelo_canvas_y_Mockups.md)
