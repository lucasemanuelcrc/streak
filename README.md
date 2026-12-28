# Streak

Diário de treino de musculação para Android: o que treinar hoje, quanto colocar na barra e se você está evoluindo. Funciona sem internet. Parte da [Prumo](https://github.com/lucasemanuelcrc).

## Recursos da versão 0.4

- Começa vazio: você monta os seus programas
- Divisões AB, ABC, ABC 2×, ABCD, ABCDE, full body, push/pull/legs ou livre
- Dias fixos para cada treino, com sugestão, e aviso do treino que ficou para trás
- Busca de exercícios por nome, músculo e equipamento, e criação dos seus
- Treino livre, montado na hora
- Carga e repetições sugeridas por progressão dupla, com o porquê
- Registro da série em um toque, com o peso descendo pelo fio
- Tipos de série: normal, aquecimento, até a falha, drop-set e rest-pause
- Bi-set e tri-set, com o app alternando os exercícios
- Descanso próprio para cada exercício, com aviso mesmo fora do app
- Resumo no fim do treino, com duração, volume e recordes
- Treino em andamento salvo a cada série
- Histórico em calendário, para abrir, corrigir ou apagar um treino
- Página de cada exercício, com recorde, gráfico, todas as vezes e a sua anotação
- Evolução por período, comparada com o período anterior, volume por semana e séries por músculo
- Perfil opcional: objetivo, como você se vê, peso e altura
- Semanas seguidas de treino
- Exportação dos dados em JSON

Os dados ficam no aparelho.

## Ainda não tem

- Meta e registro de água
- Importar o arquivo exportado
- Imagens dos exercícios

## Compilar

Precisa de JDK 17 ou mais novo, Android SDK 37 e Gradle 9.9.4. Android 9 ou mais novo.

```powershell
gradle testDebugUnitTest assembleDebug
```

O APK sai em `~/.streak-build/outputs/apk/debug/`.

O plano e o protótipo das telas estão em [`docs/`](docs/).

## Dados de teste

O app vem vazio. Para encher o app do emulador com três treinos e um mês de histórico (troca o que estiver salvo nele):

```powershell
node ferramentas/dados-de-teste.js
```

## Créditos

Fonte [Sora](https://github.com/google/fonts/tree/main/ofl/sora), [licença SIL Open Font License](licencas/Sora-OFL.txt).
