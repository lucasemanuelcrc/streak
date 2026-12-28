package app.streak

import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Image
import androidx.compose.foundation.layout.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.graphics.ColorFilter
import androidx.compose.ui.graphics.drawscope.clipRect
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.LifecycleStartEffect
import java.time.LocalDate

fun litros(ml: Int) = "${num(ml / 1000.0)} L"

/** O peso do prumo enche conforme você bebe. */
@Composable
fun TelaAgua(e: Estado, mudar: (Estado) -> Unit, voltar: () -> Unit) = PaginaCheia { altura ->
    val c = LocalCores.current
    var hoje by remember { mutableStateOf(LocalDate.now()) }
    LifecycleStartEffect(Unit) { hoje = LocalDate.now(); onStopOrDispose {} }
    var ajustando by remember { mutableStateOf(false) }
    val meta = e.metaDeAgua(hoje)
    // O mínimo: você só pode aumentar a partir da estimativa.
    val estimativa = e.metaDeAgua(hoje, e.perfil?.copy(agua = null))
    val copo = e.perfil?.copo ?: COPO
    val garrafa = e.perfil?.garrafa ?: GARRAFA
    val bebido = e.aguaDe(hoje)
    val toque = LocalHapticFeedback.current
    fun beber(ml: Int) {
        toque.performHapticFeedback(HapticFeedbackType.Confirm)
        // O dia de agora, e não o da tela, que pode ter passado da meia-noite aberta.
        hoje = LocalDate.now()
        mudar(e.beber(ml, hoje))
    }

    Box(Modifier.padding(top = 20.dp).heightIn(min = 52.dp), Alignment.Center) {
        Cabecalho("Água", voltar) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                if (bebido > 0) Toque("Desfazer", Modifier.width(96.dp)) { mudar(e.semOUltimoCopo(hoje)) }
                // Recuado para o desenho, e não a área de toque, ficar na margem.
                Icone(R.drawable.ajustes, "Ajustes da água", Modifier.offset(x = 12.dp)) { ajustando = true }
            }
        }
    }
    Rolavel {
        Spacer(Modifier)
        Column(Modifier.fillMaxWidth(), horizontalAlignment = Alignment.CenterHorizontally) {
            val cheio = animateFloatAsState((bebido / meta.toFloat()).coerceAtMost(1f), tween(350, easing = PRONTO), label = "cheio")
            Box(Modifier.height(altura * 0.28f).aspectRatio(24f / 35)) {
                Image(painterResource(R.drawable.peso), null, Modifier.fillMaxSize(), colorFilter = ColorFilter.tint(c.borda))
                Image(
                    painterResource(R.drawable.peso), null,
                    Modifier.fillMaxSize().drawWithContent { clipRect(top = size.height * (1 - cheio.value)) { this@drawWithContent.drawContent() } },
                    colorFilter = ColorFilter.tint(LASER),
                )
            }
            Texto(litros(bebido), 52, FontWeight.SemiBold, modifier = Modifier.padding(top = 24.dp).chega(bebido))
            // Só informa: a meta se muda pela engrenagem.
            Texto(if (bebido >= meta) "Meta de ${litros(meta)} cumprida" else "de ${litros(meta)}", 16, cor = c.fraca)
        }
        val cumpridos = remember(e.agua) { e.agua.filter { it.ml >= it.meta }.map { it.dia }.toSet() }
        Semana(cumpridos, hoje, "Dias desta semana com a meta de água cumprida", Modifier.align(Alignment.CenterHorizontally).padding(top = 24.dp, bottom = 26.dp))
    }
    Botao("Beber um copo de $copo ml") { beber(copo) }
    Toque("Garrafa de $garrafa ml") { beber(garrafa) }

    if (ajustando) Folha({ ajustando = false }) { escolher ->
        val propria = meta > estimativa
        fun salvar(p: Perfil) = mudar(e.copy(perfil = p))
        Texto("Meta do dia", 22, FontWeight.SemiBold, modifier = Modifier.padding(bottom = 16.dp))
        fun trocar(ml: Int?) = mudar(e.comMetaDeAgua(ml, hoje))
        Passo("Quanto beber", litros(meta), { if (propria) trocar((meta - 100).takeIf { it > estimativa }) }) { trocar((meta + 100).coerceAtMost(maxOf(8000, estimativa))) }
        Texto(
            when {
                propria -> "Você aumentou a meta. O mínimo de hoje é ${litros(estimativa)}, a estimativa."
                e.perfil?.peso == null -> "Diga o seu peso em Configurações para a conta ser a sua. No dia de treino entram mais 500 ml."
                else -> "É uma estimativa: 35 ml para cada kg do seu peso, e mais 500 ml no dia de treino. Dá para aumentar, não diminuir."
            } + " Se você tem problema de rim ou de coração, siga o seu médico.",
            13, cor = c.fraca, modifier = Modifier.padding(vertical = 14.dp),
        )
        val p = e.perfil ?: Perfil()
        Passo("Seu copo", "$copo ml", { salvar(p.copy(copo = (copo - 50).coerceAtLeast(50))) }) { salvar(p.copy(copo = (copo + 50).coerceAtMost(1000))) }
        Spacer(Modifier.height(10.dp))
        Passo("Sua garrafa", "$garrafa ml", { salvar(p.copy(garrafa = (garrafa - 50).coerceAtLeast(250))) }) { salvar(p.copy(garrafa = (garrafa + 50).coerceAtMost(3000))) }
        Spacer(Modifier.height(24.dp))
        val lembrete = e.perfil?.lembrete ?: 0
        val faltando = avisoFaltando(exata = false)
        fun lembrar(horas: Int) = mudar(e.copy(perfil = (e.perfil ?: Perfil()).copy(lembrete = horas)))
        Passo("Lembrar de beber", when (lembrete) { 0 -> "Não"; 1 -> "A cada hora"; else -> "A cada $lembrete h" }, { lembrar((lembrete - 1).coerceAtLeast(0)) }) {
            if (lembrete == 0) faltando?.second?.invoke()
            lembrar(if (lembrete == 0) 2 else (lembrete + 1).coerceAtMost(4))
        }
        Texto("Das 9h às 21h, e só até você bater a meta.", 13, cor = c.fraca, modifier = Modifier.padding(vertical = 14.dp))
        if (lembrete > 0 && faltando != null) Linha("Permitir os avisos", aoTocar = faltando.second)
        if (e.perfil?.agua != null) Linha("Voltar para a estimativa", seta = false) { escolher { trocar(null) } }
    }
}
