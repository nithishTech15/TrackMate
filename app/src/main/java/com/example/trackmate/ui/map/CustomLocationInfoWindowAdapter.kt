package com.example.trackmate.ui.map

import android.view.LayoutInflater
import android.view.View
import com.example.trackmate.data.model.LocationPoint
import com.example.trackmate.databinding.LayoutCustomInfoWindowBinding
import com.example.trackmate.util.DateTimeUtils
import com.google.android.gms.maps.GoogleMap
import com.google.android.gms.maps.model.Marker
import java.util.Locale

data class LocationMarkerTag(
    val point: LocationPoint,
    val stopNumber: Int,
    val userName: String
)

class CustomLocationInfoWindowAdapter(
    private val layoutInflater: LayoutInflater
) : GoogleMap.InfoWindowAdapter {

    private var cachedBinding: LayoutCustomInfoWindowBinding? = null

    override fun getInfoWindow(marker: Marker): View? {
        val tag = marker.tag as? LocationMarkerTag ?: return null
        val binding = cachedBinding ?: LayoutCustomInfoWindowBinding.inflate(layoutInflater)
            .also { cachedBinding = it }

        val point = tag.point
        binding.tvInfoTitle.text = "Stop #${tag.stopNumber}"
        binding.tvInfoSource.text = point.source
        binding.tvInfoAddress.text = point.address.ifBlank {
            DateTimeUtils.formatCoordinates(point.latitude, point.longitude)
        }
        binding.tvInfoTimestamp.text = DateTimeUtils.formatDateTime(point.timestamp)
        binding.tvInfoCoordinates.text = String.format(
            Locale.US,
            "Lat: %.5f  •  Lng: %.5f",
            point.latitude,
            point.longitude
        )
        binding.tvInfoMeta.text = String.format(
            Locale.US,
            "Accuracy: ±%.1fm  •  %s",
            point.accuracy,
            tag.userName
        )

        return binding.root
    }

    override fun getInfoContents(marker: Marker): View? = null
}

