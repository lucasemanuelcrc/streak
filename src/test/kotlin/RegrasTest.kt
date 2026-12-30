package app.streak

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertThrows
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.LocalDate

class RegrasTest {
    private val item = Item("Supino reto", min = 8, max = 12)
    private fun series(kg: Double, vararg reps: Int) = reps.map { Serie("Supino reto", kg, it) }

    @Test fun sobeCargaSoQuandoTodasBatemOTopo() {
        assertEquals(62.5 to 8, sugerir(item, 2.5, series(60.0, 12, 12, 12)).let { it.kg to it.reps })
        assertEquals(60.0 to 11, sugerir(item, 2.5, series(60.0, 12, 11, 10)).let { it.kg to it.reps })
        // faltou série: não sobe
        assertEquals(60.0, sugerir(item, 2.5, series(60.0, 12, 12)).kg, 0.0)
        // peso do corpo continua somando repetições
        assertEquals(12, sugerir(item, 0.0, series(0.0, 12, 12, 12)).reps)
        assertEquals(0.0, sugerir(item, 2.5, emptyList()).kg, 0.0)
    }

    @Test fun sequenciaContaSemanasSeguidas() {
        val hoje = LocalDate.of(2026, 12, 29) // terça
        assertEquals(0, sequencia(emptyList(), hoje))
        assertEquals(2, sequencia(listOf(hoje.minusWeeks(1), hoje.minusWeeks(2), hoje.minusWeeks(4)), hoje))
        assertEquals(1, sequencia(listOf(hoje), hoje))
    }

    @Test fun cadaDivisaoSugereDiasSemRepetir() {
        Divisao.entries.forEach {
            assertEquals(it.treinos.size, it.dias.size)
            assertEquals(it.dias.flatten().size, it.dias.flatten().distinct().size)
        }
    }

    @Test fun umDiaPertenceAUmTreinoSoDoPrograma() {
        val t = listOf(Treino(1, 1, "A", 0, bits(listOf(1, 4))), Treino(2, 1, "B", 1), Treino(3, 2, "outro", 0, bit(1)))
        assertEquals(listOf(bit(4), bit(1), bit(1)), alternarDia(t, 2, 1).map { it.dias })
        assertEquals(bit(4), alternarDia(t, 1, 1)[0].dias)
    }

    @Test fun treinoQueFicouParaTras() {
        val segunda = LocalDate.of(2026, 12, 21)
        val quinta = segunda.plusDays(3)
        val programa = Programa(1, "p", Divisao.ABC, segunda)
        val t = listOf(Treino(1, 1, "A", 0, bit(1)), Treino(2, 1, "B", 1, bit(3)), Treino(3, 1, "C", 2, bit(5)))
        fun feito(id: Long, dia: LocalDate) = Sessao(dia.toEpochDay(), dia, id, "", 0, 0, emptyList())

        assertEquals(2L, pendente(t, emptyList(), programa, quinta)!!.first.id)
        // B feito: sobra o A
        assertEquals(1L, pendente(t, listOf(feito(2, quinta)), programa, quinta)!!.first.id)
        assertNull(pendente(t, listOf(feito(1, segunda), feito(2, quinta)), programa, quinta))
        // dispensar um dia mostra o anterior; programa recém-ativado não cobra o passado
        assertEquals(1L, pendente(t, emptyList(), programa.copy(pulados = listOf(segunda.plusDays(2))), quinta)!!.first.id)
        assertNull(pendente(t, emptyList(), programa.copy(desde = quinta), quinta))
        // o treino de hoje não aparece também como atrasado
        assertNull(pendente(listOf(t[0].copy(dias = bits(listOf(1, 4)))), emptyList(), programa, quinta))
    }

    @Test fun gravaSoOQueMudou() {
        val (salvar, apagar) = mudancas(listOf(1 to "a", 2 to "b", 3 to "c"), listOf(1 to "a", 2 to "B", 4 to "d")) { it.first }
        assertEquals(listOf(2 to "B", 4 to "d"), salvar)
        assertEquals(listOf(3 to "c"), apagar)
    }

