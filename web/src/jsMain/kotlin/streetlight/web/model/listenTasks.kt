package streetlight.web.model

import kotlinx.serialization.Serializable
import streetlight.model.music.analysis.ExpectedTracks
import streetlight.model.music.analysis.ListenAnalysis
import streetlight.model.music.analysis.listenAnalysisOf
import streetlight.web.utility.BackgroundTask

/** The analysis of a clip's samples recorded at [sampleRate], listening for the tracks [expected]. */
@Serializable
data class ListenRequest(val sampleRate: Int, val expected: ExpectedTracks)

/** Analyzes a reference clip in the background. */
val listenAnalysisTask = BackgroundTask("listenAnalysis", ListenRequest.serializer(), ListenAnalysis.serializer()) {
    request, samples -> listenAnalysisOf(samples, request.sampleRate, request.expected)
}

/** The file the listen worker is built to, beside the page's bundle. */
const val LISTEN_WORKER_FILE = "listenWorker.js"
