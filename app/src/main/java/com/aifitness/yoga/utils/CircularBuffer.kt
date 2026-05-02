package com.aifitness.yoga.utils

/**
 * A Circular Buffer (Ring Buffer) data structure.
 * DSA: Provides efficient fixed-size storage for time-series data.
 */
class CircularBuffer(private val size: Int) {
    private val buffer = DoubleArray(size)
    private var index = 0
    private var count = 0

    fun add(value: Double) {
        buffer[index] = value
        index = (index + 1) % size
        if (count < size) count++
    }

    fun toList(): List<Double> {
        val result = mutableListOf<Double>()
        for (i in 0 until count) {
            val idx = (index - count + i + size) % size
            result.add(buffer[idx])
        }
        return result
    }

    /**
     * Calculates the rate of change (velocity) between the first and last elements.
     */
    fun getVelocity(): Double {
        if (count < 2) return 0.0
        val first = buffer[(index - count + size) % size]
        val last = buffer[(index - 1 + size) % size]
        return (last - first) / count
    }

    fun isFull() = count == size
}
