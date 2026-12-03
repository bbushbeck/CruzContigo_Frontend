package com.bushbeck.cruzcontigo.ui.pantallas

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.ImageDecoder
import android.graphics.pdf.PdfRenderer
import android.net.Uri
import android.os.Build
import android.os.ParcelFileDescriptor
import android.provider.OpenableColumns
import android.webkit.MimeTypeMap
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.activity.result.contract.ActivityResultContracts.PickVisualMedia.ImageOnly
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.detectTransformGestures
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import com.bushbeck.cruzcontigo.model.DocumentoMedico
import com.bushbeck.cruzcontigo.model.TipoDocumento
import com.bushbeck.cruzcontigo.model.fechaHoraAbreviada
import com.bushbeck.cruzcontigo.service.*
import com.bushbeck.cruzcontigo.ui.componentes.*
import com.bushbeck.cruzcontigo.ui.tema.Tema
import com.bushbeck.cruzcontigo.ui.tema.Tipo
import java.io.ByteArrayOutputStream
import java.io.File
import java.io.IOException
import java.nio.ByteBuffer
import java.util.UUID
import kotlinx.coroutines.launch

@Composable
fun DocumentosMedicosView(familiarID: UUID, puedeEditar: Boolean, cerrar: () -> Unit) {
    val contexto = LocalContext.current
    val alcance = rememberCoroutineScope()
    var documentos by remember { mutableStateOf<List<DocumentoMedico>>(emptyList()) }
    var tipoNuevo by remember { mutableStateOf(TipoDocumento.receta) }
    var filtro by remember { mutableStateOf<TipoDocumento?>(null) }
    var guardando by remember { mutableStateOf(false) }
    var abierto by remember { mutableStateOf<DocumentoMedico?>(null) }
    var porEliminar by remember { mutableStateOf<DocumentoMedico?>(null) }
    var error by remember { mutableStateOf<String?>(null) }

    /** Hace un cambio (si hay) y vuelve a leer la lista. */
    fun actualizar(cambio: () -> Unit = {}) {
        alcance.launch {
            guardando = true
            intentar {
                documentos = enDisco {
                    cambio()
                    DocumentosMedicosRepository.listar(familiarID)
                }
            }.onFailure { error = it.mensaje }
            guardando = false
        }
    }

    fun agregar(uri: Uri?, foto: Boolean) {
        if (uri == null) return
        val tipo = tipoNuevo
        actualizar {
            val extension =
                MimeTypeMap.getSingleton().getExtensionFromMimeType(contexto.contentResolver.getType(uri)).orEmpty()
            val titulo = if (foto) tipo.titulo else nombreDe(contexto, uri) ?: tipo.titulo
            DocumentosMedicosRepository.guardar(leerArchivo(contexto, uri), titulo, extension, tipo, familiarID)
        }
    }

    val elegirFoto = rememberSelector(ActivityResultContracts.PickVisualMedia()) { agregar(it, foto = true) }
    val elegirPDF = rememberSelector(ActivityResultContracts.OpenDocument()) { agregar(it, foto = false) }
    LaunchedEffect(Unit) { actualizar() }

    HojaCompleta(cerrar, agrupada = true) {
        BarraHoja("Documentos médicos", "Cerrar", alCancelar = cerrar)
        Column(Modifier.verticalScroll(rememberScrollState()).padding(16.dp), Arrangement.spacedBy(24.dp)) {
            if (puedeEditar) {
                SeccionForm(
                    "Agregar documento",
                    "Tamaño máximo: 15 MB. Los archivos se guardan cifrados en este dispositivo.",
                ) {
                    SelectorForm(
                        "Clasificar como", TipoDocumento.entries.map { it to it.titulo }, tipoNuevo,
                        habilitado = !guardando,
                    ) { tipoNuevo = it }
                    FilaAccion("Elegir foto", Iconos.Foto, habilitado = !guardando) {
                        elegirFoto(PickVisualMediaRequest(ImageOnly))
                    }
                    FilaAccion(
                        if (guardando) "Guardando…" else "Elegir PDF", Iconos.Documento, ultima = true,
                        habilitado = !guardando,
                    ) { elegirPDF(arrayOf("application/pdf")) }
                }
            }
            SeccionForm {
                val tipos = listOf<Pair<TipoDocumento?, String>>(null to "Todos") +
                    TipoDocumento.entries.map { it to it.titulo + "s" }
                SelectorForm("Filtrar por tipo", tipos, filtro, ultima = true) { filtro = it }
            }
            SeccionForm("Documentos") {
                val visibles = documentos.filter { filtro == null || it.tipo == filtro }
                if (visibles.isEmpty()) {
                    FilaForm(ultima = true) { TextoSuave("No hay documentos en esta categoría.") }
                }
                visibles.forEachIndexed { indice, documento ->
                    if (indice > 0) Separador(60.dp)
                    Row(
                        Modifier
                            .fillMaxWidth()
                            .boton(etiqueta = "abrir el documento") { abierto = documento }
                            .heightIn(min = 56.dp)
                            .padding(start = 16.dp, top = 6.dp, bottom = 6.dp, end = 4.dp),
                        Arrangement.spacedBy(12.dp), Alignment.CenterVertically,
                    ) {
                        Icono(if (documento.esPDF) Iconos.Documento else Iconos.Foto, 26.dp)
                        Column(Modifier.weight(1f), Arrangement.spacedBy(4.dp)) {
                            Texto(documento.titulo)
                            TextoSuave("${documento.tipo.titulo} · ${documento.fecha.fechaHoraAbreviada}", Tipo.pie)
                        }
                        if (puedeEditar) {
                            BotonIcono(
                                Iconos.Eliminar, "Eliminar ${documento.titulo}", tamano = 22.dp, habilitado = !guardando,
                            ) { porEliminar = documento }
                        }
                    }
                }
            }
        }
        abierto?.let { DocumentoAbierto(it) { abierto = null } }
        porEliminar?.let { documento ->
            DialogoConfirmar(
                "¿Eliminar «${documento.titulo}»?", "Se borrará de este dispositivo y no se podrá recuperar.",
                "Eliminar", cerrar = { porEliminar = null },
            ) { actualizar { DocumentosMedicosRepository.eliminar(documento) } }
        }
        DialogoAviso("No se pudo completar", error) { error = null }
    }
}

