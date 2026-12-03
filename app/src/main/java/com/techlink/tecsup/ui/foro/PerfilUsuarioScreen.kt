package com.techlink.tecsup.ui.foro

import com.techlink.tecsup.ui.common.AlLatir
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.techlink.tecsup.data.remote.PerfilSocialDto
import com.techlink.tecsup.data.repository.MensajeError
import com.techlink.tecsup.data.repository.UsuariosRepository
import com.techlink.tecsup.ui.common.BotonBorde
import com.techlink.tecsup.ui.common.BotonNegro
import com.techlink.tecsup.ui.common.Carga
import com.techlink.tecsup.ui.common.CargandoCentro
import com.techlink.tecsup.ui.common.Encabezado
import com.techlink.tecsup.ui.common.ErrorConReintento
import com.techlink.tecsup.ui.common.Etiqueta
import com.techlink.tecsup.ui.common.EtiquetaDisponible
import com.techlink.tecsup.ui.common.FotoPerfil
import com.techlink.tecsup.ui.common.Tarjeta
import com.techlink.tecsup.ui.theme.Plomo600
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

data class PerfilUsuarioUiState(
    val carga: Carga<PerfilSocialDto> = Carga.Cargando,
    val ocupado: Boolean = false,
    val error: String? = null,
)

// Perfil de otra persona, al tocar su nombre en el foro: sus datos y seguirla o dejar de seguirla.
class PerfilUsuarioViewModel(private val repo: UsuariosRepository, private val id: Int) : ViewModel() {
    private val _estado = MutableStateFlow(PerfilUsuarioUiState())
    val estado: StateFlow<PerfilUsuarioUiState> = _estado.asStateFlow()

    init { cargar() }

    fun cargar() {
        _estado.update { it.copy(carga = Carga.Cargando) }
        viewModelScope.launch {
            try {
                _estado.update { it.copy(carga = Carga.Listo(repo.perfil(id))) }
            } catch (e: MensajeError) {
                _estado.update { it.copy(carga = Carga.Error(e.message ?: "No se pudo cargar el perfil.")) }
            }
        }
    }

    fun refrescar() {
        if (_estado.value.ocupado) return
        viewModelScope.launch {
            runCatching { repo.perfil(id) }.onSuccess { p -> _estado.update { it.copy(carga = Carga.Listo(p)) } }
        }
    }

    fun alternarSeguir() {
        val p = (_estado.value.carga as? Carga.Listo)?.datos ?: return
        _estado.update { it.copy(ocupado = true, error = null) }
        viewModelScope.launch {
            try {
                if (p.siguiendo) repo.dejarDeSeguir(id) else repo.seguir(id)
                _estado.update { it.copy(carga = Carga.Listo(repo.perfil(id)), ocupado = false) }
            } catch (e: MensajeError) {
                _estado.update { it.copy(ocupado = false, error = e.message) }
            }
        }
    }
}

@Composable
fun PerfilUsuarioScreen(viewModel: PerfilUsuarioViewModel, onVolver: () -> Unit) {
    AlLatir(viewModel::refrescar)
    val estado by viewModel.estado.collectAsState()
    when (val c = estado.carga) {
        Carga.Cargando -> CargandoCentro()
        is Carga.Error -> ErrorConReintento(c.mensaje, viewModel::cargar)
        is Carga.Listo -> {
            val p = c.datos
            val esMentor = p.rol == "MENTOR"
            Column(
                Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(horizontal = 20.dp).padding(bottom = 16.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                Encabezado("Perfil", onVolver = onVolver)
                Tarjeta {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        FotoPerfil(p.idUsuario, p.tieneFoto, null, p.nombres, p.apellidos, tam = 72.dp, esMentor = esMentor)
                        Column(Modifier.padding(start = 14.dp)) {
                            Text("${p.nombres} ${p.apellidos}", fontWeight = FontWeight.ExtraBold, fontSize = 16.sp)
                            if (!p.apodo.isNullOrBlank()) Text("@${p.apodo}", fontSize = 12.sp, color = Plomo600)
                            Row(Modifier.padding(top = 6.dp), horizontalArrangement = Arrangement.spacedBy(6.dp), verticalAlignment = Alignment.CenterVertically) {
                                Etiqueta(if (esMentor) "Mentor" else "Estudiante")
                                EtiquetaDisponible(p.idUsuario)
                            }
                        }
                    }
                    if (!p.frase.isNullOrBlank()) Text("\u201C${p.frase}\u201D", fontSize = 13.sp, modifier = Modifier.padding(top = 12.dp))
                    Row(Modifier.fillMaxWidth().padding(top = 12.dp), horizontalArrangement = Arrangement.spacedBy(20.dp)) {
                        Column {
                            Text("${p.seguidores}", fontWeight = FontWeight.ExtraBold, fontSize = 16.sp)
                            Text("Seguidores", fontSize = 11.sp, color = Plomo600)
                        }
                        Column {
                            Text("${p.siguiendoTotal}", fontWeight = FontWeight.ExtraBold, fontSize = 16.sp)
                            Text("Siguiendo", fontSize = 11.sp, color = Plomo600)
                        }
                    }
                    if (!p.esYo) {
                        if (p.siguiendo) BotonBorde(if (estado.ocupado) "..." else "Siguiendo", viewModel::alternarSeguir, Modifier.padding(top = 12.dp), habilitado = !estado.ocupado)
                        else BotonNegro(if (estado.ocupado) "..." else if (p.meSigue) "Seguir también" else "Seguir", viewModel::alternarSeguir, Modifier.padding(top = 12.dp), habilitado = !estado.ocupado)
                    }
                    estado.error?.let { Text(it, fontSize = 12.sp, modifier = Modifier.padding(top = 8.dp)) }
                }

                if (!p.descripcion.isNullOrBlank()) {
                    Tarjeta {
                        Text("Sobre mí", fontWeight = FontWeight.Bold, fontSize = 13.sp)
                        Text(p.descripcion, fontSize = 13.sp, modifier = Modifier.padding(top = 6.dp))
                    }
                }
                // HU-27: si es mentor y ya tiene su constancia emitida, se muestra (se puede ver completa, no descargar).
                if (esMentor && p.idMentor != null) com.techlink.tecsup.ui.common.ConstanciaPerfil(idMentor = p.idMentor)
                if (p.intereses.isNotEmpty()) {
                    Tarjeta {
                        Text("Intereses", fontWeight = FontWeight.Bold, fontSize = 13.sp)
                        FlowRow(Modifier.padding(top = 8.dp), horizontalArrangement = Arrangement.spacedBy(6.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                            p.intereses.forEach { Etiqueta(it) }
                        }
                    }
                }
                if (p.notas.isNotEmpty()) {
                    Tarjeta {
                        Text("Notas destacadas", fontWeight = FontWeight.Bold, fontSize = 13.sp)
                        p.notas.forEach { n ->
                            Row(Modifier.fillMaxWidth().padding(top = 6.dp), verticalAlignment = Alignment.CenterVertically) {
                                Text(n.curso, fontSize = 12.sp, modifier = Modifier.weight(1f))
                                Text(n.nota?.toString() ?: "-", fontWeight = FontWeight.ExtraBold, fontSize = 13.sp)
                            }
                        }
                    }
                }
            }
        }
    }
}
