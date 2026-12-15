package com.example.trackmate.ui.map

import android.animation.Animator
import android.animation.AnimatorListenerAdapter
import android.animation.ValueAnimator
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Color
import android.os.Bundle
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import android.view.animation.LinearInterpolator
import android.widget.Toast
import androidx.core.content.ContextCompat
import androidx.core.view.isVisible
import androidx.fragment.app.Fragment
import androidx.fragment.app.activityViewModels
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.lifecycleScope
import androidx.lifecycle.repeatOnLifecycle
import com.example.trackmate.R
import com.example.trackmate.data.model.LocationPoint
import com.example.trackmate.databinding.FragmentLocationMapBinding
import com.example.trackmate.ui.main.MainViewModel
import com.example.trackmate.util.DateTimeUtils
import com.google.android.gms.maps.CameraUpdateFactory
import com.google.android.gms.maps.GoogleMap
import com.google.android.gms.maps.OnMapReadyCallback
import com.google.android.gms.maps.SupportMapFragment
import com.google.android.gms.maps.model.BitmapDescriptor
import com.google.android.gms.maps.model.BitmapDescriptorFactory
import com.google.android.gms.maps.model.Dash
import com.google.android.gms.maps.model.Gap
import com.google.android.gms.maps.model.LatLng
import com.google.android.gms.maps.model.LatLngBounds
import com.google.android.gms.maps.model.Marker
import com.google.android.gms.maps.model.MarkerOptions
import com.google.android.gms.maps.model.Polyline
import com.google.android.gms.maps.model.PolylineOptions
import kotlinx.coroutines.launch
import kotlin.math.atan2
import kotlin.math.cos
import kotlin.math.sin

class LocationMapFragment : Fragment(), OnMapReadyCallback {

    private var _binding: FragmentLocationMapBinding? = null
    private val binding get() = _binding!!

    private val viewModel: MainViewModel by activityViewModels()

    private var googleMap: GoogleMap? = null
    private val markerById = mutableMapOf<String, Marker>()
    private var staticRoutePolyline: Polyline? = null
    private var traveledPolyline: Polyline? = null
    private var playbackMarker: Marker? = null

    private var chronologicalPoints: List<LocationPoint> = emptyList()
    private var lastRenderedUserId: String? = null
    private var pendingFocusPoint: LocationPoint? = null

    private var currentAnimator: ValueAnimator? = null
    private var isPlaying = false
    private var isPaused = false
    private var playbackGeneration = 0L
    private var currentSegmentIndex = 0
    private var speedMultiplier = 1
    private val traveledPoints = mutableListOf<LatLng>()

    override fun onCreateView(
        inflater: LayoutInflater,
        container: ViewGroup?,
        savedInstanceState: Bundle?
    ): View {
        _binding = FragmentLocationMapBinding.inflate(inflater, container, false)
        return binding.root
    }

    override fun onViewCreated(view: View, savedInstanceState: Bundle?) {
        super.onViewCreated(view, savedInstanceState)

        val mapFragment = childFragmentManager.findFragmentById(R.id.mapFragment)
            as SupportMapFragment
        mapFragment.getMapAsync(this)

        binding.fabPlayback.setOnClickListener {
            startPlayback()
        }

        binding.btnFitRoute.setOnClickListener {
            fitAllMarkersOnMap()
        }

        binding.btnPauseResume.setOnClickListener {
            togglePauseResume()
        }

        binding.btnStopPlayback.setOnClickListener {
            stopPlayback()
        }

        binding.btnPlaybackSpeed.setOnClickListener {
            cyclePlaybackSpeed()
        }

        observeState()
    }