    @Test fun moverEBuscar() {
        assertEquals(listOf(2, 1, 3), listOf(1, 2, 3).mover(1, 0))
        assertEquals(listOf(1, 2), listOf(1, 2).mover(1, 2))
        assertEquals("triceps frances", semAcento("Tríceps francês"))
        assertEquals(CATALOGO.size, CATALOGO.map { it.id }.distinct().size)
    }

    @Test fun aquecimentoEDropNaoEntramNaProgressao() {
        val dia = LocalDate.of(2026, 12, 21)
        val feitas = listOf(Serie("Supino reto", 30.0, 12, Tipo.AQUECIMENTO)) + series(60.0, 12, 12, 12) + Serie("Supino reto", 47.5, 8, Tipo.DROP)
        val sessao = Sessao(1, dia, 1, "", 0, 0, feitas)
        assertEquals(series(60.0, 12, 12, 12), ultimaVez(listOf(sessao), "Supino reto"))
        val comExtras = item.copy(tipos = listOf(Tipo.AQUECIMENTO, Tipo.NORMAL, Tipo.NORMAL, Tipo.FALHA, Tipo.DROP))
        assertEquals(62.5, sugerir(comExtras, 2.5, ultimaVez(listOf(sessao), "Supino reto")).kg, 0.0)
        assertEquals(60.0 * 36 + 47.5 * 8, volume(feitas), 0.0)
        assertEquals(mapOf(Musculo.PEITO to 3), seriesPorMusculo(listOf(sessao), CATALOGO, dia))
    }

    @Test fun emendaPrecisaDeUmaSerieAntes() {
        val n = Tipo.NORMAL; val a = Tipo.AQUECIMENTO; val d = Tipo.DROP
        assertEquals(listOf(n, d, d, a, n), arrumar(listOf(d, d, d, a, d)))
        assertEquals(listOf(n, n, n, d), item.comTipo(3, d).tipos)
        assertEquals(listOf(n, d, n), item.comTipo(1, d).tipos)
    }

    @Test fun biSetAlternaEDescansaSoNoFimDaVolta() {
        val itens = juntar(listOf(Item("a", List(2) { Tipo.NORMAL }), Item("b", listOf(Tipo.NORMAL, Tipo.DROP, Tipo.NORMAL), descanso = 60), Item("c")), 0)
        val feitas = mutableListOf<Serie>()
        fun faz(i: Int): Pair<Int, Int> { feitas += Serie(itens[i].exercicio, 10.0, 10); return depoisDe(itens, feitas, i) }
        assertEquals(1 to 0, faz(0))
        assertEquals(1 to 0, faz(1)) // drop-set logo em seguida
        assertEquals(0 to 90, faz(1))
        assertEquals(1 to 0, faz(0))
        assertEquals(1 to 90, faz(1)) // bi-set completo: descansa antes do próximo exercício
        assertEquals(2 to 90, faz(2))
        faz(2)
        assertEquals("c", proximoDe(itens, feitas, 2)?.exercicio)
        assertEquals(2 to 0, faz(2)) // acabou o treino
        assertEquals(null, proximoDe(itens, feitas, 2))
        assertEquals("b", proximoDe(itens, feitas.take(1), 0)?.exercicio)
        assertEquals("a", proximoDe(itens, emptyList(), -1)?.exercicio)
        assertEquals(0 to PAUSA_S, depoisDe(listOf(Item("a", listOf(Tipo.NORMAL, Tipo.PAUSA))), listOf(Serie("a", 10.0, 10)), 0))
    }

    @Test fun moverETirarNaoQuebramBiSet() {
        val itens = juntar(listOf(Item("x"), Item("a"), Item("b"), Item("y")), 1)
        fun ids(l: List<Item>) = blocos(l).joinToString(" ") { b -> b.joinToString("+") { it.exercicio } }
        assertEquals("x a+b y", ids(itens))
        assertEquals("a+b x y", ids(moverItem(itens, 0, 1)))
        assertEquals("x b+a y", ids(moverItem(itens, 1, 1)))
        assertEquals("x y a+b", ids(moverItem(itens, 2, 1)))
        assertEquals("x a+b+y", ids(juntar(itens, 2)))
        assertEquals(listOf(0, 0, 0), tirar(itens, 1).map { it.grupo })
    }

