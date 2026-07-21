package com.ruptr.app.ui.overlay

import com.ruptr.app.SpaceType

data class ChallengeTask(
    val id: String,
    val name: String,
    val type: String,
    val goal: String,
    val motivation: String,
    val instruction: String,
    val cue: String,
    val targetReps: Int? = null,
)

object ChallengeCatalog {
    fun taskFor(space: SpaceType): ChallengeTask = when (space) {
        SpaceType.OPEN -> ChallengeTask(
            id = "open_push_through",
            name = "PUSH THROUGH",
            type = "PHYSICAL",
            goal = "20 controlled push-ups",
            motivation = "You are not your urge. Keep one promise to yourself for the next two minutes.",
            instruction = "Do 20 controlled push-ups. If you need to pause, hold a high plank and continue. The only job is to keep moving.",
            cue = "Move first. Think later.",
            targetReps = 20,
        )
        SpaceType.CLOSED -> ChallengeTask(
            id = "closed_breath_reset",
            name = "BREATH RESET",
            type = "MENTAL",
            goal = "Twelve steady breaths",
            motivation = "An urge is a wave, not an instruction. You can let it pass without following it.",
            instruction = "Plant both feet. Breathe in for four, hold for four, and exhale for six. Repeat until the timer clears.",
            cue = "An urge is a wave. Let it pass without following it.",
        )
    }
}
