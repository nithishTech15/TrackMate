package com.example.trackmate.data.local

import com.example.trackmate.data.model.LocationRecordEntity
import com.example.trackmate.data.model.UserEntity
import io.realm.kotlin.Realm
import io.realm.kotlin.RealmConfiguration

object RealmDatabase {

    @Volatile
    private var instance: Realm? = null

    fun getInstance(): Realm {
        return instance ?: synchronized(this) {
            instance ?: Realm.open(
                RealmConfiguration.Builder(
                    schema = setOf(
                        UserEntity::class,
                        LocationRecordEntity::class
                    )
                )
                    .name("trackmate.realm")
                    .schemaVersion(1)
                    .build()
            ).also { instance = it }
        }
    }
}

