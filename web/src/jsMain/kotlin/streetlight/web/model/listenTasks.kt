package streetlight.web.model

import kotlinx.serialization.Serializable
import streetlight.model.music.analysis.ListenAnalysis
import streetlight.model.music.analysis.listenAnalysisOf
import streetlight.model.music.analysis.withDrumsOf
import streetlight.web.utility.BackgroundTask

/** The analysis of a clip's samples recorded at [sampleRate]. */
@Serializable
data class ListenRequest(val sampleRate: Int)

/** The drums of a clip's samples recorded at [sampleRate], heard on the beats and sections of [analysis]. */
@Serializable
data class DrumsRequest(val sampleRate: Int, val analysis: ListenAnalysis)

/** Analyzes a reference clip in the background. */
val listenAnalysisTask = BackgroundTask("listenAnalysis", ListenRequest.serializer(), ListenAnalysis.serializer()) {
    request, samples -> listenAnalysisOf(samples, request.sampleRate)
}

/** Hears the drums of an analyzed reference clip in the background. */
val listenDrumsTask = BackgroundTask("listenDrums", DrumsRequest.serializer(), ListenAnalysis.serializer()) {
    request, samples -> withDrumsOf(request.analysis, samples, request.sampleRate)
}

/** The file the listen worker is built to, beside the page's bundle. */
const val LISTEN_WORKER_FILE = "listenWorker.js"
