package com.example.ui.math

import kotlin.random.Random

data class MathProblem(
    val id: String,
    val expression: String,
    val answer: Int,
    val difficulty: String = "MEDIUM"
)

object MathPuzzleGenerator {

    fun generateProblem(difficulty: String = "MEDIUM"): MathProblem {
        val uniqueId = System.currentTimeMillis().toString() + "_" + Random.nextInt(1000)
        return when (difficulty.uppercase()) {
            "EASY" -> generateEasy(uniqueId)
            "HARD" -> generateHard(uniqueId)
            else -> generateMedium(uniqueId)
        }
    }

    private fun generateEasy(id: String): MathProblem {
        val a = Random.nextInt(10, 45)
        val b = Random.nextInt(3, 25)
        return MathProblem(id, "$a + $b", a + b, "EASY")
    }

    private fun generateMedium(id: String): MathProblem {
        // Double-digit sum (e.g., 22 + 45)
        val a = Random.nextInt(15, 75)
        val b = Random.nextInt(12, 65)
        return MathProblem(id, "$a + $b", a + b, "MEDIUM")
    }

    private fun generateHard(id: String): MathProblem {
        // Multi-term or larger double/triple-digit sum
        val useThreeTerms = Random.nextBoolean()
        return if (useThreeTerms) {
            val a = Random.nextInt(20, 65)
            val b = Random.nextInt(15, 55)
            val c = Random.nextInt(12, 45)
            MathProblem(id, "$a + $b + $c", a + b + c, "HARD")
        } else {
            val a = Random.nextInt(85, 195)
            val b = Random.nextInt(45, 135)
            MathProblem(id, "$a + $b", a + b, "HARD")
        }
    }
}
