package com.example.data.database

import androidx.room.*
import kotlinx.coroutines.flow.Flow

@Dao
interface ConnectorDao {
    @Query("SELECT * FROM connectors ORDER BY id ASC")
    fun getAllConnectors(): Flow<List<ConnectorEntity>>

    @Query("SELECT * FROM connectors")
    suspend fun getAllConnectorsDirect(): List<ConnectorEntity>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertConnector(connector: ConnectorEntity): Long

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertAll(connectors: List<ConnectorEntity>)

    @Update
    suspend fun updateConnector(connector: ConnectorEntity)

    @Delete
    suspend fun deleteConnector(connector: ConnectorEntity)

    @Query("DELETE FROM connectors WHERE id = :id")
    suspend fun deleteById(id: Int)

    @Query("DELETE FROM connectors")
    suspend fun clearAll()
}
