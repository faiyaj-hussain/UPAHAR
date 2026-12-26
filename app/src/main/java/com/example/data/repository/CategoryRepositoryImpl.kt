package com.example.data.repository

import com.example.core.OperationType
import com.example.core.handleFirestoreError
import com.example.data.dto.CategoryDto
import com.example.domain.model.GiftCategory
import com.example.domain.repository.CategoryRepository
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.FirebaseFirestoreException
import com.google.firebase.firestore.snapshots
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.emitAll
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.map
import javax.inject.Inject
import javax.inject.Singleton

@Singleton
class CategoryRepositoryImpl @Inject constructor(
    private val db: FirebaseFirestore,
    private val auth: FirebaseAuth,
) : CategoryRepository {

    override fun observeActiveCategories(): Flow<List<GiftCategory>> = flow {
        if (auth.currentUser == null) {
            emit(GiftCategory.DefaultCatalog)
            return@flow
        }
        emitAll(
            db.collection(CATEGORIES_COLLECTION)
                .snapshots()
                .map { snapshot ->
                    val remote = snapshot.documents
                        .mapNotNull { doc -> doc.toObject(CategoryDto::class.java)?.toDomain() }
                        .filter { it.active }
                        .sortedBy { it.sortOrder }
                    if (remote.isNotEmpty()) remote else GiftCategory.DefaultCatalog
                }
                .catch { error ->
                    val firestoreError = generateSequence(error) { it.cause }
                        .filterIsInstance<FirebaseFirestoreException>()
                        .firstOrNull()
                    if (firestoreError == null && error is CancellationException) throw error
                    val exceptionToLog = firestoreError ?: (error as? Exception)
                    if (exceptionToLog != null && auth.currentUser != null) {
                        handleFirestoreError(exceptionToLog, OperationType.LIST, CATEGORIES_COLLECTION)
                    }
                    // Fall back cleanly to built-in PRD catalog if remote collection is unavailable
                    emit(GiftCategory.DefaultCatalog)
                }
        )
    }

    private companion object {
        const val CATEGORIES_COLLECTION = "categories"
    }
}
