package streetlight.web.model

import kampfire.model.OutcomeSerializer
import kotlinx.serialization.Serializable
import streetlight.model.music.analysis.ExpectedTracks
import streetlight.model.music.analysis.ListenAnalysis
import streetlight.model.music.analysis.ListenProgress
import streetlight.model.music.analysis.listenAnalysisOutcomeOf
import streetlight.web.utility.BackgroundTask

/** The analysis of a clip's samples recorded at [sampleRate], listening for the tracks [expected]. */
@Serializable
data class ListenRequest(val sampleRate: Int, val expected: ExpectedTracks)

/** Analyzes a reference clip in the background, reporting each step with the analysis so far. */
val listenAnalysisTask = BackgroundTask(
    name = "listenAnalysis",
    requests = ListenRequest.serializer(),
    progresses = ListenProgress.serializer(),
    answers = OutcomeSerializer(ListenAnalysis.serializer()),
) { request, samples, report -> listenAnalysisOutcomeOf(samples, request.sampleRate, request.expected, report) }

/** The file the listen worker is built to, beside the page's bundle. */
const val LISTEN_WORKER_FILE = "listenWorker.js"
