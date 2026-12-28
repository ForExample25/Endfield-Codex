package com.fem.endfield_codex

import androidx.room.Dao
import androidx.room.Entity
import androidx.room.Index
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.PrimaryKey
import androidx.room.Query
import androidx.room.Upsert
import kotlinx.coroutines.flow.Flow

/**
 * Room storage for synced online content (news, videos, gallery) plus per-source
 * sync status and paging cursors. Added to the existing app database (version 3).
 */

@Entity(tableName = "news_items", indices = [Index("publishedAt"), Index("category"), Index("sourceId")])
data class NewsEntity(
    @PrimaryKey val id: String,
    val sourceId: String,
    val sourceName: String,
    val remoteId: String,
    val title: String,
    val summary: String,
    val imageUrl: String,
    val category: String,
    val sourceTab: String,
    val url: String,
    val publishedAt: Long,
    val bodyBlocks: String? = null,
    val bodyFetchedAt: Long = 0L,
    val detailError: String? = null,
    val favorite: Boolean = false,
    val readLater: Boolean = false,
    val read: Boolean = false,
    val isNew: Boolean = false,
    val firstSeenAt: Long = 0L,
    val updatedAt: Long = 0L
)

@Entity(tableName = "video_items", indices = [Index("publishedAt"), Index("category"), Index("sourceId")])
data class VideoEntity(
    @PrimaryKey val id: String,
    val sourceId: String,
    val sourceName: String,
    val videoId: String,
    val title: String,
    val description: String,
    val thumbnailUrl: String,
    val channelName: String,
    val category: String,
    val contentType: String,
    val url: String,
    val publishedAt: Long,
    val durationSeconds: Int? = null,
    val viewCount: Long? = null,
    val favorite: Boolean = false,
    val isNew: Boolean = false,
    val firstSeenAt: Long = 0L,
    val updatedAt: Long = 0L
)

@Entity(tableName = "gallery_items", indices = [Index("category"), Index("sourceId"), Index("publishedAt")])
data class GalleryEntity(
    @PrimaryKey val id: String,
    val sourceId: String,
    val sourceName: String,
    val title: String,
    val imageUrl: String,
    val thumbUrl: String,
    val category: String,
    val pageUrl: String,
    val publishedAt: Long,
    val width: Int = 0,
    val height: Int = 0,
    val credit: String = "",
    val saveAllowed: Boolean = true,
    val firstSeenAt: Long = 0L,
    val updatedAt: Long = 0L
)

@Entity(tableName = "source_status")
data class SourceStatusEntity(
    @PrimaryKey val sourceId: String,
    val state: String = SourceState.IDLE.key,
    val message: String = "",
    val lastSyncAt: Long = 0L,
    val lastAttemptAt: Long = 0L,
    val cursor: String = ""
)

@Entity(tableName = "sync_meta")
data class SyncMetaEntity(
    @PrimaryKey val key: String,
    val value: String
)

@Dao
interface NewsDao {
    @Query("SELECT * FROM news_items ORDER BY publishedAt DESC, id ASC")
    fun observeAll(): Flow<List<NewsEntity>>

    @Query("SELECT * FROM news_items WHERE id = :id")
    fun observe(id: String): Flow<NewsEntity?>

    @Query("SELECT * FROM news_items WHERE id = :id")
    suspend fun get(id: String): NewsEntity?

    @Query("SELECT * FROM news_items")
    suspend fun allNow(): List<NewsEntity>

    @Query("SELECT * FROM news_items WHERE sourceId = :sourceId")
    suspend fun bySource(sourceId: String): List<NewsEntity>

    @Upsert
    suspend fun upsert(items: List<NewsEntity>)

    @Query("UPDATE news_items SET read = 1, isNew = 0 WHERE id = :id")
    suspend fun markRead(id: String)

    @Query("UPDATE news_items SET favorite = :on WHERE id = :id")
    suspend fun setFavorite(id: String, on: Boolean)

    @Query("UPDATE news_items SET readLater = :on WHERE id = :id")
    suspend fun setReadLater(id: String, on: Boolean)

    @Query("SELECT COUNT(*) FROM news_items WHERE sourceId = :sourceId")
    suspend fun countBySource(sourceId: String): Int

    @Query("SELECT COUNT(*) FROM news_items")
    suspend fun countAll(): Int
}

@Dao
interface VideoDao {
    @Query("SELECT * FROM video_items ORDER BY publishedAt DESC, id ASC")
    fun observeAll(): Flow<List<VideoEntity>>

    @Query("SELECT * FROM video_items WHERE id = :id")
    fun observe(id: String): Flow<VideoEntity?>

    @Query("SELECT * FROM video_items WHERE id = :id")
    suspend fun get(id: String): VideoEntity?

    @Query("SELECT * FROM video_items")
    suspend fun allNow(): List<VideoEntity>

    @Upsert
    suspend fun upsert(items: List<VideoEntity>)

    @Query("UPDATE video_items SET favorite = :on WHERE id = :id")
    suspend fun setFavorite(id: String, on: Boolean)

    @Query("UPDATE video_items SET isNew = 0 WHERE id = :id")
    suspend fun markSeen(id: String)

    @Query("SELECT COUNT(*) FROM video_items WHERE sourceId = :sourceId")
    suspend fun countBySource(sourceId: String): Int
}

@Dao
interface GalleryDao {
    @Query("SELECT * FROM gallery_items ORDER BY CASE WHEN publishedAt = 0 THEN 1 ELSE 0 END, publishedAt DESC, title ASC")
    fun observeAll(): Flow<List<GalleryEntity>>

    @Query("SELECT * FROM gallery_items WHERE id = :id")
    fun observe(id: String): Flow<GalleryEntity?>

    @Query("SELECT * FROM gallery_items WHERE id = :id")
    suspend fun get(id: String): GalleryEntity?

    @Query("SELECT * FROM gallery_items")
    suspend fun allNow(): List<GalleryEntity>

    @Upsert
    suspend fun upsert(items: List<GalleryEntity>)

    @Query("SELECT COUNT(*) FROM gallery_items WHERE sourceId = :sourceId")
    suspend fun countBySource(sourceId: String): Int
}

@Dao
interface SourceStatusDao {
    @Query("SELECT * FROM source_status")
    fun observeAll(): Flow<List<SourceStatusEntity>>

    @Query("SELECT * FROM source_status WHERE sourceId = :sourceId")
    suspend fun get(sourceId: String): SourceStatusEntity?

    @Upsert
    suspend fun upsert(item: SourceStatusEntity)

    @Upsert
    suspend fun upsert(items: List<SourceStatusEntity>)
}

@Dao
interface SyncMetaDao {
    @Query("SELECT * FROM sync_meta")
    fun observeAll(): Flow<List<SyncMetaEntity>>

    @Query("SELECT value FROM sync_meta WHERE `key` = :key")
    suspend fun get(key: String): String?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun put(item: SyncMetaEntity)
}
