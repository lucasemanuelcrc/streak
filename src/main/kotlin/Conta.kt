package app.streak

import android.app.Activity
import android.content.Context
import android.util.Log
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.Image
import androidx.compose.foundation.layout.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.credentials.CredentialManager
import androidx.credentials.GetCredentialRequest
import androidx.credentials.exceptions.GetCredentialCancellationException
import androidx.credentials.exceptions.NoCredentialException
import com.google.android.gms.tasks.Task
import com.google.android.libraries.identity.googleid.GetSignInWithGoogleOption
import com.google.android.libraries.identity.googleid.GoogleIdTokenCredential
import com.google.firebase.FirebaseApp
import com.google.firebase.FirebaseNetworkException
import com.google.firebase.auth.AuthCredential
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.auth.FirebaseAuthException
import com.google.firebase.auth.FirebaseAuthInvalidUserException
import com.google.firebase.auth.FirebaseUser
import com.google.firebase.auth.GoogleAuthProvider
import com.google.firebase.firestore.Blob
import com.google.firebase.firestore.FieldValue
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.FirebaseFirestoreException
import com.google.firebase.firestore.FirebaseFirestoreException.Code
import com.google.firebase.firestore.FirebaseFirestoreSettings
import com.google.firebase.firestore.MemoryCacheSettings
import com.google.firebase.firestore.Source
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.conflate
import kotlinx.coroutines.flow.distinctUntilChangedBy
import kotlinx.coroutines.suspendCancellableCoroutine
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import kotlinx.coroutines.withTimeoutOrNull
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId
import kotlin.coroutines.cancellation.CancellationException
import kotlin.coroutines.resume

private const val SEM_INTERNET = "Sem internet agora. Tente de novo quando ela voltar."

/** Espera a internet responder, mas não para sempre. */
private suspend fun <T> Task<T>.esperar(): T {
    withTimeoutOrNull(20_000) { suspendCancellableCoroutine<Unit> { c -> addOnCompleteListener { c.resume(Unit) } } } ?: throw FirebaseNetworkException("prazo")
    exception?.let { throw it }
    return result
}

/** A conta Google e a cópia dela no Firestore. O celular continua sendo a fonte principal: nada no app espera por isto. */
object Nuvem {
    /** Falso quando o app foi compilado sem o google-services.json. */
    var ligada = false
        private set
    var conta by mutableStateOf<FirebaseUser?>(null)
        private set

    /** Entrando ou apagando a conta. */
    var ocupada by mutableStateOf(false)
        private set

    /** Por que a última cópia não subiu; vazio quando deu certo. */
    var falha by mutableStateOf("")
        private set
    private var voltas by mutableIntStateOf(0)
    private val trava = Mutex()

    private val auth by lazy { FirebaseAuth.getInstance() }
    private val banco by lazy {
        // Só na memória: a cópia que fica no celular é a do Room.
        FirebaseFirestore.getInstance().apply { firestoreSettings = FirebaseFirestoreSettings.Builder().setLocalCacheSettings(MemoryCacheSettings.newBuilder().build()).build() }
    }

    // shortcut: um documento por conta, que aceita até 1 MB, ou décadas de treino compactado; dividir por ano se um dia passar disso.
    private fun documento(uid: String) = banco.collection("copias").document(uid)

    fun ligar(context: Context) {
        if (ligada || FirebaseApp.getApps(context).isEmpty()) return
        ligada = true
        conta = auth.currentUser
        auth.addAuthStateListener { conta = it.currentUser }
    }

    /** Você voltou para o app: outro celular pode ter mudado a cópia. */
    fun voltar() { voltas++ }

    /** Abre a janela do Google para você escolher a conta. */
    private suspend fun prova(tela: Activity): AuthCredential {
        val google = GetSignInWithGoogleOption.Builder(tela.getString(R.string.default_web_client_id)).build()
        val escolhida = CredentialManager.create(tela).getCredential(tela, GetCredentialRequest.Builder().addCredentialOption(google).build()).credential
        return GoogleAuthProvider.getCredential(GoogleIdTokenCredential.createFrom(escolhida.data).idToken, null)
    }

    suspend fun entrar(tela: Activity) {
        auth.signInWithCredential(prova(tela)).esperar()
        conta = auth.currentUser
    }

    fun sair() {
        auth.signOut()
        conta = null
        falha = ""
    }

