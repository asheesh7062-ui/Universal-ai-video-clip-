package com.example.data.remote

import android.content.Context
import android.os.Build
import com.example.R
import com.example.core.firebase.OperationType
import com.example.core.firebase.handleFirestoreError
import com.example.data.local.ProjectDao
import com.example.data.local.ProjectEntity
import com.example.data.local.SubtitleChapterDao
import com.google.firebase.Firebase
import com.google.firebase.FirebaseApp
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.auth.auth
import com.google.firebase.firestore.DocumentSnapshot
import com.google.firebase.firestore.FieldValue
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.FirebaseFirestoreException
import com.google.firebase.firestore.Query
import com.google.firebase.firestore.snapshots
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.emitAll
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.tasks.await

class FirebaseCloudRepository(
    private val db: FirebaseFirestore?,
    private val auth: FirebaseAuth?,
    private val projectDao: ProjectDao,
    private val subtitleChapterDao: SubtitleChapterDao
) {
    constructor(
        context: Context,
        projectDao: ProjectDao,
        subtitleChapterDao: SubtitleChapterDao
    ) : this(
        db = if (FirebaseApp.getApps(context.applicationContext).isNotEmpty()) {
            runCatching {
                val appCtx = context.applicationContext
                val dbResId = appCtx.resources.getIdentifier("firestore_database_id", "string", appCtx.packageName)
                val dbId = if (dbResId != 0) appCtx.getString(dbResId).takeIf { it.isNotBlank() } else null
                if (dbId != null) FirebaseFirestore.getInstance(dbId) else FirebaseFirestore.getInstance()
            }.getOrNull()
        } else null,
        auth = if (FirebaseApp.getApps(context.applicationContext).isNotEmpty()) {
            runCatching { Firebase.auth }.getOrNull()
        } else null,
        projectDao = projectDao,
        subtitleChapterDao = subtitleChapterDao
    )

    private fun requireDb(): FirebaseFirestore {
        return db ?: throw IllegalStateException(
            "Firebase Cloud Sync is unavailable because google-services.json was not bundled in this build."
        )
    }

    private fun requireUserId(): String {
        return auth?.currentUser?.uid?.takeIf { it.isNotBlank() }
            ?: throw IllegalStateException("User must sign in with Google before accessing Cloud Sync.")
    }

    fun observeCloudProjects(): Flow<List<CloudProject>> = flow {
        val firestore = db
        val uid = auth?.currentUser?.uid?.takeIf { it.isNotBlank() }
        if (firestore == null || uid == null) {
            emit(emptyList())
            return@flow
        }
        val path = "users/$uid/projects"
        emitAll(
            firestore.collection("users").document(uid).collection("projects")
                .orderBy("updatedAt", Query.Direction.DESCENDING)
                .snapshots()
                .map { snapshot ->
                    snapshot.toObjects(
                        CloudProject::class.java,
                        DocumentSnapshot.ServerTimestampBehavior.ESTIMATE
                    )
                }
                .catch { error ->
                    val firestoreError = generateSequence(error) { it.cause }
                        .filterIsInstance<FirebaseFirestoreException>()
                        .firstOrNull()
                    if (firestoreError == null && error is CancellationException) throw error
                    val ex = firestoreError ?: (error as? Exception)
                    if (ex != null && auth.currentUser?.uid == uid) {
                        handleFirestoreError(ex, OperationType.LIST, path)
                    }
                    throw error
                }
        )
    }

    fun observeBackupSnapshots(): Flow<List<CloudBackupSnapshot>> = flow {
        val firestore = db
        val uid = auth?.currentUser?.uid?.takeIf { it.isNotBlank() }
        if (firestore == null || uid == null) {
            emit(emptyList())
            return@flow
        }
        val path = "users/$uid/backups"
        emitAll(
            firestore.collection("users").document(uid).collection("backups")
                .orderBy("createdAt", Query.Direction.DESCENDING)
                .snapshots()
                .map { snapshot ->
                    snapshot.toObjects(
                        CloudBackupSnapshot::class.java,
                        DocumentSnapshot.ServerTimestampBehavior.ESTIMATE
                    )
                }
                .catch { error ->
                    val firestoreError = generateSequence(error) { it.cause }
                        .filterIsInstance<FirebaseFirestoreException>()
                        .firstOrNull()
                    if (firestoreError == null && error is CancellationException) throw error
                    val ex = firestoreError ?: (error as? Exception)
                    if (ex != null && auth.currentUser?.uid == uid) {
                        handleFirestoreError(ex, OperationType.LIST, path)
                    }
                    throw error
                }
        )
    }

    fun observePublishRecords(): Flow<List<PublishRecord>> = flow {
        val firestore = db
        val uid = auth?.currentUser?.uid?.takeIf { it.isNotBlank() }
        if (firestore == null || uid == null) {
            emit(emptyList())
            return@flow
        }
        val path = "users/$uid/publishRecords"
        emitAll(
            firestore.collection("users").document(uid).collection("publishRecords")
                .orderBy("createdAt", Query.Direction.DESCENDING)
                .snapshots()
                .map { snapshot ->
                    snapshot.toObjects(
                        PublishRecord::class.java,
                        DocumentSnapshot.ServerTimestampBehavior.ESTIMATE
                    )
                }
                .catch { error ->
                    val firestoreError = generateSequence(error) { it.cause }
                        .filterIsInstance<FirebaseFirestoreException>()
                        .firstOrNull()
                    if (firestoreError == null && error is CancellationException) throw error
                    val ex = firestoreError ?: (error as? Exception)
                    if (ex != null && auth.currentUser?.uid == uid) {
                        handleFirestoreError(ex, OperationType.LIST, path)
                    }
                    throw error
                }
        )
    }

    suspend fun syncProjectToCloud(project: ProjectEntity): Result<Unit> {
        val safeId = PublishRecord.sanitizeId(project.id)
        var docPath = "users/${auth?.currentUser?.uid ?: "unauthenticated"}/projects/$safeId"
        return try {
            val firestore = requireDb()
            val uid = requireUserId()
            val subCount = subtitleChapterDao.countSubtitles(project.id)
            val chapCount = subtitleChapterDao.countChapters(project.id)
            val cloudModel = CloudProject.fromLocal(project, uid, subCount, chapCount)
            val docRef = firestore.collection("users").document(uid).collection("projects").document(safeId)
            docPath = docRef.path
            val existingSnap = docRef.get().await()
            if (existingSnap.exists()) {
                docRef.update(cloudModel.toUpdateMap()).await()
            } else {
                docRef.set(cloudModel.toCreateMap(uid)).await()
            }
            projectDao.updateSyncFlag(project.id, true)
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, docPath)
            Result.failure(e)
        }
    }

    suspend fun deleteCloudProject(projectId: String): Result<Unit> {
        val safeId = PublishRecord.sanitizeId(projectId)
        var docPath = "users/${auth?.currentUser?.uid ?: "unauthenticated"}/projects/$safeId"
        return try {
            val firestore = requireDb()
            val uid = requireUserId()
            val docRef = firestore.collection("users").document(uid).collection("projects").document(safeId)
            docPath = docRef.path
            docRef.delete().await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.DELETE, docPath)
            Result.failure(e)
        }
    }

    suspend fun backupAllLocalProjects(label: String): Result<Int> {
        var docPath = "users/${auth?.currentUser?.uid ?: "unauthenticated"}/backups"
        return try {
            val firestore = requireDb()
            val uid = requireUserId()
            val localProjects = projectDao.getAllProjectsOnce()
            var syncedCount = 0
            var totalDuration = 0L
            for (proj in localProjects) {
                val res = syncProjectToCloud(proj)
                if (res.isSuccess) {
                    syncedCount++
                    totalDuration += proj.durationMs
                }
            }
            val backupId = "bkp_${System.currentTimeMillis()}"
            val docRef = firestore.collection("users").document(uid).collection("backups").document(backupId)
            docPath = docRef.path
            val deviceName = "${Build.MANUFACTURER} ${Build.MODEL}".trim().take(80)
            val snapshot = CloudBackupSnapshot(
                userId = uid,
                label = label.ifBlank { "Studio Backup" },
                projectCount = syncedCount.toLong(),
                totalDurationMs = totalDuration.coerceAtMost(86400000L),
                deviceName = deviceName
            )
            docRef.set(snapshot.toCreateMap(uid)).await()
            Result.success(syncedCount)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, docPath)
            Result.failure(e)
        }
    }

    suspend fun restoreProjectsFromCloud(): Result<Int> {
        val path = "users/${auth?.currentUser?.uid ?: "unauthenticated"}/projects"
        return try {
            val firestore = requireDb()
            val uid = requireUserId()
            val snap = firestore.collection("users").document(uid).collection("projects").get().await()
            val cloudProjects = snap.toObjects(
                CloudProject::class.java,
                DocumentSnapshot.ServerTimestampBehavior.ESTIMATE
            )
            cloudProjects.forEach { cloud ->
                projectDao.upsertProject(cloud.toLocalEntity())
            }
            Result.success(cloudProjects.size)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.LIST, path)
            Result.failure(e)
        }
    }

    suspend fun savePublishRecord(record: PublishRecord): Result<String> {
        val recordId = "pub_${System.currentTimeMillis()}"
        var docPath = "users/${auth?.currentUser?.uid ?: "unauthenticated"}/publishRecords/$recordId"
        return try {
            val firestore = requireDb()
            val uid = requireUserId()
            val docRef = firestore.collection("users").document(uid).collection("publishRecords").document(recordId)
            docPath = docRef.path
            docRef.set(record.toCreateMap(uid)).await()
            Result.success(recordId)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, docPath)
            Result.failure(e)
        }
    }

    suspend fun markPublishRecordShared(recordId: String): Result<Unit> {
        val safeId = PublishRecord.sanitizeId(recordId)
        var docPath = "users/${auth?.currentUser?.uid ?: "unauthenticated"}/publishRecords/$safeId"
        return try {
            val firestore = requireDb()
            val uid = requireUserId()
            val docRef = firestore.collection("users").document(uid).collection("publishRecords").document(safeId)
            docPath = docRef.path
            docRef.update(
                mapOf(
                    "publishStatus" to "SHARED",
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            ).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, docPath)
            Result.failure(e)
        }
    }
}
