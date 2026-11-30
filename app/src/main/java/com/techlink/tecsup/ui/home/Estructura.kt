package com.techlink.tecsup.ui.home

import androidx.compose.foundation.verticalScroll
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.Logout
import androidx.compose.material.icons.outlined.Menu
import androidx.compose.material3.CenterAlignedTopAppBar
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.ModalDrawerSheet
import androidx.compose.material3.NavigationDrawerItem
import androidx.compose.material3.NavigationDrawerItemDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.techlink.tecsup.R
import com.techlink.tecsup.data.remote.UsuarioSesion
import com.techlink.tecsup.ui.common.FotoPerfil
import com.techlink.tecsup.ui.common.LocalEnLinea
import com.techlink.tecsup.ui.theme.Lienzo
import com.techlink.tecsup.ui.theme.Plomo200
import com.techlink.tecsup.ui.theme.Plomo400
import com.techlink.tecsup.ui.theme.Plomo600
import com.techlink.tecsup.ui.theme.Tinta

// Piezas de la estructura de la app: fondo con textura, barra de arriba, barra flotante de abajo y menú lateral.

/** El fondo de la web: la textura de puntos, muy suave y solo en la parte de arriba, que se desvanece hacia el lienzo. */
@Composable
fun FondoTextura(modifier: Modifier = Modifier) {
    Box(modifier.fillMaxSize().background(Lienzo)) {
        Image(
            painterResource(R.drawable.fondo_textura), contentDescription = null, contentScale = ContentScale.Crop,
            modifier = Modifier.fillMaxWidth().height(420.dp).alpha(0.12f),
        )
        Box(Modifier.fillMaxWidth().height(420.dp).background(Brush.verticalGradient(0f to Color.Transparent, 1f to Lienzo)))
    }
}

/** Barra de arriba: botón del menú lateral, título de la pantalla y tu foto (con el aro dorado si eres mentor). */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun BarraSuperior(titulo: String, usuario: UsuarioSesion, tieneFoto: Boolean, versionFoto: String?, onMenu: () -> Unit, onPerfil: () -> Unit) {
    CenterAlignedTopAppBar(
        title = {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Image(painterResource(R.drawable.logo_techlink), contentDescription = null, modifier = Modifier.size(22.dp))
                Text("  TechLink", fontWeight = FontWeight.ExtraBold, fontSize = 18.sp)
            }
        },
        navigationIcon = { IconButton(onClick = onMenu) { Icon(Icons.Outlined.Menu, contentDescription = "Abrir menú") } },
        actions = {
            Box(Modifier.padding(end = 12.dp).clickable(interactionSource = remember { MutableInteractionSource() }, indication = null, onClick = onPerfil)) {
                FotoPerfil(usuario.id, tieneFoto, versionFoto, usuario.nombres, usuario.apellidos, tam = 34.dp, esMentor = usuario.rol == "MENTOR")
            }
        },
        colors = TopAppBarDefaults.centerAlignedTopAppBarColors(containerColor = Color.Transparent, titleContentColor = Tinta),
    )
}

/** Barra de abajo flotante y redondeada: la sección activa sube en un círculo negro (inspirada en la barra de las referencias). */
@Composable
fun BarraFlotante(secciones: List<Seccion>, activa: Seccion?, onElegir: (Seccion) -> Unit) {
    Box(Modifier.fillMaxWidth().navigationBarsPadding().padding(start = 14.dp, end = 14.dp, bottom = 10.dp, top = 22.dp)) {
        Row(
            Modifier.fillMaxWidth().height(66.dp)
                .shadow(14.dp, RoundedCornerShape(30.dp), clip = false, ambientColor = Color(0x33000033), spotColor = Color(0x33000033))
                .background(Color.White, RoundedCornerShape(30.dp)),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            secciones.forEach { s ->
                val elegida = s == activa
                Column(
                    Modifier.weight(1f).fillMaxSize().clickable(interactionSource = remember { MutableInteractionSource() }, indication = null) { onElegir(s) },
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = if (elegida) Arrangement.Bottom else Arrangement.Center,
                ) {
                    if (elegida) {
                        // El círculo sube por encima de la barra y la etiqueta queda dentro de ella.
                        Box(
                            Modifier.offset(y = (-10).dp).size(44.dp).shadow(8.dp, CircleShape).background(Tinta, CircleShape).border(3.dp, Lienzo, CircleShape),
                            contentAlignment = Alignment.Center,
                        ) { Icon(s.icono, contentDescription = s.titulo, tint = Color.White, modifier = Modifier.size(22.dp)) }
                        Text(s.titulo, fontSize = 10.sp, fontWeight = FontWeight.ExtraBold, color = Tinta, maxLines = 1, modifier = Modifier.padding(bottom = 6.dp).offset(y = (-8).dp))
                    } else {
                        Icon(s.icono, contentDescription = s.titulo, tint = Plomo400, modifier = Modifier.size(24.dp))
                        Text(s.titulo, fontSize = 10.sp, color = Plomo600, maxLines = 1, modifier = Modifier.padding(top = 2.dp))
                    }
                }
            }
        }
    }
}

