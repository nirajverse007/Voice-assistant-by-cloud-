package com.sara.voiceassistant.ui

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.os.Build
import android.os.Bundle
import android.view.Menu
import android.view.MenuItem
import android.view.View
import android.widget.Toast
import androidx.activity.viewModels
import androidx.appcompat.app.AlertDialog
import androidx.appcompat.app.AppCompatActivity
import androidx.core.content.ContextCompat
import androidx.recyclerview.widget.LinearLayoutManager
import com.sara.voiceassistant.R
import com.sara.voiceassistant.databinding.ActivityMainBinding
import com.sara.voiceassistant.service.VoiceAssistantService
import com.sara.voiceassistant.utils.Constants

/**
 * Main activity for Sara Voice Assistant.
 * Displays assistant status, command history, and controls.
 */
class MainActivity : AppCompatActivity() {

    private lateinit var binding: ActivityMainBinding
    private val viewModel: MainViewModel by viewModels()
    private lateinit var permissionManager: PermissionManager
    private lateinit var historyAdapter: CommandHistoryAdapter

    /**
     * BroadcastReceiver that listens for updates from VoiceAssistantService.
     */
    private val serviceReceiver = object : BroadcastReceiver() {
        override fun onReceive(context: Context, intent: Intent) {
            when (intent.action) {
                Constants.ACTION_VOICE_STATE_CHANGED -> {
                    val state = intent.getStringExtra("state") ?: Constants.STATE_IDLE
                    viewModel.updateState(state)

                    when (state) {
                        Constants.STATE_LISTENING_COMMAND -> binding.waveformView.startAnimation()
                        else -> binding.waveformView.stopAnimation()
                    }
                }
                Constants.ACTION_COMMAND_PROCESSED -> {
                    val command = intent.getStringExtra(Constants.EXTRA_COMMAND) ?: return
                    val response = intent.getStringExtra(Constants.EXTRA_RESPONSE) ?: ""
                    val success = intent.getBooleanExtra("success", true)
                    if (response.isNotEmpty()) {
                        viewModel.addHistoryEntry(command, response, success)
                    }
                }
                "com.sara.RMS_CHANGED" -> {
                    val rms = intent.getFloatExtra("rms", 0f)
                    viewModel.updateRms(rms)
                    binding.waveformView.updateRms(rms)
                }
            }
        }
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        binding = ActivityMainBinding.inflate(layoutInflater)
        setContentView(binding.root)

        setSupportActionBar(binding.toolbar)
        permissionManager = PermissionManager(this)

        setupRecyclerView()
        setupObservers()
        setupClickListeners()

        // Request permissions then start service
        requestPermissionsAndStart()
    }

