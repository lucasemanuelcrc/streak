// Gera os SVGs, os PNGs e os desenhos do app (ícone e nome). Uso: node marca/gerar.mjs
import { writeFileSync, mkdtempSync, rmSync } from 'node:fs'
import { execFileSync } from 'node:child_process'
import { fileURLToPath, pathToFileURL } from 'node:url'
import { tmpdir } from 'node:os'
import { join } from 'node:path'

const aqui = fileURLToPath(new URL('.', import.meta.url))
const EDGE = 'C:/Program Files (x86)/Microsoft/Edge/Application/msedge.exe'

// As mesmas cores do app.
const TINTA = '#0B1410', LASER = '#10C97F', BRANCO = '#FFFFFF'

// Contornos da Sora em negrito (licencas/Sora-OFL.txt): largura e desenho, com a base em y = 0.
const letras = {
  k: [639, 'M458.5 0L286 -255.8L208.5 -255.8L431.8 -547.5L599.5 -547.5L390.3 -275.5L392 -354.3L638.5 0L458.5 0zM72.5 0L72.5 -730L233 -730L233 0L72.5 0z'],
  r: [421, 'M72.5 0L72.5 -547.5L199.5 -547.5L199.5 -312.5L197 -312.5C197 -390 213.4 -449.8 246.3 -491.9C279.1 -534 326.8 -555 389.5 -555L410.5 -555L410.5 -416.5L370.5 -416.5C326.7 -416.5 292.8 -404.7 268.9 -381.1C245 -357.5 233 -323.6 233 -279.3L233 0L72.5 0z'],
  t: [434, 'M321.8 7.5C266.8 7.5 222.3 0.6 188.3 -13.3C154.3 -27.1 129.3 -50.2 113.4 -82.6C97.5 -115 89.5 -158.9 89.5 -214.3L90.3 -696L239.3 -696L238.5 -207.5C238.5 -181.8 245.3 -162.2 259 -148.5C272.7 -134.8 292.3 -128 318 -128L398.5 -128L398.5 7.5L321.8 7.5zM6.5 -430.5L6.5 -547.5L398.5 -547.5L398.5 -430.5L6.5 -430.5z'],
  a: [594, 'M403.8 0L403.8 -161.5L377.3 -161.5L377.3 -337.5C377.3 -365.7 370.5 -386.7 357 -400.6C343.5 -414.5 322.2 -421.5 293 -421.5C278.3 -421.5 259 -421.2 235 -420.5C211 -419.8 186.3 -418.9 160.8 -417.8C135.3 -416.6 112.2 -415.3 91.5 -414L91.5 -549C107.2 -550.3 125.3 -551.6 145.9 -552.9C166.5 -554.1 187.8 -555 209.9 -555.6C232 -556.2 252.5 -556.5 271.5 -556.5C327.7 -556.5 375 -548.6 413.4 -532.9C451.8 -517.1 481 -493.1 500.9 -460.8C520.8 -428.4 530.8 -386.8 530.8 -335.8L530.8 0L403.8 0zM228.8 14C189.8 14 155.4 7 125.6 -6.9C95.9 -20.8 72.7 -40.9 56 -67.1C39.3 -93.4 31 -124.8 31 -161.5C31 -202 41.4 -235 62.1 -260.6C82.9 -286.2 111.8 -305.1 149 -317.4C186.2 -329.6 229.3 -335.8 278.3 -335.8L394.8 -335.8L394.8 -247.3L277.3 -247.3C249.1 -247.3 227.4 -240.3 212.3 -226.4C197.1 -212.5 189.5 -194.1 189.5 -171.3C189.5 -148.9 197.1 -130.9 212.3 -117.1C227.4 -103.4 249.1 -96.5 277.3 -96.5C294.9 -96.5 311 -99.7 325.4 -106C339.8 -112.3 351.7 -123.2 361.1 -138.6C370.5 -154 375.9 -175.3 377.3 -202.5L415.3 -163C411.9 -125 402.8 -92.9 387.8 -66.8C372.8 -40.6 352.1 -20.6 325.8 -6.8C299.4 7.1 267.1 14 228.8 14z'],
  e: [624, 'M323.5 19.5C276.8 19.5 235.8 11.5 200.3 -4.5C164.8 -20.5 135.1 -42 111.3 -69.1C87.4 -96.2 69.3 -126.6 57 -160.3C44.7 -193.9 38.5 -228.5 38.5 -264L38.5 -283.5C38.5 -320.2 44.7 -355.5 57 -389.4C69.3 -423.3 87.3 -453.5 110.9 -480.1C134.5 -506.7 163.6 -527.8 198.4 -543.5C233.1 -559.2 272.8 -567 317.5 -567C376.5 -567 426.2 -553.9 466.6 -527.6C507 -501.4 537.8 -467 558.9 -424.4C580 -381.8 590.5 -335.7 590.5 -286L590.5 -231.8L106 -231.8L106 -323.3L494.3 -323.3L441.5 -280.5C441.5 -313.5 436.9 -341.6 427.6 -364.8C418.4 -387.9 404.6 -405.7 386.4 -418C368.1 -430.3 345.2 -436.5 317.5 -436.5C290 -436.5 266.5 -430.2 247 -417.6C227.5 -405 212.7 -386.6 202.6 -362.4C192.5 -338.1 187.5 -308.3 187.5 -273C187.5 -240.5 192.3 -212.1 201.9 -187.8C211.5 -163.4 226.3 -144.5 246.3 -131.1C266.3 -117.7 292 -111 323.5 -111C353 -111 377.2 -116.6 396 -127.8C414.8 -138.9 427.4 -153.1 433.8 -170.3L580.8 -170.3C572.9 -133.1 557.4 -100.2 534.1 -71.5C510.9 -42.8 481.5 -20.5 445.9 -4.5C410.3 11.5 369.5 19.5 323.5 19.5z'],
}