    override fun onMapReady(map: GoogleMap) {
        googleMap = map
        map.uiSettings.isZoomControlsEnabled = true
        map.uiSettings.isMapToolbarEnabled = false
        map.setInfoWindowAdapter(CustomLocationInfoWindowAdapter(layoutInflater))

        renderLocationsOnMap(
            pointsDesc = viewModel.locations.value,
            userName = viewModel.activeUser.value?.fullName.orEmpty(),
            userId = viewModel.activeUser.value?.id
        )

        pendingFocusPoint?.let { point ->
            pendingFocusPoint = null
            focusOnLocation(point)
        }
    }

    private fun observeState() {
        viewLifecycleOwner.lifecycleScope.launch {
            viewLifecycleOwner.repeatOnLifecycle(Lifecycle.State.STARTED) {
                launch {
                    viewModel.locations.collect { points ->
                        val user = viewModel.activeUser.value
                        if (user?.id != lastRenderedUserId) {
                            stopPlayback()
                        }
                        renderLocationsOnMap(
                            pointsDesc = points,
                            userName = user?.fullName.orEmpty(),
                            userId = user?.id
                        )
                    }
                }
                launch {
                    viewModel.activeUser.collect { user ->
                        if (user?.id != lastRenderedUserId) {
                            stopPlayback()
                            renderLocationsOnMap(
                                pointsDesc = viewModel.locations.value,
                                userName = user?.fullName.orEmpty(),
                                userId = user?.id
                            )
                        }
                    }
                }
            }
        }
    }

    private fun renderLocationsOnMap(
        pointsDesc: List<LocationPoint>,
        userName: String,
        userId: String?
    ) {
        val ordered = pointsDesc.sortedBy { it.timestamp }
        chronologicalPoints = ordered

        _binding?.let { b ->
            b.tvMapRouteSummary.text = when (ordered.size) {
                0 -> "No saved stops yet"
                1 -> "1 saved stop • Tap pin for details"
                else -> "${ordered.size} saved stops • Tap pin or Playback"
            }
            b.btnFitRoute.isEnabled = ordered.isNotEmpty()
        }

        val map = googleMap ?: return
        val userChanged = userId != lastRenderedUserId
        lastRenderedUserId = userId

        markerById.values.forEach { it.remove() }
        markerById.clear()
        staticRoutePolyline?.remove()
        staticRoutePolyline = null

        if (ordered.isEmpty()) return

        val latLngs = mutableListOf<LatLng>()

        ordered.forEachIndexed { index, point ->
            val position = LatLng(point.latitude, point.longitude)
            latLngs.add(position)

            val hue = when (index) {
                0 -> BitmapDescriptorFactory.HUE_GREEN
                ordered.lastIndex -> BitmapDescriptorFactory.HUE_AZURE
                else -> BitmapDescriptorFactory.HUE_RED
            }

            val marker = map.addMarker(
                MarkerOptions()
                    .position(position)
                    .title("Stop #${index + 1}")
                    .icon(BitmapDescriptorFactory.defaultMarker(hue))
            )
            if (marker != null) {
                marker.tag = LocationMarkerTag(
                    point = point,
                    stopNumber = index + 1,
                    userName = userName.ifBlank { "TrackMate User" }
                )
                markerById[point.id] = marker
            }
        }

        if (latLngs.size >= 2) {
            staticRoutePolyline = map.addPolyline(
                PolylineOptions()
                    .addAll(latLngs)
                    .width(9f)
                    .color(Color.argb(150, 37, 99, 235))
                    .pattern(listOf(Dash(20f), Gap(10f)))
            )
        }

        if (!isPlaying && pendingFocusPoint == null && userChanged) {
            fitLatLngsOnMap(latLngs, animate = false)
        }
    }

    private fun fitAllMarkersOnMap() {
        val latLngs = chronologicalPoints.map { LatLng(it.latitude, it.longitude) }
        if (latLngs.isEmpty()) {
            Toast.makeText(requireContext(), "No locations saved yet", Toast.LENGTH_SHORT).show()
            return
        }
        fitLatLngsOnMap(latLngs, animate = true)
    }

