package com.tallykhata.app.data

import android.content.Context
import androidx.room.*
import kotlinx.coroutines.flow.Flow

@Entity(tableName = "customers")
data class Customer(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val name: String, val phone: String = "", val address: String = ""
)

@Entity(tableName = "transactions")
data class KhataTransaction(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val customerId: Long, val type: String, val amount: Double,
    val note: String = "", val createdAt: Long = System.currentTimeMillis()
)

@Dao interface CustomerDao {
    @Query("SELECT * FROM customers ORDER BY name COLLATE NOCASE")
    fun all(): Flow<List<Customer>>
    @Insert suspend fun insert(c: Customer): Long
    @Update suspend fun update(c: Customer)
    @Delete suspend fun delete(c: Customer)
}

@Dao interface TransactionDao {
    @Query("SELECT * FROM transactions WHERE customerId=:customerId ORDER BY createdAt DESC")
    fun forCustomer(customerId: Long): Flow<List<KhataTransaction>>
    @Insert suspend fun insert(t: KhataTransaction)
    @Query("DELETE FROM transactions WHERE customerId=:customerId") suspend fun deleteForCustomer(customerId: Long)
}

@Database(entities=[Customer::class, KhataTransaction::class], version=1, exportSchema=false)
abstract class AppDatabase: RoomDatabase() {
    abstract fun customerDao(): CustomerDao
    abstract fun transactionDao(): TransactionDao
    companion object {
        @Volatile private var INSTANCE: AppDatabase? = null
        fun get(context: Context): AppDatabase = INSTANCE ?: synchronized(this) {
            INSTANCE ?: Room.databaseBuilder(context.applicationContext, AppDatabase::class.java, "srconfectionery.db").build().also { INSTANCE=it }
        }
    }
}
