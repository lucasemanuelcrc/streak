package app.streak

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.withTransform
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.acos
import kotlin.math.atan2
import kotlin.math.cos
import kotlin.math.hypot
import kotlin.math.sin

/**
 * Os movimentos, um por linha: `nome: começo / fim`, e o fim só diz o que muda. O quadro tem 200 por 196; ângulos em graus,
 * 0 para a direita e 90 para baixo. A figura é um quadril com duas pontas de cada lado:
 * - `quadril x y`, `t` tronco, `n` cabeça, `o` ombros mais altos; `frente`: vista de frente, com os dois lados iguais
 * - pernas: `pe x y` (o joelho se ajeita sozinho; `jo` diz para que lado dobra) ou os ângulos `c` coxa e `p` canela; `d` ponta do pé
 * - braços: `mao x y` (`co`: lado do cotovelo) ou `b` braço e `a` antebraço; `m` mão. `lb la lc lp` encurtam, para o que vem na sua direção
 * - com 2 no fim (`pe2`, `b2`…) é o outro lado do corpo
 * - o que se move com a mão, ou com `em:junta dx dy`: `barra`, `rolo`, `placa ângulo`, `cabo x y` e `haste x y` (de onde saem), `puxador x y`
 * - parado no lugar: `chao y`, `banco x y largura`, `linha x1 y1 x2 y2 grossura`, `caixa x y largura altura`; `escala` afasta; `parado`: sem caminho
 */
