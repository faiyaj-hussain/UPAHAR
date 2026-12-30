package com.example.data.repository

import androidx.core.net.toUri
import com.example.core.AppConfig
import com.example.core.GeohashUtils
import com.example.core.OperationType
import com.example.core.SearchTokenizer
import com.example.core.handleFirestoreError
import com.example.data.dto.GiftItemDto
import com.example.data.media.ListingStorageDataSource
import com.example.domain.model.DiscoveredGiftItem
import com.example.domain.model.DiscoveryFilter
import com.example.domain.model.DiscoverySortOrder
import com.example.domain.model.GiftItem
import com.example.domain.model.ItemStatus
import com.example.domain.model.ListingPhotoInput
import com.example.domain.model.PhotoUploadProgress
import com.example.domain.model.SaveListingDraft
import com.example.domain.repository.ItemRepository
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.firestore.DocumentSnapshot
import com.google.firebase.firestore.FieldValue
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.FirebaseFirestoreException
import com.google.firebase.firestore.snapshots
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.emitAll
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.tasks.await
import java.util.Locale
import javax.inject.Inject
import javax.inject.Singleton

@Singleton
class ItemRepositoryImpl @Inject constructor(
    private val db: FirebaseFirestore,
    private val auth: FirebaseAuth,
    private val storageDataSource: ListingStorageDataSource,
) : ItemRepository {

    private fun requireUserId(): String =
        auth.currentUser?.uid
            ?: throw IllegalStateException("User must be signed in with Google before accessing Firestore.")

    override suspend fun fetchNearbyItems(
        filter: DiscoveryFilter,
        limit: Int,
    ): Result<List<DiscoveredGiftItem>> {
        return try {
            requireUserId()
            val centerLat = filter.centerLat
            val centerLng = filter.centerLng
            val radiusKm = filter.radiusKm

            val rawItems: List<GiftItem> = if (radiusKm != null && centerLat != null && centerLng != null) {
                val bounds = GeohashUtils.queryBoundsForRadius(
                    centerLat = centerLat,
                    centerLng = centerLng,
                    radiusKm = radiusKm.toDouble(),
                )
                val perRangeLimit = (limit.coerceAtLeast(20)).toLong()
                val rangeLists = coroutineScope {
                    bounds.map { bound ->
                        async {
                            val snapshot = db.collection(ITEMS_COLLECTION)
                                .whereIn("status", HOME_FEED_STATUS_WIRE_VALUES)
                                .orderBy("geohash")
                                .startAt(bound.startHash)
                                .endAt(bound.endHash)
                                .limit(perRangeLimit)
                                .get()
                                .await()
                            snapshot.documents.mapNotNull { doc ->
                                doc.toObject(
                                    GiftItemDto::class.java,
                                    DocumentSnapshot.ServerTimestampBehavior.ESTIMATE,
                                )?.toDomain(doc.id)
                            }
                        }
                    }.awaitAll()
                }
                rangeLists.flatten().distinctBy { it.id }
            } else {
                // Entire supported area (or no coordinates set yet): single-field status query
                val snapshot = db.collection(ITEMS_COLLECTION)
                    .whereIn("status", HOME_FEED_STATUS_WIRE_VALUES)
                    .limit(limit.coerceAtLeast(30).toLong())
                    .get()
                    .await()
                snapshot.documents.mapNotNull { doc ->
                    doc.toObject(
                        GiftItemDto::class.java,
                        DocumentSnapshot.ServerTimestampBehavior.ESTIMATE,
                    )?.toDomain(doc.id)
                }
            }

            val sorted = filterAndSortHomeFeedItems(rawItems = rawItems, filter = filter)

            Result.success(sorted)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.LIST, ITEMS_COLLECTION)
            Result.failure(e)
        }
    }

    override fun observeItem(itemId: String): Flow<GiftItem?> = flow {
        if (itemId.isBlank() || auth.currentUser == null) {
            emit(null)
            return@flow
        }
        val path = "$ITEMS_COLLECTION/$itemId"
        emitAll(
            db.collection(ITEMS_COLLECTION).document(itemId)
                .snapshots()
                .map { snapshot ->
                    if (!snapshot.exists()) {
                        null
                    } else {
                        snapshot.toObject(
                            GiftItemDto::class.java,
                            DocumentSnapshot.ServerTimestampBehavior.ESTIMATE,
                        )?.toDomain(snapshot.id)
                    }
                }
                .catch { error ->
                    val firestoreError = generateSequence(error) { it.cause }
                        .filterIsInstance<FirebaseFirestoreException>()
                        .firstOrNull()
                    if (firestoreError == null && error is CancellationException) throw error
                    val exceptionToLog = firestoreError ?: (error as? Exception)
                    if (exceptionToLog != null && auth.currentUser != null) {
                        handleFirestoreError(exceptionToLog, OperationType.GET, path)
                    }
                    throw error
                }
        )
    }

    override fun observeOwnerItems(ownerId: String): Flow<List<GiftItem>> = flow {
        if (ownerId.isBlank() || auth.currentUser?.uid != ownerId) {
            emit(emptyList())
            return@flow
        }
        val path = "$ITEMS_COLLECTION?ownerId=$ownerId"
        emitAll(
            db.collection(ITEMS_COLLECTION)
                .whereEqualTo("ownerId", ownerId)
                .snapshots()
                .map { snapshot ->
                    snapshot.documents
                        .mapNotNull { doc ->
                            doc.toObject(
                                GiftItemDto::class.java,
                                DocumentSnapshot.ServerTimestampBehavior.ESTIMATE,
                            )?.toDomain(doc.id)
                        }
                        .sortedByDescending { it.updatedAtEpochMillis ?: it.createdAtEpochMillis ?: 0L }
                }
                .catch { error ->
                    val firestoreError = generateSequence(error) { it.cause }
                        .filterIsInstance<FirebaseFirestoreException>()
                        .firstOrNull()
                    if (firestoreError == null && error is CancellationException) throw error
                    val exceptionToLog = firestoreError ?: (error as? Exception)
                    if (exceptionToLog != null && auth.currentUser?.uid == ownerId) {
                        handleFirestoreError(exceptionToLog, OperationType.LIST, path)
                    }
                    throw error
                }
        )
    }

    override suspend fun createListing(
        draft: SaveListingDraft,
        ownerName: String,
        ownerPhotoUrl: String?,
        onUploadProgress: (PhotoUploadProgress) -> Unit,
    ): Result<String> {
        val uploadedPaths = mutableListOf<String>()
        var docPath = ITEMS_COLLECTION
        return try {
            val ownerId = requireUserId()
            validateDraft(draft)

            val docRef = db.collection(ITEMS_COLLECTION).document()
            val itemId = docRef.id
            docPath = docRef.path

            val resolvedUrls = uploadDraftPhotos(
                ownerId = ownerId,
                itemId = itemId,
                photos = draft.photos,
                uploadedPathsOut = uploadedPaths,
                onUploadProgress = onUploadProgress,
            )

            val trimmedTitle = draft.title.trim()
            val titleLower = trimmedTitle.lowercase(Locale.ROOT)
            val tokens = SearchTokenizer.tokenize(trimmedTitle)
            val coarseLat = GeohashUtils.coarsenCoordinate(draft.latitudeApprox)
            val coarseLng = GeohashUtils.coarsenCoordinate(draft.longitudeApprox)
            val geohash = GeohashUtils.encode(coarseLat, coarseLng, AppConfig.GEOHASH_STORE_PRECISION)
            val safeOwnerName = ownerName.trim().take(AppConfig.DISPLAY_NAME_MAX_LENGTH)
                .ifBlank { "UPAHAR Neighbor" }
            val safeOwnerPhoto = ownerPhotoUrl?.trim()?.takeIf { it.isNotEmpty() && it.length <= 500 }

            val payload = mutableMapOf<String, Any>(
                "ownerId" to ownerId,
                "ownerName" to safeOwnerName,
                "title" to trimmedTitle,
                "titleLower" to titleLower,
                "searchTokens" to tokens,
                "description" to draft.description.trim(),
                "categoryId" to draft.categoryId,
                "condition" to draft.condition.wireValue,
                "areaLabel" to draft.areaLabel.trim(),
                "latitudeApprox" to coarseLat,
                "longitudeApprox" to coarseLng,
                "geohash" to geohash,
                "photoUrls" to resolvedUrls,
                "status" to ItemStatus.AVAILABLE.wireValue,
                "requestCount" to 0,
                "createdAt" to FieldValue.serverTimestamp(),
                "updatedAt" to FieldValue.serverTimestamp(),
            )
            if (safeOwnerPhoto != null) {
                payload["ownerPhotoUrl"] = safeOwnerPhoto
            }

            docRef.set(payload).await()
            Result.success(itemId)
        } catch (e: CancellationException) {
            storageDataSource.deleteByStoragePaths(uploadedPaths)
            throw e
        } catch (e: Exception) {
            storageDataSource.deleteByStoragePaths(uploadedPaths)
            handleFirestoreError(e, OperationType.CREATE, docPath)
            Result.failure(e)
        }
    }

    override suspend fun updateListing(
        itemId: String,
        draft: SaveListingDraft,
        existingPhotoUrls: List<String>,
        ownerName: String,
        ownerPhotoUrl: String?,
        onUploadProgress: (PhotoUploadProgress) -> Unit,
    ): Result<Unit> {
        val uploadedPaths = mutableListOf<String>()
        val docPath = "$ITEMS_COLLECTION/$itemId"
        return try {
            val ownerId = requireUserId()
            require(itemId.isNotBlank()) { "Item ID is required for update." }
            validateDraft(draft)

            val resolvedUrls = uploadDraftPhotos(
                ownerId = ownerId,
                itemId = itemId,
                photos = draft.photos,
                uploadedPathsOut = uploadedPaths,
                onUploadProgress = onUploadProgress,
            )

            val trimmedTitle = draft.title.trim()
            val titleLower = trimmedTitle.lowercase(Locale.ROOT)
            val tokens = SearchTokenizer.tokenize(trimmedTitle)
            val coarseLat = GeohashUtils.coarsenCoordinate(draft.latitudeApprox)
            val coarseLng = GeohashUtils.coarsenCoordinate(draft.longitudeApprox)
            val geohash = GeohashUtils.encode(coarseLat, coarseLng, AppConfig.GEOHASH_STORE_PRECISION)
            val safeOwnerName = ownerName.trim().take(AppConfig.DISPLAY_NAME_MAX_LENGTH)
                .ifBlank { "UPAHAR Neighbor" }
            val safeOwnerPhoto = ownerPhotoUrl?.trim()?.takeIf { it.isNotEmpty() && it.length <= 500 }

            val updates = mutableMapOf<String, Any>(
                "ownerName" to safeOwnerName,
                "title" to trimmedTitle,
                "titleLower" to titleLower,
                "searchTokens" to tokens,
                "description" to draft.description.trim(),
                "categoryId" to draft.categoryId,
                "condition" to draft.condition.wireValue,
                "areaLabel" to draft.areaLabel.trim(),
                "latitudeApprox" to coarseLat,
                "longitudeApprox" to coarseLng,
                "geohash" to geohash,
                "photoUrls" to resolvedUrls,
                "updatedAt" to FieldValue.serverTimestamp(),
            )
            if (safeOwnerPhoto != null) {
                updates["ownerPhotoUrl"] = safeOwnerPhoto
            }

            db.collection(ITEMS_COLLECTION).document(itemId).update(updates).await()

            // Best-effort cleanup of photos removed by the owner
            val removedUrls = existingPhotoUrls.filterNot { it in resolvedUrls }
            if (removedUrls.isNotEmpty()) {
                storageDataSource.deleteByDownloadUrls(removedUrls)
            }

            Result.success(Unit)
        } catch (e: CancellationException) {
            storageDataSource.deleteByStoragePaths(uploadedPaths)
            throw e
        } catch (e: Exception) {
            storageDataSource.deleteByStoragePaths(uploadedPaths)
            handleFirestoreError(e, OperationType.UPDATE, docPath)
            Result.failure(e)
        }
    }

    override suspend fun softRemoveListing(itemId: String): Result<Unit> {
        val docPath = "$ITEMS_COLLECTION/$itemId"
        return try {
            val ownerId = requireUserId()
            require(itemId.isNotBlank()) { "Item ID is required." }

            val docRef = db.collection(ITEMS_COLLECTION).document(itemId)
            val existingPhotoUrls = runCatching {
                val snapshot = docRef.get().await()
                val dto = snapshot.toObject(GiftItemDto::class.java)
                if (dto != null && dto.ownerId == ownerId) {
                    dto.photoUrls.filter { it.isNotBlank() }
                } else {
                    emptyList()
                }
            }.getOrDefault(emptyList())

            docRef.update(
                mapOf(
                    "status" to ItemStatus.REMOVED.wireValue,
                    "updatedAt" to FieldValue.serverTimestamp(),
                )
            ).await()

            if (existingPhotoUrls.isNotEmpty()) {
                storageDataSource.deleteByDownloadUrls(existingPhotoUrls)
            }

            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, docPath)
            Result.failure(e)
        }
    }

    private suspend fun uploadDraftPhotos(
        ownerId: String,
        itemId: String,
        photos: List<ListingPhotoInput>,
        uploadedPathsOut: MutableList<String>,
        onUploadProgress: (PhotoUploadProgress) -> Unit,
    ): List<String> {
        val localCount = photos.count { it is ListingPhotoInput.LocalUri }
        var uploadedLocalIndex = 0
        val resolvedUrls = mutableListOf<String>()

        for (photo in photos) {
            when (photo) {
                is ListingPhotoInput.ExistingUrl -> {
                    resolvedUrls.add(photo.url)
                }
                is ListingPhotoInput.LocalUri -> {
                    val currentIdx = ++uploadedLocalIndex
                    onUploadProgress(PhotoUploadProgress(currentIdx, localCount.coerceAtLeast(1), 0f))
                    val uploaded = storageDataSource.uploadListingPhoto(
                        ownerId = ownerId,
                        itemId = itemId,
                        localUri = photo.uriString.toUri(),
                        onProgress = { fraction ->
                            onUploadProgress(PhotoUploadProgress(currentIdx, localCount.coerceAtLeast(1), fraction))
                        },
                    ).getOrThrow()
                    uploadedPathsOut.add(uploaded.storagePath)
                    resolvedUrls.add(uploaded.downloadUrl)
                }
            }
        }
        return resolvedUrls
    }

    private fun validateDraft(draft: SaveListingDraft) {
        val title = draft.title.trim()
        val description = draft.description.trim()
        val area = draft.areaLabel.trim()
        require(title.length in AppConfig.LISTING_TITLE_MIN_LENGTH..AppConfig.LISTING_TITLE_MAX_LENGTH) {
            "Title must be ${AppConfig.LISTING_TITLE_MIN_LENGTH}–${AppConfig.LISTING_TITLE_MAX_LENGTH} characters."
        }
        require(description.length in AppConfig.LISTING_DESCRIPTION_MIN_LENGTH..AppConfig.LISTING_DESCRIPTION_MAX_LENGTH) {
            "Description must be ${AppConfig.LISTING_DESCRIPTION_MIN_LENGTH}–${AppConfig.LISTING_DESCRIPTION_MAX_LENGTH} characters."
        }
        require(area.length in AppConfig.LISTING_AREA_MIN_LENGTH..AppConfig.LISTING_AREA_MAX_LENGTH) {
            "Approximate area must be ${AppConfig.LISTING_AREA_MIN_LENGTH}–${AppConfig.LISTING_AREA_MAX_LENGTH} characters."
        }
        require(draft.photos.size in AppConfig.MIN_LISTING_PHOTOS..AppConfig.MAX_LISTING_PHOTOS) {
            "Select between ${AppConfig.MIN_LISTING_PHOTOS} and ${AppConfig.MAX_LISTING_PHOTOS} photos."
        }
    }

    companion object {
        private const val ITEMS_COLLECTION = "items"

        internal val HOME_FEED_STATUSES: Set<ItemStatus> = setOf(
            ItemStatus.AVAILABLE,
            ItemStatus.RESERVED,
        )

        internal val HOME_FEED_STATUS_WIRE_VALUES: List<String> = listOf(
            ItemStatus.AVAILABLE.wireValue,
            ItemStatus.RESERVED.wireValue,
        )

        internal fun filterAndSortHomeFeedItems(
            rawItems: List<GiftItem>,
            filter: DiscoveryFilter,
        ): List<DiscoveredGiftItem> {
            val centerLat = filter.centerLat
            val centerLng = filter.centerLng
            val radiusKm = filter.radiusKm

            val discovered = rawItems
                .asSequence()
                .filter { it.status in HOME_FEED_STATUSES }
                .filter { item ->
                    filter.categoryId == null || item.categoryId == filter.categoryId
                }
                .filter { item ->
                    filter.condition == null || item.condition == filter.condition
                }
                .filter { item ->
                    filter.query.isBlank() || SearchTokenizer.matchesQuery(
                        titleLower = item.titleLower,
                        searchTokens = item.searchTokens,
                        query = filter.query,
                    )
                }
                .map { item ->
                    val distance = if (centerLat != null && centerLng != null) {
                        GeohashUtils.haversineDistanceKm(
                            lat1 = centerLat,
                            lng1 = centerLng,
                            lat2 = item.latitudeApprox,
                            lng2 = item.longitudeApprox,
                        )
                    } else {
                        null
                    }
                    DiscoveredGiftItem(item = item, distanceKm = distance)
                }
                .filter { entry ->
                    // Uncertainty-aware approximate radius filter avoids hiding nearby gifts across ~1.1 km grid lines
                    radiusKm == null ||
                        centerLat == null ||
                        entry.distanceKm == null ||
                        GeohashUtils.isWithinApproximateRadius(
                            coarseDistanceKm = entry.distanceKm,
                            requestedRadiusKm = radiusKm.toDouble(),
                            centerLat = centerLat,
                        )
                }
                .toList()

            return when (filter.sortOrder) {
                DiscoverySortOrder.NEAREST -> discovered.sortedWith(
                    compareBy<DiscoveredGiftItem> { it.distanceKm ?: Double.MAX_VALUE }
                        .thenByDescending { it.item.createdAtEpochMillis ?: 0L }
                )
                DiscoverySortOrder.MOST_RECENT -> discovered.sortedByDescending {
                    it.item.createdAtEpochMillis ?: 0L
                }
            }
        }
    }
}