    private fun fitLatLngsOnMap(latLngs: List<LatLng>, animate: Boolean) {
        val map = googleMap ?: return
        if (latLngs.isEmpty()) return

        map.stopAnimation()
        if (latLngs.size == 1) {
            val update = CameraUpdateFactory.newLatLngZoom(latLngs.first(), 15.5f)
            if (animate) map.animateCamera(update) else map.moveCamera(update)
            return
        }

        val bounds = LatLngBounds.Builder().apply {
            latLngs.forEach { include(it) }
        }.build()

        val mapContainer = childFragmentManager.findFragmentById(R.id.mapFragment)?.view
        if (mapContainer != null && mapContainer.width > 0 && mapContainer.height > 0) {
            val update = CameraUpdateFactory.newLatLngBounds(bounds, 160)
            if (animate) map.animateCamera(update) else map.moveCamera(update)
        } else {
            mapContainer?.post {
                if (_binding != null && mapContainer.width > 0 && mapContainer.height > 0) {
                    val update = CameraUpdateFactory.newLatLngBounds(bounds, 160)
                    if (animate) googleMap?.animateCamera(update) else googleMap?.moveCamera(update)
                }
            }
        }
    }

    fun focusOnLocation(point: LocationPoint) {
        val map = googleMap
        if (map == null) {
            pendingFocusPoint = point
            return
        }

        stopPlayback()
        map.stopAnimation()

        val marker = markerById[point.id]
        val target = LatLng(point.latitude, point.longitude)

        map.animateCamera(
            CameraUpdateFactory.newLatLngZoom(target, 16f),
            550,
            object : GoogleMap.CancelableCallback {
                override fun onFinish() {
                    view?.post { marker?.showInfoWindow() }
                }

                override fun onCancel() {
                    view?.post { marker?.showInfoWindow() }
                }
            }
        )
        marker?.showInfoWindow()
    }

    private fun startPlayback() {
        val map = googleMap ?: return
        val points = chronologicalPoints

        if (points.isEmpty()) {
            Toast.makeText(
                requireContext(),
                "No saved location history for this user yet",
                Toast.LENGTH_SHORT
            ).show()
            return
        }

        if (points.size == 1) {
            focusOnLocation(points.first())
            Toast.makeText(
                requireContext(),
                "Only 1 point saved. Record at least 2 points to animate route playback.",
                Toast.LENGTH_LONG
            ).show()
            return
        }

        stopPlayback()
        map.stopAnimation()

        val generation = ++playbackGeneration
        isPlaying = true
        isPaused = false
        currentSegmentIndex = 0
        traveledPoints.clear()

        val startLatLng = LatLng(points.first().latitude, points.first().longitude)
        traveledPoints.add(startLatLng)

        traveledPolyline = map.addPolyline(
            PolylineOptions()
                .addAll(traveledPoints)
                .width(13f)
                .color(ContextCompat.getColor(requireContext(), R.color.tm_route_progress))
                .zIndex(5f)
        )

        playbackMarker = map.addMarker(
            MarkerOptions()
                .position(startLatLng)
                .anchor(0.5f, 0.5f)
                .flat(true)
                .zIndex(10f)
                .icon(vectorToBitmapDescriptor(R.drawable.ic_navigation_arrow))
        )

        binding.fabPlayback.isVisible = false
        binding.cardRouteSummary.isVisible = false
        binding.cardPlaybackHud.isVisible = true
        binding.btnPauseResume.isVisible = true
        binding.btnPauseResume.setText(R.string.pause)
        binding.btnPauseResume.setIconResource(R.drawable.ic_pause)
        binding.btnStopPlayback.setText(R.string.stop)
        binding.progressPlayback.progress = 0
        binding.tvPlaybackStatus.text = "Preparing route (${points.size} stops)..."
        binding.tvPlaybackDetails.text = points.first().address.ifBlank {
            DateTimeUtils.formatCoordinates(points.first().latitude, points.first().longitude)
        }

        // Move cleanly to the first stop, then start segment animation on the next UI frame.
        // Never invoke moveCamera/ValueAnimator synchronously inside CancelableCallback.onCancel().
        map.animateCamera(
            CameraUpdateFactory.newLatLngZoom(startLatLng, 15.5f),
            450,
            object : GoogleMap.CancelableCallback {
                override fun onFinish() {
                    view?.post {
                        if (isPlaying && playbackGeneration == generation && _binding != null) {
                            animateSegment(0, generation)
                        }
                    }
                }

                override fun onCancel() {
                    view?.post {
                        if (isPlaying && playbackGeneration == generation && currentAnimator == null && _binding != null) {
                            animateSegment(0, generation)
                        }
                    }
                }
            }
        )
    }

