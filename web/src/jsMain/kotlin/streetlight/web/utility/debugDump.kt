package streetlight.web.utility

import kotlin.time.Clock

/** Hands the viewer [contents] zipped as `ddump-[name]-<time>.zip`, to look over a run of [name] after the fact. */
fun debugDump(name: String, contents: List<ZipContent>) {
    val time = Clock.System.now().toString().replace(':', '-')
    downloadFile(zipOf(contents), "ddump-$name-$time.zip", "application/zip")
}