/** Menú lateral: tu foto y estado, todas las secciones de tu rol y cerrar sesión. */
@Composable
fun PanelLateral(
    usuario: UsuarioSesion,
    tieneFoto: Boolean,
    versionFoto: String?,
    secciones: List<Seccion>,
    activa: Seccion?,
    onElegir: (Seccion) -> Unit,
    onCerrarSesion: () -> Unit,
) {
    val esMentor = usuario.rol == "MENTOR"
    ModalDrawerSheet(drawerContainerColor = Color.White, modifier = Modifier.width(264.dp)) {
      Column(Modifier.fillMaxSize().then(Modifier.verticalScroll(androidx.compose.foundation.rememberScrollState()))) {
        // Cabecera oscura con la foto, igual que en el portal de la web
        Box(Modifier.fillMaxWidth().background(Tinta).padding(horizontal = 20.dp, vertical = 28.dp)) {
            Column {
                FotoPerfil(usuario.id, tieneFoto, versionFoto, usuario.nombres, usuario.apellidos, tam = 64.dp, esMentor = esMentor)
                Spacer(Modifier.height(12.dp))
                Text("${usuario.nombres} ${usuario.apellidos}", color = Color.White, fontWeight = FontWeight.ExtraBold, fontSize = 16.sp)
                Text(usuario.correoInstitucional, color = Color(0xFFB8B8C0), fontSize = 11.sp)
                Row(Modifier.padding(top = 10.dp), verticalAlignment = Alignment.CenterVertically) {
                    Box(Modifier.clip(CircleShape).background(Color(0xFF2A2A2E)).padding(horizontal = 10.dp, vertical = 3.dp)) {
                        Text(if (esMentor) "Mentor" else "Estudiante", color = Color.White, fontSize = 11.sp, fontWeight = FontWeight.Medium)
                    }
                    if (usuario.id in LocalEnLinea.current) {
                        Row(Modifier.padding(start = 8.dp).clip(CircleShape).background(Color(0xFFDCFCE7)).padding(horizontal = 10.dp, vertical = 3.dp), verticalAlignment = Alignment.CenterVertically) {
                            Box(Modifier.size(7.dp).clip(CircleShape).background(Color(0xFF22C55E)))
                            Text("  Activo", fontSize = 11.sp, fontWeight = FontWeight.Bold, color = Color(0xFF14532D))
                        }
                    }
                }
            }
        }

        Spacer(Modifier.height(8.dp))
        secciones.forEach { s ->
            NavigationDrawerItem(
                label = { Text(s.titulo, fontWeight = if (s == activa) FontWeight.Bold else FontWeight.Medium) },
                icon = { Icon(s.icono, contentDescription = null) },
                selected = s == activa,
                onClick = { onElegir(s) },
                modifier = Modifier.padding(horizontal = 12.dp),
                colors = NavigationDrawerItemDefaults.colors(
                    selectedContainerColor = Tinta, selectedIconColor = Color.White, selectedTextColor = Color.White,
                    unselectedContainerColor = Color.Transparent, unselectedIconColor = Plomo600, unselectedTextColor = Tinta,
                ),
            )
        }
        HorizontalDivider(Modifier.padding(horizontal = 20.dp, vertical = 8.dp), color = Plomo200)
        NavigationDrawerItem(
            label = { Text("Cerrar sesión", fontWeight = FontWeight.Medium) },
            icon = { Icon(Icons.AutoMirrored.Outlined.Logout, contentDescription = null) },
            selected = false,
            onClick = onCerrarSesion,
            modifier = Modifier.padding(horizontal = 12.dp),
            colors = NavigationDrawerItemDefaults.colors(unselectedContainerColor = Color.Transparent, unselectedIconColor = Plomo600, unselectedTextColor = Tinta),
        )
        Spacer(Modifier.height(16.dp))
      }
    }
}


/** Con el celular de lado la barra de abajo se come media pantalla: sus secciones pasan a un riel vertical a la izquierda. */
@Composable
fun RielLateral(secciones: List<Seccion>, activa: Seccion?, onElegir: (Seccion) -> Unit) {
    Column(
        Modifier.fillMaxHeight().width(76.dp).padding(start = 8.dp, top = 4.dp, bottom = 8.dp).verticalScroll(androidx.compose.foundation.rememberScrollState())
            .background(Color.White, RoundedCornerShape(26.dp)).padding(vertical = 8.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(0.dp),
    ) {
        secciones.forEach { s ->
            val elegida = s == activa
            Column(
                Modifier.fillMaxWidth().clickable(interactionSource = remember { MutableInteractionSource() }, indication = null) { onElegir(s) }.padding(vertical = 2.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
            ) {
                Box(Modifier.size(32.dp).background(if (elegida) Tinta else Color.Transparent, CircleShape), contentAlignment = Alignment.Center) {
                    Icon(s.icono, contentDescription = s.titulo, tint = if (elegida) Color.White else Plomo400, modifier = Modifier.size(19.dp))
                }
                Text(s.titulo, fontSize = 9.sp, fontWeight = if (elegida) FontWeight.ExtraBold else FontWeight.Normal, color = if (elegida) Tinta else Plomo600, maxLines = 1)
            }
        }
    }
}
