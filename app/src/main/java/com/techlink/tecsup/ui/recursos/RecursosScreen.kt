package com.techlink.tecsup.ui.recursos

import com.techlink.tecsup.ui.common.AlLatir
import android.content.ClipData
import com.techlink.tecsup.ui.theme.Plomo200
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.OutlinedTextField
import androidx.compose.foundation.layout.Row
import androidx.activity.result.contract.ActivityResultContracts
import androidx.activity.compose.rememberLauncherForActivityResult
import android.content.ClipboardManager
import android.content.Context
import android.content.Intent
import android.net.ConnectivityManager
import android.net.NetworkCapabilities
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalUriHandler
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.content.FileProvider
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.techlink.tecsup.data.remote.RecursoDto
import com.techlink.tecsup.data.repository.MensajeError
import com.techlink.tecsup.data.repository.RecursosRepository
import com.techlink.tecsup.ui.common.BotonBorde
import com.techlink.tecsup.ui.common.Carga
import com.techlink.tecsup.ui.common.CargandoCentro
import com.techlink.tecsup.ui.common.Encabezado
import com.techlink.tecsup.ui.common.ErrorConReintento
import com.techlink.tecsup.ui.common.Etiqueta
import com.techlink.tecsup.ui.common.Tarjeta
import com.techlink.tecsup.ui.common.Vacio
import com.techlink.tecsup.ui.theme.Plomo100
import com.techlink.tecsup.ui.theme.Plomo600
import com.techlink.tecsup.ui.theme.Tinta
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import java.io.File

private const val UMBRAL_PESADO = 5L * 1024 * 1024 // 5 MB

data class RecursosUiState(
    val carga: Carga<List<RecursoDto>> = Carga.Cargando,
    val descargando: Int? = null,
    val listo: Pair<File, String>? = null,
    val error: String? = null,
    val subiendo: Boolean = false,
    val aviso: String? = null,
)

// HU-44: recursos que el mentor compartió en una sesión (archivos, enlaces y código).
class RecursosViewModel(private val repo: RecursosRepository, private val idSesion: Int) : ViewModel() {
    private val _estado = MutableStateFlow(RecursosUiState())
    val estado: StateFlow<RecursosUiState> = _estado.asStateFlow()

    init { cargar() }

    fun refrescar() {
        viewModelScope.launch {
            runCatching { repo.lista(idSesion) }.onSuccess { l -> _estado.update { it.copy(carga = Carga.Listo(l)) } }
        }
    }

    fun cargar() {
        _estado.update { it.copy(carga = Carga.Cargando) }
        viewModelScope.launch {
            try {
                _estado.update { it.copy(carga = Carga.Listo(repo.lista(idSesion))) }
            } catch (e: MensajeError) {
                _estado.update { it.copy(carga = Carga.Error(e.message ?: "No se pudieron cargar los recursos.")) }
            }
        }
    }

    fun descargar(r: RecursoDto) {
        _estado.update { it.copy(descargando = r.id, error = null) }
        viewModelScope.launch {
            try {
                val archivo = repo.descargar(r.id, r.nombreArchivo ?: "recurso")
                _estado.update { it.copy(descargando = null, listo = archivo to (r.tipoContenido ?: "*/*")) }
            } catch (e: MensajeError) {
                _estado.update { it.copy(descargando = null, error = e.message) }
            }
        }
    }

    fun archivoAbierto() = _estado.update { it.copy(listo = null) }

    // El mentor comparte o elimina recursos. Al terminar, la lista se actualiza sola.
    fun compartirEnlace(titulo: String, descripcion: String, url: String) = accion("Enlace compartido.") { repo.compartirEnlace(idSesion, titulo, descripcion, url) }
    fun compartirCodigo(titulo: String, lenguaje: String, codigo: String) = accion("Código compartido.") { repo.compartirCodigo(idSesion, titulo, lenguaje, codigo) }
    fun compartirArchivo(bytes: ByteArray, nombre: String, tipo: String, titulo: String) = accion("Archivo compartido.") { repo.compartirArchivo(idSesion, bytes, nombre, tipo, titulo) }
    fun eliminar(r: RecursoDto) = accion("Recurso eliminado.") { repo.eliminar(r.id) }

