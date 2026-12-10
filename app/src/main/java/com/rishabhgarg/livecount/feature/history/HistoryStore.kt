package com.rishabhgarg.livecount.feature.history

import android.content.Context
import androidx.room.Dao
import androidx.room.Database
import androidx.room.Delete
import androidx.room.Embedded
import androidx.room.Entity
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.PrimaryKey
import androidx.room.Query
import androidx.room.Room
import androidx.room.RoomDatabase
import androidx.room.TypeConverter
import androidx.room.TypeConverters
import com.rishabhgarg.livecount.core.common.BoundingBox
import com.rishabhgarg.livecount.core.common.DetectedObject
import com.rishabhgarg.livecount.core.common.DetectionResults
import kotlinx.coroutines.flow.Flow
import org.json.JSONArray
import org.json.JSONObject
import java.util.Date

data class ImageInfo(
    val imagePath: String,
    val date: Date,
)

@Entity(tableName = "History")
data class History(
    @PrimaryKey(autoGenerate = true)
    val id: Int = 0,
    val count: String,

    @Embedded
    val result: DetectionResults?,

    @Embedded
    val imageInfo: ImageInfo,
)

class HistoryTypeConverters {
    @TypeConverter
    fun fromDate(date: Date?): Long? = date?.time

    @TypeConverter
    fun toDate(timestamp: Long?): Date? = timestamp?.let { Date(it) }

    @TypeConverter
    fun fromClassCounts(classCounts: Map<String, Int>?): String? {
        if (classCounts == null) return null
        val json = JSONObject()
        classCounts.forEach { (label, count) ->
            json.put(label, count)
        }
        return json.toString()
    }

    @TypeConverter
    fun toClassCounts(value: String?): Map<String, Int>? {
        if (value == null) return null
        val json = JSONObject(value)
        val result = LinkedHashMap<String, Int>(json.length())
        val keys = json.keys()
        while (keys.hasNext()) {
            val key = keys.next()
            result[key] = json.optInt(key, 0)
        }
        return result
    }

    @TypeConverter
    fun fromDetectedObjects(detections: List<DetectedObject>?): String? {
        if (detections == null) return null
        val array = JSONArray()
        detections.forEach { detection ->
            val box = detection.boundingBox
            val item = JSONObject().apply {
                put("label", detection.label)
                put("confidence", detection.confidence.toDouble())
                put("classId", detection.classId)
                put("x1", box.x1.toDouble())
                put("y1", box.y1.toDouble())
                put("x2", box.x2.toDouble())
                put("y2", box.y2.toDouble())
                put("score", box.score.toDouble())
            }
            array.put(item)
        }
        return array.toString()
    }

    @TypeConverter
    fun toDetectedObjects(value: String?): List<DetectedObject>? {
        if (value == null) return null
        val array = JSONArray(value)
        val list = ArrayList<DetectedObject>(array.length())
        for (i in 0 until array.length()) {
            val item = array.getJSONObject(i)
            val classId = item.optInt("classId", 0)
            val confidence = item.optDouble("confidence", 0.0).toFloat()
            val score = item.optDouble("score", confidence.toDouble()).toFloat()
            list.add(
                DetectedObject(
                    boundingBox = BoundingBox(
                        x1 = item.optDouble("x1", 0.0).toFloat(),
                        y1 = item.optDouble("y1", 0.0).toFloat(),
                        x2 = item.optDouble("x2", 0.0).toFloat(),
                        y2 = item.optDouble("y2", 0.0).toFloat(),
                        score = score,
                        classId = classId,
                    ),
                    label = item.optString("label", ""),
                    confidence = confidence,
                    classId = classId,
                )
            )
        }
        return list
    }
}

@Dao
interface HistoryDao {
    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertResult(history: History): Long

    @Delete
    suspend fun deleteHistory(history: History)

    @Query("DELETE FROM History WHERE id = :id")
    suspend fun deleteHistoryById(id: Int): Int

    @Query("DELETE FROM History")
    suspend fun clearHistory()

    @Query("SELECT * FROM History ORDER BY date DESC, id DESC")
    fun getHistory(): Flow<List<History>>

    @Query("SELECT * FROM History WHERE id = :id")
    suspend fun getHistoryById(id: Int): History?
}

@Database(
    entities = [History::class],
    version = 1,
    exportSchema = false,
)
@TypeConverters(HistoryTypeConverters::class)
abstract class HistoryDatabase : RoomDatabase() {
    abstract fun historyDao(): HistoryDao

    companion object {
        @Volatile
        private var instance: HistoryDatabase? = null

        fun getInstance(context: Context): HistoryDatabase {
            return instance ?: synchronized(this) {
                instance ?: Room.databaseBuilder(
                    context.applicationContext,
                    HistoryDatabase::class.java,
                    DATABASE_NAME,
                ).build().also { instance = it }
            }
        }

        private const val DATABASE_NAME = "livecount_history.db"
    }
}

class HistoryStore(
    private val historyDao: HistoryDao,
) {
    constructor(context: Context) : this(
        HistoryDatabase.getInstance(context).historyDao()
    )

    val historyFlow: Flow<List<History>> = historyDao.getHistory()

    suspend fun insertResult(history: History): Long {
        return historyDao.insertResult(history)
    }

    suspend fun insertDetection(
        results: DetectionResults,
        imagePath: String = "",
        date: Date = Date(),
    ): Long {
        return historyDao.insertResult(
            History(
                count = results.totalCount.toString(),
                result = results,
                imageInfo = ImageInfo(
                    imagePath = imagePath,
                    date = date,
                ),
            )
        )
    }

    suspend fun deleteHistory(history: History) {
        historyDao.deleteHistory(history)
    }

    suspend fun deleteHistoryById(id: Int): Int {
        return historyDao.deleteHistoryById(id)
    }

    suspend fun getHistoryById(id: Int): History? {
        return historyDao.getHistoryById(id)
    }

    suspend fun clearHistory() {
        historyDao.clearHistory()
    }
}