private const val FIGURAS = """
supino: chao 160 banco 24 125 100 quadril 109 116 t 182 pe 147 152 mao 80 98 / mao 66 64
inclinado: chao 176 linha 92 148 42 109 9 linha 90 148 122 148 9 linha 104 150 104 176 6 quadril 94 132 t 218 pe 138 168 mao 82 90 / mao 66 54
declinado: chao 172 linha 132 115 38 142 9 linha 58 140 58 172 6 linha 114 122 114 172 6 quadril 120 104 t 164 pe 166 128 mao 92 104 / mao 78 67
pressSentado: chao 176 linha 54 76 58 134 9 linha 58 143 98 143 9 linha 78 146 78 176 6 quadril 74 128 t -94 pe 118 168 mao 88 94 haste 112 34 / mao 119 86
crucifixo: frente quadril 100 104 caixa 85 46 30 106 c 72 p 92 lp 0.85 b 4 a -8 / lb -0.25 la -0.25
voador: frente chao 184 caixa 85 68 30 62 caixa 78 134 44 8 quadril 100 124 lc 0.35 c 70 p 90 b 4 a -90 la 0.85 / lb -0.3
crossover: frente chao 184 quadril 100 93 pe 114 176 co -1 mao 164 34 cabo 190 10 / mao 107 90
crossoverBaixo: frente chao 184 quadril 100 93 pe 114 176 b 52 a 55 cabo 190 180 / b 20 a 20 lb -0.25 la -0.25
flexao: chao 178 quadril 107 138 t -15 pe 26 159 d 95 mao 152 172 em:ombro / quadril 109 157 t -2
flexaoInclinada: chao 178 banco 122 134 56 quadril 100 108 t -36 pe 32 158 d 95 mao 140 128 em:ombro / quadril 111 128 t -20
paralelas: chao 184 linha 66 104 128 104 7 linha 122 104 122 184 6 linha 72 104 72 184 6 quadril 90 97 t -88 c 96 p 168 d 178 mao 92 98 em:ombro / quadril 84 124 t -72
pullover: chao 160 banco 37 125 100 quadril 122 116 t 182 pe 160 152 b 188 a 194 / b 266 a 272
puxada: frente chao 184 caixa 80 134 40 8 quadril 100 126 lc 0.35 c 70 p 90 mao 154 46 puxador 100 8 / mao 150 84
puxadaTriangulo: chao 180 linha 64 147 104 147 9 linha 84 150 84 180 6 linha 108 112 130 112 8 quadril 82 132 t -82 pe 128 172 mao 112 40 cabo 112 8 / t -102 mao 96 98
pulldown: chao 184 quadril 82 97 t -68 pe 88 176 b -18 a -10 cabo 178 10 / b 84 a 90
barraFixa: frente linha 36 34 164 34 6 quadril 100 121 c 84 p 92 lp 0.4 mao 148 34 em:cabeca / quadril 100 94
barraFixaSupinada: linha 82 34 126 34 7 quadril 96 132 t -90 c 84 p 166 d 176 mao 104 36 em:cabeca / quadril 92 100 t -84
remadaBaixa: chao 176 banco 32 146 74 linha 152 112 152 160 7 quadril 62 132 t -74 pe 142 138 d -80 mao 120 98 cabo 188 104 / t -98 mao 78 112
remadaCurvada: chao 184 quadril 76 106 t -34 pe 92 176 mao 114 131 / mao 97 111
remadaUnilateral: chao 184 banco 34 154 112 quadril 74 108 t -10 pe 62 176 c2 82 p2 178 mao2 128 150 mao 122 150 / mao 102 110
remadaMaquina: chao 178 linha 52 145 92 145 9 linha 72 148 72 178 6 linha 93 86 93 106 9 quadril 70 130 t -86 pe 116 170 mao 122 92 haste 154 36 / mao 92 100
remadaBanco: chao 184 linha 82 132 128 90 9 linha 112 108 124 184 6 quadril 74 118 t -42 pe 50 176 mao 112 136 / mao 98 104
terra: chao 184 quadril 68 132 t -38 pe 92 176 mao 105 153 barra 26 / quadril 92 93 t -88 mao 98 97
encolhimento: escala 0.92 chao 184 quadril 92 93 t -88 pe 90 176 b 90 a 86 o 0 / o 9
lombar: chao 184 linha 84 110 108 110 10 linha 96 112 96 184 6 linha 40 146 40 184 6 quadril 92 93 t 52 pe 40 158 mao 104 116 em:ombro / t -38 mao 112 82
remadaInvertida: chao 178 linha 108 94 150 94 6 linha 146 94 146 178 5 quadril 104 149 t -12 pe 22 166 d -80 co -1 mao 130 94 em:ombro / quadril 97 128 t -27
desenvolvimento: frente chao 184 caixa 84 76 32 58 caixa 78 134 44 8 quadril 100 126 lc 0.35 c 70 p 90 mao 142 62 / mao 126 30
elevacaoLateral: frente chao 184 quadril 100 93 pe 112 176 b 86 a 84 / b 2 a 8
elevacaoFrontal: chao 184 quadril 92 93 t -90 pe 90 176 b 86 a 80 / b 0 a -4
inverso: frente quadril 100 104 caixa 85 46 30 106 c 80 p 90 lp 0.85 b 0 a 6 lb -0.25 la -0.25 / lb 1 la 1 b -4 a 4
voadorInverso: frente chao 184 caixa 85 82 30 48 caixa 78 134 44 8 quadril 100 124 lc 0.35 c 70 p 90 b 0 a 4 lb -0.25 la -0.25 / lb 1 la 1 b -2
facePull: chao 184 quadril 84 94 t -94 pe 86 176 b -6 a -10 cabo 188 34 / lb -0.35 a -62
remadaAlta: frente chao 184 quadril 100 93 pe 112 176 b 80 a 108 / b -20 a 164
rosca: chao 184 quadril 93 93 t -88 pe 90 176 b 92 a 66 / b 88 a -52
scott: chao 178 linha 44 143 84 143 9 linha 64 146 64 178 6 linha 88 108 112 128 10 linha 106 124 106 178 6 quadril 62 128 t -72 pe 106 170 b 40 a 36 / a -78
concentrada: chao 180 banco 36 141 50 quadril 66 126 t -52 pe 106 172 b 84 a 92 / a -48
roscaInclinada: chao 174 linha 84 144 42 88 9 linha 84 144 116 144 9 linha 98 146 98 174 6 quadril 92 128 t 235 pe 134 166 b 95 a 86 / a -38
punho: chao 174 banco 38 139 50 quadril 66 124 t -70 pe 108 166 b 75 a 8 m 65 / m -50
fazendeiro: chao 184 quadril 92 94 t -88 pe 110 176 pe2 72 168 d2 40 d 6 b 90 a 88 b2 90 a2 88 parado / pe 74 168 d 40 pe2 110 176 d2 6
tricepsPolia: chao 184 quadril 84 95 t -78 pe 86 176 b 95 a -45 cabo 120 8 / a 74
testa: chao 160 banco 24 125 100 quadril 109 116 t 182 pe 147 152 b 278 a 200 / a 272
frances: chao 184 banco 66 147 52 quadril 92 132 t -90 n -78 pe 134 176 b -84 a 125 / a 272
coice: chao 184 quadril 76 106 t -14 pe 84 176 b 188 a 84 / a 186
tricepsBanco: chao 180 banco 24 130 62 quadril 97 125 t -103 pe 154 172 mao 78 125 em:ombro / quadril 100 148 t -100
tricepsMaquina: chao 178 linha 58 74 62 138 9 linha 62 145 102 145 9 linha 82 148 82 178 6 quadril 78 130 t -90 pe 122 170 mao 100 96 haste 146 60 / mao 96 128
agacha: chao 184 quadril 100 93 t -82 pe 96 176 b 112 a -78 / quadril 79 139 t -58 b 130 a -62
frontal: chao 184 quadril 98 93 t -86 pe 96 176 b 14 a 192 / quadril 80 139 t -66
goblet: chao 184 quadril 98 93 t -86 pe 96 176 b 78 a -58 / quadril 80 140 t -64 b 74 a -56
agachaLivre: chao 184 quadril 98 93 t -86 pe 96 176 b 84 a 78 em:quadril / quadril 78 140 t -60 b -4 a -4
hack: chao 188 linha 50 40 100 162 9 linha 112 188 152 176 8 quadril 92 104 t -112 pe 126 172 d -16 b 60 a -122 em:ombro / quadril 106 138
sumo: frente chao 184 quadril 100 101 pe 140 176 co -1 mao 104 102 / quadril 100 136 mao 104 137
bulgaro: chao 184 banco 18 150 44 quadril 92 100 t -84 pe 112 176 pe2 40 140 d2 176 b 90 a 90 / quadril 84 134 t -80
avanco: chao 184 quadril 90 100 t -88 pe 124 176 pe2 48 162 d2 65 b 90 a 90 / quadril 88 134
passada: chao 184 quadril 62 93 t -88 pe 62 176 pe2 60 176 d2 6 b 90 a 90 / quadril 96 132 pe 132 176 pe2 56 162 d2 65
subida: escala 0.84 chao 204 caixa 100 168 66 36 quadril 82 115 t -80 pe 120 160 pe2 70 196 b 90 a 90 / quadril 118 77 t -88 pe2 112 160
legpress: chao 182 linha 30 120 80 162 10 linha 60 168 170 76 6 quadril 80 144 t 220 pe 108 104 d -136 b 60 a 20 em:pe placa 44 / pe 137 86
legpressHorizontal: chao 178 linha 34 84 46 142 9 linha 46 147 92 147 9 linha 68 150 68 178 6 linha 92 164 176 164 6 quadril 62 132 t -106 pe 104 112 d -90 b 70 a 40 em:pe placa 90 / pe 142 118
extensora: chao 178 linha 42 72 48 132 9 linha 48 135 100 135 10 linha 74 138 74 178 6 quadril 66 119 t -96 c 0 p 100 d 10 b 95 a 60 em:pe rolo / p 4 d -82
cadeiraFlexora: chao 178 linha 42 72 48 132 9 linha 48 135 100 135 10 linha 74 138 74 178 6 quadril 66 119 t -96 c 0 p 4 d -82 b 95 a 60 em:pe rolo / p 112 d 22
abdutora: frente chao 186 caixa 83 66 34 62 caixa 78 134 44 8 quadril 100 118 lc 0.45 c 76 p 90 b 70 a 95 em:joelho rolo / lc 0.95 c 24 p 92
adutora: frente chao 186 caixa 83 66 34 62 caixa 78 134 44 8 quadril 100 118 lc 0.95 c 24 p 92 b 70 a 95 em:joelho rolo / lc 0.45 c 76 p 90
aducaoPolia: frente chao 184 quadril 92 93 pe2 84 176 c 58 p 60 co -1 mao 107 88 em:pe cabo 190 172 / c 101 p 103
abducaoPolia: frente chao 184 quadril 100 93 pe2 90 176 c 98 p 98 co -1 mao 115 88 em:pe cabo 14 172 / c 58 p 60
mesaFlexora: escala 0.93 chao 174 linha 30 128 128 128 10 linha 46 130 46 174 6 linha 114 130 114 174 6 quadril 92 113 t 180 c 2 p 4 d 84 b 100 a 150 em:pe rolo / p -112 d -30
stiff: chao 184 quadril 92 93 t -88 pe 92 176 b 86 a 88 / quadril 74 99 t -10 b 92 a 92
flexoraEmPe: chao 184 linha 134 60 134 184 6 linha 100 124 112 124 8 quadril 90 94 t -82 pe2 92 176 d2 6 c 90 p 94 d 6 mao 130 84 em:pe rolo / p 192 d 100
bomDia: chao 184 quadril 92 93 t -86 pe 92 176 b 115 a -80 / quadril 74 99 t -16 b 128 a -40
nordica: escala 0.92 chao 180 linha 22 156 40 156 9 quadril 70 125 t -90 c 90 p 176 d 176 b 70 a -20 em:ombro / quadril 105 143 t -35 c 145 b 40 a -30
pelvica: chao 184 banco 18 134 48 quadril 90 159 t 227 pe 138 175 co -1 mao 96 143 em:quadril 0 -15 / quadril 104 129 t 185 mao 106 114
ponte: chao 178 quadril 104 167 t 180 pe 144 170 b 6 a 2 em:quadril / quadril 98 139 t 148 b 8 a 2
gluteoPolia: chao 184 linha 148 30 148 184 6 quadril 84 96 t -62 pe2 88 176 d2 6 c 84 p 92 d 6 mao 144 66 em:pe cabo 146 172 / c 138 p 146 d 70
quatroApoios: escala 0.92 chao 176 quadril 86 122 t -1 c2 90 p2 178 d2 178 c 90 p 178 d 178 mao 134 170 em:pe / c 192 p 262 d 262
panturrilhaPe: escala 0.88 chao 192 caixa 104 178 40 14 quadril 98 102 t -88 pe 97 184 d -28 b 112 a -78 em:ombro / quadril 101 82 pe 101 164 d 40
panturrilhaSentado: chao 186 banco 36 145 46 caixa 114 174 40 12 quadril 62 130 t -86 pe 104 178 d -22 b 50 a 40 em:joelho 0 -13 rolo / pe 106 162 d 36
panturrilhaLeg: chao 182 linha 30 120 80 162 10 linha 60 168 170 76 6 quadril 80 144 t 220 pe 137 86 d -122 b 60 a 20 em:dedo placa 44 / d -72
abdominal: chao 178 quadril 106 166 t 181 pe 148 170 b 245 a 160 em:ombro / t 208 n 222 b 272 a 190
infra: escala 0.9 chao 178 quadril 94 166 t 180 c -6 p -2 b 6 a 2 em:joelho / c -118 p -20
elevacaoPernas: escala 0.82 linha 76 4 118 4 7 quadril 94 100 t -90 c 90 p 92 d 70 mao 97 5 em:pe / c -4 p -2 d -80
elevacaoJoelhos: escala 0.82 linha 76 4 118 4 7 quadril 94 100 t -90 c 90 p 92 d 70 mao 97 5 em:joelho / c -14 p 96 d 20
abdominalPolia: chao 180 quadril 78 128 t -58 c 90 p 178 d 178 mao 120 68 cabo 142 8 / quadril 76 130 t 14 mao 140 150
abdominalMaquina: chao 178 linha 52 145 92 145 9 linha 72 148 72 178 6 linha 50 82 54 138 9 quadril 70 130 t -92 pe 114 170 b 50 a -70 em:ombro 8 0 rolo haste 30 60 / t -48 b 80 a -40
prancha: chao 170 quadril 106 139 t -6 pe 24 148 d 95 b 90 a 4 parado / t -6
pranchaLateral: chao 172 quadril 104 136 t -14 pe 24 160 d 20 b 88 a 6 b2 -92 a2 -92 parado / t -14
bicicleta: escala 0.9 chao 178 quadril 92 164 t 208 n 220 c -112 p 4 c2 -8 p2 -6 b 262 a 176 parado / c -8 p -6 c2 -112 p2 4
roda: escala 0.84 chao 180 quadril 74 131 t -24 c 110 p 178 d 178 mao 122 164 barra 12 / quadril 93 145 t 2 c 143 mao 180 164
abdominalDeclinado: chao 176 linha 34 146 136 116 10 linha 58 140 58 176 6 linha 124 122 124 176 6 quadril 116 107 t 164 pe 160 128 b 230 a 150 em:ombro / t 218 n 230 b 284 a 200
escalador: chao 178 quadril 107 138 t -15 pe2 26 159 d2 95 pe 34 158 d 95 mao 152 172 em:pe / pe 100 161 d 80
remador: escala 0.84 chao 178 quadril 96 164 t 181 c -4 p -2 b 196 a 190 em:ombro / t 236 n 240 c -58 p 20 b 340 a 350
gluteoMaquina: escala 0.92 chao 184 linha 148 30 148 184 6 linha 128 70 142 96 9 quadril 84 96 t -62 pe2 88 176 d2 6 c 60 p 150 d 60 mao 144 66 em:pe placa 60 / c 138 p 146 d 56 placa 56
"""

