package com.mystore.manager.domain.repository

import androidx.paging.PagingSource
import com.mystore.manager.data.local.entity.AuditLogEntity
import kotlinx.coroutines.flow.Flow

interface AuditRepository {
    fun getLogsPaged(): PagingSource<Int, AuditLogEntity>
    fun getRecentLogs(limit: Int = 20): Flow<List<AuditLogEntity>>
    suspend fun log(action: String, entityName: String, entityId: Long? = null, details: String)
}