/** Lee como máximo lo permitido, aunque el proveedor no diga cuánto mide el archivo. */
fun leerArchivo(contexto: Context, uri: Uri): ByteArray {
    val maximo = DocumentosMedicosRepository.tamanoMaximo
    val salida = ByteArrayOutputStream()
    val entrada = contexto.contentResolver.openInputStream(uri) ?: throw IOException("No se pudo abrir")
    entrada.use {
        val bloque = ByteArray(64 * 1024)
        while (salida.size() <= maximo) {
            val leidos = it.read(bloque)
            if (leidos < 0) break
            salida.write(bloque, 0, leidos)
        }
    }
    return salida.toByteArray()
}

private fun nombreDe(contexto: Context, uri: Uri): String? =
    contexto.contentResolver.query(uri, arrayOf(OpenableColumns.DISPLAY_NAME), null, null, null)?.use {
        if (it.moveToFirst()) it.getString(0)?.substringBeforeLast('.')?.ifBlank { null } else null
    }

/** Abre el documento dentro de la app para no entregar datos médicos a otras apps. */
@Composable
private fun DocumentoAbierto(documento: DocumentoMedico, cerrar: () -> Unit) {
    val contexto = LocalContext.current
    var paginas by remember { mutableStateOf<Result<List<Bitmap>>?>(null) }
    LaunchedEffect(documento) { paginas = intentar { enDisco { cargarPaginas(contexto, documento) } } }

    HojaCompleta(cerrar) {
        BarraHoja(documento.titulo, "Cerrar", alCancelar = cerrar)
        val cargadas = paginas
        when {
            cargadas == null -> Cargando("Abriendo documento…", Modifier.weight(1f))
            cargadas.getOrNull().isNullOrEmpty() ->
                Mensaje(Iconos.Error, "No se pudo abrir el documento", modifier = Modifier.weight(1f))
            documento.esPDF -> Column(
                Modifier.weight(1f).background(Tema.colores.rellenoSuave).verticalScroll(rememberScrollState()).padding(8.dp),
                Arrangement.spacedBy(8.dp),
            ) {
                cargadas.getOrThrow().forEachIndexed { indice, pagina ->
                    Image(
                        pagina.asImageBitmap(), "Página ${indice + 1}", Modifier.fillMaxWidth(),
                        contentScale = ContentScale.FillWidth,
                    )
                }
            }
            else -> FotoConZoom(cargadas.getOrThrow().first(), documento.titulo, Modifier.weight(1f))
        }
    }
}

