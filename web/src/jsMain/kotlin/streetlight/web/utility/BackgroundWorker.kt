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
 * Work too long for the page's thread, known by [name]: [run] answers a request, given the samples sent with it. A
 * task is declared once, where both the page and its worker can reach it.
 */
class BackgroundTask<Request, Answer>(
    val name: String,
    val requests: KSerializer<Request>,
    val answers: KSerializer<Answer>,
    val run: (Request, FloatArray) -> Answer,
)

/**
 * Runs [BackgroundTask]s in a worker loaded from [scriptUrl], off the page's thread so a long task drops no frames.
 * The worker starts with the first task and is kept for the next; a task whose caller is cancelled ends the worker,
 * and the next task starts a fresh one.
 */
class BackgroundWorker(private val scriptUrl: String) {
    private var worker: Worker? = null
    private val waiting = mutableMapOf<Int, CompletableDeferred<BackgroundMessage>>()
    private var nextId = 0

    /**
     * The answer [task] gives to [request] and [samples], worked out in the worker. The samples are copied once and
     * handed over, not cloned. Throws [BackgroundProblem] when the task fails there.
     */
    suspend fun <Request, Answer> run(
        task: BackgroundTask<Request, Answer>,
        request: Request,
        samples: FloatArray,
    ): Answer {
        val running = worker ?: start()
        val id = nextId++
        val reply = CompletableDeferred<BackgroundMessage>()
        waiting[id] = reply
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
        }
        answer.problem?.let { throw BackgroundProblem(it) }
        return Json.decodeFromString(task.answers, answer.json)
    }

    private fun start() = Worker(scriptUrl).also { started ->
        started.addEventListener(MessageEvent.MESSAGE, { event ->
            val message = event.data.unsafeCast<BackgroundMessage>()
            waiting[message.id]?.complete(message)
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
 * Answers each message this worker receives with the task of [tasks] it names, the answer or the failure sent back
 * under the message's id. Called once from a worker's `main`.
 */
fun serveBackgroundTasks(tasks: List<BackgroundTask<*, *>>) {
    val scope = js("self").unsafeCast<DedicatedWorkerGlobalScope>()
    val byName = tasks.associateBy { it.name }
    scope.addEventListener(MessageEvent.MESSAGE, { event ->
        val message = event.data.unsafeCast<BackgroundMessage>()
        val reply = try {
            val task = byName[message.name] ?: error("No background task is named ${message.name}")
            BackgroundMessage(id = message.id, name = message.name, json = task.answer(message))
        } catch (error: Throwable) {
            val problem = error.message ?: error.toString()
            BackgroundMessage(id = message.id, name = message.name, json = "", problem = problem)
        }
        scope.postMessage(reply)
    })
}

/** The JSON of this task's answer to [message]. */
private fun <Request, Answer> BackgroundTask<Request, Answer>.answer(message: BackgroundMessage): String {
    val samples = message.samples?.unsafeCast<FloatArray>() ?: FloatArray(0)
    return Json.encodeToString(answers, run(Json.decodeFromString(requests, message.json), samples))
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

/** A message between the page and its worker: the task [name] and its request or answer as [json], under [id]. */
@JsPlainObject
external interface BackgroundMessage : JsAny {
    val id: Int
    val name: String
    val json: String
    val samples: Float32Array<ArrayBuffer>?
    val problem: String?
}
