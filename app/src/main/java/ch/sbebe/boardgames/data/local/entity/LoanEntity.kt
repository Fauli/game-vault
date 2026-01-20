package ch.sbebe.boardgames.data.local.entity

import androidx.room.Entity
import androidx.room.ForeignKey
import androidx.room.Index
import androidx.room.PrimaryKey
import java.util.UUID

/**
 * Represents a loan record for tracking borrowed/lent game history.
 * This provides historical tracking of all loans, not just current status.
 */
@Entity(
    tableName = "loans",
    indices = [
        Index(value = ["gameId"]),
        Index(value = ["isActive"]),
        Index(value = ["personName"])
    ],
    foreignKeys = [
        ForeignKey(
            entity = GameEntity::class,
            parentColumns = ["id"],
            childColumns = ["gameId"],
            onDelete = ForeignKey.CASCADE
        )
    ]
)
data class LoanEntity(
    @PrimaryKey
    val id: String = UUID.randomUUID().toString(),
    val gameId: String,
    /** Use [LOAN_TYPE_LENT] or [LOAN_TYPE_BORROWED] */
    val loanType: String,
    val personName: String,
    val startedAt: Long = System.currentTimeMillis(),
    /** null = still active loan */
    val returnedAt: Long? = null,
    val isActive: Boolean = true,
    val notes: String? = null
) {
    companion object {
        const val LOAN_TYPE_LENT = "LENT"
        const val LOAN_TYPE_BORROWED = "BORROWED"
    }
}
