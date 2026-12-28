# Streak: como o app vai funcionar

Proposta de como o app vai funcionar. Escrita em 27/12/2026 e atualizada em 28/12/2026, na versão 0.7. As decisões tomadas estão no fim.

## 1. Regras do produto

1. **Nada entra sem a pessoa escolher.** Treino pronto por nível, visto antes de usar, ou montado por ela com o app ensinando.
2. **Registrar uma série leva um toque.**
3. **Funciona sem internet.** A conta é opcional e serve para backup e troca de aparelho.
4. **Tudo interligado.** O que você faz numa tela atualiza as outras.
5. **Histórico não muda sozinho.** Editar ou apagar um treino não altera o que já foi feito.
6. **Uma tarefa por tela.** Cada tela responde a uma pergunta; o resto fica a um toque.

## 2. Como os apps conhecidos funcionam

- **Hevy:** rotinas reutilizáveis organizadas em pastas; também dá para começar um treino vazio e depois salvar como rotina. Na tela de treino aparece o que você fez da última vez, na mesma rotina ou em qualquer uma.
- **Strong:** modelos de treino (3 no grátis), série marcada como aquecimento, drop-set ou falha, esforço de 6 a 10, descanso que dispara sozinho. Calculadoras de anilhas e aquecimento são pagas.
- **MFIT:** o personal monta a ficha, o aluno executa, com vídeo do exercício e histórico de carga.

## 3. Como o treino se organiza

```
Programa (a divisão)  →  Treino (A, B, C…)  →  Bloco (exercício ou bi-set)  →  Série
```

### Divisões

Ao criar um programa, você escolhe a divisão e o app cria as letras **vazias**.

| Divisão | Dias na semana | Exemplo comum (só como referência) |
|---|---|---|
| AB | 2 a 4 | superior / inferior |
| ABC | 3 | peito, ombro, tríceps / costas, bíceps / pernas, abdômen |
| ABC 2× | 6 | o ABC duas vezes |
| ABCD | 4 | peito, tríceps / costas, bíceps / pernas / ombros |
| ABCDE | 5 | peito / costas / pernas / ombros / braços |
| Full body | 2 a 3 | o corpo todo em cada dia |
| Push, pull, legs | 3 a 6 | empurrar / puxar / pernas |
| Livre | qualquer | você dá os nomes |

### Dias de cada treino (decidido: dias fixos)

Cada letra fica presa a dias da semana. O app **sugere** os dias conforme a divisão e você troca o que quiser. Um treino pode ter mais de um dia; os dias sem treino são de descanso.

| Divisão | Sugestão do app |
|---|---|
| AB (4 dias) | seg A, ter B, qui A, sex B |
| ABC | seg A, qua B, sex C |
| ABC 2× | seg A, ter B, qua C, qui A, sex B, sáb C |
| ABCD | seg A, ter B, qui C, sex D |
| ABCDE | seg A, ter B, qua C, qui D, sex E |
| Full body | seg, qua, sex |
| Push, pull, legs (6 dias) | seg push, ter pull, qua legs, qui push, sex pull, sáb legs |

- **Hoje** mostra o treino do dia da semana, ou "Descanso", com a opção de treinar mesmo assim.
- **Faltou num dia:** o app oferece fazer o treino depois, sem mudar os dias.

### Séries e métodos

- **Tipo de série:** aquecimento, normal, até a falha, pirâmide, drop-set, rest-pause. Aquecimento não conta para recorde nem volume.
- **Agrupamento:** bi-set e tri-set (exercícios seguidos, descanso só no fim).
- **Atalhos de montagem:** pirâmide, GVT (10×10), FST-7 (7 séries com 45 s). São só jeitos rápidos de preencher as séries, em "Montar séries".
- **Por exercício:** faixa de repetições, descanso próprio, cadência, anotação e esforço (quantas repetições sobraram).

## 4. Telas

Três abas: **Hoje, Treinos, Evolução**. As configurações ficam na engrenagem da Hoje. Os desenhos aprovados estão em [`prototipos/`](prototipos/).

