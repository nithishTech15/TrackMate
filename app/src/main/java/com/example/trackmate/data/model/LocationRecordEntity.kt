package com.example.trackmate.data.model

import io.realm.kotlin.types.RealmObject
import io.realm.kotlin.types.annotations.Index
import io.realm.kotlin.types.annotations.PrimaryKey

class LocationRecordEntity : RealmObject {
    @PrimaryKey
    var id: String = ""

    @Index
    var userId: String = ""
    var latitude: Double = 0.0
    var longitude: Double = 0.0
    var accuracy: Float = 0f
    var address: String = ""
    var source: String = "Background (15m)"

    @Index
    var timestamp: Long = 0L
}

