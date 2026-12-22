package com.example.data

import android.content.Context
import android.net.Uri
import androidx.room.ColumnInfo
import androidx.room.Dao
import androidx.room.Database
import androidx.room.Entity
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.PrimaryKey
import androidx.room.Query
import androidx.room.Room
import androidx.room.RoomDatabase
import androidx.room.migration.Migration
import androidx.sqlite.db.SupportSQLiteDatabase
import com.example.model.AppState
import com.example.model.AuditAction
import com.example.model.AuditLogEntry
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.withContext
import java.io.File
import java.security.MessageDigest

private fun localOwnerScope(ownerUid: String?): String {
    if (ownerUid.isNullOrBlank()) return "unauthenticated"
    val digest = MessageDigest.getInstance("SHA-256").digest(ownerUid.toByteArray(Charsets.UTF_8))
    return digest.joinToString("") { byte ->
        (byte.toInt() and 0xff).toString(16).padStart(2, '0')
    }
}

@Entity(tableName = "app_snapshot")
data class AppSnapshotEntity(
    @PrimaryKey val id: Int = 1,
    val stateJson: String,
    val updatedAtMillis: Long,
    @ColumnInfo(defaultValue = "2")
    val schemaVersion: Int = 2
)

@Entity(tableName = "audit_logs")
data class AuditLogEntity(
    @PrimaryKey val id: String,
    val timestampMillis: Long,
    val userEmail: String,
    val entityType: String,
    val entityId: String,
    val action: String,
    val beforeSummary: String,
    val afterSummary: String,
    @ColumnInfo(defaultValue = "0")
    val isClosedDayAdjustment: Boolean = false
)

@Dao
interface AppSnapshotDao {
    @Query("SELECT * FROM app_snapshot WHERE id = 1")
    fun observeSnapshot(): Flow<AppSnapshotEntity?>

    @Query("SELECT * FROM app_snapshot WHERE id = 1")
    suspend fun getSnapshot(): AppSnapshotEntity?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun saveSnapshot(entity: AppSnapshotEntity)
}

@Dao
interface AuditLogDao {
    @Query("SELECT * FROM audit_logs ORDER BY timestampMillis DESC")
    fun observeLogs(): Flow<List<AuditLogEntity>>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertLogs(logs: List<AuditLogEntity>)
}

@Database(
    entities = [AppSnapshotEntity::class, AuditLogEntity::class],
    version = 2,
    exportSchema = false
)
abstract class AlAmirDatabase : RoomDatabase() {
    abstract fun snapshotDao(): AppSnapshotDao
    abstract fun auditLogDao(): AuditLogDao

    companion object {
        private val INSTANCES = mutableMapOf<String, AlAmirDatabase>()

        val MIGRATION_1_2 = object : Migration(1, 2) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL(
                    """
                    CREATE TABLE IF NOT EXISTS `audit_logs` (
                        `id` TEXT NOT NULL PRIMARY KEY,
                        `timestampMillis` INTEGER NOT NULL,
                        `userEmail` TEXT NOT NULL,
                        `entityType` TEXT NOT NULL,
                        `entityId` TEXT NOT NULL,
                        `action` TEXT NOT NULL,
                        `beforeSummary` TEXT NOT NULL,
                        `afterSummary` TEXT NOT NULL,
                        `isClosedDayAdjustment` INTEGER NOT NULL DEFAULT 0
                    )
                    """.trimIndent()
                )
                db.execSQL(
                    "ALTER TABLE `app_snapshot` ADD COLUMN `schemaVersion` INTEGER NOT NULL DEFAULT 2"
                )
            }
        }

        fun getInstance(context: Context, ownerUid: String?): AlAmirDatabase {
            val ownerScope = localOwnerScope(ownerUid)
            return synchronized(this) {
                INSTANCES.getOrPut(ownerScope) {
                    Room.databaseBuilder(
                        context.applicationContext,
                        AlAmirDatabase::class.java,
                        "alamir_pro_ledger_$ownerScope.db"
                    )
                        .addMigrations(MIGRATION_1_2)
                        .build()
                }
            }
        }
    }
}

