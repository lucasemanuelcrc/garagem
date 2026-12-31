package app.prumo.garagem

import android.content.Context
import androidx.room.AutoMigration
import androidx.room.ColumnInfo
import androidx.room.Dao
import androidx.room.Database
import androidx.room.Delete
import androidx.room.Embedded
import androidx.room.Entity
import androidx.room.PrimaryKey
import androidx.room.Query
import androidx.room.Room
import androidx.room.RoomDatabase
import androidx.room.Upsert
import java.io.File
import java.util.concurrent.Callable

enum class Cilindrada(val rotulo: String, val curto: String) {
    PEQUENA("até 125", "125"), MEDIA("150 a 160", "160"), GRANDE("250 a 300", "300"), MAIOR("400 ou mais", "400+")
}

enum class Tipo { ABASTECIMENTO, SERVICO, GASTO }
enum class Combustivel(val nome: String) { GASOLINA("Gasolina"), ADITIVADA("Aditivada"), ETANOL("Etanol") }
enum class Categoria(val nome: String) { EQUIPAMENTO("Equipamento"), PAPELADA("Papelada"), OUTRO("Outro") }

/** Há uma moto só, sempre com id 1. Os dias são contados desde 1970-01-01. */
@Entity
data class Moto(
    @PrimaryKey val id: Int = 1,
    val apelido: String,
    val cilindrada: Cilindrada,
    val km: Int,
    /** Quando o km foi informado pela última vez. */
    val kmDia: Long,
    val ano: Int? = null,
    val desde: Long,
    val foto: String? = null,
    /** Marca e modelo, da lista ou escrito. O apelido é da pessoa; este vai para o dossiê. */
    val modelo: String? = null,
    @ColumnInfo(defaultValue = "URBANA") val desenho: Desenho = Desenho.URBANA,
    @Embedded(prefix = "pneu_") val pneus: Pneus = Pneus(),
)

/** A calibragem: as pressões em psi que a pessoa anotou, de quantos em quantos dias, e a última vez. */
data class Pneus(
    val dianteiro: Int? = null,
    val traseiro: Int? = null,
    val garupaDianteiro: Int? = null,
    val garupaTraseiro: Int? = null,
    @ColumnInfo(defaultValue = "15") val dias: Int = 15,
    @ColumnInfo(defaultValue = "1") val aviso: Boolean = true,
    val calibrado: Long? = null,
)

/** O que precisa de manutenção, e de quanto em quanto. */
@Entity
data class Item(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val nome: String,
    /** O que fazer, para o título da tela Hoje. */
    val acao: String,
    val km: Int?,
    val meses: Int? = null,
    /** A pessoa já respondeu quando foi a última vez, mesmo que com "não lembro". */
    @ColumnInfo(defaultValue = "0") val perguntado: Boolean = false,
    /** O que ela lembrou: o km do painel e o dia, por alto. Só servem para a previsão, não são um serviço. */
    val lembraKm: Int? = null,
    val lembraDia: Long? = null,
)

/** Tudo o que aconteceu com a moto. */
@Entity
data class Registro(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val tipo: Tipo,
    val dia: Long,
    val km: Int? = null,
    /** Em centavos. */
    val valor: Long,
    val nome: String,
    val itemId: Long? = null,
    /** Mililitros, só no abastecimento. */
    val ml: Int = 0,
    val combustivel: Combustivel? = null,
    val cheio: Boolean = false,
    val categoria: Categoria? = null,
    /** Nome do arquivo da nota em [pastaDeFotos]. */
    val foto: String? = null,
)

@Entity
data class Documento(@PrimaryKey(autoGenerate = true) val id: Long = 0, val nome: String, val vence: Long)

/** Uma leitura de tudo: a tela, o widget e os lembretes partem dela. */
data class Estado(val moto: Moto?, val itens: List<Item>, val registros: List<Registro>, val documentos: List<Documento>)

@Dao
interface Consultas {
    @Query("SELECT * FROM Moto WHERE id = 1") fun moto(): Moto?
    @Query("SELECT * FROM Item ORDER BY id") fun itens(): List<Item>
    @Query("SELECT * FROM Registro ORDER BY dia DESC, id DESC") fun registros(): List<Registro>
    @Query("SELECT * FROM Documento ORDER BY vence") fun documentos(): List<Documento>

    @Upsert fun salvar(m: Moto)
    @Upsert fun salvar(i: Item)
    @Upsert fun salvar(r: Registro): Long
    @Upsert fun salvar(d: Documento)
    @Delete fun apagar(i: Item)
    @Delete fun apagar(r: Registro)
    @Delete fun apagar(d: Documento)
    @Query("DELETE FROM Item") fun apagarItens()
    @Query("DELETE FROM Registro") fun apagarRegistros()
    @Query("DELETE FROM Documento") fun apagarDocumentos()
}