```mermaid
flowchart LR
  Hoje --> Andamento[Treino em andamento] --> Resumo --> Evolução
  Hoje --> Livre[Treino livre] --> Andamento
  Hoje --> Configurações --> Conta
  Hoje --> Água
  Treinos --> Treino --> Editor[Editor do treino] --> Buscar[Buscar exercício] --> Detalhe[Detalhe do exercício]
  Treinos --> Programa[Ajustes do programa]
  Treino --> Andamento
  Evolução --> Historico[Histórico] --> Sessao[Treino feito]
  Evolução --> Detalhe
  Evolução --> Corpo[Seu corpo]
```

| Tela | O que mostra | O que dá para fazer |
|---|---|---|
| Entrada e recepção (uma vez) | A logo e, depois, uma pergunta por tela (seção 5) | Entrar com Google ou continuar sem conta; responder ou pular |
| Hoje, vazia | Convite para montar | Criar programa, treino livre |
| Hoje | Treino do dia ou descanso, e a semana em sete pontos | Começar; em "Outro treino", trocar, treinar livre ou pular |
| Treinos | Os treinos do programa em uso | Abrir um treino, criar outro, trocar de programa |
| Ajustes do programa | Nome e situação | Aceitar os dias sugeridos, duplicar, arquivar |
| Treino | Os dias da semana e os exercícios | Começar, editar, trocar os dias, mudar a ordem, duplicar, apagar |
| Editor do treino | Exercícios, séries, descanso | Juntar em bi-set, reordenar, montar pirâmide, 10 × 10 ou FST-7 |
| Buscar exercício | Lista com filtro por músculo e equipamento | Escolher vários, criar o seu |
| Detalhe do exercício | Como fazer, histórico, recorde, gráfico | Anotar, editar o que você criou |
| Treino em andamento | O exercício, a série atual, carga e repetições, última vez ou descanso | Marcar a série; tocar na carga mostra as anilhas; nos três pontos, trocar ou incluir exercício, tipo da série, aquecimento, como fazer, esforço, desfazer, terminar |
| Resumo | Duração, carga total, séries, recordes | Salvar mudanças no treino, anotar |
| Evolução | A linha de um exercício | Trocar de exercício, abrir o recorde, o histórico e os músculos da semana |
| Histórico | Semanas seguidas e calendário dos treinos | Abrir, corrigir, apagar, comparar períodos |
| Seu corpo | O peso ou uma medida, com a linha e o que já foi anotado | Anotar, corrigir, apagar, trocar de medida |
| Água | Quanto já bebeu, com o peso do prumo enchendo, a meta e a semana | Somar copo ou garrafa, desfazer, mudar a meta, ligar o lembrete |
| Configurações | Perfil, treino, app e dados, em lista | Mudar o perfil, o descanso padrão e a aparência, pedir o esforço, pôr o treino do dia na tela inicial, a conta, salvar e trazer um arquivo; depois, kg ou lb e apagar tudo |

**Mais adiante:** fotos do corpo e estimativa de carga máxima.

### O que se liga a quê

Ao **terminar um treino**, de uma vez só: entra no histórico, atualiza Hoje, marca o dia na semana, atualiza a sequência, recalcula recordes e gráficos e muda a próxima sugestão de carga.

## 5. Perfil e água

### Perfil

Perguntado na primeira abertura, em passos curtos. Tudo pode ser pulado e mudado depois em **Configurações**. O perfil não cria treino sozinho.

| Pergunta | Opções | Serve para |
|---|---|---|
| Objetivo | ganhar massa, perder gordura, ganhar força, saúde | Sugerir a faixa de repetições |
| Como você se vê | magro, falso magro, acima do peso, não sei | Ajustar textos e o que acompanhar |
| Peso e altura | kg e cm | Meta de água, IMC, evolução do peso |

O app **pergunta** o tipo de corpo em vez de deduzir: o IMC (peso dividido pela altura ao quadrado) não separa músculo de gordura, então não identifica o falso magro. Cintura e percentual de gordura, nas medidas, ajudam.

### Água

- **Meta do dia:** peso × 35 ml. Com 70 kg, cerca de 2,5 L. Sem o peso, 2 L. Dá para aumentar, nunca para menos que a estimativa do dia.
- **Dia de treino:** a estimativa soma 500 ml.
- **Registro:** um toque em copo (250 ml) ou garrafa (500 ml), com o tamanho ajustável na engrenagem da página, e opção de desfazer. Zera a cada dia.
- **Onde fica:** página própria, aberta pela gota no alto da Hoje.
- **Lembretes:** opcionais, de 1 em 1 a 4 em 4 horas, das 9h às 21h, e param quando a meta é cumprida. A permissão só é pedida quando você liga.

