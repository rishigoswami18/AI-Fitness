package com.aifitness.yoga.ui

import androidx.lifecycle.*
import com.aifitness.yoga.analysis.RepCounter
import com.aifitness.yoga.data.Session
import com.aifitness.yoga.data.SessionDao
import com.aifitness.yoga.utils.MovingAverageFilter
import kotlinx.coroutines.launch

class YogaViewModel(private val sessionDao: SessionDao) : ViewModel() {

    private val _repCount = MutableLiveData<Int>(0)
    val repCount: LiveData<Int> = _repCount

    private val _feedback = MutableLiveData<String>("Align yourself in the frame")
    val feedback: LiveData<String> = _feedback

    private val _isCorrect = MutableLiveData<Boolean>(true)
    val isCorrect: LiveData<Boolean> = _isCorrect

    private val _progress = MutableLiveData<Float>(0f)
    val progress: LiveData<Float> = _progress

    private val _avgSpeed = MutableLiveData<String>("0.0s")
    val avgSpeed: LiveData<String> = _avgSpeed

    private val _calories = MutableLiveData<Int>(0)
    val calories: LiveData<Int> = _calories

    private val _sessionTime = MutableLiveData<String>("00:00")
    val sessionTime: LiveData<String> = _sessionTime

    private val _countdown = MutableLiveData<Int>(-1)
    val countdown: LiveData<Int> = _countdown

    private val _isWorkoutActive = MutableLiveData<Boolean>(false)
    val isWorkoutActive: LiveData<Boolean> = _isWorkoutActive

    private val _sessionSaved = MutableLiveData<Boolean>(false)
    val sessionSaved: LiveData<Boolean> = _sessionSaved

    private val _goalReached = MutableLiveData<Boolean>(false)
    val goalReached: LiveData<Boolean> = _goalReached

    private var targetReps: Int = 0
    private var exerciseType: String = "Squats"
    private val _exerciseType = MutableLiveData<String>("Squats")
    val exerciseTypeState: LiveData<String> = _exerciseType
    private val repDurations = mutableListOf<Long>()
    private var repStartTime: Long = 0
    private var sessionStartTime: Long = 0
    private var totalFrames = 0
    private var stableFrames = 0

    private val angleFilter = MovingAverageFilter(windowSize = 5)
    private val repCounter = RepCounter()

    init {
        sessionStartTime = System.currentTimeMillis()
        updateTimer()
        startCountdown()
    }

    private fun startCountdown() {
        viewModelScope.launch {
            for (i in 5 downTo 1) {
                _countdown.postValue(i)
                kotlinx.coroutines.delay(1000)
            }
            _countdown.postValue(0)
            _isWorkoutActive.postValue(true)
        }
    }

    private fun updateTimer() {
        viewModelScope.launch {
            while (true) {
                val elapsed = (System.currentTimeMillis() - sessionStartTime) / 1000
                val mins = elapsed / 60
                val secs = elapsed % 60
                _sessionTime.postValue(String.format("%02d:%02d", mins, secs))
                kotlinx.coroutines.delay(1000)
            }
        }
    }

    fun setTarget(target: Int, type: String) {
        targetReps = target
        exerciseType = type
        _exerciseType.value = type
        _goalReached.value = false
    }

