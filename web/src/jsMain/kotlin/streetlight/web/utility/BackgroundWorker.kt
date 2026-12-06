package streetlight.web.utility

import js.array.asList
import js.array.jsArrayOf
import js.buffer.ArrayBuffer
import js.serialization.Transferable
import js.typedarrays.Float32Array
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CompletableDeferred
import kotlinx.js.JsPlainObject
import kotlinx.serialization.KSerializer
import kotlinx.serialization.json.Json
import web.dom.document
import web.events.addEventListener
import web.html.HTMLScriptElement
import web.messaging.MESSAGE
import web.messaging.MessageEvent
import web.workers.DedicatedWorkerGlobalScope
import web.workers.Worker

/**
 * Work too long for the page's thread, known by [name]: [run] answers a request, given the samples sent with it, and
 * may report its progress on the way. A task is declared once, where both the page and its worker can reach it.
 */
class BackgroundTask<Request, Progress, Answer>(
    val name: String,
    val requests: KSerializer<Request>,
    val progresses: KSerializer<Progress>,
    val answers: KSerializer<Answer>,
    val run: (request: Request, samples: FloatArray, report: (Progress) -> Unit) -> Answer,
)

/**
 * Runs [BackgroundTask]s in a worker loaded from [scriptUrl], off the page's thread so a long task drops no frames.
 * The worker starts with the first task and is kept for the next; a task whose caller is cancelled ends the worker,
 * and the next task starts a fresh one.
 */
class BackgroundWorker(private val scriptUrl: String) {
    private var worker: Worker? = null
    private val waiting = mutableMapOf<Int, CompletableDeferred<BackgroundMessage>>()
    private val reporting = mutableMapOf<Int, (String) -> Unit>()
    private var nextId = 0

    /**
     * The answer [task] gives to [request] and [samples], worked out in the worker, each report of its progress on the
     * way handed to [onProgress]. The samples are copied once and handed over, not cloned. Throws [BackgroundProblem]
     * when the task fails there.
     */
    suspend fun <Request, Progress, Answer> run(
        task: BackgroundTask<Request, Progress, Answer>,
        request: Request,
        samples: FloatArray,
        onProgress: (Progress) -> Unit = {},
    ): Answer {
        val running = worker ?: start()
        val id = nextId++
        val reply = CompletableDeferred<BackgroundMessage>()
        waiting[id] = reply
        reporting[id] = { json -> onProgress(Json.decodeFromString(task.progresses, json)) }
        val handed = samples.copyOf().unsafeCast<Float32Array<ArrayBuffer>>()
        val json = Json.encodeToString(task.requests, request)
        val message = BackgroundMessage(id = id, name = task.name, json = json, samples = handed)
        running.postMessage(message, jsArrayOf<Transferable>(handed.buffer))
        val answer = try {
            reply.await()
        } catch (error: CancellationException) {
            stop()
            throw error
        } finally {
            waiting.remove(id)
            reporting.remove(id)
        }
        answer.problem?.let { throw BackgroundProblem(it) }
        return Json.decodeFromString(task.answers, answer.json)
    }

    private fun start() = Worker(scriptUrl).also { started ->
        started.addEventListener(MessageEvent.MESSAGE, { event ->
            val message = event.data.unsafeCast<BackgroundMessage>()
            if (message.isProgress == true) reporting[message.id]?.invoke(message.json)
            else waiting[message.id]?.complete(message)
        })
        worker = started
    }

    private fun stop() {
        worker?.terminate()
        worker = null
        waiting.values.forEach { it.completeExceptionally(CancellationException("The background worker stopped")) }
    }
}

/** A failure a [BackgroundTask] met in the worker, carrying its message. */
class BackgroundProblem(message: String) : Exception(message)

/**
 * Answers each message this worker receives with the task of [tasks] it names, its reports of progress, then the
 * answer or the failure, sent back under the message's id. Called once from a worker's `main`.
 */
fun serveBackgroundTasks(tasks: List<BackgroundTask<*, *, *>>) {
    val scope = js("self").unsafeCast<DedicatedWorkerGlobalScope>()
    val byName = tasks.associateBy { it.name }
    scope.addEventListener(MessageEvent.MESSAGE, { event ->
        val message = event.data.unsafeCast<BackgroundMessage>()
        val reply = try {
            val task = byName[message.name] ?: error("No background task is named ${message.name}")
            val report = { json: String ->
                scope.postMessage(BackgroundMessage(id = message.id, name = message.name, json = json, isProgress = true))
            }
            BackgroundMessage(id = message.id, name = message.name, json = task.answer(message, report))
        } catch (error: Throwable) {
            val problem = error.message ?: error.toString()
            BackgroundMessage(id = message.id, name = message.name, json = "", problem = problem)
        }
        scope.postMessage(reply)
    })
}

/** The JSON of this task's answer to [message], each report of its progress sent as JSON to [report]. */
private fun <Request, Progress, Answer> BackgroundTask<Request, Progress, Answer>.answer(
    message: BackgroundMessage,
    report: (String) -> Unit,
): String {
    val samples = message.samples?.unsafeCast<FloatArray>() ?: FloatArray(0)
    val answer = run(Json.decodeFromString(requests, message.json), samples) { report(Json.encodeToString(progresses, it)) }
    return Json.encodeToString(answers, answer)
}

/**
 * The URL of the script [fileName] built beside the page's own bundle, as a worker's script is: the page's bundle
 * named [bundleName] is found among its scripts.
 */
fun bundleUrlOf(fileName: String, bundleName: String = "web.js"): String {
    val source = document.querySelectorAll("script[src]").asList()
        .map { it.unsafeCast<HTMLScriptElement>().src }
        .first { it.substringBefore('?').endsWith("/$bundleName") }
    return source.substringBeforeLast('/') + "/" + fileName
}

/**
 * A message between the page and its worker: the task [name] and its request, a report of its progress when
 * [isProgress], or its answer, as [json], under [id].
 */
@JsPlainObject
external interface BackgroundMessage : JsAny {
    val id: Int
    val name: String
    val json: String
    val samples: Float32Array<ArrayBuffer>?
    val problem: String?
    val isProgress: Boolean?
}