    override fun onResume() {
        super.onResume()
        // Register for service broadcasts
        val filter = IntentFilter().apply {
            addAction(Constants.ACTION_VOICE_STATE_CHANGED)
            addAction(Constants.ACTION_COMMAND_PROCESSED)
            addAction("com.sara.RMS_CHANGED")
        }
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            registerReceiver(serviceReceiver, filter, RECEIVER_NOT_EXPORTED)
        } else {
            registerReceiver(serviceReceiver, filter)
        }
    }

    override fun onPause() {
        super.onPause()
        unregisterReceiver(serviceReceiver)
    }

    /**
     * Setup RecyclerView for command history.
     */
    private fun setupRecyclerView() {
        historyAdapter = CommandHistoryAdapter()
        binding.recyclerViewHistory.apply {
            adapter = historyAdapter
            layoutManager = LinearLayoutManager(this@MainActivity)
            setHasFixedSize(false)
        }
    }

    /**
     * Observe LiveData from ViewModel and update UI accordingly.
     */
    private fun setupObservers() {
        viewModel.statusText.observe(this) { status ->
            binding.tvStatus.text = status
        }

        viewModel.isEnabled.observe(this) { enabled ->
            binding.fabToggle.setImageResource(
                if (enabled) R.drawable.ic_mic else R.drawable.ic_mic_off
            )
            binding.tvAssistantName.text = if (enabled) "Sara" else "Sara (Paused)"
        }

        viewModel.currentState.observe(this) { state ->
            // Update pulsing animation on the central orb
            when (state) {
                Constants.STATE_LISTENING_WAKE -> {
                    binding.ivOrbGlow.visibility = View.VISIBLE
                    binding.ivOrbGlow.alpha = 0.4f
                }
                Constants.STATE_LISTENING_COMMAND -> {
                    binding.ivOrbGlow.visibility = View.VISIBLE
                    binding.ivOrbGlow.alpha = 1.0f
                    startPulseAnimation()
                }
                Constants.STATE_PROCESSING, Constants.STATE_SPEAKING -> {
                    binding.ivOrbGlow.visibility = View.VISIBLE
                    binding.ivOrbGlow.alpha = 0.7f
                }
                else -> {
                    binding.ivOrbGlow.visibility = View.INVISIBLE
                }
            }
        }

        viewModel.commandHistory.observe(this) { history ->
            historyAdapter.submitList(history)
            if (history.isNotEmpty()) {
                binding.recyclerViewHistory.scrollToPosition(0)
                binding.tvEmptyHistory.visibility = View.GONE
            } else {
                binding.tvEmptyHistory.visibility = View.VISIBLE
            }
        }
    }

    /**
     * Set up button click listeners.
     */
    private fun setupClickListeners() {
        // Main FAB: toggle Sara on/off
        binding.fabToggle.setOnClickListener {
            if (VoiceAssistantService.isRunning) {
                val toggleIntent = Intent(this, VoiceAssistantService::class.java).apply {
                    action = Constants.ACTION_TOGGLE_LISTENING
                }
                startService(toggleIntent)
                viewModel.toggleEnabled()
            } else {
                startVoiceService()
            }
        }

        // Long press FAB to stop service completely
        binding.fabToggle.setOnLongClickListener {
            showStopDialog()
            true
        }

        // Microphone button in center orb - manual activation
        binding.btnManualListen.setOnClickListener {
            if (VoiceAssistantService.isRunning) {
                Toast.makeText(this, "Say your command!", Toast.LENGTH_SHORT).show()
            } else {
                startVoiceService()
            }
        }

        // Clear history
        binding.btnClearHistory.setOnClickListener {
            viewModel.clearHistory()
        }
    }

    /**
     * Request permissions and start voice service.
     */
    private fun requestPermissionsAndStart() {
        permissionManager.requestPermissions { granted ->
            if (granted) {
                startVoiceService()
                permissionManager.requestBatteryOptimizationWhitelist()
            } else {
                Toast.makeText(
                    this,
                    "Some permissions were denied. Sara may not work correctly.",
                    Toast.LENGTH_LONG
                ).show()
                // Still try to start with limited functionality
                startVoiceService()
            }
        }
    }

    /**
     * Start the background voice assistant service.
     */
    private fun startVoiceService() {
        val intent = Intent(this, VoiceAssistantService::class.java)
        ContextCompat.startForegroundService(this, intent)
    }

    /**
     * Animate the orb glow with pulsing effect.
     */
    private fun startPulseAnimation() {
        binding.ivOrbGlow.animate()
            .scaleX(1.3f).scaleY(1.3f)
            .setDuration(600)
            .withEndAction {
                binding.ivOrbGlow.animate()
                    .scaleX(1.0f).scaleY(1.0f)
                    .setDuration(600)
                    .withEndAction {
                        // Repeat only if still listening
                        if (viewModel.currentState.value == Constants.STATE_LISTENING_COMMAND) {
                            startPulseAnimation()
                        }
                    }.start()
            }.start()
    }

    /**
     * Show dialog to confirm stopping Sara.
     */
    private fun showStopDialog() {
        AlertDialog.Builder(this)
            .setTitle("Stop Sara?")
            .setMessage("This will stop voice assistance completely. You can restart from the app.")
            .setPositiveButton("Stop") { _, _ ->
                val stopIntent = Intent(this, VoiceAssistantService::class.java).apply {
                    action = Constants.ACTION_STOP_SERVICE
                }
                startService(stopIntent)
            }
            .setNegativeButton("Cancel") { dialog, _ -> dialog.dismiss() }
            .show()
    }

    override fun onCreateOptionsMenu(menu: Menu): Boolean {
        menuInflater.inflate(R.menu.main_menu, menu)
        return true
    }

    override fun onOptionsItemSelected(item: MenuItem): Boolean {
        return when (item.itemId) {
            R.id.action_settings -> {
                startActivity(Intent(this, SettingsActivity::class.java))
                true
            }
            R.id.action_help -> {
                showHelpDialog()
                true
            }
            else -> super.onOptionsItemSelected(item)
        }
    }

    private fun showHelpDialog() {
        AlertDialog.Builder(this)
            .setTitle("Sara Voice Commands")
            .setMessage("""
                🎤 Say "Hey Sara" to wake me up, then:
                
                📱 Open Apps: "Open YouTube"
                📞 Call: "Call Mom"
                💬 WhatsApp: "Send WhatsApp to John saying hello"
                📨 SMS: "Send SMS to 9876543210 saying hi"
                🔍 Search: "Search for recipes on Google"
                ▶️ YouTube: "Play Bollywood songs on YouTube"
                ⏰ Alarm: "Set alarm for 7 AM"
                ⏱️ Timer: "Set timer for 10 minutes"
                🌦️ Weather: "What's the weather in Mumbai?"
                🔋 Battery: "Battery percentage"
                ⏰ Time/Date: "What time is it?"
                🔦 Torch: "Turn on flashlight"
                📶 WiFi: "Turn on WiFi"
                🔵 Bluetooth: "Turn on Bluetooth"
                🔊 Volume: "Volume up" / "Mute"
                ☀️ Brightness: "Increase brightness"
                🔇 DND: "Enable do not disturb"
                🧮 Math: "What is 25 times 4?"
            """.trimIndent())
            .setPositiveButton("Got it!") { dialog, _ -> dialog.dismiss() }
            .show()
    }
}
