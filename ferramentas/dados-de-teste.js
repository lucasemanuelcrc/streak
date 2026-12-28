// Enche o app do EMULADOR com treinos e um mês de histórico, para testar. O app em si continua vindo vazio.
// Uso: node ferramentas/dados-de-teste.js
// Atenção: troca o que estiver salvo (a versão anterior vai para uma cópia na pasta temporária).
const { execFileSync } = require('child_process')
const fs = require('fs'), os = require('os'), path = require('path')

const APP = 'app.streak.treino'
const adb = path.join(process.env.ANDROID_HOME || path.join(os.homedir(), 'AppData/Local/Android/Sdk'), 'platform-tools/adb')
// -e: só emulador, para nunca mexer num celular de verdade.
const rodar = (args, input) => execFileSync(adb, ['-e', ...args], { input, encoding: 'utf8' })

// [exercício, carga inicial, quanto a carga sobe]
const treinos = [
  { id: 1, nome: 'A · Peito, ombro e tríceps', dia: 1, ex: [['Supino reto', 50, 2.5], ['Supino declinado', 40, 2.5], ['Desenvolvimento', 30, 2.5], ['Elevação lateral', 8, 2], ['Tríceps polia', 25, 2.5]] },
  { id: 2, nome: 'B · Costas e bíceps', dia: 3, ex: [['Puxada frente', 45, 2.5], ['Remada curvada', 40, 2.5], ['Remada baixa', 45, 2.5], ['Rosca direta', 20, 2.5], ['Rosca martelo', 10, 2]] },
  { id: 3, nome: 'C · Pernas e abdômen', dia: 5, ex: [['Agachamento livre', 70, 5], ['Leg press', 140, 10], ['Mesa flexora', 35, 2.5], ['Panturrilha em pé', 60, 5], ['Abdominal', 0, 0]] },
]

// Segunda, quarta e sexta das últimas quatro semanas; hoje fica livre para testar.
const hoje = new Date()
const iso = d => `${d.getFullYear()}-${String(d.getMonth() + 1).padStart(2, '0')}-${String(d.getDate()).padStart(2, '0')}`
const datas = []
for (let atras = 28; atras >= 1; atras--) {
  const d = new Date(hoje.getFullYear(), hoje.getMonth(), hoje.getDate() - atras)
  if (treinos.some(t => t.dia === d.getDay())) datas.push(d)
}

const sessoes = datas.map(d => {
  const t = treinos.find(t => t.dia === d.getDay())
  const anteriores = datas.filter(x => x < d && x.getDay() === d.getDay()).length
  const series = t.ex.flatMap(([e, kg, salto], i) => {
    // A carga sobe na terceira semana. O primeiro exercício fecha o mês no topo (o app sugere subir de novo).
    const reps = i === 0 ? [11, 12, 8, 12][anteriores] : [11, 12, 8, 9][anteriores]
    const base = i === 0 ? kg - salto : kg
    const carga = anteriores < 2 ? base : base + salto
    return [0, 1, 2].map(() => ({ e, kg: carga, r: reps }))
  })
  return { dia: iso(d), treino: t.id, series }
})

// O primeiro exercício tem aquecimento; os dois últimos são um bi-set.
const estado = {
  versao: 1,
  treinos: treinos.map(t => ({ id: t.id, nome: t.nome, dias: 1 << (t.dia - 1), itens: t.ex.map(([e], i) => ({ e, t: i === 0 ? 'ANNN' : 'NNN', min: 8, max: 12, d: i === 0 ? 120 : 60, g: i > 2 ? 1 : 0 })) })),
  sessoes,
  proprios: [{ nome: 'Supino declinado', musculo: 'PEITO', salto: 2.5 }],
}

rodar(['shell', 'am', 'force-stop', APP])
// Guarda uma cópia do banco atual antes de trocar. O -wal tem as últimas gravações.
const banco = ['streak.db', 'streak.db-wal', 'streak.db-shm']
const existe = arq => rodar(['shell', `run-as ${APP} sh -c 'test -f ${arq} && echo sim || true'`]).trim() === 'sim'
if (existe('databases/streak.db')) {
  const copia = fs.mkdtempSync(path.join(os.tmpdir(), 'streak-antes-'))
  for (const nome of banco.filter(n => existe('databases/' + n)))
    fs.writeFileSync(path.join(copia, nome), execFileSync(adb, ['-e', 'exec-out', 'run-as', APP, 'cat', 'databases/' + nome]))
  console.log('Cópia do que havia:', copia)
}
rodar(['shell', 'run-as', APP, 'rm', '-f', ...banco.map(n => 'databases/' + n), 'files/streak.json.importado'])

// O app importa o formato da versão 0.1 quando o banco está vazio.
// shell, e não exec-in: este volta antes de o aparelho terminar de gravar.
rodar(['shell', '-T', `run-as ${APP} sh -c 'mkdir -p files && cat > files/streak.json'`], JSON.stringify(estado))
require('assert').deepStrictEqual(JSON.parse(rodar(['exec-out', 'run-as', APP, 'cat', 'files/streak.json'])), estado)
rodar(['shell', 'am', 'start', '-n', `${APP}/app.streak.MainActivity`])

const limite = Date.now() + 20000
while (!existe('files/streak.json.importado')) {
  if (Date.now() > limite) throw new Error('O app não importou os dados. Ele está na versão 0.3 ou mais nova?')
  Atomics.wait(new Int32Array(new SharedArrayBuffer(4)), 0, 0, 500)
}
console.log(`Pronto: ${estado.treinos.length} treinos e ${sessoes.length} sessões.`)