    private fun accion(exito: String, bloque: suspend () -> Unit) {
        _estado.update { it.copy(subiendo = true, error = null, aviso = null) }
        viewModelScope.launch {
            try {
                bloque()
                _estado.update { it.copy(subiendo = false, aviso = exito) }
                cargar()
            } catch (e: MensajeError) {
                _estado.update { it.copy(subiendo = false, error = e.message) }
            }
        }
    }
    fun mostrarError(m: String) = _estado.update { it.copy(error = m) }
}

private fun tamano(bytes: Int?): String = when {
    bytes == null -> ""
    bytes >= 1024 * 1024 -> "%.1f MB".format(bytes / 1024f / 1024f)
    else -> "${maxOf(1, bytes / 1024)} KB"
}

// Con datos móviles (red con costo) un archivo grande pide confirmación antes de bajarse.
private fun usaDatosMoviles(contexto: Context): Boolean {
    val cm = contexto.getSystemService(Context.CONNECTIVITY_SERVICE) as ConnectivityManager
    val capacidades = cm.getNetworkCapabilities(cm.activeNetwork) ?: return false
    return !capacidades.hasCapability(NetworkCapabilities.NET_CAPABILITY_NOT_METERED)
}

@Composable
fun RecursosScreen(viewModel: RecursosViewModel, esMentor: Boolean, onVolver: () -> Unit) {
    AlLatir(viewModel::refrescar)
    val estado by viewModel.estado.collectAsState()
    val contexto = LocalContext.current
    val abrirUrl = LocalUriHandler.current
    var porConfirmar by remember { mutableStateOf<RecursoDto?>(null) }
    var porEliminar by remember { mutableStateOf<RecursoDto?>(null) }
    var dialogo by remember { mutableStateOf("") } // "enlace" o "codigo"

    // El mentor elige un archivo del celular para compartirlo (hasta 10 MB, como en la web).
    val elegirArchivo = rememberLauncherForActivityResult(ActivityResultContracts.GetContent()) { uri ->
        if (uri == null) return@rememberLauncherForActivityResult
        val resolver = contexto.contentResolver
        val bytes = runCatching { resolver.openInputStream(uri)?.use { it.readBytes() } }.getOrNull()
        val nombre = resolver.query(uri, null, null, null, null)?.use { c ->
            val i = c.getColumnIndex(android.provider.OpenableColumns.DISPLAY_NAME)
            if (c.moveToFirst() && i >= 0) c.getString(i) else null
        } ?: "archivo"
        when {
            bytes == null -> viewModel.mostrarError("No se pudo leer el archivo.")
            bytes.size > 10 * 1024 * 1024 -> viewModel.mostrarError("El archivo no puede pesar más de 10 MB.")
            else -> viewModel.compartirArchivo(bytes, nombre, resolver.getType(uri) ?: "application/octet-stream", nombre)
        }
    }

    // Cuando el archivo termina de bajar, se abre con la app del celular que corresponda.
    LaunchedEffect(estado.listo) {
        val (archivo, tipo) = estado.listo ?: return@LaunchedEffect
        val uri = FileProvider.getUriForFile(contexto, "${contexto.packageName}.archivos", archivo)
        try {
            contexto.startActivity(
                Intent(Intent.ACTION_VIEW).setDataAndType(uri, tipo).addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION or Intent.FLAG_ACTIVITY_NEW_TASK),
            )
        } catch (e: Exception) {
            viewModel.mostrarError("No hay una app en tu celular para abrir este archivo. Quedó guardado en la memoria de TechLink.")
        }
        viewModel.archivoAbierto()
    }

    Column(Modifier.fillMaxSize()) {
        Column(Modifier.padding(horizontal = 20.dp)) { Encabezado("Recursos", "Lo que compartió tu mentor", onVolver = onVolver) }
        if (esMentor) {
            Column(Modifier.padding(horizontal = 20.dp, vertical = 8.dp)) {
                Text("Comparte con tus estudiantes", fontSize = 12.sp, color = Plomo600, modifier = Modifier.padding(bottom = 6.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    BotonBorde("Archivo", { elegirArchivo.launch("*/*") }, habilitado = !estado.subiendo)
                    BotonBorde("Enlace", { dialogo = "enlace" }, habilitado = !estado.subiendo)
                    BotonBorde("Código", { dialogo = "codigo" }, habilitado = !estado.subiendo)
                }
                if (estado.subiendo) Text("Subiendo...", fontSize = 12.sp, color = Plomo600, modifier = Modifier.padding(top = 6.dp))
            }
        }
        estado.aviso?.let { Text(it, fontSize = 13.sp, fontWeight = FontWeight.Medium, modifier = Modifier.padding(horizontal = 20.dp, vertical = 4.dp)) }
        estado.error?.let { Text(it, fontSize = 13.sp, fontWeight = FontWeight.Medium, modifier = Modifier.padding(horizontal = 20.dp, vertical = 6.dp)) }
        when (val c = estado.carga) {
            Carga.Cargando -> CargandoCentro()
            is Carga.Error -> ErrorConReintento(c.mensaje, viewModel::cargar)
            is Carga.Listo -> {
                if (c.datos.isEmpty()) Vacio(if (esMentor) "Todavía no compartiste recursos en esta sesión." else "Esta sesión todavía no tiene recursos.")
                else LazyColumn(contentPadding = androidx.compose.foundation.layout.PaddingValues(20.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    items(c.datos, key = { it.id }) { r ->
                        Tarjeta {
                            Text(r.titulo ?: r.nombreArchivo ?: "Recurso", fontWeight = FontWeight.Bold, fontSize = 15.sp)
                            if (!r.descripcion.isNullOrBlank()) Text(r.descripcion, fontSize = 12.sp, color = Plomo600, modifier = Modifier.padding(top = 2.dp))
                            if (r.puedeEliminar) {
                                BotonBorde("Eliminar", { porEliminar = r }, Modifier.padding(top = 8.dp), peligro = true)
                            }
                            when (r.tipo) {
                                "ARCHIVO" -> {
                                    Etiqueta("Archivo · ${tamano(r.tamanoBytes)}", Modifier.padding(top = 8.dp))
                                    BotonBorde(
                                        if (estado.descargando == r.id) "Descargando..." else "Abrir o descargar",
                                        {
                                            if ((r.tamanoBytes ?: 0) > UMBRAL_PESADO && usaDatosMoviles(contexto)) porConfirmar = r else viewModel.descargar(r)
                                        },
                                        Modifier.padding(top = 8.dp),
                                        habilitado = estado.descargando == null,
                                    )
                                }
                                "ENLACE" -> {
                                    Etiqueta("Enlace", Modifier.padding(top = 8.dp))
                                    BotonBorde("Abrir enlace", { r.url?.let { u -> runCatching { abrirUrl.openUri(u) } } }, Modifier.padding(top = 8.dp))
                                }
                                else -> {
                                    Etiqueta("Código" + (r.lenguaje?.let { " · $it" } ?: ""), Modifier.padding(top = 8.dp))
                                    Text(
                                        r.codigo.orEmpty(), fontFamily = FontFamily.Monospace, fontSize = 12.sp,
                                        modifier = Modifier.fillMaxWidth().padding(top = 8.dp).clip(RoundedCornerShape(10.dp)).background(Plomo100).padding(10.dp),
                                    )
                                    BotonBorde("Copiar código", { copiar(contexto, r.codigo.orEmpty()) }, Modifier.padding(top = 8.dp))
                                }
                            }
                        }
                    }
                }
            }
        }
    }

    porEliminar?.let { r ->
        AlertDialog(
            onDismissRequest = { porEliminar = null },
            title = { Text("¿Eliminar este recurso?") },
            text = { Text("Tus estudiantes dejarán de verlo.") },
            confirmButton = { TextButton(onClick = { porEliminar = null; viewModel.eliminar(r) }) { Text("Eliminar", color = Tinta, fontWeight = FontWeight.Bold) } },
            dismissButton = { TextButton(onClick = { porEliminar = null }) { Text("Volver", color = Plomo600) } },
        )
    }
    if (dialogo == "enlace") {
        DialogoEnlace(onCerrar = { dialogo = "" }, onCompartir = { t, d, u -> dialogo = ""; viewModel.compartirEnlace(t, d, u) })
    }
    if (dialogo == "codigo") {
        DialogoCodigo(onCerrar = { dialogo = "" }, onCompartir = { t, l, c -> dialogo = ""; viewModel.compartirCodigo(t, l, c) })
    }

    porConfirmar?.let { r ->
        AlertDialog(
            onDismissRequest = { porConfirmar = null },
            title = { Text("Archivo pesado") },
            text = { Text("Este archivo pesa ${tamano(r.tamanoBytes)} y estás usando datos móviles. ¿Quieres descargarlo ahora?") },
            confirmButton = { TextButton(onClick = { porConfirmar = null; viewModel.descargar(r) }) { Text("Descargar", color = Tinta, fontWeight = FontWeight.Bold) } },
            dismissButton = { TextButton(onClick = { porConfirmar = null }) { Text("Esperar al Wi-Fi", color = Plomo600) } },
        )
    }
}

private fun copiar(contexto: Context, texto: String) {
    val cm = contexto.getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager
    cm.setPrimaryClip(ClipData.newPlainText("codigo", texto))
}

@Composable
private fun DialogoEnlace(onCerrar: () -> Unit, onCompartir: (String, String, String) -> Unit) {
    var titulo by remember { mutableStateOf("") }
    var descripcion by remember { mutableStateOf("") }
    var url by remember { mutableStateOf("") }
    val completo = titulo.isNotBlank() && url.startsWith("http")
    AlertDialog(
        onDismissRequest = onCerrar,
        title = { Text("Compartir un enlace", fontSize = 18.sp) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                OutlinedTextField(titulo, { titulo = it.take(120) }, placeholder = { Text("Título", fontSize = 13.sp) }, singleLine = true, colors = camposTinta())
                OutlinedTextField(url, { url = it.take(500) }, placeholder = { Text("https://...", fontSize = 13.sp) }, singleLine = true, colors = camposTinta())
                OutlinedTextField(descripcion, { descripcion = it.take(300) }, placeholder = { Text("Descripción (opcional)", fontSize = 13.sp) }, minLines = 2, colors = camposTinta())
            }
        },
        confirmButton = { TextButton(onClick = { onCompartir(titulo, descripcion, url) }, enabled = completo) { Text("Compartir", color = if (completo) Tinta else Plomo600, fontWeight = FontWeight.Bold) } },
        dismissButton = { TextButton(onClick = onCerrar) { Text("Cancelar", color = Plomo600) } },
    )
}

