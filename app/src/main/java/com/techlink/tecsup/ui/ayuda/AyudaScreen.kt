package com.techlink.tecsup.ui.ayuda

import android.content.Intent
import android.net.Uri
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.techlink.tecsup.data.remote.AyudaDto
import com.techlink.tecsup.data.remote.PreguntaDto
import com.techlink.tecsup.data.repository.AyudaRepository
import com.techlink.tecsup.data.repository.MensajeError
import com.techlink.tecsup.ui.common.BotonNegro
import com.techlink.tecsup.ui.common.Carga
import com.techlink.tecsup.ui.common.CargandoCentro
import com.techlink.tecsup.ui.common.Encabezado
import com.techlink.tecsup.ui.common.ErrorConReintento
import com.techlink.tecsup.ui.common.Tarjeta
import com.techlink.tecsup.ui.common.Vacio
import com.techlink.tecsup.ui.theme.Plomo200
import com.techlink.tecsup.ui.theme.Plomo600
import com.techlink.tecsup.ui.theme.Tinta
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

data class AyudaUiState(val texto: String = "", val carga: Carga<AyudaDto> = Carga.Cargando)

// Centro de ayuda: preguntas frecuentes por tema, con búsqueda, y el contacto de soporte si no se encuentra respuesta.
class AyudaViewModel(private val repo: AyudaRepository) : ViewModel() {
    private val _estado = MutableStateFlow(AyudaUiState())
    val estado: StateFlow<AyudaUiState> = _estado.asStateFlow()

    init { buscar() }

    fun cambiarTexto(t: String) = _estado.update { it.copy(texto = t) }

    fun buscar() {
        _estado.update { it.copy(carga = if (it.carga is Carga.Listo) it.carga else Carga.Cargando) }
        viewModelScope.launch {
            try {
                _estado.update { it.copy(carga = Carga.Listo(repo.buscar(it.texto))) }
            } catch (e: MensajeError) {
                _estado.update { it.copy(carga = Carga.Error(e.message ?: "No se pudo cargar la ayuda.")) }
            }
        }
    }
}

@Composable
fun AyudaScreen(viewModel: AyudaViewModel) {
    val estado by viewModel.estado.collectAsState()
    val contexto = LocalContext.current

    Column(Modifier.fillMaxSize()) {
        Column(Modifier.padding(horizontal = 16.dp)) {
            Encabezado("Ayuda", "Respuestas a las preguntas frecuentes")
            OutlinedTextField(
                value = estado.texto, onValueChange = viewModel::cambiarTexto,
                placeholder = { Text("Busca tu duda", fontSize = 13.sp, color = Plomo600) },
                singleLine = true, shape = CircleShape,
                keyboardOptions = KeyboardOptions(imeAction = ImeAction.Search), keyboardActions = KeyboardActions(onSearch = { viewModel.buscar() }),
                colors = OutlinedTextFieldDefaults.colors(focusedBorderColor = Tinta, unfocusedBorderColor = Plomo200, cursorColor = Tinta),
                modifier = Modifier.fillMaxWidth().padding(top = 8.dp),
            )
        }
        when (val c = estado.carga) {
            Carga.Cargando -> CargandoCentro()
            is Carga.Error -> ErrorConReintento(c.mensaje, viewModel::buscar)
            is Carga.Listo -> LazyColumn(contentPadding = androidx.compose.foundation.layout.PaddingValues(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                if (c.datos.temas.isEmpty()) item { Vacio("No encontré respuestas para esa búsqueda.") }
                items(c.datos.temas, key = { it.id }) { tema ->
                    Tarjeta {
                        Text(tema.nombre, fontWeight = FontWeight.ExtraBold, fontSize = 14.sp)
                        tema.preguntas.forEachIndexed { i, p ->
                            if (i > 0) HorizontalDivider(color = Plomo200, modifier = Modifier.padding(vertical = 2.dp))
                            Pregunta(p)
                        }
                    }
                }
                item {
                    Tarjeta {
                        Text("¿No encontraste respuesta?", fontWeight = FontWeight.Bold, fontSize = 14.sp)
                        Text("Escríbele a nuestro equipo de soporte.", fontSize = 12.sp, color = Plomo600, modifier = Modifier.padding(top = 4.dp, bottom = 10.dp))
                        BotonNegro("Escribir a soporte", {
                            val correo = c.datos.correoSoporte ?: "soporte.techlink.app@gmail.com"
                            runCatching { contexto.startActivity(Intent(Intent.ACTION_SENDTO, Uri.parse("mailto:$correo")).putExtra(Intent.EXTRA_SUBJECT, "Ayuda con TechLink")) }
                        })
                    }
                }
            }
        }
    }
}

@Composable
private fun Pregunta(p: PreguntaDto) {
    var abierta by remember { mutableStateOf(false) }
    Column(Modifier.fillMaxWidth().clickable { abierta = !abierta }.padding(vertical = 10.dp)) {
        Row(verticalAlignment = androidx.compose.ui.Alignment.CenterVertically) {
            Text(p.pregunta, fontWeight = FontWeight.Medium, fontSize = 13.sp, modifier = Modifier.weight(1f))
            Text(if (abierta) "−" else "+", fontSize = 18.sp, fontWeight = FontWeight.Bold)
        }
        AnimatedVisibility(abierta) { Text(p.respuesta, fontSize = 12.sp, color = Plomo600, modifier = Modifier.padding(top = 6.dp)) }
    }
}
