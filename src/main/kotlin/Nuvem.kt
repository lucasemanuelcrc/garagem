package app.prumo.garagem

// A conta Google e a cópia dos registros no Firestore. O celular é a fonte principal: nada no app espera por isto.

import android.app.Activity
import android.content.Context
import android.os.SystemClock
import android.util.Log
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.credentials.ClearCredentialStateRequest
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
import com.google.firebase.auth.FirebaseUser
import com.google.firebase.auth.GoogleAuthProvider
import com.google.firebase.firestore.Blob
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.FirebaseFirestoreException
import com.google.firebase.firestore.FirebaseFirestoreSettings
import com.google.firebase.firestore.MemoryCacheSettings
import com.google.firebase.firestore.Source
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.NonCancellable
import kotlinx.coroutines.suspendCancellableCoroutine
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import kotlinx.coroutines.withTimeoutOrNull
import java.io.ByteArrayOutputStream
import java.security.MessageDigest
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId
import java.util.UUID
import java.util.zip.GZIPInputStream
import java.util.zip.GZIPOutputStream
import kotlin.coroutines.cancellation.CancellationException
import kotlin.coroutines.resume

enum class Rumo { NADA, ALINHAR, SUBIR, TRAZER, PERGUNTAR }

/** Um lado da comparação: o resumo dos dados e quantos registros há. [marca] identifica a versão na nuvem. */
data class Lado(val sinal: String, val registros: Int, val marca: String = "")

/** Sinal de quem escolheu começar do zero: a cópia da nuvem só é trocada quando houver um registro. */
const val DO_ZERO = "zero"

/**
 * O que fazer com a cópia. [marca] é a última versão da nuvem que este celular conheceu e [sinal] o resumo
 * dos dados daquela hora. Nada é trocado sozinho se isso puder sumir com um registro.
 */
fun rumo(aqui: Lado?, nuvem: Lado?, marca: String?, sinal: String?): Rumo {
    if (nuvem == null) return if (aqui == null) Rumo.NADA else Rumo.SUBIR
    val nuvemIgual = nuvem.marca == marca
    if (aqui == null) return if (nuvemIgual) Rumo.NADA else Rumo.PERGUNTAR
    if (aqui.sinal == nuvem.sinal) return if (nuvemIgual && aqui.sinal == sinal) Rumo.NADA else Rumo.ALINHAR
    if (nuvemIgual) return if (aqui.sinal == sinal || (sinal == DO_ZERO && aqui.registros == 0)) Rumo.NADA else Rumo.SUBIR
    return if (aqui.sinal == sinal && nuvem.registros >= aqui.registros) Rumo.TRAZER else Rumo.PERGUNTAR
}

/** Resume os dados, para saber se mudaram. A ordem das listas não conta. */
fun sinalDe(e: Estado): String {
    val ordenado = Estado(e.moto, e.itens.sortedBy { it.id }, e.registros.sortedBy { it.id }, e.documentos.sortedBy { it.id })
    return MessageDigest.getInstance("SHA-256").digest(paraJson(ordenado, 0).toByteArray()).joinToString("") { "%02x".format(it) }
}

/** O que há dos dois lados, para a pessoa escolher. */
class Pergunta(val nuvem: Copia, val aqui: Estado, val marca: String)

const val NAO_SUBIU = "Não subiu"
private const val SEM_INTERNET = "Sem internet agora. Tente de novo quando ela voltar."

/** Espera a internet responder, mas não para sempre. */
private suspend fun <T> Task<T>.esperar(): T {
    withTimeoutOrNull(20_000) { suspendCancellableCoroutine<Unit> { c -> addOnCompleteListener { c.resume(Unit) } } } ?: throw FirebaseNetworkException("prazo")
    exception?.let { throw it }
    return result
}

object Nuvem {
    /** Falso quando o app foi compilado sem o google-services.json. */
    var ligada = false
        private set
    var conta by mutableStateOf<FirebaseUser?>(null)
        private set
    /** Entrando, apagando ou escolhendo entre as cópias. */
    var ocupada by mutableStateOf(false)
        private set
    /** "Salvando…", "Salva hoje" ou "Não subiu". */
    var situacao by mutableStateOf("")
        private set
    var pergunta by mutableStateOf<Pergunta?>(null)
        private set
    /** A pessoa fechou a pergunta: até ela voltar a pedir, nada sobe nem desce. */
    private var adiada = false
    private var conferido = 0L
    private val trava = Mutex()