class AlAmirRepository(private val context: Context, ownerUid: String? = null) {
    private val ownerScope = localOwnerScope(ownerUid)
    private val db = AlAmirDatabase.getInstance(context, ownerUid)
    private val dao = db.snapshotDao()
    private val auditDao = db.auditLogDao()

    val stateFlow: Flow<AppState?> = dao.observeSnapshot().map { entity ->
        entity?.let {
            runCatching { StateSerializer.fromJsonString(it.stateJson) }.getOrNull()
        }
    }

    val auditLogsFlow: Flow<List<AuditLogEntry>> = auditDao.observeLogs().map { rows ->
        rows.map { r ->
            AuditLogEntry(
                id = r.id,
                timestampMillis = r.timestampMillis,
                userEmail = r.userEmail,
                entityType = r.entityType,
                entityId = r.entityId,
                action = runCatching { AuditAction.valueOf(r.action) }.getOrDefault(AuditAction.EDIT),
                beforeSummary = r.beforeSummary,
                afterSummary = r.afterSummary,
                isClosedDayAdjustment = r.isClosedDayAdjustment
            )
        }
    }

    suspend fun ensureInitialized(): AppState = withContext(Dispatchers.IO) {
        val existing = dao.getSnapshot()
        if (existing != null) {
            runCatching { StateSerializer.fromJsonString(existing.stateJson) }
                .getOrElse {
                    val fresh = SeedData.createInitialState()
                    saveState(fresh)
                    fresh
                }
        } else {
            val fresh = SeedData.createInitialState()
            saveState(fresh)
            fresh
        }
    }

    suspend fun saveState(state: AppState) = withContext(Dispatchers.IO) {
        val json = StateSerializer.toJsonString(state)
        dao.saveSnapshot(
            AppSnapshotEntity(
                id = 1,
                stateJson = json,
                updatedAtMillis = System.currentTimeMillis(),
                schemaVersion = 2
            )
        )
        if (state.auditLogs.isNotEmpty()) {
            auditDao.insertLogs(
                state.auditLogs.map { log ->
                    AuditLogEntity(
                        id = log.id,
                        timestampMillis = log.timestampMillis,
                        userEmail = log.userEmail,
                        entityType = log.entityType,
                        entityId = log.entityId,
                        action = log.action.name,
                        beforeSummary = log.beforeSummary,
                        afterSummary = log.afterSummary,
                        isClosedDayAdjustment = log.isClosedDayAdjustment
                    )
                }
            )
        }
    }

    suspend fun copyLogoToInternalStorage(sourceUri: Uri): String = withContext(Dispatchers.IO) {
        val dir = File(context.filesDir, "shop_assets/$ownerScope").apply { mkdirs() }
        val target = File(dir, "shop_logo_${System.currentTimeMillis()}.jpg")
        // Clean previous logos to avoid accumulating junk
        dir.listFiles()?.forEach { old -> if (old.name.startsWith("shop_logo_")) old.delete() }
        context.contentResolver.openInputStream(sourceUri)?.use { inp ->
            target.outputStream().use { out -> inp.copyTo(out) }
        } ?: error("تعذر قراءة صورة الشعار")
        target.absolutePath
    }

    suspend fun saveEncryptedDriveVault(state: AppState, email: String): File = withContext(Dispatchers.IO) {
        val json = StateSerializer.toJsonString(state)
        val encrypted = CryptoBackupManager.encryptJson(json, email)
        val dir = File(context.filesDir, "drive_vault/$ownerScope").apply { mkdirs() }
        val file = File(dir, "alamir_pro_backup.enc")
        file.writeText(encrypted, Charsets.UTF_8)
        file
    }

    suspend fun loadEncryptedDriveVault(email: String): AppState? = withContext(Dispatchers.IO) {
        val file = File(File(context.filesDir, "drive_vault/$ownerScope"), "alamir_pro_backup.enc")
        if (!file.exists()) return@withContext null
        val plain = CryptoBackupManager.decryptJson(file.readText(Charsets.UTF_8), email)
        StateSerializer.fromJsonString(plain)
    }
}