@Composable
private fun DialogoCodigo(onCerrar: () -> Unit, onCompartir: (String, String, String) -> Unit) {
    var titulo by remember { mutableStateOf("") }
    var lenguaje by remember { mutableStateOf("") }
    var codigo by remember { mutableStateOf("") }
    val completo = titulo.isNotBlank() && codigo.isNotBlank()
    AlertDialog(
        onDismissRequest = onCerrar,
        title = { Text("Compartir código", fontSize = 18.sp) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                OutlinedTextField(titulo, { titulo = it.take(120) }, placeholder = { Text("Título", fontSize = 13.sp) }, singleLine = true, colors = camposTinta())
                OutlinedTextField(lenguaje, { lenguaje = it.take(20) }, placeholder = { Text("Lenguaje (java, js...)", fontSize = 13.sp) }, singleLine = true, colors = camposTinta())
                OutlinedTextField(codigo, { codigo = it.take(5000) }, placeholder = { Text("Pega tu código", fontSize = 13.sp) }, minLines = 4, colors = camposTinta(), textStyle = androidx.compose.ui.text.TextStyle(fontFamily = FontFamily.Monospace, fontSize = 12.sp))
            }
        },
        confirmButton = { TextButton(onClick = { onCompartir(titulo, lenguaje, codigo) }, enabled = completo) { Text("Compartir", color = if (completo) Tinta else Plomo600, fontWeight = FontWeight.Bold) } },
        dismissButton = { TextButton(onClick = onCerrar) { Text("Cancelar", color = Plomo600) } },
    )
}

@Composable
private fun camposTinta() = OutlinedTextFieldDefaults.colors(focusedBorderColor = Tinta, unfocusedBorderColor = Plomo200, cursorColor = Tinta)