    private val auth by lazy { FirebaseAuth.getInstance() }
    private val banco by lazy {
        // Só na memória: a cópia que fica no celular é a do Room.
        FirebaseFirestore.getInstance().apply { firestoreSettings = FirebaseFirestoreSettings.Builder().setLocalCacheSettings(MemoryCacheSettings.newBuilder().build()).build() }
    }

    private fun documento(uid: String) = banco.collection("copias").document(uid)
    private fun guardado(c: Context) = c.getSharedPreferences("nuvem", Context.MODE_PRIVATE)

    fun ligar(c: Context) {
        if (ligada || FirebaseApp.getApps(c).isEmpty()) return
        ligada = true
        conta = auth.currentUser
    }

    private fun lembrar(c: Context, uid: String, marca: String, sinal: String) =
        guardado(c).edit().putString("uid", uid).putString("marca", marca).putString("sinal", sinal).putLong("em", System.currentTimeMillis()).apply()

    private fun salvaQuando(c: Context): String {
        val em = guardado(c).getLong("em", 0)
        if (em == 0L) return ""
        val dia = Instant.ofEpochMilli(em).atZone(ZoneId.systemDefault()).toLocalDate()
        return "Salva " + if (dia == LocalDate.now()) "hoje" else curta(dia)
    }

    private fun comprimir(texto: String) = ByteArrayOutputStream().also { s -> GZIPOutputStream(s).use { it.write(texto.toByteArray()) } }.toByteArray()
    private fun abrir(dados: ByteArray) = GZIPInputStream(dados.inputStream()).use { deJson(it.readBytes().decodeToString()) }

    /**
     * Põe a cópia e o celular de acordo. Devolve verdadeiro quando os dados daqui mudaram.
     * Sem [forcar], uma conferência recente e sem mudança aqui não volta a perguntar ao servidor.
     */
    suspend fun sincronizar(c: Context, forcar: Boolean = false): Boolean {
        if (!ligada) return false
        if (forcar) adiada = false
        return trava.withLock {
            val uid = auth.currentUser?.uid ?: return false
            if (adiada || pergunta != null) return false
            var porSubir = false
            try {
                withContext(Dispatchers.IO) {
                    val room = Banco.de(c)
                    val local = room.ler()
                    val aqui = local.moto?.let { Lado(sinalDe(local), local.registros.size) }
                    val p = guardado(c)
                    val meu = p.getString("uid", null) == uid
                    val marca = if (meu) p.getString("marca", null) else null
                    val sinal = if (meu) p.getString("sinal", null) else null
                    porSubir = aqui != null && aqui.sinal != sinal
                    if (!forcar && !porSubir && SystemClock.elapsedRealtime() - conferido < 60_000) {
                        situacao = salvaQuando(c)
                        return@withContext false
                    }
                    if (porSubir) situacao = "Salvando…"
                    val doc = documento(uid).get(Source.SERVER).esperar()
                    val copia = doc.getBlob("dados")?.let { abrir(it.toBytes()) }
                    val nuvem = copia?.let { Lado(sinalDe(it.estado), it.estado.registros.size, doc.getString("marca").orEmpty()) }
                    conferido = SystemClock.elapsedRealtime()
                    var mudou = false
                    when (rumo(aqui, nuvem, marca, sinal)) {
                        Rumo.NADA -> {}
                        Rumo.ALINHAR -> lembrar(c, uid, nuvem!!.marca, aqui!!.sinal)
                        Rumo.SUBIR -> if (!subir(c, uid, local, nuvem?.marca)) conferido = 0
                        Rumo.TRAZER -> room.runInTransaction {
                            // Se algo foi anotado enquanto a internet respondia, fica para a próxima conferência.
                            if (sinalDe(room.ler()) == aqui!!.sinal) {
                                room.trocar(copia!!.estado)
                                lembrar(c, uid, nuvem!!.marca, nuvem.sinal)
                                mudou = true
                            }
                        }
                        Rumo.PERGUNTAR -> pergunta = Pergunta(copia!!, local, nuvem!!.marca)
                    }
                    situacao = if (pergunta != null) "Escolha qual fica" else salvaQuando(c)
                    mudou
                }
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                Log.w("garagem", "nuvem", e)
                // A cópia veio de um app mais novo: insistir não resolve.
                situacao = if (e is CopiaRecusada) "Atualize o app" else if (porSubir) NAO_SUBIU else salvaQuando(c).ifEmpty { NAO_SUBIU }
                false
            }
        }
    }

