package com.techlink.tecsup.ui.perfil

import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.techlink.tecsup.ui.common.BotonBorde
import com.techlink.tecsup.ui.common.BotonNegro
import com.techlink.tecsup.ui.common.Carga
import com.techlink.tecsup.ui.common.CargandoCentro
import com.techlink.tecsup.ui.common.Encabezado
import com.techlink.tecsup.ui.common.ErrorConReintento
import com.techlink.tecsup.ui.common.FotoPerfil
import com.techlink.tecsup.ui.common.Opcion
import com.techlink.tecsup.ui.common.Tarjeta
import com.techlink.tecsup.ui.theme.Plomo200
import com.techlink.tecsup.ui.theme.Plomo600
import com.techlink.tecsup.ui.theme.Tinta
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

private const val MAX_FOTO_BYTES = 2 * 1024 * 1024

// HU-32: ver y editar el perfil (foto, descripción, ciclo e intereses). Los cambios se reflejan también en la web.
@Composable
fun PerfilScreen(viewModel: PerfilViewModel, onCerrarSesion: () -> Unit) {
    val estado by viewModel.estado.collectAsState()
    val contexto = LocalContext.current
    val alcance = rememberCoroutineScope()

    val elegirFoto = rememberLauncherForActivityResult(ActivityResultContracts.GetContent()) { uri ->
        if (uri == null) return@rememberLauncherForActivityResult
        alcance.launch {
            val leida = withContext(Dispatchers.IO) {
                runCatching {
                    val bytes = contexto.contentResolver.openInputStream(uri)?.use { it.readBytes() }
                    bytes to (contexto.contentResolver.getType(uri) ?: "image/jpeg")
                }.getOrNull()
            }
            when {
                leida?.first == null -> viewModel.mostrarError("No se pudo leer la imagen.")
                leida.first!!.size > MAX_FOTO_BYTES -> viewModel.mostrarError("La foto no puede pesar más de 2 MB.")
                else -> viewModel.subirFoto(leida.first!!, leida.second)
            }
        }
    }

    when (val carga = estado.carga) {
        Carga.Cargando -> CargandoCentro()
        is Carga.Error -> Column(Modifier.fillMaxSize().padding(20.dp)) {
            Box(Modifier.weight(1f)) { ErrorConReintento(carga.mensaje, viewModel::cargar) }
            BotonBorde("Cerrar sesión", onCerrarSesion, Modifier.fillMaxWidth())
        }
        is Carga.Listo -> {
            val perfil = carga.datos
            Column(
                Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(horizontal = 20.dp).padding(bottom = 24.dp),
                verticalArrangement = Arrangement.spacedBy(14.dp),
            ) {
                Encabezado("Mi perfil", if (perfil.rol == "MENTOR") "Mentor" else "Estudiante")

                Tarjeta {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        FotoPerfil(perfil.id, perfil.tieneFoto, perfil.fotoActualizada, perfil.nombres, perfil.apellidos, tam = 72.dp, esMentor = perfil.rol == "MENTOR")
                        Column(Modifier.padding(start = 16.dp)) {
                            Text("${perfil.nombres} ${perfil.apellidos}", fontWeight = FontWeight.Bold, fontSize = 16.sp)
                            Text(perfil.correoInstitucional, fontSize = 12.sp, color = Plomo600)
                        }
                    }
                    Row(Modifier.padding(top = 14.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        BotonBorde("Cambiar foto", { elegirFoto.launch("image/*") }, habilitado = !estado.ocupado)
                        if (perfil.tieneFoto) BotonBorde("Quitar", viewModel::quitarFoto, habilitado = !estado.ocupado)
                    }
                }

                // HU-27: el mentor ve su constancia emitida, la abre completa y la puede descargar.
                if (perfil.rol == "MENTOR") com.techlink.tecsup.ui.common.ConstanciaPerfil(propia = true)

                Tarjeta {
                    Text("Descripción", fontWeight = FontWeight.Bold, fontSize = 13.sp)
                    OutlinedTextField(
                        value = estado.descripcion,
                        onValueChange = viewModel::cambiarDescripcion,
                        placeholder = { Text("Cuéntales a los demás quién eres", color = Plomo600, fontSize = 13.sp) },
                        minLines = 3,
                        colors = camposTinta(),
                        modifier = Modifier.fillMaxWidth().padding(top = 8.dp),
                    )
                    Text("${estado.descripcion.length}/300", fontSize = 11.sp, color = Plomo600, modifier = Modifier.padding(top = 4.dp))

                    if (perfil.rol == "ESTUDIANTE") {
                        Text("Ciclo", fontWeight = FontWeight.Bold, fontSize = 13.sp, modifier = Modifier.padding(top = 16.dp, bottom = 8.dp))
                        FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                            (1..10).forEach { c -> Opcion(c.toString(), estado.ciclo == c, { viewModel.cambiarCiclo(c) }) }
                        }
                    }

                    Text("Intereses", fontWeight = FontWeight.Bold, fontSize = 13.sp, modifier = Modifier.padding(top = 16.dp, bottom = 8.dp))
                    FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        estado.intereses.forEach { i -> Opcion("$i  ✕", true, { viewModel.quitarInteres(i) }) }
                    }
                    Row(Modifier.padding(top = 10.dp), verticalAlignment = Alignment.CenterVertically) {
                        OutlinedTextField(
                            value = estado.nuevoInteres,
                            onValueChange = viewModel::cambiarNuevoInteres,
                            placeholder = { Text("Ej.: JavaScript, IA", color = Plomo600, fontSize = 13.sp) },
                            singleLine = true,
                            shape = CircleShape,
                            colors = camposTinta(),
                            modifier = Modifier.weight(1f),
                        )
                        Spacer(Modifier.padding(start = 8.dp))
                        BotonBorde("Agregar", viewModel::agregarInteres)
                    }
                }

                BotonNegro("Guardar cambios", viewModel::guardar, habilitado = !estado.ocupado)
                estado.aviso?.let { Text(it, color = Tinta, fontSize = 13.sp, fontWeight = FontWeight.Medium) }
                estado.error?.let { Text(it, color = Tinta, fontSize = 13.sp, fontWeight = FontWeight.Medium) }

                Spacer(Modifier.height(4.dp))
                BotonBorde("Cerrar sesión", onCerrarSesion, Modifier.fillMaxWidth())
            }
        }
    }
}

@Composable
private fun camposTinta() = OutlinedTextFieldDefaults.colors(
    focusedBorderColor = Tinta,
    unfocusedBorderColor = Plomo200,
    cursorColor = Tinta,
)