    /** Apaga a cópia e a conta do Streak. O Google confirma antes que é você. */
    suspend fun apagar(tela: Activity) {
        val prova = prova(tela)
        trava.withLock {
            val eu = auth.currentUser ?: return
            eu.reauthenticate(prova).esperar()
            banco.runTransaction { it.delete(documento(eu.uid)) }.esperar()
            eu.delete().esperar()
        }
        sair()
    }

    /** O que está guardado na conta, ou nulo se ela ainda não tem cópia. */
    suspend fun ler(): Estado? {
        val doc = documento(auth.currentUser!!.uid).get(Source.SERVER).esperar()
        val dados = doc.getBlob("dados")?.toBytes() ?: return null
        return withContext(Dispatchers.Default) { abrir(dados) }.copy(copia = Copia(doc.id, dados, doc.getTimestamp("salvoEm")!!.toDate().time))
    }

    /** Junta a cópia da conta com o que está [aqui] e guarda o resultado nela. Numa transação, para dois celulares não se atropelarem. */
    private suspend fun sincronizar(aqui: Estado): Estado = trava.withLock {
        val uid = auth.currentUser?.uid ?: return aqui
        banco.runTransaction { t ->
            val la = t.get(documento(uid)).getBlob("dados")?.let { abrir(it.toBytes()) }
            val base = aqui.copia?.takeIf { it.uid == uid }?.let { abrir(it.dados) } ?: Estado()
            val junto = if (la == null) aqui else conciliar(base, aqui, la)
            val dados = junto.fechar()
            if (la == null || !junto.igual(la)) t.set(documento(uid), mapOf("dados" to Blob.fromBytes(dados), "salvoEm" to FieldValue.serverTimestamp()))
            junto.copy(copia = Copia(uid, dados, System.currentTimeMillis()))
        }.esperar()
    }

    /** Mantém a cópia em dia enquanto o app está aberto: ao entrar, ao voltar e a cada mudança, com uma pausa entre uma vez e outra. */
    suspend fun manter(estado: () -> Estado, mudar: (Estado) -> Unit) = snapshotFlow { voltas to estado() }
        .distinctUntilChangedBy { (volta, e) -> volta to e.copy(andamento = null, copia = null) }.conflate().collect {
            do {
                val aqui = estado()
                falha = try {
                    val junto = sincronizar(aqui)
                    // O que você fez enquanto a internet respondia continua valendo.
                    estado().let { mudar(if (it === aqui) junto else conciliar(aqui, it, junto).copy(copia = junto.copia)) }
                    ""
                } catch (e: Exception) {
                    motivo(e)
                }
                delay(if (falha == SEM_INTERNET) 30_000 else 5_000)
            } while (falha == SEM_INTERNET)
        }

    /** Uma coisa de cada vez. Devolve o que dizer se não deu; desistir na janela do Google não é erro. */
    suspend fun tentar(acao: suspend () -> Unit): String {
        if (ocupada) return ""
        ocupada = true
        return try {
            acao()
            ""
        } catch (_: GetCredentialCancellationException) {
            ""
        } catch (e: Exception) {
            motivo(e)
        } finally {
            ocupada = false
        }
    }

    private fun motivo(e: Exception): String {
        if (e is CancellationException) throw e
        Log.w("Streak", "conta", e)
        val codigo = (e as? FirebaseFirestoreException)?.code
        return when {
            e.message == MAIS_NOVA -> MAIS_NOVA
            e is FirebaseNetworkException || codigo == Code.UNAVAILABLE -> SEM_INTERNET
            e is NoCredentialException -> "Não achei uma conta Google neste celular."
            e is FirebaseAuthException && e.errorCode == "ERROR_USER_MISMATCH" -> "Escolha a mesma conta que está no Streak."
            e is FirebaseAuthInvalidUserException || codigo == Code.UNAUTHENTICATED || codigo == Code.PERMISSION_DENIED -> "Esta conta parou de responder. Saia e entre de novo."
            else -> "Não deu certo agora. Tente de novo daqui a pouco."
        }
    }

    /** O recado da cópia que sobe sozinha: sem internet, você não precisa fazer nada. */
    val aviso get() = if (falha == SEM_INTERNET) "Sem internet agora. A cópia sobe sozinha quando ela voltar." else falha
}

