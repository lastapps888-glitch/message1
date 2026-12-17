package fr.bulle.sms.data

import android.content.Context
import androidx.room.Dao
import androidx.room.Database
import androidx.room.Entity
import androidx.room.Index
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.PrimaryKey
import androidx.room.Query
import androidx.room.Room
import androidx.room.RoomDatabase
import kotlinx.coroutines.flow.Flow

/** États d'un message. */
object St {
    const val QUEUED = 0     // en attente (pas de réseau, ou pas encore parti)
    const val SENDING = 1
    const val SENT = 2
    const val DELIVERED = 3
    const val FAILED = 4
    const val RECEIVED = 5
    const val SCHEDULED = 6  // programmé : partira à l'heure choisie
}

@Entity(tableName = "messages", indices = [Index("threadKey"), Index("timestamp")])
data class Msg(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val threadKey: String,
    val address: String,
    val body: String = "",
    val timestamp: Long,
    val outgoing: Boolean,
    val status: Int,
    val isMms: Boolean = false,
    val mediaPath: String? = null,
    val mediaMime: String? = null,
    val durationMs: Long = 0,
    /** Message auquel celui-ci répond (local). */
    val replyToId: Long? = null,
    /** Extrait cité, affiché au-dessus de la bulle. */
    val replyPreview: String? = null,
    val read: Boolean = true,
    /** Message technique (porteur d'une réaction) : jamais affiché. */
    val hidden: Boolean = false,
)

val Msg.isAudio: Boolean get() = mediaMime?.startsWith("audio/") == true
val Msg.isImage: Boolean get() = mediaMime?.startsWith("image/") == true
val Msg.isVideo: Boolean get() = mediaMime?.startsWith("video/") == true

@Entity(tableName = "reactions", primaryKeys = ["messageId", "fromMe"])
data class Reaction(val messageId: Long, val fromMe: Boolean, val emoji: String)

data class Unread(val threadKey: String, val c: Int)

@Dao
interface BulleDao {
    @Insert suspend fun insert(m: Msg): Long
    @Insert suspend fun insertAll(l: List<Msg>)

    @Query("SELECT * FROM messages WHERE id = :id")
    suspend fun get(id: Long): Msg?

    @Query("SELECT * FROM messages WHERE threadKey = :k AND hidden = 0 ORDER BY timestamp, id")
    fun thread(k: String): Flow<List<Msg>>

    @Query(
        """SELECT m.* FROM messages m
           JOIN (SELECT MAX(id) AS mid FROM messages WHERE hidden = 0 GROUP BY threadKey) x ON m.id = x.mid
           ORDER BY m.timestamp DESC"""
    )
    fun conversations(): Flow<List<Msg>>

    @Query("SELECT threadKey, COUNT(*) AS c FROM messages WHERE read = 0 AND hidden = 0 GROUP BY threadKey")
    fun unread(): Flow<List<Unread>>

    @Query("UPDATE messages SET read = 1 WHERE threadKey = :k AND read = 0")
    suspend fun markRead(k: String)

    @Query("UPDATE messages SET status = :newS WHERE id = :id")
    suspend fun setStatus(id: Long, newS: Int)

    /** Un message programmé arrive à l'heure : il passe « en attente » avec l'heure réelle d'envoi. */
    @Query("UPDATE messages SET status = 0, timestamp = :now WHERE id = :id AND status = 6")
    suspend fun release(id: Long, now: Long)

    @Query("UPDATE messages SET status = :newS WHERE id = :id AND status IN (:oldS)")
    suspend fun transition(id: Long, newS: Int, oldS: List<Int>)

    @Query("UPDATE messages SET status = 4 WHERE outgoing = 1 AND status = 1 AND timestamp < :before")
    suspend fun failStuck(before: Long)

    @Query("SELECT * FROM messages WHERE outgoing = 1 AND status = 0 ORDER BY id")
    suspend fun queued(): List<Msg>

    @Query("SELECT * FROM messages WHERE threadKey = :k AND hidden = 0 AND substr(body, 1, :len) = :p ORDER BY id DESC LIMIT 1")
    suspend fun findByPrefix(k: String, len: Int, p: String): Msg?

    @Query("SELECT * FROM messages WHERE threadKey = :k AND hidden = 0 AND mediaMime LIKE :m ORDER BY id DESC LIMIT 1")
    suspend fun lastByMime(k: String, m: String): Msg?

    @Query("DELETE FROM messages WHERE id = :id")
    suspend fun delete(id: Long)

    @Query("SELECT * FROM messages WHERE threadKey = :k")
    suspend fun all(k: String): List<Msg>

    @Query("DELETE FROM reactions WHERE messageId IN (SELECT id FROM messages WHERE threadKey = :k)")
    suspend fun deleteThreadReactions(k: String)

    @Query("DELETE FROM messages WHERE threadKey = :k")
    suspend fun deleteThread(k: String)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertReaction(r: Reaction)

    @Query("DELETE FROM reactions WHERE messageId = :id AND fromMe = :me")
    suspend fun deleteReaction(id: Long, me: Boolean)

    @Query("DELETE FROM reactions WHERE messageId = :id")
    suspend fun deleteReactionsOf(id: Long)

    @Query("SELECT r.* FROM reactions r JOIN messages m ON m.id = r.messageId WHERE m.threadKey = :k")
    fun reactions(k: String): Flow<List<Reaction>>

    @Query("SELECT * FROM reactions WHERE messageId = :id AND fromMe = 1")
    suspend fun myReaction(id: Long): Reaction?
}

@Database(entities = [Msg::class, Reaction::class], version = 1, exportSchema = false)
abstract class Db : RoomDatabase() {
    abstract fun dao(): BulleDao

    companion object {
        @Volatile private var instance: Db? = null
        fun get(ctx: Context): Db = instance ?: synchronized(this) {
            instance ?: Room.databaseBuilder(ctx.applicationContext, Db::class.java, "bulle.db")
                .build().also { instance = it }
        }
    }
}