@Database(entities = [Moto::class, Item::class, Registro::class, Documento::class], version = 3, autoMigrations = [AutoMigration(from = 1, to = 2), AutoMigration(from = 2, to = 3)])
abstract class Banco : RoomDatabase() {
    abstract fun consultas(): Consultas

    companion object {
        @Volatile private var unico: Banco? = null
        fun de(c: Context): Banco = unico ?: synchronized(this) {
            unico ?: Room.databaseBuilder(c.applicationContext, Banco::class.java, "garagem").build().also { unico = it }
        }
    }
}

fun Banco.ler(): Estado = consultas().run { Estado(moto(), itens(), registros(), documentos()) }

/** Cria a moto e os itens sugeridos para a cilindrada. Chamado de novo, não faz nada. */
fun Banco.comecar(moto: Moto) = runInTransaction {
    if (consultas().moto() != null) return@runInTransaction
    consultas().salvar(moto)
    itensPara(moto).forEach { consultas().salvar(it) }
}

/** Salva o que foi editado. Trocando para uma moto sem corrente, ou de volta, o cuidado acompanha. */
fun Banco.trocarMoto(nova: Moto) = runInTransaction {
    val c = consultas()
    val antes = c.moto()
    c.salvar(nova)
    if (antes == null || antes.modelo == nova.modelo) return@runInTransaction
    val corrente = c.itens().firstOrNull { it.nome == "Corrente" }
    if (!temCorrente(nova.modelo)) {
        // Com serviço anotado, o item fica: é histórico.
        if (corrente != null && c.registros().none { it.itemId == corrente.id }) c.apagar(corrente)
    } else if (!temCorrente(antes.modelo) && corrente == null) {
        itensPara(nova).firstOrNull { it.nome == "Corrente" }?.let { c.salvar(it) }
    }
}

/** Guarda um registro e adianta o km da moto, se ele for maior. */
fun Banco.registrar(r: Registro, hoje: Long) = runInTransaction {
    val c = consultas()
    c.salvar(r)
    val m = c.moto() ?: return@runInTransaction
    if (r.km != null && r.km > m.km) c.salvar(m.copy(km = r.km, kmDia = hoje))
}

/** "Já fiz" num toque: hoje, no km atual, sem valor. Nulo quando já estava anotado. */
fun Banco.anotarFeito(itemId: Long, hoje: Long): Registro? = runInTransaction(Callable {
    // Ler e gravar numa transação só: dois toques não passam juntos pela conferência.
    val e = ler()
    val item = e.itens.firstOrNull { it.id == itemId }
    val moto = e.moto
    if (item == null || moto == null || jaAnotado(e.registros, item.id, hoje, moto.km)) null
    else {
        val r = Registro(tipo = Tipo.SERVICO, dia = hoje, km = moto.km, valor = 0, nome = item.nome, itemId = item.id)
        r.copy(id = consultas().salvar(r))
    }
})

/** Guarda a correção de um registro; o km da moto acompanha quando era dele. */
fun Banco.corrigir(antigo: Registro, novo: Registro, hoje: Long) = runInTransaction {
    val c = consultas()
    c.salvar(novo)
    val m = c.moto() ?: return@runInTransaction
    val km = kmCorrigido(m.km, antigo.km, novo.km, c.registros().filter { it.id != novo.id }.mapNotNull { it.km })
    if (km != m.km) c.salvar(m.copy(km = km, kmDia = hoje))
}

/** Anota a calibragem. Um dia mais antigo que o já anotado não volta a contagem. */
fun Banco.calibrar(dia: Long) = runInTransaction {
    val m = consultas().moto() ?: return@runInTransaction
    if (dia > (m.pneus.calibrado ?: Long.MIN_VALUE)) consultas().salvar(m.copy(pneus = m.pneus.copy(calibrado = dia)))
}

/** Os números e o prazo que a pessoa ajustou; a última calibragem fica como está no banco. */
fun Banco.ajustarPneus(novo: Pneus) = runInTransaction {
    val m = consultas().moto() ?: return@runInTransaction
    consultas().salvar(m.copy(pneus = novo.copy(calibrado = m.pneus.calibrado)))
}

/** Volta a última calibragem ao que era, para o "Desfazer". */
fun Banco.desfazerCalibragem(antes: Long?) = runInTransaction {
    val m = consultas().moto() ?: return@runInTransaction
    consultas().salvar(m.copy(pneus = m.pneus.copy(calibrado = antes)))
}

fun pastaDeFotos(c: Context) = File(c.filesDir, "fotos").apply { mkdirs() }