    @Test fun recordeSoContraOQueJaExistia() {
        val antes = listOf(Sessao(1, LocalDate.of(2026, 12, 1), 1, "", 0, 0, series(60.0, 10, 8)))
        assertEquals(series(60.0, 11), recordes(series(60.0, 11, 9), antes))
        assertEquals(series(62.5, 8), recordes(series(62.5, 8) + Serie("novo", 10.0, 10), antes))
        assertEquals(emptyList<Serie>(), recordes(series(60.0, 10) + Serie("Supino reto", 80.0, 1, Tipo.AQUECIMENTO), antes))
    }

    @Test fun cargaInicialSegueOTipo() {
        val s = Sugestao(60.0, 9, "")
        assertEquals(30.0 to 12, preparar(item, Tipo.AQUECIMENTO, emptyList(), s))
        assertEquals(60.0 to 9, preparar(item, Tipo.NORMAL, listOf(Serie("Supino reto", 30.0, 12, Tipo.AQUECIMENTO)), s))
        assertEquals(47.5 to 8, preparar(item, Tipo.DROP, series(60.0, 9), s))
        assertEquals(60.0 to 4, preparar(item, Tipo.PAUSA, series(60.0, 9), s))
    }

    @Test fun periodoComparaESomaPorSemana() {
        val hoje = LocalDate.of(2026, 12, 27) // domingo
        fun feito(dia: LocalDate, kg: Double) = Sessao(dia.toEpochDay(), dia, 1, "", 0, 0, series(kg, 10) + Serie("Supino reto", 5.0, 10, Tipo.AQUECIMENTO))
        val s = listOf(feito(hoje, 60.0), feito(hoje.minusDays(6), 50.0), feito(hoje.minusDays(7), 40.0), feito(hoje.minusDays(28), 30.0))
        assertEquals(Balanco(3, 3, 1500.0), balanco(s, hoje.minusDays(27), hoje))
        assertEquals(Balanco(1, 1, 300.0), balanco(s, hoje.minusDays(55), hoje.minusDays(28)))
        // semana vazia aparece com zero; 21/12 é a segunda da semana atual
        assertEquals(listOf(0.0, 400.0, 1100.0), volumePorSemana(s, 3, hoje).map { it.second })
        assertEquals(LocalDate.of(2026, 12, 21), volumePorSemana(s, 3, hoje).last().first)
    }

    @Test fun calendarioComecaNaSegunda() {
        val m = semanasDoMes(LocalDate.of(2026, 12, 1)) // terça
        assertEquals(listOf(null, 1, 2, 3, 4, 5, 6), m[0].map { it?.dayOfMonth })
        assertEquals(listOf(28, 29, 30, 31, null, null, null), m.last().map { it?.dayOfMonth })
        assertEquals(4, semanasDoMes(LocalDate.of(2027, 2, 1)).size)
    }

    @Test fun pesoDoCorpoFalaEmRepeticoes() {
        assertEquals("12 repetições", Serie("Flexão", 0.0, 12).texto())
        assertEquals("62,5 kg × 8", Serie("Supino reto", 62.5, 8).texto())
        val dia = LocalDate.of(2026, 12, 1)
        assertEquals(listOf(dia to 12.0), pontos(listOf(dia to listOf(Serie("Flexão", 0.0, 9), Serie("Flexão", 0.0, 12)))))
        assertEquals(listOf(dia to 60.0), pontos(listOf(dia to series(60.0, 9) + Serie("Supino reto", 80.0, 1, Tipo.AQUECIMENTO))))
        // cargas misturadas: só as séries da maior carga aparecem junto dela
        assertEquals("Última vez: 80 kg × 6", sugerir(item, 2.5, series(80.0, 6) + series(50.0, 12)).porque)
        assertEquals("Última vez: 12, 10 repetições", sugerir(item, 0.0, series(0.0, 12, 10)).porque)
    }

