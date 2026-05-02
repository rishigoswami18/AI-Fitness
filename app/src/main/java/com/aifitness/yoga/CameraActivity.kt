package com.aifitness.yoga

import android.Manifest
import android.content.pm.PackageManager
import android.os.Bundle
import android.os.Build
import android.os.VibrationEffect
import android.os.Vibrator
import android.util.Log
import android.widget.Toast
import androidx.appcompat.app.AppCompatActivity
import androidx.camera.core.*
import androidx.camera.lifecycle.ProcessCameraProvider
import androidx.core.app.ActivityCompat
import androidx.core.content.ContextCompat
import androidx.lifecycle.ViewModelProvider
import com.aifitness.yoga.analysis.PoseAnalyzer
import com.aifitness.yoga.databinding.ActivityCameraBinding
import android.view.LayoutInflater
import androidx.appcompat.app.AlertDialog
import com.aifitness.yoga.databinding.DialogSessionSummaryBinding
import com.aifitness.yoga.data.AppDatabase
import com.aifitness.yoga.ui.YogaViewModel
import com.aifitness.yoga.ui.YogaViewModelFactory
import com.aifitness.yoga.utils.AngleUtils
import com.google.mlkit.vision.pose.Pose
import com.google.mlkit.vision.pose.PoseLandmark
import java.util.concurrent.ExecutorService
import java.util.concurrent.Executors

import android.speech.tts.TextToSpeech
import java.util.*

class CameraActivity : AppCompatActivity(), TextToSpeech.OnInitListener {

    private lateinit var binding: ActivityCameraBinding
    private lateinit var cameraExecutor: ExecutorService
    private lateinit var viewModel: YogaViewModel
    private var tts: TextToSpeech? = null
    private var lastTtsFeedback: String = ""

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        binding = ActivityCameraBinding.inflate(layoutInflater)
        setContentView(binding.root)

        tts = TextToSpeech(this, this)

        val dao = AppDatabase.getDatabase(application).sessionDao()
        val factory = YogaViewModelFactory(dao)
        viewModel = ViewModelProvider(this, factory)[YogaViewModel::class.java]
        
        val target = intent.getIntExtra("TARGET_REPS", 10)
        val type = intent.getStringExtra("EXERCISE_TYPE") ?: "Squats"
        viewModel.setTarget(target, type)

        cameraExecutor = Executors.newSingleThreadExecutor()

        if (allPermissionsGranted()) {
            startCamera()
        } else {
            ActivityCompat.requestPermissions(
                this, REQUIRED_PERMISSIONS, REQUEST_CODE_PERMISSIONS
            )
        }