// O S: duas curvas iguais ligadas pela tangente comum, que é a barra. Cabe em 64 × 64, centrado.
const TRACO = 10.5, RAIO = 5.8, VAO = 1.8
const f = (n) => +n.toFixed(2)
function esse() {
  const [ax, ay, bx, by] = [22.5, 15 + RAIO, 41.5, 49 - RAIO]
  const a = Math.atan2(by - ay, bx - ax) - Math.asin((2 * RAIO) / Math.hypot(bx - ax, by - ay))
  const [ux, uy] = [Math.cos(a), Math.sin(a)]
  const fora = RAIO + TRACO / 2, dentro = RAIO - TRACO / 2
  // Ponto a [r] do centro da curva de cima, na direção da barra, andando [d] ao longo dela.
  const p = (r, d = 0) => [ax - uy * r + ux * d, ay + ux * r + uy * d]
  const gira = ([x, y]) => [64 - x, 64 - y]
  const t = (q) => q.map(f).join(' ')
  // Por dentro a quina é reta: o corte da barra encontra o traço de cima.
  const curva = (g) => `M${t(g([49, ay - fora]))}L${t(g([ax, ay - fora]))}A${fora} ${fora} 0 0 0 ${t(g(p(fora)))}L${t(g(p(-dentro / ux)))}L${t(g([49, ay - dentro]))}Z`
  const [c1, c2] = [p(fora, VAO), p(dentro, VAO)]
  return { curvas: curva((q) => q) + curva(gira), barra: `M${t(c1)}L${t(c2)}L${t(gira(c1))}L${t(gira(c2))}Z` }
}
const S = esse()
const simbolo = (tinta, barra = LASER) => `<path fill="${tinta}" d="${S.curvas}"/><path fill="${barra}" d="${S.barra}"/>`

// O nome: o S com a altura do x da Sora e as outras letras um pouco mais juntas que o normal.
const ALTURA_X = 547.5, JUNTAR = 40
const escala = f(ALTURA_X / (34 + TRACO))
let largura = (49 - 11.45) * escala + 38
const resto = [...'treak'].map((l) => {
  const [avanco, d] = letras[l]
  const x = f(largura)
  largura += avanco - JUNTAR
  return [x, d]
})
largura = Math.round(largura + JUNTAR)
const nome = (tinta) => svg(`0 -730 ${largura} 750`, `<g transform="scale(${escala}) translate(-11.45 -54.25)">${simbolo(tinta)}</g><g fill="${tinta}">${resto.map(([x, d]) => `<path transform="translate(${x} 0)" d="${d}"/>`).join('')}</g>`)