    @Test fun objetivoDefineAFaixaDoExercicioNovo() {
        assertEquals(3 to 6, Estado(perfil = Perfil(Objetivo.FORCA)).novoItem("x").let { it.min to it.max })
        assertEquals(Item("x"), Estado(perfil = Perfil()).novoItem("x"))
        assertEquals("", Estado().comNota("x", "banco 3").comNota("x", " ").notaDe("x"))
        assertEquals(22.9, imc(70.0, 175), 0.05)
    }

    @Test fun copiaVaiEVoltaSemPerderNada() {
        val dia = LocalDate.of(2026, 12, 28)
        val cheio = Estado(
            programas = listOf(Programa(1, "p", Divisao.ABC, dia, ativo = true, pulados = listOf(dia))),
            treinos = listOf(Treino(2, 1, "A", 0, 5, juntar(listOf(Item("Supino reto", listOf(Tipo.AQUECIMENTO, Tipo.NORMAL, Tipo.DROP), 6, 10, 60), Item("u1")), 0))),
            sessoes = listOf(Sessao(3, dia, 2, "A", 10, 20, listOf(Serie("Supino reto", 52.5, 8, Tipo.FALHA, 0)), "dormi mal"), Sessao(4, dia, null, "Treino livre", 30, 40, listOf(Serie("u1", 0.0, 12)))),
            proprios = listOf(Exercicio("Meu", Musculo.COSTAS, 5.0, Equipamento.POLIA, "u1")),
            perfil = Perfil(Objetivo.FORCA, 70.5, 175, 60, 3000, true, 2, Tema.ESCURO, consentiu = dia),
            notas = listOf(Nota("u1", "banco 3", 1.0, 10.0)),
            medidas = listOf(Medida(Parte.PESO, dia, 70.5), Medida(Parte.CINTURA, dia, 82.0)),
            agua = listOf(Agua(dia, listOf(250, 500), 2500)),
        )
        assertEquals(cheio, estadoDe(cheio.paraJson()))
        // o consentimento vai na cópia, mas um arquivo não consente por quem o abre
        assertEquals(cheio.copy(perfil = cheio.perfil!!.copy(consentiu = null)), Estado().trazer(cheio))
        assertEquals(cheio, cheio.trazer(cheio))
        assertEquals(Estado(perfil = Perfil()), estadoDe(Estado(perfil = Perfil()).paraJson()))
        // o que está aqui ganha do que vem no arquivo, e só um programa fica em uso
        val aqui = Estado(listOf(Programa(9, "novo", Divisao.AB, dia, ativo = true)), perfil = Perfil(peso = 80.0), agua = listOf(Agua(dia, listOf(250), 2800)))
        val junto = aqui.trazer(cheio)
        assertEquals(listOf(9L to true, 1L to false), junto.programas.map { it.id to it.ativo })
        assertEquals(80.0 to 250, junto.perfil?.peso to junto.aguaDe(dia))
        assertEquals(2, junto.sessoes.size)
        // arquivo da 0.6, sem o id do treino feito: trazer duas vezes não repete
        val antigo = org.json.JSONObject(cheio.paraJson()).apply { put("versao", 6); getJSONArray("sessoes").let { l -> repeat(l.length()) { l.getJSONObject(it).remove("id") } } }.toString()
        assertEquals(2, cheio.trazer(estadoDe(antigo)).sessoes.size)
        listOf("", "{}", "[]", "oi", """{"versao":99}""").forEach { assertThrows(Exception::class.java) { estadoDe(it) } }
    }

