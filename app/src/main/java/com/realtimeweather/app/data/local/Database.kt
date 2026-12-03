package com.realtimeweather.app.data.local

import androidx.room.Dao
import androidx.room.Database
import androidx.room.Entity
import androidx.room.ForeignKey
import androidx.room.Insert
import androidx.room.PrimaryKey
import androidx.room.Query
import androidx.room.RoomDatabase
import androidx.room.Transaction
import androidx.room.Update
import androidx.room.Upsert
import kotlinx.coroutines.flow.Flow

@Entity(tableName = "cities")
data class CityEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val name: String,
    val region: String?,
    val country: String?,
    val latitude: Double,
    val longitude: Double,
    val isCurrentLocation: Boolean = false,
    val sortOrder: Int = 0,
)

@Entity(
    tableName = "weather_cache",
    foreignKeys = [
        ForeignKey(
            entity = CityEntity::class,
            parentColumns = ["id"],
            childColumns = ["cityId"],
            onDelete = ForeignKey.CASCADE,
        ),
    ],
)
data class WeatherCacheEntity(
    @PrimaryKey val cityId: Long,
    /** JSON-encoded [com.realtimeweather.app.domain.WeatherBundle]. */
    val payload: String,
    val fetchedAt: Long,
)

@Dao
interface CityDao {
    @Query("SELECT * FROM cities ORDER BY isCurrentLocation DESC, sortOrder ASC, id ASC")
    fun observeAll(): Flow<List<CityEntity>>

    @Query("SELECT * FROM cities ORDER BY isCurrentLocation DESC, sortOrder ASC, id ASC")
    suspend fun getAll(): List<CityEntity>

    @Query("SELECT * FROM cities WHERE isCurrentLocation = 1 LIMIT 1")
    suspend fun currentLocation(): CityEntity?

    @Query("SELECT COALESCE(MAX(sortOrder), 0) FROM cities")
    suspend fun maxSortOrder(): Int

    @Query("SELECT COUNT(*) FROM cities")
    suspend fun count(): Int

    @Insert
    suspend fun insert(city: CityEntity): Long

    @Update
    suspend fun update(city: CityEntity)

    @Update
    suspend fun updateAll(cities: List<CityEntity>)

    @Query("DELETE FROM cities WHERE id = :id")
    suspend fun delete(id: Long)

    @Transaction
    suspend fun reorder(ordered: List<CityEntity>) {
        updateAll(ordered.mapIndexed { index, city -> city.copy(sortOrder = index) })
    }
}

@Dao
interface WeatherCacheDao {
    @Query("SELECT * FROM weather_cache")
    fun observeAll(): Flow<List<WeatherCacheEntity>>

    @Query("SELECT * FROM weather_cache WHERE cityId = :cityId")
    suspend fun get(cityId: Long): WeatherCacheEntity?

    @Upsert
    suspend fun upsert(entity: WeatherCacheEntity)

    @Query("DELETE FROM weather_cache WHERE cityId = :cityId")
    suspend fun delete(cityId: Long)
}

@Database(entities = [CityEntity::class, WeatherCacheEntity::class], version = 1, exportSchema = false)
abstract class WeatherDatabase : RoomDatabase() {
    abstract fun cityDao(): CityDao
    abstract fun weatherCacheDao(): WeatherCacheDao
}
