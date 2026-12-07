package streetlight.model.music.analysis

import kampfire.model.Problem

/** The problems of listening to a reference clip, each written for the user. */
object ListenProblem {
    val noMusic = Problem("I couldn't hear any music. Check that your browser is using the right mic.")
    val noClip = Problem("Record a clip first")
    val noAudio = Problem("The clip's audio could not be read")
    val noAnalysis = Problem("Analyze the clip first")
    fun analysisFailed(message: String?) = Problem("The analysis failed: ${message ?: "no reason given"}")
}
