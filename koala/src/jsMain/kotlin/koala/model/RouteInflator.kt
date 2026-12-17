package koala.model

import kampfire.model.HttpProblem
import kampfire.model.Messenger
import kampfire.model.Outcome
import kampfire.model.toDataOr
import kampfire.utils.launch
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Deferred
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitCancellation
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.flow.filter
import kotlinx.coroutines.flow.map

/**
 * Fetches the content of each new route as it arrives, skipping the initial route of a screen with a shell.
 *
 * A fetch refused for want of a sign-in is delivered empty and without a message, and is made again when the view asks
 * for its content.
 */
class RouteInflator(
    private val scope: CoroutineScope, // appScope
    private val fetcher: ContentFetcher,
    private val portal: Portal,
    val messenger: Messenger,
) {
    @PublishedApi internal var delivery: Deferred<RouteDelivery>? = null

    init {
        scope.launch(RouteInflator::class) {
            portal.stateFlow.filter { !it.isInitialRoute || !it.route.screen.hasShell }.map { it.route }.collectLatest { route ->
                delivery = async {
                    when (val outcome = fetcher.fetchContent(route)) {
                        HttpProblem.NotAuthorized -> RouteDelivery(route, null)
                        else -> RouteDelivery(route, outcome.toDataOr(messenger) { awaitCancellation() })
                    }
                }
            }
        }
    }

    /** The content fetched for [route]. Throws, after telling the user, when it is missing or another type. */
    suspend inline fun <reified T: FetcherContent> contentFor(route: WebRoute): T {
        val delivered = delivery?.await()?.takeIf { it.route == route }
        val content = (if (delivered != null && delivered.content == null) refetchContent(route) else delivered?.content) as? T
        if (content == null) {
            messenger.deliver("Something went wrong")
            error("no content for route: $route")
        }
        return content
    }

    /** Fetches the content of [route] again, waiting forever after telling the user when that fails too. */
    @PublishedApi internal suspend fun refetchContent(route: WebRoute): FetcherContent =
        fetcher.fetchContent(route).toDataOr(messenger) { awaitCancellation() }

    fun clear() {
        delivery = null
    }
}

/** The content fetched for a route, `null` when it was refused for want of a sign-in. */
data class RouteDelivery(
    val route: WebRoute,
    val content: FetcherContent?
)

/** Maps a route to the call that fetches its content. The app implements it. */
interface ContentFetcher {
    suspend fun fetchContent(route: WebRoute): Outcome<FetcherContent>
}