Os 35 ml por kg são uma regra prática, não uma diretriz oficial: a busca indicou que o parecer europeu (EFSA, 2010) fala em 25 a 35 ml por kg, mas não consegui abrir o documento. Os 500 ml do treino também não têm fonte oficial conferida. O app deve dizer que é uma estimativa e que quem tem problema de rim ou coração segue o médico.

## 6. Back-end

### Recomendação: banco no celular + Firebase

```
Telas  →  banco no aparelho (Room)  ⇄  sincronização  ⇄  Firebase (Auth + Firestore)
```

- O celular é a fonte principal; o app nunca espera a internet.
- A nuvem guarda uma cópia por usuário, e cada um só acessa a sua.
- O celular guarda o que ele e a conta tinham em comum na última cópia. Comparando com ela, de cada registro vale o lado que mudou, e a exclusão chega aos outros aparelhos sem precisar de marca. Se os dois mudaram, vale o do celular que está salvando; o que um apagou e o outro mudou fica.
- A cópia sobe com o app aberto: ao entrar, ao voltar e a cada mudança, com 5 segundos entre uma vez e outra. Sem internet, tenta de novo a cada 30 segundos.
- É um documento por conta, compactado. O limite do Firestore é 1 MB.
- No primeiro login, os dados do aparelho são unidos aos da conta, sem sobrescrever.
- Fotos ficam só no aparelho.

| Opção | A favor | Contra |
|---|---|---|
| **Firebase** (recomendo) | Você já usa na Garagem; funciona offline de fábrica; sem servidor para cuidar | Banco não relacional; arquivos e funções de servidor exigem plano pago |
| Supabase | Banco relacional (Postgres) | Não tem offline próprio, precisa de outra camada (como PowerSync); projeto grátis pausa após uma semana parado |
| Só no aparelho | Mais simples | Perdeu o celular, perdeu o histórico |

**Limites grátis, conferidos nas páginas oficiais:** Firebase, 50 mil usuários por mês, 1 GiB, 50 mil leituras e 20 mil gravações por dia. Supabase, 500 MB, 50 mil usuários e 2 projetos.

### Dados

| Registro | Guarda |
|---|---|
| Exercício | nome, músculo principal e secundários, equipamento, se é seu |
| Programa | nome, divisão, se está ativo |
| Treino | programa, letra, nome, ordem, dias da semana |
| Bloco | treino, ordem, tipo (simples, bi-set, tri-set) |
| Série planejada | bloco, exercício, tipo, faixa de repetições, descanso, cadência |
| Sessão | treino de origem, nome na época, início, fim, anotação |
| Série feita | sessão, exercício, tipo, carga, repetições, esforço, hora |
| Medida | data, peso, circunferências |
| Perfil | objetivo, como se vê, altura, meta de água |
| Água | quantidade, hora |

Todo registro tem identificador próprio.

### Se for para a Play Store

Com conta, o Google exige excluir a conta e os dados dentro do app e também por um link na web. Precisa ainda de política de privacidade e chave de assinatura própria.

## 7. Ordem de construção

| Etapa | Entrega |
|---|---|
| 1. Base | Banco novo, programas com divisões, editor completo, treino livre |
| 2. Treino | Tipos de série, bi-set, descanso por exercício com aviso fora do app, resumo |
| 3. Acompanhamento | Histórico editável, detalhe do exercício, evolução completa, aba Você com o perfil |
| 4. Conta | Login, sincronização, importar e exportar |
| 5. Extras | Água, medidas, calculadoras, Health Connect |

**Etapa 1 pronta na 0.2, etapa 2 na 0.3 e etapa 3 na 0.4.** A 0.5 refez as telas a partir dos desenhos, trocou a aba Você pela recepção e pelas configurações e trouxe a logo nova. A 0.6 trouxe o treino mais vivo, a contagem do descanso na tela bloqueada e a água, da etapa 5. A 0.7 trouxe 121 exercícios com desenho e passos, a cópia que vai e volta, anilhas, aquecimento, atalhos de montagem, esforço, anotação, peso e medidas, lembrete de água, modo escuro e o treino do dia na tela inicial. As séries e os bi-sets ficam dentro do registro do treino. A 0.8 trouxe a conta Google com a cópia na nuvem, da etapa 4.

