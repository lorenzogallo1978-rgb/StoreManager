package com.mystore.manager.ui.viewmodel

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.mystore.manager.data.datastore.AppSettings
import com.mystore.manager.data.datastore.SettingsDataStore
import com.mystore.manager.data.local.entity.AuditLogEntity
import com.mystore.manager.domain.model.DashboardSummary
import com.mystore.manager.domain.repository.AuditRepository
import com.mystore.manager.domain.usecase.GetDashboardSummaryUseCase
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.stateIn
import javax.inject.Inject

@HiltViewModel
class DashboardViewModel @Inject constructor(
    getDashboardSummary: GetDashboardSummaryUseCase,
    auditRepository: AuditRepository,
    settingsDataStore: SettingsDataStore
) : ViewModel() {

    val summary: StateFlow<DashboardSummary> = getDashboardSummary()
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), DashboardSummary())

    val recentLogs: StateFlow<List<AuditLogEntity>> = auditRepository.getRecentLogs(10)
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val settings: StateFlow<AppSettings> = settingsDataStore.settingsFlow
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), AppSettings())
}