private typealias Valores = Map<String, List<Float>>

private val FIXOS = setOf("linha", "caixa", "banco")

class Movimento(val cenario: List<Pair<String, List<Float>>>, val ini: Valores, val fim: Valores) {
    val frente = "frente" in ini
    private val apoio = ini.keys.find { it.startsWith("em:") } ?: "em:mao"
    private val desvio = ini[apoio]?.takeIf { it.size == 2 }?.let { Offset(it[0], it[1]) } ?: Offset.Zero

    /** A posição no instante [t], de 0 (começo) a 1 (fim). */
    fun em(t: Float): Valores = ini + fim.mapValues { (k, v) ->
        v.mapIndexed { i, x -> (ini[k]?.get(i) ?: if (k in ENCURTAM) 1f else x).let { it + (x - it) * t } }
    }

    /** Por onde passa o peso ou, sem peso, a parte do corpo que o exercício move. */
    fun alvo(c: Corpos) = (c.direito[apoio.drop(3)] ?: c.centro.getValue(apoio.drop(3))) + desvio
}

private val ENCURTAM = setOf("lb", "la", "lc", "lp")

private val MOVIMENTOS: Map<String, Pair<String, String>> by lazy {
    FIGURAS.trim().lines().associate { l -> l.substringBefore(": ") to l.substringAfter(": ").let { it.substringBefore(" / ") to it.substringAfter(" / ", "") } }
}

