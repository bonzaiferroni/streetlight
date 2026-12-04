package koala.model

import kampfire.api.Slug
import kampfire.api.Username
import kampfire.api.toSlug
import kampfire.api.toUsername
import io.ktor.http.Parameters
import io.ktor.http.parseQueryString
import kotlin.uuid.Uuid

/** A place in the app, with the [screen] that renders it and the path that reaches it. */
interface WebRoute {
    val screen: AppScreen
    val origin: String
    fun toRelativePath() = basePath
    fun toAbsolutePath() = "$origin${toRelativePath()}"
    val title: String // td initialize as screen title
    val basePath get() = screen.pathBase

    /** The identity of the view this route shows: a change between routes with one key keeps the view. */
    val screenKey: Any get() = this

    /** The identity of the route's history entry: a change between routes with one key replaces the entry. */
    val historyKey: Any get() = screenKey

    companion object {
        /**
         * The route [path] and its raw [query] lead to, parsed by the [AppScreen] whose path root it starts with,
         * or `null` when none matches.
         */
        fun routeOf(path: String, query: String, screens: List<AppScreen>): WebRoute? {
            val pathNodes = path.dropStart('/').split('/')
            val parameters = parseQueryString(query)
            val rootNode = pathNodes[0].lowercase()
            val screen = screens.firstOrNull { it.pathRoot == rootNode } ?: return null

            val idArg = pathNodes.getOrNull(1)
            return when (val parse = screen.routeParse) {
                is StaticParse -> parse.block(parameters)
                is UuidParse -> idArg?.let { parse.block(parameters, Uuid.parse(it)) }
                is IdParse -> idArg?.let { parse.block(parameters, it) }
                is SlugOrNullParse -> parse.block(parameters, idArg?.toSlug())
                is SlugParse -> idArg?.let { parse.block(parameters, idArg.toSlug()) }
                is UsernameParse -> idArg?.let { parse.block(parameters, idArg.toUsername()) }
                is PathParse -> parse.block(parameters, pathNodes)
            }
        }
    }
}

/**
 * A kind of page in the app, with the path root it is reached by and the [routeParse] that turns a path into its
 * route.
 */
interface AppScreen {
    val pathRoot: String
    val pathBase: String
    val routeParse: RouteParse
    val screenId: String
    val hasShell: Boolean
    // td: add title
}

private fun String.dropStart(char: Char) = if (startsWith(char)) drop(1) else this

/** Turns the segments of a path into an [WebRoute], by the shape of its argument, with its query parameters in reach. */
sealed interface RouteParse {
    val label: String get() = "id"
}

/** A route with no argument. */
data class StaticParse(
    val block: Parameters.() -> WebRoute
): RouteParse

/** A route with a [Uuid] argument. */
data class UuidParse(
    val block: Parameters.(Uuid) -> WebRoute
): RouteParse

/** A route with a text id argument. */
data class IdParse(
    val block: Parameters.(String) -> WebRoute
): RouteParse

/** A route with an optional [Slug] argument. */
data class SlugOrNullParse(
    val block: Parameters.(Slug?) -> WebRoute
): RouteParse

/** A route with a [Slug] argument. */
data class SlugParse(
    val block: Parameters.(Slug) -> WebRoute
): RouteParse

/** A route with a [Username] argument. */
data class UsernameParse(
    val block: Parameters.(Username) -> WebRoute
): RouteParse

/** A route read from all its path segments, reachable under each of [roots]. */
data class PathParse(
    val roots: List<String>,
    val block: Parameters.(List<String>) -> WebRoute
): RouteParse

