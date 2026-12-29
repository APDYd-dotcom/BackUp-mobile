package bi.apdy.backup.data.remote

import kotlinx.serialization.Serializable

// ---------- Plans, billing and the Owner console (see /billing and /owner in openapi.yaml) ----------

@Serializable
data class RegisterRequest(val name: String, val email: String, val password: String)

@Serializable
data class RegisterResponse(val registered: Boolean = false, val message: String = "")

@Serializable
data class Plan(
    val id: Int = 0,
    val code: String = "",
    val name: String = "",
    val description: String = "",
    /** null means unlimited. */
    val maxAdmins: Int? = null,
    /** null means unlimited. */
    val maxUsersPerAdmin: Int? = null,
    val maxAccountsPerUser: Int = 5,
    val monthlyPrice: Long = 0,
    val yearlyPrice: Long = 0,
    val currency: String = "BIF",
    val isActive: Boolean = true
) {
    fun price(cycle: BillingCycle): Long = if (cycle == BillingCycle.Yearly) yearlyPrice else monthlyPrice
}

enum class BillingCycle(val apiValue: String, val label: String, val period: String) {
    Monthly("monthly", "Monthly", "per month"),
    Yearly("yearly", "Yearly", "per year");

    companion object {
        fun from(value: String?): BillingCycle = entries.firstOrNull { it.apiValue == value } ?: Monthly
    }
}

@Serializable
data class PaymentSettings(
    val lumicashNumber: String = "",
    val lumicashAgentNumber: String = "",
    val lumicashAccountName: String = "",
    val contactEmail: String = "",
    val paymentInstructions: String = ""
)

@Serializable
data class PublicPlans(
    val plans: List<Plan> = emptyList(),
    val paymentSettings: PaymentSettings = PaymentSettings()
)

@Serializable
data class PaymentOwner(val id: Int = 0, val name: String = "", val email: String = "")

@Serializable
data class PlanPayment(
    val id: Int = 0,
    val superAdmin: PaymentOwner? = null,
    val planId: Int = 0,
    val planName: String = "",
    val billingCycle: String = "monthly",
    val amount: Long = 0,
    val currency: String = "BIF",
    val payerPhone: String = "",
    val transactionRef: String? = null,
    val status: String = "pending",
    val ownerNote: String? = null,
    val reviewedAt: String? = null,
    val createdAt: String = ""
)

@Serializable
data class Subscription(
    val id: Int = 0,
    val plan: Plan? = null,
    val billingCycle: String = "monthly",
    val status: String = "active",
    val startsAt: String = "",
    val expiresAt: String = "",
    val daysLeft: Int = 0
)

@Serializable
data class TeamUsage(val admins: Int = 0, val users: Int = 0)

@Serializable
data class BillingStatus(
    val active: Boolean = false,
    val subscription: Subscription? = null,
    val usage: TeamUsage = TeamUsage(),
    val pendingPaymentId: Int? = null,
    val payments: List<PlanPayment> = emptyList(),
    val plans: List<Plan> = emptyList(),
    val paymentSettings: PaymentSettings = PaymentSettings()
)

@Serializable
data class SubmitPaymentRequest(
    val planId: Int,
    val billingCycle: String,
    val payerPhone: String,
    val transactionRef: String?,
    val proofImage: String
)

@Serializable
data class SubmitPaymentResponse(val id: Int = 0, val status: String = "", val message: String = "")

@Serializable
data class OwnerOverview(
    val superAdmins: Int = 0,
    val activeSubscriptions: Int = 0,
    val pendingPayments: Int = 0,
    val unreadNotifications: Int = 0
)

@Serializable
data class PlanRef(val id: Int = 0, val name: String = "")

@Serializable
data class SuperAdminSummary(
    val id: Int = 0,
    val name: String = "",
    val email: String = "",
    val active: Boolean = false,
    val plan: PlanRef? = null,
    val billingCycle: String? = null,
    val expiresAt: String? = null,
    val usage: TeamUsage = TeamUsage()
)

@Serializable
data class NoteRequest(val note: String)

@Serializable
data class ReviewResult(val status: String = "", val expiresAt: String? = null)

@Serializable
data class GrantRequest(val planId: Int, val billingCycle: String)

@Serializable
data class PlanUpdate(
    val name: String,
    val monthlyPrice: Long,
    val yearlyPrice: Long,
    val currency: String,
    val maxAdmins: Int?,
    val maxUsersPerAdmin: Int?,
    val maxAccountsPerUser: Int,
    val isActive: Boolean
)

/** "2027-01-29 10:00:00" (UTC from SQLite) -> "29 Jan 2027". */
fun formatServerDate(value: String?): String {
    if (value.isNullOrBlank()) return "—"
    val date = value.take(10).split("-")
    if (date.size != 3) return value
    val months = listOf("Jan", "Feb", "Mar", "Apr", "May", "Jun", "Jul", "Aug", "Sep", "Oct", "Nov", "Dec")
    val month = date[1].toIntOrNull()?.let { months.getOrNull(it - 1) } ?: return value
    return "${date[2].trimStart('0')} $month ${date[0]}"
}

/** 10000 -> "10,000 BIF". */
fun formatMoney(amount: Long, currency: String): String {
    val digits = amount.toString()
    val grouped = digits.reversed().chunked(3).joinToString(",").reversed()
    return "$grouped $currency"
}

fun limitLabel(value: Int?, unit: String): String =
    if (value == null) "Unlimited ${unit}s" else "$value $unit${if (value == 1) "" else "s"}"
