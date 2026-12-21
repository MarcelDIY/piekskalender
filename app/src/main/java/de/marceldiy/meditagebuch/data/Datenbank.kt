package de.marceldiy.meditagebuch.data

import android.content.Context
import androidx.room.Dao
import androidx.room.Database
import androidx.room.Entity
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.PrimaryKey
import androidx.room.Query
import androidx.room.Room
import androidx.room.RoomDatabase
import androidx.room.TypeConverter
import androidx.room.TypeConverters
import androidx.room.Update
import de.marceldiy.meditagebuch.domain.Eintrag
import de.marceldiy.meditagebuch.domain.Meiden
import de.marceldiy.meditagebuch.domain.Packung
import de.marceldiy.meditagebuch.domain.Verworfen
import kotlinx.coroutines.flow.Flow
import java.time.LocalDate
import java.time.LocalTime

// Datum/Zeit als lesbare Texte (ISO), damit die Datenbank auch ohne App verständlich bleibt.
class Umwandler {
    @TypeConverter fun datumZuText(d: LocalDate?): String? = d?.toString()
    @TypeConverter fun textZuDatum(s: String?): LocalDate? = s?.let(LocalDate::parse)
    @TypeConverter fun zeitZuText(z: LocalTime?): String? = z?.let { "%02d:%02d".format(it.hour, it.minute) }
    @TypeConverter fun textZuZeit(s: String?): LocalTime? = s?.let(LocalTime::parse)
}

@Entity(tableName = "eintrag")
data class EintragEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val datum: LocalDate,
    val zeit: LocalTime,
    val bereich: String,
    val stelle: Int,
    val reaktion: String?,
    val notiz: String,
) {
    fun zuDomain() = Eintrag(id, datum, zeit, bereich, stelle, reaktion, notiz)
    companion object {
        fun von(e: Eintrag) = EintragEntity(e.id, e.datum, e.zeit, e.bereich, e.stelle, e.reaktion, e.notiz)
    }
}

@Entity(tableName = "meiden", primaryKeys = ["bereich", "stelle"])
data class MeidenEntity(val bereich: String, val stelle: Int, val seit: LocalDate) {
    fun zuDomain() = Meiden(bereich, stelle, seit)
}

@Entity(tableName = "packung")
data class PackungEntity(@PrimaryKey(autoGenerate = true) val id: Long = 0, val start: LocalDate, val inhalt: Int) {
    fun zuDomain() = Packung(id, start, inhalt)
}

@Entity(tableName = "verworfen")
data class VerworfenEntity(@PrimaryKey(autoGenerate = true) val id: Long = 0, val datum: LocalDate, val grund: String) {
    fun zuDomain() = Verworfen(id, datum, grund)
}

@Dao
interface TagebuchDao {
    @Query("SELECT * FROM eintrag ORDER BY datum, zeit, id") fun eintraege(): Flow<List<EintragEntity>>
    @Query("SELECT * FROM eintrag ORDER BY datum, zeit, id") suspend fun eintraegeJetzt(): List<EintragEntity>
    @Insert suspend fun eintragNeu(e: EintragEntity): Long
    @Update suspend fun eintragAendern(e: EintragEntity)
    @Query("DELETE FROM eintrag WHERE id = :id") suspend fun eintragLoeschen(id: Long)

    @Query("SELECT * FROM meiden") fun meiden(): Flow<List<MeidenEntity>>
    @Query("SELECT * FROM meiden") suspend fun meidenJetzt(): List<MeidenEntity>
    @Insert(onConflict = OnConflictStrategy.REPLACE) suspend fun meidenSetzen(m: MeidenEntity)
    @Query("DELETE FROM meiden WHERE bereich = :bereich AND stelle = :stelle") suspend fun meidenAufheben(bereich: String, stelle: Int)

    @Query("SELECT * FROM packung ORDER BY start, id") fun packungen(): Flow<List<PackungEntity>>
    @Query("SELECT * FROM packung ORDER BY start, id") suspend fun packungenJetzt(): List<PackungEntity>
    @Insert suspend fun packungNeu(p: PackungEntity): Long

    @Query("SELECT * FROM verworfen ORDER BY datum, id") fun verworfen(): Flow<List<VerworfenEntity>>
    @Query("SELECT * FROM verworfen ORDER BY datum, id") suspend fun verworfenJetzt(): List<VerworfenEntity>
    @Insert suspend fun verworfenNeu(v: VerworfenEntity): Long
}

/**
 * Schema-Version 1, exportiert nach app/schemas/.
 * Niemals fallbackToDestructiveMigration – Schemaänderungen nur mit Migration + Migrations-Test.
 */
@Database(
    entities = [EintragEntity::class, MeidenEntity::class, PackungEntity::class, VerworfenEntity::class],
    version = 1,
    exportSchema = true,
)
@TypeConverters(Umwandler::class)
abstract class TagebuchDatenbank : RoomDatabase() {
    abstract fun dao(): TagebuchDao

    companion object {
        @Volatile private var instanz: TagebuchDatenbank? = null
        fun hole(context: Context): TagebuchDatenbank = instanz ?: synchronized(this) {
            // Dateiname der Datenbank nie ändern (bestehende Installationen fänden ihre Daten nicht mehr)
            instanz ?: Room.databaseBuilder(context.applicationContext, TagebuchDatenbank::class.java, "medi-tagebuch.db")
                .build().also { instanz = it }
        }
    }
}
