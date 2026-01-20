package ch.sbebe.boardgames.data.local

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.Query
import androidx.room.Update
import ch.sbebe.boardgames.data.local.entity.LoanEntity
import kotlinx.coroutines.flow.Flow

@Dao
interface LoanDao {
    @Insert
    suspend fun insertLoan(loan: LoanEntity)

    @Update
    suspend fun updateLoan(loan: LoanEntity)

    @Query("SELECT * FROM loans WHERE id = :id")
    suspend fun getLoanById(id: String): LoanEntity?

    @Query("SELECT * FROM loans WHERE gameId = :gameId ORDER BY startedAt DESC")
    fun getLoansForGame(gameId: String): Flow<List<LoanEntity>>

    @Query("SELECT * FROM loans WHERE gameId = :gameId AND isActive = 1 LIMIT 1")
    suspend fun getActiveLoanForGame(gameId: String): LoanEntity?

    @Query("SELECT * FROM loans WHERE isActive = 1 ORDER BY startedAt DESC")
    fun getActiveLoans(): Flow<List<LoanEntity>>

    @Query("SELECT * FROM loans WHERE isActive = 1 AND loanType = :loanType ORDER BY startedAt DESC")
    fun getActiveLoansByType(loanType: String): Flow<List<LoanEntity>>

    @Query("SELECT * FROM loans ORDER BY startedAt DESC")
    fun getAllLoans(): Flow<List<LoanEntity>>

    @Query("SELECT * FROM loans ORDER BY startedAt DESC LIMIT :limit")
    fun getRecentLoans(limit: Int): Flow<List<LoanEntity>>

    @Query("SELECT DISTINCT personName FROM loans ORDER BY personName ASC")
    fun getAllPersonNames(): Flow<List<String>>

    @Query("SELECT DISTINCT personName FROM loans WHERE loanType = :loanType ORDER BY personName ASC")
    fun getPersonNamesByType(loanType: String): Flow<List<String>>

    @Query("SELECT COUNT(*) FROM loans WHERE isActive = 1 AND loanType = 'LENT'")
    fun getActiveLentCount(): Flow<Int>

    @Query("SELECT COUNT(*) FROM loans WHERE isActive = 1 AND loanType = 'BORROWED'")
    fun getActiveBorrowedCount(): Flow<Int>

    @Query("UPDATE loans SET isActive = 0, returnedAt = :returnedAt WHERE id = :loanId")
    suspend fun markLoanReturned(loanId: String, returnedAt: Long)

    @Query("DELETE FROM loans WHERE id = :id")
    suspend fun deleteLoan(id: String)

    @Query("DELETE FROM loans WHERE gameId = :gameId")
    suspend fun deleteLoansForGame(gameId: String)
}
