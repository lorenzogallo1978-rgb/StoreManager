package com.mystore.manager.data.repository

import androidx.paging.PagingSource
import com.mystore.manager.data.local.AppDatabase
import com.mystore.manager.data.local.entity.AuditLogEntity
import com.mystore.manager.domain.repository.AuditRepository
import kotlinx.coroutines.flow.Flow
import javax.inject.Inject
import javax.inject.Singleton

@Singleton
class AuditRepositoryImpl @Inject constructor(
    db: AppDatabase
) : AuditRepository {

    private val auditDao = db.auditDao()

    override fun getLogsPaged(): PagingSource<Int, AuditLogEntity> = auditDao.getLogsPaged()

    override fun getRecentLogs(limit: Int): Flow<List<AuditLogEntity>> = auditDao.getRecentLogs(limit)

    override suspend fun log(action: String, entityName: String, entityId: Long?, details: String) {
        auditDao.insertLog(
            AuditLogEntity(
                action = action,
                entityName = entityName,
                entityId = entityId,
                details = details
            )
        )
    }
}