    fun updatePoseData(rawAngle: Double, isPoseCorrect: Boolean) {
        if (_isWorkoutActive.value != true) return

        val filterResult = angleFilter.add(rawAngle)
        val smoothedAngle = filterResult.mean
        val isStable = filterResult.variance < 5.0
        
        totalFrames++
        if (isStable && isPoseCorrect) stableFrames++

        val (thresholdDown, thresholdUp) = when (exerciseType) {
            "Pushups" -> 70.0 to 160.0
            "Plank" -> 165.0 to 180.0 
            "Yoga" -> 160.0 to 180.0 // Warrior Pose/Mountain Pose stability
            else -> 100.0 to 160.0 
        }

        if (exerciseType == "Plank" || exerciseType == "Yoga") {
            // For Plank and Yoga, we track duration while in correct form
            val isFormCorrect = if (exerciseType == "Yoga") {
                smoothedAngle >= thresholdDown && smoothedAngle <= thresholdUp
            } else {
                smoothedAngle >= thresholdDown
            }
            
            _isCorrect.postValue(isFormCorrect && isStable)
            
            if (isFormCorrect && isStable) {
                handleHoldDuration()
            }
            
            val feedbackMsg = when {
                !isFormCorrect -> if (exerciseType == "Yoga") "Align your posture!" else "Keep your back straight!"
                !isStable -> "Stay still..."
                else -> "Perfect! Hold it."
            }
            _feedback.postValue(feedbackMsg)
            _progress.postValue(if (isFormCorrect && isStable) 1.0f else 0f)
        } else {
            val result = repCounter.process(smoothedAngle, thresholdDown, thresholdUp)
            handlePerformanceTracking(result.count)

            val finalFeedback = if (!isStable) "Steady now..." else result.feedback
            
            _feedback.postValue(finalFeedback)
            _isCorrect.postValue(isPoseCorrect && isStable)
            _progress.postValue(result.progress)
            
            if (result.count != _repCount.value) {
                _repCount.postValue(result.count)
                _calories.postValue((result.count * 0.5).toInt())

                if (targetReps > 0 && result.count >= targetReps && _goalReached.value == false) {
                    _goalReached.postValue(true)
                }
            }
        }
    }

    private var lastHoldTick: Long = 0
    private fun handleHoldDuration() {
        val now = System.currentTimeMillis()
        if (now - lastHoldTick >= 1000) {
            val currentSeconds = _repCount.value ?: 0
            _repCount.postValue(currentSeconds + 1)
            
            // Yoga burns ~0.05 kcal/sec, Plank ~0.1 kcal/sec
            val burnRate = if (exerciseType == "Yoga") 0.05 else 0.1
            _calories.postValue(((currentSeconds + 1) * burnRate).toInt())
            
            lastHoldTick = now
            
            if (targetReps > 0 && (currentSeconds + 1) >= targetReps && _goalReached.value == false) {
                _goalReached.postValue(true)
            }
        }
    }

    fun saveSession() {
        val count = _repCount.value ?: 0
        if (count == 0) return

        val accuracy = if (totalFrames > 0) (stableFrames * 100) / totalFrames else 0
        val duration = (System.currentTimeMillis() - sessionStartTime) / 1000

        viewModelScope.launch {
            sessionDao.insertSession(
                Session(
                    date = System.currentTimeMillis(),
                    exerciseType = exerciseType,
                    repCount = count,
                    durationSeconds = duration.toInt(),
                    accuracyScore = accuracy
                )
            )
            _sessionSaved.postValue(true)
        }
    }

    fun getCalories(): Int = _calories.value ?: 0

    private fun handlePerformanceTracking(currentCount: Int) {
        val now = System.currentTimeMillis()
        
        // If a new rep just started (moving from START state)
        if (repStartTime == 0L && _progress.value ?: 0f > 0.1f) {
            repStartTime = now
        }

        // If a rep just finished
        if (currentCount > (_repCount.value ?: 0)) {
            if (repStartTime != 0L) {
                val duration = now - repStartTime
                repDurations.add(duration)
                
                // DAA: Calculate Average in O(1) if we kept a running sum, 
                // but O(N) here for simplicity unless the list gets huge.
                val avg = repDurations.average() / 1000.0
                _avgSpeed.postValue(String.format("%.1fs", avg))
            }
            repStartTime = 0L // Reset for next rep
        }
    }

    fun resetSession() {
        repCounter.reset()
        _repCount.value = 0
        _feedback.value = "Starting new session..."
    }
}