    @Test fun celularENuvemSeJuntamSemPerderNada() {
        val dia = LocalDate.of(2026, 12, 28)
        fun treinos(vararg nomes: Pair<Int, String>) = nomes.map { (id, nome) -> Treino(id.toLong(), 1, nome, 0) }
        fun nomes(e: Estado) = e.treinos.sortedBy { it.id }.map { it.nome }
        val base = Estado(
            treinos = treinos(1 to "a", 2 to "b", 3 to "c", 4 to "d", 5 to "e", 6 to "f", 7 to "g"),
            perfil = Perfil(peso = 70.0, lembrete = 2),
            agua = listOf(Agua(dia, listOf(250), 2500)),
        )
        // aqui: mudou 1, 5 e 6, apagou 2 e 7, criou 8; lá: mudou 3, 5 e 7, apagou 4 e 6, criou 9
        val andamento = Andamento(1, "a", dia, 0, emptyList())
        val aqui = base.copy(treinos = treinos(1 to "a aqui", 3 to "c", 4 to "d", 5 to "e aqui", 6 to "f aqui", 8 to "novo aqui"), perfil = Perfil(peso = 70.0, lembrete = 2, tema = Tema.ESCURO), andamento = andamento)
        val la = base.copy(treinos = treinos(1 to "a", 2 to "b", 3 to "c lá", 5 to "e lá", 7 to "g lá", 9 to "novo lá"), perfil = Perfil(peso = 72.0), agua = emptyList())
        val junto = conciliar(base, aqui, la)
        assertEquals(listOf("a aqui", "c lá", "e aqui", "f aqui", "g lá", "novo aqui", "novo lá"), nomes(junto))
        assertEquals(Perfil(peso = 72.0, tema = Tema.ESCURO), junto.perfil)
        assertEquals(emptyList<Agua>() to andamento, junto.agua to junto.andamento)
        // o outro celular recebe o mesmo, e daí em diante ninguém tem o que gravar
        assertTrue(conciliar(la, la, junto).igual(junto))
        assertTrue(conciliar(junto, junto, junto).igual(junto))
        assertTrue(abrir(junto.fechar()).igual(junto))
        // sem base, soma os dois; com a cópia de lá como base e nada aqui, apaga o que está lá
        assertEquals(9, conciliar(Estado(), aqui, la.copy(treinos = la.treinos.filter { it.id != 5L } + treinos(4 to "d"))).treinos.size)
        assertEquals(emptyList<String>(), nomes(conciliar(la, Estado(perfil = Perfil()), la)))
        // cada lado ligou um programa: vale o daqui, e lá passa a valer o mesmo
        fun programas(ativo: Long) = Estado(programas = (1L..3L).map { Programa(it, "p$it", Divisao.AB, dia, ativo = it == ativo) })
        val ligado = conciliar(programas(1), programas(2), programas(3))
        assertEquals(listOf(2L), ligado.programas.filter { it.ativo }.map { it.id })
        assertEquals(listOf(2L), conciliar(programas(3), programas(3), ligado).programas.filter { it.ativo }.map { it.id })
        assertEquals(listOf(3L), conciliar(programas(1), programas(1), programas(3)).programas.filter { it.ativo }.map { it.id })
    }

    @Test fun todoExercicioTemDesenhoEPassos() {
        assertEquals(CATALOGO.size, COMO_FAZER.size)
        CATALOGO.forEach { x ->
            val como = COMO_FAZER.getValue(x.id)
            assertEquals(x.nome, 3, como.passos.size)
            val m = movimento(como.figura)
            val escala = m.ini["escala"]?.first() ?: 1f
            // o corpo inteiro cabe no quadro durante todo o movimento
            for (i in 0..8) corpos(m.em(i / 8f), m.frente).run { (direito + centro + esquerdo.orEmpty()).values + m.alvo(this) }.forEach {
                val (px, py) = 100 + (it.x - 100) * escala to 98 + (it.y - 98) * escala
                assertTrue("${x.nome}: $px, $py", px in 8f..192f && py in 8f..190f)
            }
        }
    }

    @Test fun cargaSobeNoPassoDoExercicio() {
        // exercício seu com o mesmo id de um do catálogo não aparece duas vezes
        val seu = Exercicio("Supino declinado", Musculo.PEITO)
        assertEquals(listOf(seu), Estado(proprios = listOf(seu)).catalogo.filter { it.id == seu.id })
        val e = Estado(notas = listOf(Nota("Supino reto", "")))
        assertEquals(2.5, e.catalogo.first { it.id == "Supino reto" }.salto, 0.0)
        val mudado = e.comSalto("Supino reto", 5.0).comNota("Supino reto", "banco 3").comNota("Supino reto", "")
        assertEquals(5.0, mudado.catalogo.first { it.id == "Supino reto" }.salto, 0.0)
        assertEquals(22.0 to 8, preparar(Item("a"), Tipo.DROP, listOf(Serie("a", 28.0, 8)), Sugestao(28.0, 8, ""), 2.0))
    }

