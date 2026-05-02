package com.aifitness.yoga.analysis

/**
 * Advanced Rep Counter using a Finite State Machine (FSM).
 * DAA: Improves accuracy and provides granular progress feedback.
 */
class RepCounter {
    enum class State {
        START,      // Standing straight
        PROCEEDING, // Going down
        THRESHOLD,  // Reached target depth
        RETURNING   // Coming back up
    }

    private var currentState = State.START
    private var count = 0
    private var progress = 0f // 0.0 to 1.0

    fun process(angle: Double, thresholdDown: Double, thresholdUp: Double): RepResult {
        // Calculate progress percentage for UI feedback
        val range = thresholdUp - thresholdDown
        progress = ((thresholdUp - angle) / range).coerceIn(0.0, 1.0).toFloat()

        when (currentState) {
            State.START -> {
                if (angle < thresholdUp - 10) {
                    currentState = State.PROCEEDING
                }
            }
            State.PROCEEDING -> {
                if (angle <= thresholdDown) {
                    currentState = State.THRESHOLD
                } else if (angle >= thresholdUp) {
                    currentState = State.START
                }
            }
            State.THRESHOLD -> {
                if (angle > thresholdDown + 10) {
                    currentState = State.RETURNING
                }
            }
            State.RETURNING -> {
                if (angle >= thresholdUp - 5) {
                    count++
                    currentState = State.START
                }
            }
        }
        
        val feedback = when(currentState) {
            State.START -> "Ready? Start your rep!"
            State.PROCEEDING -> "Moving... ${ (progress * 100).toInt() }%"
            State.THRESHOLD -> "Target depth reached! Now return."
            State.RETURNING -> "Almost there! Finish the rep."
        }

        return RepResult(count, feedback, progress, currentState == State.THRESHOLD)
    }

    fun getCount() = count
    fun reset() {
        count = 0
        currentState = State.START
    }

    data class RepResult(
        val count: Int,
        val feedback: String,
        val progress: Float,
        val isAtThreshold: Boolean
    )
}