private fun ler(texto: String): List<Pair<String, List<Float>>> {
    val l = mutableListOf<Pair<String, MutableList<Float>>>()
    texto.split(' ').filter { it.isNotEmpty() }.forEach { p -> p.toFloatOrNull()?.let { l.last().second += it } ?: l.add(p to mutableListOf()) }
    return l
}

/** [figura] é o nome de um movimento e, depois dele, o que este exercício tem de diferente. */
fun movimento(figura: String): Movimento {
    val (ini, fim) = MOVIMENTOS.getValue(figura.substringBefore(' '))
    val (fixos, corpo) = ler(ini + " " + figura.substringAfter(' ', "")).partition { it.first in FIXOS }
    return Movimento(fixos, corpo.toMap(), corpo.toMap() + ler(fim))
}

/** Onde está cada junta. No [direito] e no [esquerdo]: quadril, joelho, pe, dedo, ombro, cotovelo, punho e mao. */
class Corpos(val centro: Map<String, Offset>, val direito: Map<String, Offset>, val esquerdo: Map<String, Offset>?)

private fun Offset.rumo(graus: Float, passo: Float) = Offset(x + passo * cos(graus * PI / 180).toFloat(), y + passo * sin(graus * PI / 180).toFloat())

/** A junta do meio e a ponta de um membro de tamanhos [a] e [b] que sai de [de] e tenta chegar em [ate], dobrando para o [lado]. */
private fun dobrar(de: Offset, ate: Offset, a: Float, b: Float, lado: Float): Pair<Offset, Offset> {
    val d = hypot(ate.x - de.x, ate.y - de.y).coerceIn(abs(a - b) + 0.01f, a + b - 0.01f)
    val rumo = (atan2(ate.y - de.y, ate.x - de.x) * 180 / PI).toFloat()
    val abre = (acos((a * a + d * d - b * b) / (2 * a * d)) * 180 / PI).toFloat()
    return de.rumo(rumo + lado * abre, a) to de.rumo(rumo, d)
}