    @Test fun anilhasDeCadaLado() {
        assertEquals(listOf(20.0, 5.0) to 0.0, anilhas(70.0, 20.0))
        assertEquals(listOf(15.0, 1.25) to 0.0, anilhas(52.5, 20.0))
        assertEquals(listOf(2.5) to 1.0, anilhas(26.0, 20.0))
        assertEquals(emptyList<Double>() to 0.0, anilhas(20.0, 20.0))
        assertEquals(emptyList<Double>() to 0.0, anilhas(10.0, 20.0))
        assertEquals(List(5) { 20.0 } to 0.0, anilhas(220.0, 20.0))
    }

    @Test fun aquecimentoSobeAteACarga() {
        assertEquals(listOf(40.0 to 8, 60.0 to 5, 80.0 to 3), aquecer(3, item, 100.0))
        assertEquals(listOf(20.0 to 8, 32.5 to 3), aquecer(2, item, 40.0, barra = 20.0))
        assertEquals(listOf(15.0 to 12), aquecer(1, item, 15.0, barra = 20.0))
        val i = item.copy(tipos = List(2) { Tipo.AQUECIMENTO } + Tipo.NORMAL)
        val s = Sugestao(100.0, 8, "")
        val feitas = listOf(Serie(i.exercicio, 40.0, 8, Tipo.AQUECIMENTO), Serie(i.exercicio, 80.0, 3, Tipo.AQUECIMENTO))
        assertEquals(listOf(40.0 to 8, 80.0 to 3, 80.0 to 3), (0..2).map { preparar(i, Tipo.AQUECIMENTO, feitas.take(it), s) })
        assertEquals(100.0 to 8, preparar(i, Tipo.NORMAL, feitas, s))
    }

    @Test fun piramideSobeACargaEDesceAsRepeticoes() {
        val i = Modelo.PIRAMIDE.monta(item)
        val feitas = mutableListOf<Serie>()
        repeat(4) { preparar(i, Tipo.PIRAMIDE, feitas, Sugestao(100.0, 6, "")).let { (kg, reps) -> feitas += Serie(i.exercicio, kg, reps, Tipo.PIRAMIDE) } }
        assertEquals(listOf(70.0 to 12, 80.0 to 10, 90.0 to 8, 100.0 to 6), feitas.map { it.kg to it.reps })
        // série além das planejadas repete a última; a primeira vez e o peso do corpo começam do zero
        assertEquals(100.0 to 6, preparar(i, Tipo.PIRAMIDE, feitas, Sugestao(100.0, 6, "")))
        assertEquals(0.0 to 10, preparar(i, Tipo.PIRAMIDE, listOf(Serie(i.exercicio, 0.0, 12, Tipo.PIRAMIDE)), Sugestao(0.0, 6, "")))
        // sobe de carga quando a última série passa duas do mínimo
        assertEquals(100.0, sugerir(i, 2.5, feitas).kg, 0.0)
        assertEquals(102.5, sugerir(i, 2.5, feitas.dropLast(1) + Serie(i.exercicio, 100.0, 8, Tipo.PIRAMIDE)).kg, 0.0)
    }

    @Test fun sobrandoMuitoACargaSobe() {
        val i = item.copy(tipos = List(3) { Tipo.NORMAL }, min = 8, max = 12)
        fun feitas(vararg sobra: Int?) = sobra.map { Serie(i.exercicio, 50.0, 9, sobra = it) }
        assertEquals(52.5, sugerir(i, 2.5, feitas(3, 4, 3)).kg, 0.0)
        assertEquals(50.0, sugerir(i, 2.5, feitas(3, 4, 1)).kg, 0.0)
        assertEquals(50.0, sugerir(i, 2.5, feitas(3, 4, null)).kg, 0.0)
    }