**Da seção 3, ainda não feito:** cadência.

**Esforço:** é a quantidade de repetições que ainda dava para fazer. Marcar é opcional; sobrando 3 ou mais em todas as séries, a próxima sugestão sobe a carga.

**Da seção 4, ainda não feito:** kg ou lb e apagar tudo.

**Movimento:** a barra, a troca de telas e os botões são animados, quase sempre em menos de 0,3 segundo. No treino, os números rolam, o nome do próximo exercício desliza, a linha do descanso encurta e marcar a série vibra de leve. Ficou para depois:

- No resumo e na evolução: números que contam, gráfico que se desenha e cartões que deslizam ao mudar de ordem.

**Aviso de descanso:** fora do app, a contagem fica numa notificação sem som, na tela bloqueada e, do Android 16 em diante, no alto da tela. O aviso do fim precisa de duas permissões do Android, notificações e alarmes na hora exata. O app só pede durante o descanso, quando você toca no botão. Sem a segunda, o aviso pode atrasar cerca de um minuto.

**Já existia na 0.1:** começar vazio, montar treinos simples, registrar séries, sugestão de carga, descanso de 90 s com o app aberto, gráfico por exercício, sequência e exportação.

## 8. Decisões (27 e 28/12/2026)

| Tema | Decidido |
|---|---|
| Publicação | Construir pensando na Play Store, com conta opcional |
| Dias de treino | Fixos: você escolhe, o app sugere |
| Lista de exercícios | Fica, como catálogo para escolher |
| Modelos prontos | Não por enquanto |
| Personal e aluno | Fica para depois |
| Imagens | Ilustrações próprias no estilo da Prumo |
| Conta e backup | Firebase |
| Perfil | Na primeira abertura, curto e com botão de pular |
| Telas | Minimalistas: uma tarefa por tela, com o resto a um toque. Desenho em imagem antes de programar |
| Entrada | Login com Google, com "Continuar sem conta" |
| Logo | O S com a barra verde, no ícone e na primeira letra do nome |
| Água | Página própria, sem encher a Hoje |
| Aparência | Claro por padrão; no fim da entrada escolhe-se claro, escuro ou igual ao celular; o treino segue o mesmo modo |
| Conta, Play Store e celular real | Só com você presente |
| Falta num dia | O app oferece o treino depois, sem mudar os dias |

## Fontes

- Divisões: [Smart Fit](https://www.smartfit.com.br/news/fitness/treino-abc-o-que-e-e-como-fazer/), [Cia Athletica](https://blog.ciaathletica.com.br/definicao/treinos/divisoes-de-treino/), [Personal por Perto](https://www.personalporperto.com.br/musculacao/divisao-de-treino/)
- Métodos: [Blog Educação Física](https://blogeducacaofisica.com.br/19-metodos-de-treinamento-de-forca/), [Lund Trainers](https://lundtrainers.com.br/artigos/tecnicas-avancadas/). Pirâmide e cadência são conhecimento geral.
- Hevy: [rotinas](https://help.hevyapp.com/hc/en-us/articles/33703513582871-Workouts-vs-Routines-in-Hevy-What-They-Mean-and-How-to-Use-Them), [valores anteriores](https://help.hevyapp.com/hc/en-us/articles/36011896355479-How-to-Use-Previous-Workout-Values-to-Improve-Performance-in-Hevy)
- Strong: [análise de terceiros](https://griptapp.com/compare/strong-app-review)
- MFIT: [App Store](https://apps.apple.com/br/app/mfit-personal/id1283273690)
- [Preços do Firebase](https://firebase.google.com/pricing), [offline no Firestore](https://firebase.google.com/docs/firestore/manage-data/enable-offline), [preços do Supabase](https://supabase.com/pricing)
- Água: [regra dos 35 ml por kg](https://www.calcdragon.com/learn/water-intake-calculator-explained)
- [Exclusão de conta no Google Play](https://support.google.com/googleplay/android-developer/answer/13327111?hl=en)