/** "hoje", "ontem" ou "em 12 de dez." */
private fun quandoFoi(quando: Long): String {
    val hoje = LocalDate.now()
    return when (val dia = Instant.ofEpochMilli(quando).atZone(ZoneId.systemDefault()).toLocalDate()) {
        hoje -> "hoje"
        hoje.minusDays(1) -> "ontem"
        else -> "em ${data(dia)}"
    }
}

/** "3 treinos e 12 dias de histórico" */
fun Estado.tamanho() = "${quantos(treinos.size, "treino", "treinos")} e ${quantos(sessoes.distinctBy { it.dia }.size, "dia", "dias")} de histórico"

@Composable
fun Google() = Image(painterResource(R.drawable.google), null, Modifier.size(20.dp))

/** Quem entra numa conta que já tem cópia escolhe se traz ou começa do zero. */
@Composable
fun Achados(la: Estado, trazer: () -> Unit, doZero: () -> Unit, voltar: () -> Unit) = PaginaCheia(fio = true) { altura ->
    var confirmando by rememberSaveable { mutableStateOf(false) }
    BackHandler(onBack = voltar)
    Rolavel {
        Prumo(altura * 0.24f, altura * 0.14f, Modifier.fillMaxWidth())
        Column(Modifier.fillMaxWidth().padding(vertical = altura * 0.06f), Arrangement.spacedBy(16.dp), Alignment.CenterHorizontally) {
            Texto("Achamos os seus treinos", 38, FontWeight.SemiBold, centro = true)
            Texto("${la.tamanho()}, salvos ${quandoFoi(la.copia!!.quando)}", 16, cor = LocalCores.current.fraca, centro = true)
        }
    }
    Botao("Trazer para este celular", aoTocar = trazer)
    Toque("Começar do zero") { confirmando = true }
    if (confirmando) Confirmar("Começar do zero", "Apagar e começar", { confirmando = false }, "A cópia que está na nuvem será apagada, com ${la.tamanho()}. Não dá para desfazer.", aoConfirmar = doZero)
}

/** A conta em Configurações. [salva] é quando a cópia ficou em dia pela última vez. */
@Composable
fun SecaoDaConta(salva: Long?, falta: Boolean, entrar: () -> Unit, responder: () -> Unit, apagar: () -> Unit) {
    var aberta by rememberSaveable { mutableStateOf("") }
    val fechar = { aberta = "" }
    val conta = Nuvem.conta
    Spacer(Modifier.height(16.dp))
    Etiqueta("conta")
    Column {
        if (conta == null) Linha("Entrar com Google", if (Nuvem.ocupada) "Entrando…" else "", "Guarda na nuvem uma cópia dos seus dados", seta = false, antes = { Google() }, aoTocar = entrar)
        else {
            if (falta) Linha("Cópia na nuvem", "Falta o seu sim", aoTocar = responder)
            else Linha("Cópia na nuvem", if (Nuvem.falha.isNotEmpty()) "Não subiu" else salva?.let { "Salva ${quandoFoi(it)}" } ?: "Salvando…") { aberta = "copia" }
            Linha("Sair ou apagar a conta", if (Nuvem.ocupada) "Apagando…" else "") { aberta = "sair" }
        }
    }
    @Composable
    fun topo(titulo: String) {
        Texto(titulo, 22, FontWeight.SemiBold)
        Texto(conta?.email.orEmpty(), cor = LocalCores.current.fraca, modifier = Modifier.padding(top = 4.dp, bottom = 16.dp))
    }
    if (conta != null) when (aberta) {
        "copia" -> Folha(fechar) {
            topo("Cópia na nuvem")
            Texto(Nuvem.aviso.ifEmpty { "Sobe sozinha a cada mudança. Para ter os mesmos treinos em outro celular, entre nele com esta conta." })
        }
        "sair" -> Folha(fechar) { escolher ->
            topo("Sua conta")
            Linha("Sair", detalhe = "Os treinos continuam neste celular", seta = false) { escolher { Nuvem.sair() } }
            Linha("Apagar a conta", detalhe = "Apaga também a cópia na nuvem", seta = false) { aberta = "apagar" }
        }
        "apagar" -> Confirmar("Apagar a conta", "Apagar", fechar, "A cópia na nuvem e a sua conta no Streak serão apagadas. Os treinos continuam neste celular, e a sua conta Google não muda.", aoConfirmar = apagar)
    }
}