fun corpos(v: Valores, frente: Boolean): Corpos {
    fun n(k: String, padrao: Float) = v[k]?.first() ?: padrao
    val quadril = v.getValue("quadril").let { Offset(it[0], it[1]) }
    val ombro = quadril.rumo(n("t", -90f), 47f) - Offset(0f, n("o", 0f))
    val cabeca = ombro.rumo(n("n", n("t", -90f)), 25f)

    fun espelho(p: Offset) = if (frente) Offset(2 * quadril.x - p.x, p.y) else p
    fun lado(s: String): Map<String, Offset> {
        fun g(k: String) = v[k + s]?.first() ?: n(k, 6f)
        /** A ponta que o membro busca, se ela foi dada em x e y e não em ângulos. */
        fun ponta(k: String, angulo: String): Offset? {
            val dela = v[k + s]?.let { Offset(it[0], it[1]) }
            if (dela != null) return if (s.isEmpty()) dela else espelho(dela)
            return if (angulo + s in v) null else v[k]?.let { Offset(it[0], it[1]) }
        }
        val q = if (frente) quadril + Offset(9f, 0f) else quadril
        val o = if (frente) ombro + Offset(17f, 0f) else ombro
        val (joelho, pe) = ponta("pe", "c")?.let { dobrar(q, it, 43f, 41f, n("jo", -1f)) } ?: q.rumo(g("c"), 43 * n("lc", 1f)).let { it to it.rumo(g("p"), 41 * n("lp", 1f)) }
        val (cotovelo, punho) = ponta("mao", "b")?.let { dobrar(o, it, 26f, 24f, n("co", 1f)) } ?: o.rumo(g("b"), 26 * n("lb", 1f)).let { it to it.rumo(g("a"), 24 * n("la", 1f)) }
        val juntas = mapOf(
            "quadril" to q, "joelho" to joelho, "pe" to pe, "dedo" to if (frente) pe + Offset(4f, 5f) else pe.rumo(g("d"), 19f),
            "ombro" to o, "cotovelo" to cotovelo, "punho" to punho, "mao" to (v["m"]?.let { punho.rumo(it[0], 10f) } ?: punho),
        )
        return if (s.isEmpty()) juntas else juntas.mapValues { espelho(it.value) }
    }
    val outro = frente || listOf("c2", "pe2", "b2", "mao2").any { it in v }
    return Corpos(mapOf("quadril" to quadril, "ombro" to ombro, "cabeca" to cabeca), lado(""), if (outro) lado("2") else null)
}