        setupObservers()
        binding.btnClose.setOnClickListener { finish() }
        binding.btnFinish.setOnClickListener {
            viewModel.saveSession()
        }
    }

    override fun onInit(status: Int) {
        if (status == TextToSpeech.SUCCESS) {
            tts?.language = Locale.US
        }
    }

    private fun speak(text: String) {
        if (lastTtsFeedback != text) {
            tts?.speak(text, TextToSpeech.QUEUE_FLUSH, null, null)
            lastTtsFeedback = text
        }
    }

    private fun setupObservers() {
        viewModel.exerciseTypeState.observe(this) { type ->
            binding.tvExerciseTitle.text = type.uppercase()
            binding.tvRepUnit.text = if (type == "Plank" || type == "Yoga") "SEC" else "REPS"
        }
        viewModel.sessionSaved.observe(this) { saved ->
            if (saved) {
                showSummaryDialog()
            }
        }
        viewModel.repCount.observe(this) { count ->
            binding.tvRepCount.text = count.toString()
            if (count > 0) {
                vibrateOnRep()
                speak(count.toString())
            }
        }

        viewModel.feedback.observe(this) { msg ->
            binding.tvFeedback.text = msg
            if (msg.contains("Great depth") || msg.contains("Ready")) {
                speak(msg)
            }
        }

        viewModel.progress.observe(this) { progress ->
            binding.pbRepProgress.progress = (progress * 100).toInt()
        }

        viewModel.avgSpeed.observe(this) { speed ->
            binding.tvAvgSpeed.text = speed
        }

        viewModel.isCorrect.observe(this) { isCorrect ->
            binding.tvFeedback.setTextColor(
                if (isCorrect) ContextCompat.getColor(this, R.color.teal_200)
                else ContextCompat.getColor(this, android.R.color.white)
            )
        }

        viewModel.sessionTime.observe(this) { time ->
            binding.tvTimer.text = time
        }

        viewModel.calories.observe(this) { calories ->
            binding.tvCalories.text = calories.toString()
        }

        viewModel.countdown.observe(this) { count ->
            if (count > 0) {
                binding.flCountdown.visibility = android.view.View.VISIBLE
                binding.tvCountdown.text = count.toString()
                speak(count.toString())
            } else if (count == 0) {
                binding.flCountdown.visibility = android.view.View.GONE
                speak("Go!")
            }
        }

        viewModel.goalReached.observe(this) { reached ->
            if (reached) {
                binding.cvGoalReached.visibility = android.view.View.VISIBLE
                speak("Goal reached! Fantastic job!")
                vibrateOnGoal()
            }
        }
    }

    private fun showSummaryDialog() {
        val dialogBinding = com.aifitness.yoga.databinding.DialogSessionSummaryBinding.inflate(LayoutInflater.from(this))
        val dialog = AlertDialog.Builder(this)
            .setView(dialogBinding.root)
            .setCancelable(false)
            .create()

        val type = viewModel.exerciseTypeState.value ?: "Squats"
        dialogBinding.tvSummaryRepsLabel.text = if (type == "Plank" || type == "Yoga") "Total Seconds" else "Total Reps"
        dialogBinding.tvSummaryReps.text = viewModel.repCount.value.toString()
        dialogBinding.tvSummaryCalories.text = "${viewModel.getCalories()} kcal"
        dialogBinding.tvSummaryDuration.text = viewModel.sessionTime.value
        dialogBinding.tvSummaryAvgSpeed.text = viewModel.avgSpeed.value

        dialogBinding.btnDone.setOnClickListener {
            dialog.dismiss()
            finish()
        }

        dialog.window?.setBackgroundDrawableResource(android.R.color.transparent)
        dialog.show()
    }

    private fun vibrateOnGoal() {
        val vibrator = getSystemService(VIBRATOR_SERVICE) as Vibrator
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            vibrator.vibrate(VibrationEffect.createWaveform(longArrayOf(0, 200, 100, 200), -1))
        } else {
            vibrator.vibrate(500)
        }
    }

    private fun startCamera() {
        val cameraProviderFuture = ProcessCameraProvider.getInstance(this)

        cameraProviderFuture.addListener({
            val cameraProvider: ProcessCameraProvider = cameraProviderFuture.get()

            val preview = Preview.Builder()
                .build()
                .also {
                    it.setSurfaceProvider(binding.previewView.surfaceProvider)
                }

            val imageAnalyzer = ImageAnalysis.Builder()
                .setBackpressureStrategy(ImageAnalysis.STRATEGY_KEEP_ONLY_LATEST)
                .build()
                .also {
                    it.setAnalyzer(cameraExecutor, PoseAnalyzer { pose ->
                        processPose(pose)
                    })
                }

            val cameraSelector = CameraSelector.DEFAULT_FRONT_CAMERA

            try {
                cameraProvider.unbindAll()
                cameraProvider.bindToLifecycle(
                    this, cameraSelector, preview, imageAnalyzer
                )
            } catch (exc: Exception) {
                Log.e(TAG, "Use case binding failed", exc)
            }

        }, ContextCompat.getMainExecutor(this))
    }

    private fun processPose(pose: Pose) {
        val type = viewModel.exerciseTypeState.value ?: "Squats"
        
        val firstLandmark: PoseLandmark?
        val midLandmark: PoseLandmark?
        val lastLandmark: PoseLandmark?

        if (type == "Pushups") {
            // Using elbow angle for pushups
            firstLandmark = pose.getPoseLandmark(PoseLandmark.LEFT_SHOULDER)
            midLandmark = pose.getPoseLandmark(PoseLandmark.LEFT_ELBOW)
            lastLandmark = pose.getPoseLandmark(PoseLandmark.LEFT_WRIST)
        } else if (type == "Plank") {
            // Using hip angle for plank straightness
            firstLandmark = pose.getPoseLandmark(PoseLandmark.LEFT_SHOULDER)
            midLandmark = pose.getPoseLandmark(PoseLandmark.LEFT_HIP)
            lastLandmark = pose.getPoseLandmark(PoseLandmark.LEFT_KNEE)
        } else if (type == "Yoga") {
            // Using shoulder-hip-knee angle for general posture
            firstLandmark = pose.getPoseLandmark(PoseLandmark.LEFT_SHOULDER)
            midLandmark = pose.getPoseLandmark(PoseLandmark.LEFT_HIP)
            lastLandmark = pose.getPoseLandmark(PoseLandmark.LEFT_KNEE)
        } else {
            // Default to Squats (hip-knee-ankle)
            firstLandmark = pose.getPoseLandmark(PoseLandmark.LEFT_HIP)
            midLandmark = pose.getPoseLandmark(PoseLandmark.LEFT_KNEE)
            lastLandmark = pose.getPoseLandmark(PoseLandmark.LEFT_ANKLE)
        }

        if (firstLandmark != null && midLandmark != null && lastLandmark != null) {
            val angle = AngleUtils.getAngle(firstLandmark, midLandmark, lastLandmark)
            
            runOnUiThread {
                binding.poseOverlayView.setPose(pose, 480, 640)
                viewModel.updatePoseData(angle, true)
            }
        }
    }

    private fun vibrateOnRep() {
        val vibrator = getSystemService(VIBRATOR_SERVICE) as Vibrator
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            vibrator.vibrate(VibrationEffect.createOneShot(100, VibrationEffect.DEFAULT_AMPLITUDE))
        } else {
            vibrator.vibrate(100)
        }
    }

    private fun allPermissionsGranted() = REQUIRED_PERMISSIONS.all {
        ContextCompat.checkSelfPermission(baseContext, it) == PackageManager.PERMISSION_GRANTED
    }

    override fun onDestroy() {
        super.onDestroy()
        cameraExecutor.shutdown()
    }

    companion object {
        private const val TAG = "CameraXApp"
        private const val REQUEST_CODE_PERMISSIONS = 10
        private val REQUIRED_PERMISSIONS = arrayOf(Manifest.permission.CAMERA)
    }
}