    private fun animateSegment(segmentIndex: Int, generation: Long) {
        if (!isPlaying || playbackGeneration != generation || _binding == null) return
        val points = chronologicalPoints
        if (segmentIndex >= points.size - 1) {
            onPlaybackComplete()
            return
        }

        currentSegmentIndex = segmentIndex
        val fromPoint = points[segmentIndex]
        val toPoint = points[segmentIndex + 1]
        val fromLatLng = LatLng(fromPoint.latitude, fromPoint.longitude)
        val toLatLng = LatLng(toPoint.latitude, toPoint.longitude)
        val bearing = computeBearing(fromLatLng, toLatLng)

        binding.tvPlaybackStatus.text =
            "Playing Stop #${segmentIndex + 1} → #${segmentIndex + 2} of ${points.size} (${speedMultiplier}x)"
        binding.tvPlaybackDetails.text =
            "${DateTimeUtils.formatDateTime(toPoint.timestamp)} • ${toPoint.address.ifBlank { DateTimeUtils.formatCoordinates(toPoint.latitude, toPoint.longitude) }}"

        val totalSegments = (points.size - 1).coerceAtLeast(1)
        val durationMs = (BASE_SEGMENT_DURATION_MS / speedMultiplier).coerceAtLeast(350L)

        val animator = ValueAnimator.ofFloat(0f, 1f).apply {
            duration = durationMs
            interpolator = LinearInterpolator()

            addUpdateListener { anim ->
                if (!isPlaying || playbackGeneration != generation || _binding == null) {
                    return@addUpdateListener
                }
                val fraction = anim.animatedValue as Float
                val lat = fromLatLng.latitude + (toLatLng.latitude - fromLatLng.latitude) * fraction
                val lng = fromLatLng.longitude + (toLatLng.longitude - fromLatLng.longitude) * fraction
                val interpolated = LatLng(lat, lng)

                playbackMarker?.apply {
                    position = interpolated
                    rotation = bearing
                }

                val updatedTrail = traveledPoints.toMutableList().apply { add(interpolated) }
                traveledPolyline?.points = updatedTrail
                runCatching {
                    googleMap?.moveCamera(CameraUpdateFactory.newLatLng(interpolated))
                }

                val overallProgress = (((segmentIndex + fraction) / totalSegments) * 1000f).toInt()
                binding.progressPlayback.progress = overallProgress.coerceIn(0, 1000)
            }

            addListener(object : AnimatorListenerAdapter() {
                private var cancelled = false

                override fun onAnimationCancel(animation: Animator) {
                    cancelled = true
                }

                override fun onAnimationEnd(animation: Animator) {
                    if (!cancelled && isPlaying && playbackGeneration == generation && _binding != null) {
                        traveledPoints.add(toLatLng)
                        traveledPolyline?.points = traveledPoints
                        animateSegment(segmentIndex + 1, generation)
                    }
                }
            })
        }

        currentAnimator = animator
        animator.start()
    }

