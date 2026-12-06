package com.hardysaint.webclaw

import android.content.Context
import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.hardysaint.webclaw.data.database.WebClawDatabase
import com.hardysaint.webclaw.data.repository.LibraryRepositoryImpl
import com.hardysaint.webclaw.domain.model.MediaItem
import com.hardysaint.webclaw.domain.model.MediaType
import com.hardysaint.webclaw.domain.model.ProviderId
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.test.runTest
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class WebClawDatabaseTest {

    private lateinit var db: WebClawDatabase
    private lateinit var libraryRepository: LibraryRepositoryImpl

    @Before
    fun createDb() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        db = Room.inMemoryDatabaseBuilder(context, WebClawDatabase::class.java)
            .allowMainThreadQueries()
            .build()
        libraryRepository = LibraryRepositoryImpl(db.savedMediaDao(), db.collectionDao())
    }

    @After
    fun closeDb() {
        db.close()
    }

    @Test
    fun bookmarkFavoriteAndCollectionPersistence() = runTest {
        val item = MediaItem(
            id = "nasa:PIA12345",
            providerId = ProviderId.NASA,
            externalId = "PIA12345",
            title = "Carina Nebula",
            mediaType = MediaType.IMAGE,
            thumbnailUrl = "https://images-assets.nasa.gov/image/PIA12345/thumb.jpg",
            sourceUrl = "https://images.nasa.gov/details/PIA12345",
            tags = listOf("nebula", "space")
        )

        assertTrue(libraryRepository.toggleBookmark(item))
        assertEquals(1, libraryRepository.observeSavedMedia().first().size)

        val colId = libraryRepository.createCollection("Deep Space", "Favorite astronomy captures")
        libraryRepository.addMediaToCollection(colId, item)

        val detail = libraryRepository.observeCollectionDetail(colId).first()
        assertEquals("Deep Space", detail?.collection?.name)
        assertEquals(1, detail?.items?.size)

        libraryRepository.renameCollection(colId, "Cosmos", "Updated")
        assertEquals("Cosmos", libraryRepository.observeCollectionDetail(colId).first()?.collection?.name)

        assertTrue(libraryRepository.toggleFavorite(item))
        assertEquals(1, libraryRepository.observeFavorites().first().size)

        // Removing bookmark keeps favorite intact
        assertFalse(libraryRepository.toggleBookmark(item))
        assertEquals(1, libraryRepository.observeFavorites().first().size)

        libraryRepository.deleteCollection(colId)
        assertTrue(libraryRepository.observeCollections().first().isEmpty())
    }
}