    /** Só grava se a nuvem continua na versão [esperada]: dois celulares não se atropelam. */
    private suspend fun subir(c: Context, uid: String, e: Estado, esperada: String?): Boolean = withContext(NonCancellable) {
        // Cortar entre gravar lá e lembrar aqui faria a própria cópia parecer de outro celular.
        val dados = comprimir(paraJson(e, System.currentTimeMillis()))
        // shortcut: um documento aceita 1 MB, ou anos de registros compactados; dividir se um dia passar disso.
        check(dados.size < 900_000) { "cópia grande demais: ${dados.size}" }
        val nova = UUID.randomUUID().toString()
        val gravou = banco.runTransaction { t ->
            val la = t.get(documento(uid))
            val atual = if (la.exists()) la.getString("marca").orEmpty() else null
            if (atual != esperada) false
            else {
                t.set(documento(uid), mapOf("dados" to Blob.fromBytes(dados), "marca" to nova, "salvaEm" to System.currentTimeMillis()))
                true
            }
        }.esperar()
        if (gravou) lembrar(c, uid, nova, sinalDe(e))
        gravou
    }

    /** A resposta à pergunta: fica a da nuvem ou a deste celular. */
    suspend fun escolher(c: Context, daNuvem: Boolean) {
        val q = pergunta ?: return
        val uid = auth.currentUser?.uid ?: return
        withContext(Dispatchers.IO) {
            if (daNuvem) {
                Banco.de(c).trocar(q.nuvem.estado)
                lembrar(c, uid, q.marca, sinalDe(q.nuvem.estado))
            } else lembrar(c, uid, q.marca, if (q.aqui.moto == null) DO_ZERO else "outro")
        }
        pergunta = null
        sincronizar(c, forcar = true)
    }

    fun adiar() {
        pergunta = null
        adiada = true
    }

    /** Abre a janela do Google para escolher a conta. */
    private suspend fun prova(tela: Activity): AuthCredential {
        val id = tela.resources.getIdentifier("default_web_client_id", "string", tela.packageName)
        val google = GetSignInWithGoogleOption.Builder(tela.getString(id)).build()
        val escolhida = CredentialManager.create(tela).getCredential(tela, GetCredentialRequest.Builder().addCredentialOption(google).build()).credential
        return GoogleAuthProvider.getCredential(GoogleIdTokenCredential.createFrom(escolhida.data).idToken, null)
    }

    suspend fun entrar(tela: Activity) {
        auth.signInWithCredential(prova(tela)).esperar()
        adiada = false
        conferido = 0
        situacao = ""
        conta = auth.currentUser
        sincronizar(tela.applicationContext, forcar = true)
    }

    suspend fun sair(c: Context) {
        auth.signOut()
        conta = null
        situacao = ""
        pergunta = null
        adiada = false
        // Para o Google voltar a perguntar qual conta, na próxima vez.
        runCatching { CredentialManager.create(c).clearCredentialState(ClearCredentialStateRequest()) }
    }

    /** Apaga a cópia e a conta do garagem. O Google confirma antes que é você. */
    suspend fun apagar(tela: Activity) {
        val prova = prova(tela)
        trava.withLock {
            val eu = auth.currentUser ?: return
            eu.reauthenticate(prova).esperar()
            banco.runTransaction { it.delete(documento(eu.uid)) }.esperar()
            eu.delete().esperar()
            guardado(tela).edit().clear().apply()
        }
        sair(tela)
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
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Log.w("garagem", "conta", e)
            val codigo = (e as? FirebaseFirestoreException)?.code
            when {
                e is FirebaseNetworkException || codigo == FirebaseFirestoreException.Code.UNAVAILABLE -> SEM_INTERNET
                e is NoCredentialException -> "Não achei uma conta Google neste celular."
                else -> "Não deu certo agora. Tente de novo daqui a pouco."
            }
        } finally {
            ocupada = false
        }
    }
}
