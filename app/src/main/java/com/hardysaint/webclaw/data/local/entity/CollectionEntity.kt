package com.hardysaint.webclaw.data.local.entity

import androidx.room.Embedded
import androidx.room.Entity
import androidx.room.ForeignKey
import androidx.room.Index
import androidx.room.PrimaryKey
import com.hardysaint.webclaw.domain.model.MediaCollection

@Entity(tableName = "collections", indices = [Index(value = ["createdAt"])])
data class CollectionEntity(
    @PrimaryKey val id: String,
    val name: String,
    val description: String?,
    val createdAt: Long,
)

@Entity(
    tableName = "collection_media",
    primaryKeys = ["collectionId", "mediaId"],
    foreignKeys = [
        ForeignKey(
            entity = CollectionEntity::class,
            parentColumns = ["id"],
            childColumns = ["collectionId"],
            onDelete = ForeignKey.CASCADE,
        ),
        ForeignKey(
            entity = SavedMediaEntity::class,
            parentColumns = ["id"],
            childColumns = ["mediaId"],
            onDelete = ForeignKey.CASCADE,
        ),
    ],
    indices = [Index(value = ["mediaId"])],
)
data class CollectionMediaCrossRef(
    val collectionId: String,
    val mediaId: String,
    val addedAt: Long,
)

data class CollectionWithCount(
    @Embedded val collection: CollectionEntity,
    val mediaCount: Int,
)

fun CollectionWithCount.toDomain(): MediaCollection = MediaCollection(
    id = collection.id,
    name = collection.name,
    description = collection.description,
    createdAt = collection.createdAt,
    mediaCount = mediaCount,
)
