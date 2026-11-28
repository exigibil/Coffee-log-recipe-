package com.example.data.local.dao

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import androidx.room.Transaction
import com.example.data.local.entity.KnowledgeRoomEntryEntity
import com.example.data.local.entity.UserTokenAccountEntity
import kotlinx.coroutines.flow.Flow

@Dao
interface KnowledgeRoomDao {

    @Query("SELECT * FROM knowledge_room_entries WHERE userEmail = :userEmail ORDER BY updatedAt DESC, title ASC")
    fun observeEntriesForEmail(userEmail: String): Flow<List<KnowledgeRoomEntryEntity>>

    @Query("SELECT * FROM knowledge_room_entries WHERE userEmail = :userEmail ORDER BY updatedAt DESC, title ASC")
    suspend fun getEntriesForEmail(userEmail: String): List<KnowledgeRoomEntryEntity>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertEntry(entry: KnowledgeRoomEntryEntity)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertEntries(entries: List<KnowledgeRoomEntryEntity>)

    @Query("DELETE FROM knowledge_room_entries WHERE id = :id AND userEmail = :userEmail")
    suspend fun deleteEntryById(id: String, userEmail: String)

    @Query("DELETE FROM knowledge_room_entries WHERE userEmail = :userEmail AND sourceType IN (:sourceTypes)")
    suspend fun deleteEntriesBySourceTypes(userEmail: String, sourceTypes: List<String>)

    @Query("DELETE FROM knowledge_room_entries WHERE userEmail = :userEmail AND sourceType = :sourceType")
    suspend fun deleteEntriesBySourceType(userEmail: String, sourceType: String)

    @Transaction
    suspend fun replaceScannedEntries(
        userEmail: String,
        scannedSourceTypes: List<String>,
        freshEntries: List<KnowledgeRoomEntryEntity>
    ) {
        deleteEntriesBySourceTypes(userEmail, scannedSourceTypes)
        if (freshEntries.isNotEmpty()) {
            upsertEntries(freshEntries)
        }
    }

    @Query("SELECT * FROM user_token_accounts WHERE userEmail = :userEmail LIMIT 1")
    fun observeTokenAccount(userEmail: String): Flow<UserTokenAccountEntity?>

    @Query("SELECT * FROM user_token_accounts WHERE userEmail = :userEmail LIMIT 1")
    suspend fun getTokenAccount(userEmail: String): UserTokenAccountEntity?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertTokenAccount(account: UserTokenAccountEntity)
}
