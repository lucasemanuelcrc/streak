package app.streak

import android.content.Intent
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.selection.toggleable
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.core.net.toUri

/**
 * O pedido que vem antes de qualquer dado subir: a LGPD quer um sim destacado para os de saúde.
 * [jaTem]: a conta é de antes deste pedido, e a resposta é sobre a cópia que já está lá.
 */
@Composable
fun Consentimento(jaTem: Boolean, concordar: () -> Unit, recusar: () -> Unit, voltar: () -> Unit) {
    // Numa tela baixa o desenho sai, para a lista caber.
    val alta = LocalConfiguration.current.screenHeightDp > 700
    PaginaCheia(fio = alta) { altura ->
        val c = LocalCores.current
        val contexto = LocalContext.current
        var saude by rememberSaveable { mutableStateOf(false) }
        var maior by rememberSaveable { mutableStateOf(false) }
        BackHandler(onBack = voltar)
        Rolavel {
            Column(Modifier.fillMaxWidth()) {
                if (alta) Prumo(altura * 0.06f, 52.dp, Modifier.fillMaxWidth())
                Texto(if (jaTem) "Falta o seu sim" else "Cópia na nuvem", 30, FontWeight.SemiBold, modifier = Modifier.fillMaxWidth().padding(top = 20.dp, bottom = 14.dp), centro = true)
                Item("Peso, altura, medidas e objetivo", "dados de saúde")
                Item("Treinos, água, suplementos e o seu perfil")
                Item("Nome, e-mail e foto da conta Google")
                Texto("Só para guardar e levar a outro celular. A cópia fica em São Paulo; o login passa pelos Estados Unidos.", 13, cor = c.fraca, modifier = Modifier.padding(top = 12.dp))
            }
        }
        // Fora da rolagem: sem vê-las não dá para saber por que o botão está apagado.
        Column(Modifier.fillMaxWidth().padding(top = 8.dp)) {
            Marca("Concordo em guardar os meus dados de saúde", saude) { saude = it }
            Marca("Tenho 18 anos ou mais", maior) { maior = it }
        }
        Box(Modifier.fillMaxWidth().heightIn(min = 48.dp).clip(CircleShape).clickable(role = Role.Button) { runCatching { contexto.startActivity(Intent(Intent.ACTION_VIEW, POLITICA.toUri())) } }, Alignment.Center) {
            Texto("Política de privacidade", 14, cor = c.verde)
        }
        val livre = !Nuvem.ocupada
        val pode = saude && maior && livre
        Botao(
            if (!livre) (if (jaTem) "Um instante…" else "Entrando…") else if (jaTem) "Concordo" else "Entrar com Google",
            ativo = pode, antes = { if (!jaTem) Box(Modifier.alpha(if (pode) 1f else 0.45f)) { Google() } }, aoTocar = concordar,
        )
        Toque(if (jaTem) "Não concordo" else "Agora não") { if (livre) recusar() }
    }
}

/** Uma linha do que vai para a nuvem. [destaque] é o aviso em verde em cima dela. */
@Composable
private fun Item(texto: String, destaque: String = "") {
    val c = LocalCores.current
    Column(Modifier.fillMaxWidth().padding(vertical = 11.dp)) {
        if (destaque.isNotEmpty()) Texto(destaque, 13, cor = c.verde)
        Texto(texto, 15, if (destaque.isEmpty()) FontWeight.Normal else FontWeight.SemiBold)
    }
    Box(Modifier.fillMaxWidth().height(1.dp).background(c.borda))
}

@Composable
private fun Marca(texto: String, marcada: Boolean, mudar: (Boolean) -> Unit) {
    val c = LocalCores.current
    Row(Modifier.fillMaxWidth().heightIn(min = 48.dp).toggleable(marcada, role = Role.Checkbox, onValueChange = mudar).padding(vertical = 4.dp), Arrangement.spacedBy(14.dp), Alignment.CenterVertically) {
        Box(Modifier.size(26.dp).then(if (marcada) Modifier.background(LASER, CircleShape) else Modifier.border(1.5.dp, c.fraca.copy(alpha = 0.5f), CircleShape)), Alignment.Center) {
            if (marcada) Texto("✓", 15, FontWeight.Bold, CLARO.tinta)
        }
        Texto(texto, 14, modifier = Modifier.weight(1f))
    }
}