@Composable
private fun FotoConZoom(foto: Bitmap, descripcion: String, modifier: Modifier) {
    var escala by remember { mutableFloatStateOf(1f) }
    var desplazo by remember { mutableStateOf(Offset.Zero) }
    Box(
        modifier
            .fillMaxWidth()
            .clipToBounds()
            .pointerInput(Unit) {
                detectTransformGestures { _, movimiento, zoom, _ ->
                    escala = (escala * zoom).coerceIn(1f, 5f)
                    val limiteX = size.width * (escala - 1) / 2
                    val limiteY = size.height * (escala - 1) / 2
                    desplazo = Offset(
                        (desplazo.x + movimiento.x).coerceIn(-limiteX, limiteX),
                        (desplazo.y + movimiento.y).coerceIn(-limiteY, limiteY),
                    )
                }
            },
    ) {
        Image(
            foto.asImageBitmap(), descripcion,
            Modifier.fillMaxSize().graphicsLayer {
                scaleX = escala
                scaleY = escala
                translationX = desplazo.x
                translationY = desplazo.y
            },
        )
    }
}

private const val ladoMaximo = 2048
private const val paginasMaximas = 20

private fun cargarPaginas(contexto: Context, documento: DocumentoMedico): List<Bitmap> {
    val datos = DocumentosMedicosRepository.leer(documento) ?: return emptyList()
    return if (documento.esPDF) paginasPDF(contexto, datos) else listOfNotNull(decodificarFoto(datos))
}

private fun decodificarFoto(datos: ByteArray): Bitmap? {
    if (Build.VERSION.SDK_INT >= 28) {
        // Respeta la orientación de la foto y admite HEIC.
        return ImageDecoder.decodeBitmap(ImageDecoder.createSource(ByteBuffer.wrap(datos))) { decodificador, info, _ ->
            decodificador.allocator = ImageDecoder.ALLOCATOR_SOFTWARE
            val mayor = maxOf(info.size.width, info.size.height)
            decodificador.setTargetSampleSize((mayor + ladoMaximo - 1) / ladoMaximo)
        }
    }
    val opciones = BitmapFactory.Options().apply { inJustDecodeBounds = true }
    BitmapFactory.decodeByteArray(datos, 0, datos.size, opciones)
    val muestra = (maxOf(opciones.outWidth, opciones.outHeight) + ladoMaximo - 1) / ladoMaximo
    return BitmapFactory.decodeByteArray(
        datos, 0, datos.size, BitmapFactory.Options().apply { inSampleSize = muestra.coerceAtLeast(1) },
    )
}

/** `PdfRenderer` necesita un archivo: se descifra en la caché privada y se borra al terminar. */
private fun paginasPDF(contexto: Context, datos: ByteArray): List<Bitmap> {
    val temporal = File.createTempFile("documento", ".pdf", contexto.cacheDir)
    try {
        temporal.writeBytes(datos)
        ParcelFileDescriptor.open(temporal, ParcelFileDescriptor.MODE_READ_ONLY).use { descriptor ->
            PdfRenderer(descriptor).use { pdf ->
                return (0 until minOf(pdf.pageCount, paginasMaximas)).map { indice ->
                    pdf.openPage(indice).use { pagina ->
                        val ancho = 1080
                        val alto = (ancho.toFloat() * pagina.height / pagina.width).toInt().coerceIn(1, 4096)
                        Bitmap.createBitmap(ancho, alto, Bitmap.Config.ARGB_8888).also {
                            it.eraseColor(android.graphics.Color.WHITE)
                            pagina.render(it, null, null, PdfRenderer.Page.RENDER_MODE_FOR_DISPLAY)
                        }
                    }
                }
            }
        }
    } finally {
        temporal.delete()
    }
}