private fun DrawScope.risco(a: Offset, b: Offset, grossura: Float, cor: Color) = drawLine(cor, a, b, grossura, StrokeCap.Round)

private fun DrawScope.fio(pontos: List<Offset>, grossura: Float, cor: Color) =
    drawPath(Path().apply { moveTo(pontos[0].x, pontos[0].y); pontos.drop(1).forEach { lineTo(it.x, it.y) } }, cor, style = Stroke(grossura, cap = StrokeCap.Round, join = StrokeJoin.Round))

private fun DrawScope.perna(l: Map<String, Offset>, cor: Color) {
    risco(l.getValue("quadril"), l.getValue("joelho"), 14f, cor)
    risco(l.getValue("joelho"), l.getValue("pe"), 11f, cor)
    risco(l.getValue("pe"), l.getValue("dedo"), 8f, cor)
}

/** O corpo na posição [v], com o que ele segura. [atras] é a cor do que fica por trás: o outro lado do corpo, cabos e hastes. */
private fun DrawScope.pessoa(m: Movimento, v: Valores, equipamento: Equipamento, cor: Color, atras: Color, fundo: Color) {
    val c = corpos(v, m.frente)
    val meio = c.centro.getValue("quadril").x
    val peso = m.alvo(c)
    fun braco(l: Map<String, Offset>, tom: Color, borda: Boolean = true) = listOf("ombro", "cotovelo", "punho", "mao").map { l.getValue(it) }.let {
        if (borda) fio(it, 13f, fundo)
        fio(it, 9f, tom)
    }

    if (c.esquerdo != null && !m.frente) {
        if ("c2" in v || "pe2" in v) perna(c.esquerdo, atras)
        if ("b2" in v || "mao2" in v) braco(c.esquerdo, atras, false)
    }
    perna(c.direito, cor)
    if (m.frente) {
        val e = c.esquerdo!!
        perna(e, cor)
        val tronco = Path().apply {
            listOf(e.getValue("ombro"), c.direito.getValue("ombro"), c.direito.getValue("quadril"), e.getValue("quadril")).forEachIndexed { i, p -> if (i == 0) moveTo(p.x, p.y) else lineTo(p.x, p.y) }
            close()
        }
        drawPath(tronco, cor)
        drawPath(tronco, cor, style = Stroke(13f, join = StrokeJoin.Round))
    } else risco(c.centro.getValue("quadril"), c.centro.getValue("ombro"), 17f, cor)
    drawCircle(cor, 11.5f, c.centro.getValue("cabeca"))

    // De frente, o que está numa mão está na outra, menos quando os dois lados fazem coisas diferentes.
    val doisLados = m.frente && listOf("b2", "c2", "pe2", "mao2").none { it in v }
    fun nosLados(f: (Offset, (Offset) -> Offset) -> Unit) {
        f(peso) { it }
        if (doisLados) f(Offset(2 * meio - peso.x, peso.y)) { Offset(2 * meio - it.x, it.y) }
    }
    listOf("cabo" to 2.5f, "haste" to 6f).forEach { (nome, grossura) -> v[nome]?.let { de -> nosLados { p, vira -> risco(vira(Offset(de[0], de[1])), p, grossura, atras) } } }
    v["placa"]?.let { risco(peso.rumo(it[0], 24f), peso.rumo(it[0], -24f), 8f, cor) }
    v["puxador"]?.let {
        risco(Offset(it[0], it[1]), Offset(meio, peso.y), 2.5f, atras)
        risco(Offset(peso.x + 10, peso.y), Offset(2 * meio - peso.x - 10, peso.y), 5f, cor)
    }
    val barra = equipamento == Equipamento.BARRA || "barra" in v
    val halter = equipamento == Equipamento.HALTER && !barra
    if (m.frente && barra) {
        risco(Offset(peso.x + 24, peso.y), Offset(2 * meio - peso.x - 24, peso.y), 5f, cor)
        nosLados { p, vira -> (vira(Offset(peso.x + 22, 0f)).x).let { x -> risco(Offset(x, p.y - 11), Offset(x, p.y + 11), 8f, cor) } }
    } else if (m.frente && halter) nosLados { p, _ ->
        risco(p - Offset(9f, 0f), p + Offset(9f, 0f), 4f, cor)
        listOf(-9f, 9f).forEach { x -> risco(p + Offset(x, -5f), p + Offset(x, 5f), 6f, cor) }
    } else if (barra || halter) {
        val raio = if (barra) v["barra"]?.firstOrNull() ?: 13f else 8.5f
        drawCircle(fundo, raio, peso)
        drawCircle(cor, raio, peso, style = Stroke(5f))
    }
    if ("rolo" in v) nosLados { p, _ -> drawCircle(fundo, 8f, p); drawCircle(cor, 8f, p, style = Stroke(4f)) }
    braco(c.direito, cor)
    if (m.frente) braco(c.esquerdo!!, cor)
}

