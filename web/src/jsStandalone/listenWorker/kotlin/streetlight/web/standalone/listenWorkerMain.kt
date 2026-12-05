package streetlight.web.standalone

import streetlight.web.model.listenAnalysisTask
import streetlight.web.utility.serveBackgroundTasks

/** The worker that analyzes reference clips off the page's thread. */
fun main() = serveBackgroundTasks(listOf(listenAnalysisTask))
