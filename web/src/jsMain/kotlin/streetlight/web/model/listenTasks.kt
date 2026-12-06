package streetlight.web.model

import kotlinx.serialization.Serializable
import streetlight.model.music.analysis.ExpectedTracks
import streetlight.model.music.analysis.ListenAnalysis
import streetlight.model.music.analysis.ListenProgress
import streetlight.model.music.analysis.listenAnalysisOf
import streetlight.web.utility.BackgroundTask

/** The analysis of a clip's samples recorded at [sampleRate], listening for the tracks [expected]. */
@Serializable
data class ListenRequest(val sampleRate: Int, val expected: ExpectedTracks)

/** Analyzes a reference clip in the background, reporting each step with the analysis so far. */
val listenAnalysisTask = BackgroundTask(
    name = "listenAnalysis",
    requests = ListenRequest.serializer(),
    progresses = ListenProgress.serializer(),
    answers = ListenAnalysis.serializer(),
) { request, samples, report -> listenAnalysisOf(samples, request.sampleRate, request.expected, report) }

/** The file the listen worker is built to, beside the page's bundle. */
const val LISTEN_WORKER_FILE = "listenWorker.js"
