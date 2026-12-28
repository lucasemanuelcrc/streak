package app.streak

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType

// Tocar de novo na opção marcada desmarca: tudo no perfil é opcional.

@Composable
private fun EscolherObjetivo(p: Perfil, mudar: (Perfil) -> Unit) {
    Fileira { Objetivo.entries.forEach { Pilula(it.nome, marcada = it == p.objetivo) { mudar(p.copy(objetivo = if (it == p.objetivo) null else it)) } } }
    val (min, max) = p.objetivo?.let { it.min to it.max } ?: (8 to 12)
    Texto("Um exercício novo começa com $min a $max repetições. Você muda como quiser.", 13, cor = LocalCores.current.fraca)
}

@Composable
private fun EscolherCorpo(p: Perfil, mudar: (Perfil) -> Unit) {
    Fileira { Corpo.entries.forEach { Pilula(it.nome, marcada = it == p.corpo) { mudar(p.copy(corpo = if (it == p.corpo) null else it)) } } }
    p.corpo?.let { Texto(it.dica, 13, cor = LocalCores.current.fraca) }
}

@Composable
private fun Medidas(p: Perfil, mudar: (Perfil) -> Unit) {
    var peso by rememberSaveable { mutableStateOf(p.peso?.let(::num).orEmpty()) }
    var altura by rememberSaveable { mutableStateOf(p.altura?.toString().orEmpty()) }
    val kg = peso.replace(',', '.').toDoubleOrNull()?.takeIf { it in 20.0..400.0 }
    val cm = altura.toIntOrNull()?.takeIf { it in 100..250 }
    Campo(peso, "Peso (kg)", KeyboardType.Decimal) { novo ->
        peso = novo
        mudar(p.copy(peso = novo.replace(',', '.').toDoubleOrNull()?.takeIf { it in 20.0..400.0 }))
    }
    if (peso.isNotEmpty() && kg == null) Texto("Use um peso entre 20 e 400 kg.", 13)
    Campo(altura, "Altura (cm)", KeyboardType.Number) { novo ->
        altura = novo
        mudar(p.copy(altura = novo.toIntOrNull()?.takeIf { it in 100..250 }))
    }
    if (altura.isNotEmpty() && cm == null) Texto("Use a altura em centímetros, como 175.", 13)
    if (kg != null && cm != null) Texto("IMC: ${"%.1f".format(BR, imc(kg, cm))}. Ele não separa músculo de gordura, então é só uma referência.", 13, cor = LocalCores.current.fraca)
}

@Composable
fun Voce(e: Estado, mudar: (Perfil) -> Unit, exportar: () -> Unit) = Pagina {
    val p = e.perfil ?: Perfil()
    Titulo("Você")
    Texto("Tudo é opcional, e você muda quando quiser.", cor = LocalCores.current.fraca)
    Cartao { Texto("Seu objetivo", 16, FontWeight.SemiBold); EscolherObjetivo(p, mudar) }
    Cartao { Texto("Como você se vê", 16, FontWeight.SemiBold); EscolherCorpo(p, mudar) }
    Cartao { Texto("Peso e altura", 16, FontWeight.SemiBold); Medidas(p, mudar) }
    Pilula("Exportar meus dados", Modifier.fillMaxWidth(), aoTocar = exportar)
}

/** Primeira abertura. Cada resposta já fica salva; pular leva direto ao app. */
@Composable
fun BoasVindas(p: Perfil, mudar: (Perfil) -> Unit, terminar: () -> Unit) = Pagina {
    var passo by rememberSaveable { mutableIntStateOf(0) }
    BackHandler(passo > 0) { passo-- }
    if (passo > 0) Etiqueta("$passo de 3 · opcional")
    when (passo) {
        0 -> {
            Titulo("Treino no prumo.")
            Texto("Monte os seus treinos, registre cada série em um toque e veja a sua linha subir. Funciona sem internet.", cor = LocalCores.current.fraca)
            Texto("Antes, três perguntas rápidas para ajustar o app a você.", cor = LocalCores.current.fraca)
        }
        1 -> { Titulo("Qual é o seu objetivo?"); EscolherObjetivo(p, mudar) }
        2 -> { Titulo("Como você se vê?"); EscolherCorpo(p, mudar) }
        else -> { Titulo("Peso e altura"); Medidas(p, mudar) }
    }
    Botao(if (passo < 3) "Continuar" else "Começar a usar") { if (passo < 3) passo++ else terminar() }
    Pilula("Pular", Modifier.fillMaxWidth(), aoTocar = terminar)
}
