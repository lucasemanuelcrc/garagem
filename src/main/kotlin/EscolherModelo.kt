package app.prumo.garagem

// A lista de motos: por marca, ou pela busca nas quatro de uma vez.

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.unit.dp

private const val LUPA = "M4 10a6 6 0 1 0 12 0a6 6 0 1 0-12 0M14.500 14.500L20 20"

@Composable
fun EscolherModelo(aoEscolher: (Modelo) -> Unit) {
    var busca by rememberSaveable { mutableStateOf("") }
    var marca by rememberSaveable { mutableStateOf(MARCAS.first()) }
    Column(Modifier.fillMaxWidth()) {
        Row(
            Modifier.fillMaxWidth().heightIn(min = 52.dp).clip(CircleShape).background(cores.cartao)
                .border(if (busca.isEmpty()) 1.dp else 2.dp, if (busca.isEmpty()) cores.borda else LASER, CircleShape).padding(horizontal = 18.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Traco(LUPA, cores.fraca, 18.dp)
            BasicTextField(
                busca, { busca = it.take(30) }, Modifier.weight(1f).padding(start = 10.dp).semantics { contentDescription = "Procurar o modelo" },
                textStyle = letra(15, cores.tinta), cursorBrush = SolidColor(LASER), singleLine = true,
                decorationBox = { campo ->
                    Box {
                        if (busca.isEmpty()) Texto("Procurar o modelo", 15, cores.fraca)
                        campo()
                    }
                },
            )
        }
        val procurando = busca.isNotBlank()
        if (!procurando) Box(Modifier.padding(top = 12.dp)) { Segmentos(MARCAS, marca, { it }) { marca = it } }
        val modelos = if (procurando) procurar(busca) else MODELOS.filter { it.marca == marca }
        if (modelos.isEmpty()) Texto("Nenhum modelo com esse nome.", 14, cores.fraca, Modifier.fillMaxWidth().padding(vertical = 24.dp), centro = true)
        modelos.forEach { m ->
            Row(Modifier.fillMaxWidth().heightIn(min = 54.dp).clickable { aoEscolher(m) }.padding(horizontal = 4.dp, vertical = 8.dp), verticalAlignment = Alignment.CenterVertically) {
                Text(
                    realcado(m.nome, busca.trim()), Modifier.weight(1f).padding(end = 10.dp),
                    style = letra(16, cores.tinta, FontWeight.SemiBold),
                )
                val scooter = if (m.desenho == Desenho.SCOOTER) " · scooter" else ""
                Texto(if (procurando) "${m.marca}$scooter" else "${m.cc} cc$scooter", 12, cores.fraca)
            }
            Divisor()
        }
    }
}

/** O pedaço digitado em verde, quando aparece tal e qual no nome. */
@Composable
private fun realcado(nome: String, busca: String) = buildAnnotatedString {
    val de = if (busca.isEmpty()) -1 else nome.indexOf(busca, ignoreCase = true)
    if (de < 0) append(nome) else {
        append(nome.substring(0, de))
        withStyle(SpanStyle(color = cores.verde)) { append(nome.substring(de, de + busca.length)) }
        append(nome.substring(de + busca.length))
    }
}
