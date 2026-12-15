package com.example.trackmate.ui.history

import android.Manifest
import android.os.Build
import android.os.Bundle
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import androidx.activity.result.contract.ActivityResultContracts
import androidx.core.view.isVisible
import androidx.fragment.app.Fragment
import androidx.fragment.app.activityViewModels
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.lifecycleScope
import androidx.lifecycle.repeatOnLifecycle
import androidx.recyclerview.widget.LinearLayoutManager
import com.example.trackmate.databinding.FragmentLocationHistoryBinding
import com.example.trackmate.location.LocationCaptureHelper
import com.example.trackmate.ui.main.MainViewModel
import com.google.android.material.dialog.MaterialAlertDialogBuilder
import kotlinx.coroutines.launch

class LocationHistoryFragment : Fragment() {

    private var _binding: FragmentLocationHistoryBinding? = null
    private val binding get() = _binding!!

    private val viewModel: MainViewModel by activityViewModels()
    private lateinit var adapter: LocationHistoryAdapter

    private val foregroundPermissionLauncher = registerForActivityResult(
        ActivityResultContracts.RequestMultiplePermissions()
    ) { grants ->
        val granted = grants[Manifest.permission.ACCESS_FINE_LOCATION] == true ||
            grants[Manifest.permission.ACCESS_COARSE_LOCATION] == true
        if (granted) {
            viewModel.ensurePeriodicTrackingScheduledIfPermitted()
            maybeRequestBackgroundLocation()
        }
        refreshPermissionUi()
    }

    private val backgroundPermissionLauncher = registerForActivityResult(
        ActivityResultContracts.RequestPermission()
    ) {
        refreshPermissionUi()
    }

    override fun onCreateView(
        inflater: LayoutInflater,
        container: ViewGroup?,
        savedInstanceState: Bundle?
    ): View {
        _binding = FragmentLocationHistoryBinding.inflate(inflater, container, false)
        return binding.root
    }

    override fun onViewCreated(view: View, savedInstanceState: Bundle?) {
        super.onViewCreated(view, savedInstanceState)

        adapter = LocationHistoryAdapter(
            onItemClick = { point -> viewModel.onLocationItemClicked(point) },
            onDeleteClick = { point -> viewModel.deleteLocation(point.id) }
        )

        binding.rvLocations.layoutManager = LinearLayoutManager(requireContext())
        binding.rvLocations.adapter = adapter

        binding.switchBackgroundTracking.setOnCheckedChangeListener { _, isChecked ->
            viewModel.setBackgroundTrackingEnabled(isChecked)
            refreshPermissionUi()
        }

        binding.btnGrantPermission.setOnClickListener {
            requestNeededLocationPermissions()
        }

        binding.fabRecordNow.setOnClickListener {
            if (LocationCaptureHelper.hasForegroundLocationPermission(requireContext())) {
                viewModel.recordCurrentLocationNow()
            } else {
                requestNeededLocationPermissions()
            }
        }

        observeState()
        refreshPermissionUi()
    }

    override fun onResume() {
        super.onResume()
        refreshPermissionUi()
    }

    private fun observeState() {
        viewLifecycleOwner.lifecycleScope.launch {
            viewLifecycleOwner.repeatOnLifecycle(Lifecycle.State.STARTED) {
                launch {
                    viewModel.locations.collect { points ->
                        adapter.submitList(points)
                        binding.emptyState.isVisible = points.isEmpty()
                        binding.rvLocations.isVisible = points.isNotEmpty()
                        binding.tvSectionHeader.text =
                            "Saved Locations (${points.size}) • Tap item for Map Info Window"
                    }
                }
                launch {
                    viewModel.isCapturing.collect { capturing ->
                        binding.fabRecordNow.isEnabled = !capturing
                        binding.fabRecordNow.text = if (capturing) "Recording..." else "Record Now"
                    }
                }
                launch {
                    viewModel.isTrackingEnabled.collect { enabled ->
                        if (binding.switchBackgroundTracking.isChecked != enabled) {
                            binding.switchBackgroundTracking.isChecked = enabled
                        }
                        refreshPermissionUi()
                    }
                }
            }
        }
    }

    private fun refreshPermissionUi() {
        val ctx = context ?: return
        val hasFg = LocationCaptureHelper.hasForegroundLocationPermission(ctx)
        val hasBg = LocationCaptureHelper.hasBackgroundLocationPermission(ctx)
        val enabled = viewModel.isTrackingEnabled.value

        binding.btnGrantPermission.isVisible = !hasFg || !hasBg
        binding.btnGrantPermission.text = when {
            !hasFg -> "Grant Location Permission"
            !hasBg -> "Allow Background Location (All the Time)"
            else -> ""
        }

        binding.tvTrackingStatus.text = when {
            !enabled -> "Paused by user"
            !hasFg -> "Location permission required"
            !hasBg -> "Foreground allowed • Enable 'All the time' for reliable 15m background tracking"
            else -> "Active • Saves location every 15 minutes for the logged-in user"
        }
    }

    private fun requestNeededLocationPermissions() {
        val ctx = requireContext()
        if (!LocationCaptureHelper.hasForegroundLocationPermission(ctx)) {
            foregroundPermissionLauncher.launch(
                arrayOf(
                    Manifest.permission.ACCESS_FINE_LOCATION,
                    Manifest.permission.ACCESS_COARSE_LOCATION
                )
            )
        } else {
            maybeRequestBackgroundLocation()
        }
    }

    private fun maybeRequestBackgroundLocation() {
        val ctx = requireContext()
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q &&
            !LocationCaptureHelper.hasBackgroundLocationPermission(ctx)
        ) {
            MaterialAlertDialogBuilder(ctx)
                .setTitle("Allow background location")
                .setMessage("TrackMate saves your location every 15 minutes even when the app is in the background. Please select \"Allow all the time\" on the next screen.")
                .setPositiveButton("Continue") { _, _ ->
                    backgroundPermissionLauncher.launch(Manifest.permission.ACCESS_BACKGROUND_LOCATION)
                }
                .setNegativeButton("Not now", null)
                .show()
        }
    }

    override fun onDestroyView() {
        super.onDestroyView()
        _binding = null
    }

    companion object {
        fun newInstance(): LocationHistoryFragment = LocationHistoryFragment()
    }
}