const svg = (viewBox, corpo) => `<svg xmlns="http://www.w3.org/2000/svg" viewBox="${viewBox}">${corpo}</svg>\n`
const quadro = (canto) => svg('0 0 64 64', `<rect width="64" height="64" rx="${canto}" fill="${TINTA}"/><g transform="translate(3.2 3.2) scale(.9)">${simbolo(BRANCO)}</g>`)
const arquivos = {
  'streak.svg': nome(TINTA),
  'streak-escuro.svg': nome(BRANCO),
  'simbolo.svg': svg('0 0 64 64', simbolo(TINTA)),
  'simbolo-escuro.svg': svg('0 0 64 64', simbolo(BRANCO)),
  'icone.svg': quadro(14),
}
for (const [n, c] of Object.entries(arquivos)) writeFileSync(join(aqui, n), c)

// Android. Aqui o grupo aumenta primeiro e anda depois; no SVG acima é o contrário.
const res = join(aqui, '../src/main/res/drawable')
const grupo = (x, y, tamanho, ...partes) => `    <group android:translateX="${f(x)}" android:translateY="${f(y)}" android:scaleX="${tamanho}" android:scaleY="${tamanho}">
${partes.map(([cor, d]) => `        <path android:fillColor="${cor}" android:pathData="${d}" />`).join('\n')}
    </group>
`
const vetor = (dpL, dpA, l, a, grupos) => `<vector xmlns:android="http://schemas.android.com/apk/res/android"
    android:width="${dpL}dp" android:height="${dpA}dp" android:viewportWidth="${l}" android:viewportHeight="${a}">
${grupos}</vector>
`
// O nome, para fundo claro e escuro. Com 33dp ele tem a altura do texto de 44sp; diminuir com Modifier.height, sem passar disso.
for (const [n, tinta] of [['nome', TINTA], ['nome_escuro', BRANCO]]) writeFileSync(join(res, `${n}.xml`), vetor(f((33 * largura) / 750), 33, largura, 750,
  grupo(-11.45 * escala, 730 - 54.25 * escala, escala, [tinta, S.curvas], [LASER, S.barra]) + resto.map(([x, d]) => grupo(x, 730, 1, [tinta, d])).join('')))
// O celular recorta o ícone no formato dele, então o fundo vai até a borda e o S fica no meio.
writeFileSync(join(res, 'simbolo.xml'), vetor(108, 108, 108, 108, grupo(23.6, 23.6, 0.95, [BRANCO, S.curvas], [LASER, S.barra])))
writeFileSync(join(res, 'icone.xml'), `<adaptive-icon xmlns:android="http://schemas.android.com/apk/res/android">
    <background><color android:color="${TINTA}" /></background>
    <foreground android:drawable="@drawable/simbolo" />
    <monochrome android:drawable="@drawable/simbolo" />
</adaptive-icon>
`)

const temp = mkdtempSync(join(tmpdir(), 'streak-marca-'))
function png(nomeDoArquivo, corpo, largura, altura) {
  const html = join(temp, 'a.html')
  writeFileSync(html, `<!doctype html><meta charset="utf-8"><style>body{margin:0}svg{display:block;width:${largura}px}</style>${corpo}`)
  execFileSync(EDGE, ['--headless=new', '--disable-gpu', '--hide-scrollbars', '--default-background-color=00000000', `--user-data-dir=${join(temp, 'perfil')}`,
    `--window-size=${largura},${altura}`, `--screenshot=${join(aqui, nomeDoArquivo)}`, pathToFileURL(html).href], { stdio: 'ignore' })
}
png('icone-1024.png', quadro(14), 1024, 1024)
png('icone-loja-512.png', quadro(0), 512, 512) // a loja arredonda os cantos sozinha
png('streak.png', arquivos['streak.svg'], 1600, Math.round((1600 * 750) / largura))
png('streak-escuro.png', arquivos['streak-escuro.svg'], 1600, Math.round((1600 * 750) / largura))
rmSync(temp, { recursive: true, force: true, maxRetries: 5, retryDelay: 200 })