    private fun onPlaybackComplete() {
        isPlaying = false
        isPaused = false
        currentAnimator = null

        val lastPoint = chronologicalPoints.lastOrNull()
        if (_binding != null) {
            binding.progressPlayback.progress = 1000
            binding.tvPlaybackStatus.text = "Playback complete (${chronologicalPoints.size} stops)"
            if (lastPoint != null) {
                binding.tvPlaybackDetails.text =
                    "Arrived: ${DateTimeUtils.formatDateTime(lastPoint.timestamp)} • ${lastPoint.address}"
            }
            binding.btnPauseResume.isVisible = false
            binding.btnStopPlayback.text = "Done"
        }

        if (lastPoint != null) {
            markerById[lastPoint.id]?.showInfoWindow()
        }
    }

    private fun togglePauseResume() {
        val animator = currentAnimator ?: return
        if (isPaused) {
            isPaused = false
            animator.resume()
            binding.btnPauseResume.setText(R.string.pause)
            binding.btnPauseResume.setIconResource(R.drawable.ic_pause)
        } else {
            isPaused = true
            animator.pause()
            binding.btnPauseResume.setText(R.string.resume)
            binding.btnPauseResume.setIconResource(R.drawable.ic_play_arrow)
        }
    }

    private fun cyclePlaybackSpeed() {
        speedMultiplier = when (speedMultiplier) {
            1 -> 2
            2 -> 4
            else -> 1
        }
        binding.btnPlaybackSpeed.text = "${speedMultiplier}x"
        if (isPlaying && !isPaused) {
            currentAnimator?.cancel()
            currentAnimator = null
            animateSegment(currentSegmentIndex, playbackGeneration)
        }
    }

    fun stopPlayback() {
        playbackGeneration++
        isPlaying = false
        isPaused = false
        currentAnimator?.cancel()
        currentAnimator = null

        playbackMarker?.remove()
        playbackMarker = null
        traveledPolyline?.remove()
        traveledPolyline = null
        traveledPoints.clear()

        _binding?.let {
            it.cardPlaybackHud.isVisible = false
            it.cardRouteSummary.isVisible = true
            it.fabPlayback.isVisible = true
            it.btnPauseResume.isVisible = true
            it.btnStopPlayback.setText(R.string.stop)
        }
    }

    private fun computeBearing(start: LatLng, end: LatLng): Float {
        val lat1 = Math.toRadians(start.latitude)
        val lon1 = Math.toRadians(start.longitude)
        val lat2 = Math.toRadians(end.latitude)
        val lon2 = Math.toRadians(end.longitude)

        val dLon = lon2 - lon1
        val y = sin(dLon) * cos(lat2)
        val x = cos(lat1) * sin(lat2) - sin(lat1) * cos(lat2) * cos(dLon)
        val bearing = Math.toDegrees(atan2(y, x))
        return ((bearing + 360.0) % 360.0).toFloat()
    }

    private fun vectorToBitmapDescriptor(drawableId: Int): BitmapDescriptor {
        val drawable = ContextCompat.getDrawable(requireContext(), drawableId)
            ?: return BitmapDescriptorFactory.defaultMarker(BitmapDescriptorFactory.HUE_AZURE)
        val width = drawable.intrinsicWidth.coerceAtLeast(64)
        val height = drawable.intrinsicHeight.coerceAtLeast(64)
        val bitmap = Bitmap.createBitmap(width, height, Bitmap.Config.ARGB_8888)
        val canvas = Canvas(bitmap)
        drawable.setBounds(0, 0, canvas.width, canvas.height)
        drawable.draw(canvas)
        return BitmapDescriptorFactory.fromBitmap(bitmap)
    }

    override fun onDestroyView() {
        stopPlayback()
        googleMap = null
        markerById.clear()
        super.onDestroyView()
        _binding = null
    }

    companion object {
        private const val BASE_SEGMENT_DURATION_MS = 1800L

        fun newInstance(): LocationMapFragment = LocationMapFragment()
    }
}
