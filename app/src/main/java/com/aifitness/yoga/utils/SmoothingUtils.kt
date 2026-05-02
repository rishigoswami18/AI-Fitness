package com.aifitness.yoga.utils

import java.util.*

/**
 * A simple Moving Average Filter to smooth noisy sensor/pose data.
 * This is an application of the Sliding Window technique (DSA).
 */
class MovingAverageFilter(private val windowSize: Int) {
    private val window: Queue<Double> = LinkedList()
    private var sum = 0.0
    private var sumSq = 0.0

    fun add(value: Double): FilterResult {
        sum += value
        sumSq += value * value
        window.add(value)
        
        if (window.size > windowSize) {
            val removed = window.remove()
            sum -= removed
            sumSq -= removed * removed
        }
        
        val mean = sum / window.size
        // Variance formula: E[X^2] - (E[X])^2
        val variance = (sumSq / window.size) - (mean * mean)
        
        return FilterResult(mean, variance)
    }

    data class FilterResult(val mean: Double, val variance: Double)

    fun reset() {
        window.clear()
        sum = 0.0
        sumSq = 0.0
    }
}
