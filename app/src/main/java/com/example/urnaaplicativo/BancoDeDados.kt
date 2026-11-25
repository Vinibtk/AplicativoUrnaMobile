package com.example.urnaaplicativo

import android.content.Context
import androidx.room.Dao
import androidx.room.Database
import androidx.room.Entity
import androidx.room.Index
import androidx.room.Insert
import androidx.room.PrimaryKey
import androidx.room.Query
import androidx.room.Room
import androidx.room.RoomDatabase

@Entity(tableName = "candidatos", indices = [Index(value = ["numero"], unique = true)])
data class Candidato(
    @PrimaryKey(autoGenerate = true) val id: Int = 0,
    val nome: String,
    val numero: String,
    val cargo: String
)

@Dao
interface CandidatoDao {
    @Query("SELECT * FROM candidatos ORDER BY cargo, numero")
    fun listarTodos(): List<Candidato>

    @Insert
    fun inserir(candidato: Candidato)

    @Query("DELETE FROM candidatos WHERE id = :id")
    fun deletar(id: Int)
}

@Entity(tableName = "votos")
data class Voto(
    @PrimaryKey(autoGenerate = true) val id: Int = 0,
    val candidatoId: Int?,
    val dataHora: String
)

@Dao
interface VotoDao {
    @Insert
    fun inserir(voto: Voto)

    @Query("SELECT COUNT(*) FROM votos WHERE candidatoId IS NOT NULL")
    fun contarVotosValidos(): Int

    @Query("SELECT COUNT(*) FROM votos WHERE candidatoId IS NULL")
    fun contarVotosBrancos(): Int

    // NOVAS FUNÇÕES AQUI:
    @Query("SELECT COUNT(*) FROM votos WHERE candidatoId = :candidatoId")
    fun contarVotosPorCandidato(candidatoId: Int): Int

    @Query("DELETE FROM votos")
    fun limparTodosOsVotos()
}

@Database(entities = [Candidato::class, Voto::class], version = 2, exportSchema = false)
abstract class AppDatabase : RoomDatabase() {
    abstract fun candidatoDao(): CandidatoDao
    abstract fun votoDao(): VotoDao

    companion object {
        @Volatile
        private var INSTANCE: AppDatabase? = null

        fun getDatabase(context: Context): AppDatabase {
            return INSTANCE ?: synchronized(this) {
                val instance = Room.databaseBuilder(
                    context.applicationContext,
                    AppDatabase::class.java,
                    "urna_database"
                )
                    .fallbackToDestructiveMigration()
                    .build()
                INSTANCE = instance
                instance
            }
        }
    }
}