private fun DrawScope.cenario(m: Movimento, cor: Color) {
    val chao = m.ini["chao"]?.first()
    if (chao != null) risco(Offset(14f, chao), Offset(186f, chao), 2f, cor)
    m.cenario.forEach { (nome, n) ->
        when (nome) {
            "linha" -> risco(Offset(n[0], n[1]), Offset(n[2], n[3]), n[4], cor)
            "caixa" -> drawRoundRect(cor, Offset(n[0], n[1]), Size(n[2], n[3]), CornerRadius(4f))
            else -> {
                listOf(n[0] + 14, n[0] + n[2] - 14).forEach { risco(Offset(it, n[1] + 6), Offset(it, chao!!), 7f, cor) }
                drawRoundRect(cor, Offset(n[0], n[1]), Size(n[2], 9f), CornerRadius(4.5f))
            }
        }
    }
}

/** Desenha no quadro de 200 por 196, seja qual for o tamanho na tela. */
private fun DrawScope.quadro(m: Movimento, desenho: DrawScope.() -> Unit) = withTransform({
    val s = minOf(size.width / 184, size.height / 184)
    translate((size.width - 184 * s) / 2, (size.height - 184 * s) / 2)
    scale(s, s, Offset.Zero)
    translate(-8f, -6f)
    m.ini["escala"]?.first()?.let { scale(it, it, Offset(100f, 98f)) }
}, desenho)

