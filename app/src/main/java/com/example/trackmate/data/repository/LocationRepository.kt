package com.example.trackmate.data.repository

import com.example.trackmate.data.local.RealmDatabase
import com.example.trackmate.data.model.LocationPoint
import com.example.trackmate.data.model.LocationRecordEntity
import com.example.trackmate.data.model.toDomain
import io.realm.kotlin.Realm
import io.realm.kotlin.ext.query
import io.realm.kotlin.query.Sort
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map
import java.util.UUID

class LocationRepository(
    private val realm: Realm = RealmDatabase.getInstance()
) {

    suspend fun saveLocation(
        userId: String,
        latitude: Double,
        longitude: Double,
        accuracy: Float,
        address: String,
        source: String,
        timestamp: Long = System.currentTimeMillis()
    ): LocationPoint {
        val recordId = UUID.randomUUID().toString()
        return realm.write {
            val entity = copyToRealm(
                LocationRecordEntity().apply {
                    id = recordId
                    this.userId = userId
                    this.latitude = latitude
                    this.longitude = longitude
                    this.accuracy = accuracy
                    this.address = address
                    this.source = source
                    this.timestamp = timestamp
                }
            )
            entity.toDomain()
        }
    }

    fun observeLocationsDescending(userId: String): Flow<List<LocationPoint>> {
        return realm.query<LocationRecordEntity>("userId == $0", userId)
            .sort("timestamp", Sort.DESCENDING)
            .asFlow()
            .map { results -> results.list.map { it.toDomain() } }
    }

    fun getLocationsChronological(userId: String): List<LocationPoint> {
        return realm.query<LocationRecordEntity>("userId == $0", userId)
            .sort("timestamp", Sort.ASCENDING)
            .find()
            .map { it.toDomain() }
    }

    suspend fun deleteLocation(locationId: String) {
        realm.write {
            val target = query<LocationRecordEntity>("id == $0", locationId).first().find()
            if (target != null) {
                delete(target)
            }
        }
    }
}

