<h1>
  <picture>
    <source media="(prefers-color-scheme: dark)" srcset="marca/streak-escuro.svg">
    <img src="marca/streak.svg" alt="Streak" width="240">
  </picture>
</h1>

Diário de treino de musculação para Android: o que treinar hoje, quanto colocar na barra e se você está evoluindo. Funciona sem internet, e a conta é opcional. Parte da [Prumo](https://github.com/lucasemanuelcrc).

## Recursos da versão 0.25

- Uma tarefa por tela: a Hoje mostra o treino do dia e o botão de começar
- Quatro perguntas na primeira abertura, que dá para pular: nome, objetivo, peso e altura e modo de cor
- Apresentação de quatro passos depois da entrada, apontando onde fica cada coisa
- Guia curto no primeiro treino, e a apresentação pode ser revista na Ajuda
- Lembrete na hora que você escolher, só nos dias de treino, com Começar e Hoje não
- Imagem do treino feito ou da sequência de semanas, para compartilhar
- Abertura curta com o logo, telas vazias desenhadas e Ajuda e sobre no perfil
- Treino pronto para 2 a 6 dias por semana: os dias escolhem a divisão e o nível escolhe os exercícios; ou montar o seu com dicas
- Divisões AB, ABC, ABC 2×, ABCD, ABCDE, corpo todo, push/pull/legs ou livre
- Dias fixos para cada treino, com sugestão, e aviso do treino que ficou para trás
- 121 exercícios, cada um com desenho que se mexe e três frases de como fazer
- Exercícios em seis partes do corpo, sem rolar para escolher, com filtro de equipamento
- Busca por nome, músculo ou equipamento, e criação dos seus
- Treino livre, montado na hora
- Carga e repetições sugeridas por progressão dupla, com o porquê e no passo que você escolher para cada exercício
- Anilhas de cada lado da barra e séries de aquecimento já calculadas
- Registro da série em um toque, com o app passando sozinho para o próximo exercício
- Tipos de série: normal, aquecimento, pirâmide, até a falha, drop-set e rest-pause
- Pirâmide, 10 × 10 e FST-7 montados num toque
- Quantas repetições sobraram em cada série, se você quiser marcar
- Bi-set e tri-set, com o app alternando os exercícios
- Descanso próprio para cada exercício, com mais 15 segundos num toque, a contagem na tela bloqueada e aviso no fim
- Resumo no fim do treino, com duração, volume, recordes e a sua anotação
- Treino em andamento salvo a cada série
- O voltar do celular não derruba o treino, e o app pergunta antes de terminar com séries faltando, descartar ou apagar
- Histórico em calendário, para abrir, corrigir ou apagar um treino
- Página de cada exercício, com recorde, gráfico, todas as vezes e a sua anotação
- Evolução da carga em cada exercício, séries por músculo e comparação entre períodos
- Semanas seguidas de treino
- Peso e medidas do corpo ao longo do tempo
- Água do dia, com um toque por copo, meta estimada pelo peso e lembrete opcional
- Água com a meta do dia (dá para aumentar, nunca abaixo da estimativa) e o tamanho do seu copo e da sua garrafa
- Suplementos num lugar só: água, creatina e whey (o whey só para quem usa), com os gramas de cada dose, a semana marcada, a meta de dias e o lembrete com "Tomei" na própria notificação
- Aviso na Hoje quando sai uma versão nova, com o link para baixar (o app pergunta ao GitHub ao ser aberto, e há "Procurar atualização" nas Configurações)
- Constância de creatina e whey na Evolução: o mês no calendário, semanas seguidas, recorde e correção de dias esquecidos
- Começa no claro e pergunta no fim da entrada o modo de cor: claro, escuro ou igual ao celular; o treino segue o mesmo modo
- Treino do dia na tela inicial do celular
- Cópia de todos os dados num arquivo, para guardar e trazer de volta
- Conta Google opcional, para maiores de 18 e com o seu consentimento para os dados de saúde: a cópia sobe sozinha para a nuvem e leva os mesmos treinos para outro celular
- Perfil com nome e foto, opcionais; a foto você posiciona arrastando e aproximando
- Seus dados num lugar só: baixar, ler a [política de privacidade](PRIVACIDADE.md), apagar tudo do celular ou apagar a conta com a cópia da nuvem

Sem conta, os dados ficam só no aparelho.

## Ainda não tem

- Cargas em libras

## Compilar

Precisa de JDK 17 ou mais novo, Android SDK 37 e Gradle 9.9.4. Android 9 ou mais novo.

```powershell
gradle testDebugUnitTest assembleDebug
```

O APK sai em `~/.streak-build/outputs/apk/debug/`.

O plano e os desenhos das telas estão em [`docs/`](docs/); a logo, em [`marca/`](marca/), sai de `node marca/gerar.mjs`.

## Ligar a conta

Sem o arquivo do Firebase o app compila e funciona, só sem a conta. Para ligar:

1. No [console do Firebase](https://console.firebase.google.com), crie um projeto e um app Android com o pacote `app.streak.treino` e o SHA-1 da sua chave de assinatura.
2. Em **Authentication**, ative o **Google**. Só depois baixe o `google-services.json` e coloque na raiz do projeto.
3. Em **Firestore Database**, crie o banco em modo de produção e publique as regras de [`firestore.rules`](firestore.rules).

## Dados de teste

O app vem vazio. Para encher o app do emulador com três treinos e um mês de histórico (troca o que estiver salvo nele):

```powershell
node ferramentas/dados-de-teste.js
```

## Créditos

Fonte [Sora](https://github.com/google/fonts/tree/main/ofl/sora), [licença SIL Open Font License](licencas/Sora-OFL.txt).
