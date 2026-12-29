package bi.apdy.backup.viewmodel

import bi.apdy.backup.data.remote.toUserMessage

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import bi.apdy.backup.data.remote.*
import bi.apdy.backup.data.repository.AdminRepository
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.async
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

data class UsersUiState(
    val loading: Boolean = true,
    val users: List<User> = emptyList(),
    val revealedPasswords: Map<String, String> = emptyMap(),
    val error: String? = null
)

data class SecurityCenterUiState(
    val loading: Boolean = true,
    val refreshing: Boolean = false,
    val approvals: List<PendingLoginApproval> = emptyList(),
    val notifications: List<VaultNotification> = emptyList(),
    val audit: List<AuditEvent> = emptyList(),
    val auditFilter: String = "",
    val decidingId: String? = null,
    val error: String? = null,
    val message: String? = null
) {
    val unreadCount: Int get() = notifications.count { it.readAt == null }
}

/** User management for Admins and Super Admins, plus the Super Admin security center. */
class AdminViewModel(
    private val repository: AdminRepository
) : ViewModel() {

    private val _users = MutableStateFlow(UsersUiState())
    val users: StateFlow<UsersUiState> = _users.asStateFlow()

    private val _center = MutableStateFlow(SecurityCenterUiState())
    val center: StateFlow<SecurityCenterUiState> = _center.asStateFlow()

    private suspend fun <T> io(block: suspend () -> T): T = withContext(Dispatchers.Default) { block() }

    // ---- Users ----

    fun loadUsers() {
        viewModelScope.launch {
            _users.update { it.copy(loading = true, error = null) }
            try {
                val list = io { repository.getUsers() }
                _users.update { it.copy(loading = false, users = list) }
            } catch (e: Exception) {
                _users.update { it.copy(loading = false, error = e.toUserMessage("Failed to load users")) }
            }
        }
    }

    fun userById(id: String): User? = _users.value.users.firstOrNull { it.id == id }

    suspend fun createUser(name: String, email: String, password: String, role: String): Result<User> = runCatching {
        val created = io {
            repository.createUser(CreateUserRequest(name.trim(), email.trim(), password.ifBlank { null }, role))
        }
        _users.update { it.copy(users = listOf(created) + it.users) }
        created
    }

    suspend fun deleteUser(user: User, password: String): Result<Unit> = runCatching {
        io { repository.deleteUser(user.id, password) }
        _users.update { state -> state.copy(users = state.users.filterNot { it.id == user.id }) }
    }

    suspend fun updateAdminPassword(user: User, password: String): Result<Unit> = runCatching {
        io { repository.updateAdminPassword(user.id, password) }
        hidePassword(user.id)
    }

    suspend fun revealAdminPassword(user: User, masterKey: String): Result<Unit> = runCatching {
        val password = io { repository.revealAdminPassword(user.id, masterKey) }
        _users.update { it.copy(revealedPasswords = it.revealedPasswords + (user.id to password)) }
    }

    fun hidePassword(userId: String) = _users.update { it.copy(revealedPasswords = it.revealedPasswords - userId) }

    // ---- Security center ----

    fun loadSecurityCenter(quiet: Boolean = false) {
        viewModelScope.launch {
            _center.update { if (quiet) it.copy(refreshing = true) else it.copy(loading = true, error = null) }
            try {
                val filter = _center.value.auditFilter
                val approvals = async { io { repository.getPendingLoginApprovals() } }
                val notifications = async { io { repository.getNotifications() } }
                val audit = async { io { repository.getAuditLog(filter) } }
                _center.update {
                    it.copy(
                        loading = false,
                        refreshing = false,
                        approvals = approvals.await(),
                        notifications = notifications.await(),
                        audit = audit.await()
                    )
                }
            } catch (e: Exception) {
                _center.update {
                    it.copy(loading = false, refreshing = false, error = e.toUserMessage("Could not load security data."))
                }
            }
        }
    }

    fun setAuditFilter(filter: String) = _center.update { it.copy(auditFilter = filter) }

    fun searchAudit() {
        viewModelScope.launch {
            try {
                val audit = io { repository.getAuditLog(_center.value.auditFilter) }
                _center.update { it.copy(audit = audit) }
            } catch (e: Exception) {
                _center.update { it.copy(error = e.toUserMessage("Could not load the audit log.")) }
            }
        }
    }

    fun decide(approval: PendingLoginApproval, selectedNumber: Int?, deny: Boolean) {
        viewModelScope.launch {
            _center.update { it.copy(decidingId = approval.id, error = null, message = null) }
            try {
                io { repository.decideLoginApproval(approval.id, selectedNumber, deny) }
                _center.update {
                    it.copy(decidingId = null, message = if (deny) "Login request denied." else "Login decision recorded.")
                }
                loadSecurityCenter(quiet = true)
            } catch (e: Exception) {
                _center.update { it.copy(decidingId = null, error = e.toUserMessage("Could not record this decision.")) }
            }
        }
    }

    fun markRead(notification: VaultNotification) {
        if (notification.readAt != null) return
        viewModelScope.launch {
            try {
                io { repository.markNotificationRead(notification.id) }
                _center.update { state ->
                    state.copy(notifications = state.notifications.map {
                        if (it.id == notification.id) it.copy(readAt = "now") else it
                    })
                }
            } catch (e: Exception) {
                _center.update { it.copy(error = e.toUserMessage("Could not update notification.")) }
            }
        }
    }

    fun clearCenterMessages() = _center.update { it.copy(error = null, message = null) }
}