    @Test fun lembreteDeAguaVaiDasNoveAsVinteEUma() {
        fun as_(h: Int, m: Int = 0) = LocalDate.of(2026, 12, 28).atTime(h, m)
        assertEquals(as_(9), proximoLembrete(as_(3), 2))
        assertEquals(as_(11), proximoLembrete(as_(9), 2))
        assertEquals(as_(21), proximoLembrete(as_(20, 59), 4))
        assertEquals(as_(9).plusDays(1), proximoLembrete(as_(21), 1))
    }

    @Test fun pesoAnotadoValeNoPerfil() {
        val d = LocalDate.of(2026, 12, 28)
        val e = Estado().comPerfil(Perfil(peso = 80.0), d.minusDays(7)).comMedida(Medida(Parte.PESO, d, 78.5)).comMedida(Medida(Parte.CINTURA, d, 82.0))
        assertEquals(listOf(80.0, 78.5), e.medidas.filter { it.parte == Parte.PESO }.map { it.valor })
        assertEquals(78.5, e.perfil!!.peso!!, 0.0)
        // anotar um dia antigo não muda o peso de agora; corrigir o mesmo dia não cria outro ponto; apagar volta ao anterior
        assertEquals(78.5, e.comMedida(Medida(Parte.PESO, d.minusDays(3), 79.0)).perfil!!.peso!!, 0.0)
        assertEquals(3, e.comMedida(Medida(Parte.PESO, d, 78.0)).medidas.size)
        assertEquals(80.0, e.semMedida(Medida(Parte.PESO, d, 78.5)).perfil!!.peso!!, 0.0)
        assertEquals(e, e.comPerfil(e.perfil!!, d.plusDays(1)))
        assertEquals("Desceu 0,3 kg em 1 semana", frase(listOf(d.minusDays(7) to 70.4, d to 70.1), "kg"))
        assertEquals("Desceu 1 cm em 1 semana", frase(listOf(d.minusDays(7) to 83.0, d to 82.0), "cm"))
    }

    @Test fun aguaDoDia() {
        assertEquals(listOf(2450, 2950), listOf(false, true).map { metaDeAgua(Perfil(peso = 70.0), it) })
        assertEquals(2500, metaDeAgua(null, treina = true))
        assertEquals(3000, metaDeAgua(Perfil(peso = 70.0, agua = 3000), treina = true))
        assertEquals(2950, metaDeAgua(Perfil(peso = 70.0, agua = 1000), treina = true)) // nunca abaixo da estimativa
        val dia = LocalDate.of(2026, 12, 28)
        val e = Estado(perfil = Perfil(peso = 70.0)).beber(COPO, dia).beber(500, dia)
        assertEquals(listOf(Agua(dia, listOf(250, 500), 2450)), e.agua)
        assertEquals(0, e.aguaDe(dia.plusDays(1))) // zera no dia seguinte
        assertEquals(250, e.semOUltimoCopo(dia).aguaDe(dia))
        assertEquals(emptyList<Agua>(), e.semOUltimoCopo(dia).semOUltimoCopo(dia).semOUltimoCopo(dia).agua)
        // trocar a meta vale para hoje, e não para os dias que passaram
        val dois = e.beber(COPO, dia.plusDays(1)).comMetaDeAgua(3000, dia.plusDays(1))
        assertEquals(listOf(2450, 3000), dois.agua.map { it.meta })
        // dia de treino: vale antes e depois de treinar
        val t = Estado(listOf(Programa(1, "p", Divisao.LIVRE, dia, ativo = true)), listOf(Treino(1, 1, "A", 0, bit(1))))
        assertEquals(2500, t.metaDeAgua(dia))
        assertEquals(2500, t.copy(sessoes = listOf(Sessao(1, dia, 1, "", 0, 0, emptyList()))).metaDeAgua(dia))
        assertEquals(2000, t.metaDeAgua(dia.plusDays(1)))
    }

    @Test fun duracaoEstimada() {
        // 60 + 4 × 40 + 4 × 120 = 700 s; no bi-set, 3 voltas com um descanso só: 60 + 240 + 180 = 480 s
        val sozinho = Item("a", List(4) { Tipo.NORMAL }, descanso = 120)
        val juntos = juntar(listOf(Item("b", descanso = 60), Item("c", descanso = 60)), 0)
        assertEquals(10, minutos(listOf(sozinho)))
        assertEquals(20, minutos(listOf(sozinho) + juntos))
        assertEquals(5, minutos(listOf(Item("d", listOf(Tipo.NORMAL), descanso = 0))))
    }