/** O caminho do peso, do começo ao fim. */
private fun caminho(m: Movimento) = if ("parado" in m.ini) emptyList() else List(25) { m.alvo(corpos(m.em(it / 24f), m.frente)) }

/** O começo em claro, a posição [v] em escuro e o caminho do peso em verde. */
private fun DrawScope.inteiro(m: Movimento, v: Valores, equipamento: Equipamento, c: Cores, caminho: List<Offset>) {
    val atras = lerp(c.tinta, c.fundo, 0.5f)
    val sombra = lerp(c.fundo, c.tinta, 0.17f)
    cenario(m, lerp(c.fundo, c.tinta, 0.12f))
    pessoa(m, m.ini, equipamento, sombra, sombra, c.fundo)
    pessoa(m, v, equipamento, c.tinta, atras, c.fundo)
    if (caminho.isNotEmpty()) {
        fio(caminho, 4f, LASER)
        drawCircle(LASER, 5.5f, m.alvo(corpos(v, m.frente)))
    }
}

/** Uma posição do movimento, pequena, para reconhecer o exercício numa lista. Com [completa], o movimento parado inteiro. */
@Composable
fun Miniatura(figura: String, equipamento: Equipamento, modifier: Modifier = Modifier, completa: Boolean = false) {
    val c = LocalCores.current
    val m = remember(figura) { movimento(figura) }
    Canvas(modifier) {
        quadro(m) {
            if (completa) return@quadro inteiro(m, m.em(1f), equipamento, c, caminho(m))
            cenario(m, lerp(c.fundo, c.tinta, 0.16f))
            // Quando o fim esconde os braços na frente do corpo, o começo diz mais.
            pessoa(m, if ((m.fim["lb"]?.first() ?: 1f) < 0f) m.ini else m.fim, equipamento, c.tinta, lerp(c.tinta, c.fundo, 0.5f), c.fundo)
        }
    }
}

/** O movimento desenhado: claro é o começo, escuro é o fim, e a linha verde é o caminho do peso. Repete três vezes e para. */
@Composable
fun Figura(figura: String, equipamento: Equipamento, modifier: Modifier = Modifier) {
    val c = LocalCores.current
    val m = remember(figura) { movimento(figura) }
    val caminho = remember(m) { caminho(m) }
    val instante = remember { Animatable(1f) }
    var vez by remember { mutableIntStateOf(0) }
    LaunchedEffect(vez) {
        repeat(3) {
            instante.animateTo(0f, tween(800, if (it == 0) 500 else 250))
            instante.animateTo(1f, tween(1000, 150))
        }
    }
    Canvas(modifier.clip(RoundedCornerShape(24.dp)).clickable(onClickLabel = "Repetir o movimento") { vez++ }.semantics { contentDescription = "Desenho do movimento" }) {
        val v = m.em(instante.value)
        quadro(m) { inteiro(m, v, equipamento, c, caminho) }
    }
}

/** O desenho e as três frases. Exercício criado por você não tem. */
@Composable
fun Passos(x: Exercicio) {
    val como = COMO_FAZER[x.id] ?: return
    Column(verticalArrangement = Arrangement.spacedBy(14.dp)) {
        Figura(como.figura, x.equipamento, Modifier.fillMaxWidth().height(270.dp))
        como.passos.forEachIndexed { i, frase ->
            Row(Modifier.fillMaxWidth(), Arrangement.spacedBy(16.dp), Alignment.Top) {
                Texto("${i + 1}", 16, FontWeight.SemiBold, LocalCores.current.verde, Modifier.widthIn(min = 12.dp))
                Texto(frase, 16)
            }
        }
    }
}

@Composable
fun FolhaComoFazer(x: Exercicio, fechar: () -> Unit) = Folha(fechar) {
    Texto(x.nome, 24, FontWeight.SemiBold, modifier = Modifier.padding(bottom = 12.dp))
    Passos(x)
    Spacer(Modifier.height(12.dp))
}
