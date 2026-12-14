package app.chatheads.data

import android.content.Context
import androidx.room.Dao
import androidx.room.Database
import androidx.room.Entity
import androidx.room.Index
import androidx.room.Insert
import androidx.room.PrimaryKey
import androidx.room.Query
import androidx.room.Room
import androidx.room.migration.Migration
import androidx.sqlite.db.SupportSQLiteDatabase
import androidx.paging.PagingSource
import androidx.room.RoomDatabase
import kotlinx.coroutines.flow.Flow
import org.json.JSONArray
import org.json.JSONObject

data class MediaItem(val path: String, val mime: String)

data class MessageItem(
    val sender: String?,
    val text: String?,
    val time: Long,
    val mediaPath: String?,
    val mime: String?,
    val isSelf: Boolean,
)

/** One captured notification. History is never pruned automatically (unlimited). */
@Entity(
    tableName = "notifications",
    indices = [Index("postedAt"), Index("packageName"), Index("sbnKey"), Index("packageName", "postedAt")],
)
data class NotificationRecord(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val sbnKey: String,
    val packageName: String,
    val appLabel: String,
    val title: String?,
    val text: String?,
    val bigText: String?,
    val subText: String?,
    val conversationTitle: String?,
    val lines: String?,
    val postedAt: Long,
    val iconPath: String?,
    val mediaJson: String?,
    val messagesJson: String?,
    val category: String?,
) {
    fun media(): List<MediaItem> = decodeMedia(mediaJson)
    fun messages(): List<MessageItem> = decodeMessages(messagesJson)
    fun headline(): String = conversationTitle ?: title ?: appLabel
    fun preview(): String = messages().lastOrNull()?.let { m ->
        listOfNotNull(m.sender, m.text ?: if (m.mediaPath != null) "📎 Media" else null).joinToString(": ")
    } ?: (text ?: bigText ?: lines ?: "")

    fun allMediaPaths(): List<String> =
        media().map { it.path } + messages().mapNotNull { it.mediaPath } + listOfNotNull(iconPath)
}

fun encodeMedia(items: List<MediaItem>): String? = if (items.isEmpty()) null else JSONArray().apply {
    items.forEach { put(JSONObject().put("path", it.path).put("mime", it.mime)) }
}.toString()

fun decodeMedia(json: String?): List<MediaItem> {
    if (json.isNullOrEmpty()) return emptyList()
    val arr = runCatching { JSONArray(json) }.getOrNull() ?: return emptyList()
    // Decode entry by entry so one damaged item can't hide every other picture in the record.
    return (0 until arr.length()).mapNotNull { i ->
        runCatching {
            val o = arr.getJSONObject(i)
            MediaItem(o.getString("path"), o.optString("mime", "image/*"))
        }.getOrNull()
    }
}

fun encodeMessages(items: List<MessageItem>): String? = if (items.isEmpty()) null else JSONArray().apply {
    items.forEach { m ->
        put(JSONObject().apply {
            m.sender?.let { put("sender", it) }
            m.text?.let { put("text", it) }
            put("time", m.time)
            m.mediaPath?.let { put("mediaPath", it) }
            m.mime?.let { put("mime", it) }
            put("self", m.isSelf)
        })
    }
}.toString()

fun decodeMessages(json: String?): List<MessageItem> {
    if (json.isNullOrEmpty()) return emptyList()
    val arr = runCatching { JSONArray(json) }.getOrNull() ?: return emptyList()
    // Decode entry by entry so one damaged message can't blank out the whole conversation.
    return (0 until arr.length()).mapNotNull { i ->
        runCatching {
            val o = arr.getJSONObject(i)
            MessageItem(
                sender = o.optString("sender").ifEmpty { null },
                text = o.optString("text").ifEmpty { null },
                time = o.optLong("time"),
                mediaPath = o.optString("mediaPath").ifEmpty { null },
                mime = o.optString("mime").ifEmpty { null },
                isSelf = o.optBoolean("self"),
            )
        }.getOrNull()
    }
}

data class AppRef(val packageName: String, val appLabel: String)

@Dao
interface NotificationDao {
    @Insert
    suspend fun insert(record: NotificationRecord): Long

    @Query(
        """
        SELECT * FROM notifications
        WHERE (:pkg IS NULL OR packageName = :pkg)
          AND (:q = '' OR title LIKE '%' || :q || '%' OR text LIKE '%' || :q || '%'
               OR bigText LIKE '%' || :q || '%' OR appLabel LIKE '%' || :q || '%'
               OR conversationTitle LIKE '%' || :q || '%' OR messagesJson LIKE '%' || :q || '%')
        ORDER BY postedAt DESC
        LIMIT :limit
        """
    )
    fun observe(q: String, pkg: String?, limit: Int): Flow<List<NotificationRecord>>

    /** Paged source for the History tab: only the rows on screen are ever loaded. */
    @Query(
        """
        SELECT * FROM notifications
        WHERE (:pkg IS NULL OR packageName = :pkg)
          AND (:q = '' OR title LIKE '%' || :q || '%' OR text LIKE '%' || :q || '%'
               OR bigText LIKE '%' || :q || '%' OR appLabel LIKE '%' || :q || '%'
               OR conversationTitle LIKE '%' || :q || '%' OR messagesJson LIKE '%' || :q || '%')
        ORDER BY postedAt DESC
        """
    )
    fun paging(q: String, pkg: String?): PagingSource<Int, NotificationRecord>

    /** Keyset page of one app's (optionally one conversation's) history, older than [before]. */
    @Query(
        """
        SELECT * FROM notifications
        WHERE packageName = :pkg AND (:sbnKey IS NULL OR sbnKey = :sbnKey) AND postedAt < :before
        ORDER BY postedAt DESC
        LIMIT :limit
        """
    )
    suspend fun olderForApp(pkg: String, sbnKey: String?, before: Long, limit: Int): List<NotificationRecord>

    @Query("SELECT packageName, MAX(appLabel) AS appLabel FROM notifications GROUP BY packageName ORDER BY appLabel COLLATE NOCASE")
    fun apps(): Flow<List<AppRef>>

    @Query("SELECT COUNT(*) FROM notifications")
    fun count(): Flow<Int>

    @Query("SELECT * FROM notifications WHERE id = :id")
    suspend fun get(id: Long): NotificationRecord?

    @Query("DELETE FROM notifications WHERE id = :id")
    suspend fun delete(id: Long)

    @Query("DELETE FROM notifications")
    suspend fun clear()

    @Query("SELECT COUNT(*) FROM notifications WHERE mediaJson LIKE '%' || :path || '%' OR messagesJson LIKE '%' || :path || '%' OR iconPath = :path")
    suspend fun referencesTo(path: String): Int
}

@Database(entities = [NotificationRecord::class], version = 2, exportSchema = false)
abstract class AppDatabase : RoomDatabase() {
    abstract fun dao(): NotificationDao

    companion object {
        @Volatile private var instance: AppDatabase? = null

        private val MIGRATION_1_2 = object : Migration(1, 2) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL("CREATE INDEX IF NOT EXISTS `index_notifications_packageName_postedAt` ON `notifications` (`packageName`, `postedAt`)")
            }
        }
        fun get(context: Context): AppDatabase = instance ?: synchronized(this) {
            instance ?: Room.databaseBuilder(context.applicationContext, AppDatabase::class.java, "history.db")
                .addMigrations(MIGRATION_1_2)
                .build().also { instance = it }
        }
    }
}