    @Test fun hojeMostraUmaCoisaSo() {
        val segunda = LocalDate.of(2026, 12, 21)
        val terca = segunda.plusDays(1)
        val p = Programa(1, "p", Divisao.AB, segunda)
        val a = Treino(1, 1, "A", 0, bit(1))
        val b = Treino(2, 1, "B", 1, bit(3))
        val t = listOf(a, b)
        fun feito(id: Long, dia: LocalDate) = Sessao(dia.toEpochDay(), dia, id, "", 0, 0, emptyList())

        assertEquals(Situacao.TREINO to (a to segunda), situacao(t, emptyList(), p, segunda))
        assertEquals(Situacao.FEITO to (b to segunda.plusDays(2)), situacao(t, listOf(feito(1, segunda)), p, segunda))
        assertEquals(Situacao.PULADO to (b to segunda.plusDays(2)), situacao(t, emptyList(), p.copy(pulados = listOf(segunda)), segunda))
        assertEquals(Situacao.DESCANSO to (b to segunda.plusDays(2)), situacao(t, listOf(feito(1, segunda)), p, terca))
        assertEquals(Situacao.ATRASADO to (a to segunda), situacao(t, emptyList(), p, terca))
        // só um dia por semana: o próximo é daqui a sete dias; sem dia nenhum, não há próximo
        assertEquals(Situacao.FEITO to (a to segunda.plusDays(7)), situacao(listOf(a), listOf(feito(1, segunda)), p, segunda))
        assertEquals(Situacao.DESCANSO to null, situacao(listOf(a.copy(dias = 0)), emptyList(), p, segunda))
    }

    @Test fun letraENomeDoTreino() {
        val t = Treino(1, 1, "A · Peito, ombro e tríceps", 2)
        assertEquals("A" to "Peito, ombro e tríceps", t.letra() to t.titulo(CATALOGO))
        // só a letra: diz os músculos, do mais trabalhado para o menos
        val soLetra = t.copy(nome = "B", itens = listOf("Rosca direta", "Puxada frente", "Remada baixa").map { Item(it) })
        assertEquals("B" to "Costas e bíceps", soLetra.letra() to soLetra.titulo(CATALOGO))
        assertEquals("Treino B", soLetra.copy(itens = emptyList()).titulo(CATALOGO))
        assertEquals(listOf("B · Costas e bíceps", t.nome), listOf(soLetra, t).map { it.nomeCompleto(CATALOGO) })
        // sem letra no nome: vale a posição
        listOf("Push", "A volta", "Treino 4").forEach { assertEquals("C" to it, t.copy(nome = it).run { letra() to titulo(CATALOGO) }) }
    }

    @Test fun fraseDaEvolucao() {
        val dia = LocalDate.of(2026, 12, 1)
        fun em(vararg v: Double) = v.mapIndexed { i, x -> dia.plusWeeks(i.toLong()) to x }
        assertEquals("Subiu 2,5 kg em 2 semanas", frase(em(50.0, 50.0, 52.5), "kg"))
        assertEquals("Desceu 1 repetição em 1 semana", frase(em(12.0, 11.0), "repetições"))
        assertEquals("Igual há 1 semana", frase(em(50.0, 50.0), "kg"))
        assertEquals("A linha aparece na próxima vez", frase(em(50.0), "kg"))
        // dois treinos na mesma semana
        assertEquals("Subiu 5 kg em 1 semana", frase(listOf(dia to 50.0, dia.plusDays(2) to 55.0), "kg"))
    }

    @Test fun exercicioNovoUsaODescansoPadrao() {
        assertEquals(90, Estado().novoItem("a").descanso)
        assertEquals(Item("a", min = 3, max = 6, descanso = 150), Estado(perfil = Perfil(Objetivo.FORCA, descanso = 150)).novoItem("a"))
    }
}
