package streetlight.web.model

import kampfire.api.Slug
import koala.model.Toaster
import kampfire.model.GeoPoint
import kampfire.model.Labeled
import kampfire.model.toDataOr
import koala.utility.dedup
import kampfire.model.tapOf
import kampfire.model.mutableTapOf
import kampfire.model.reactIn
import kampfire.model.storeOf
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.launch
import streetlight.model.data.EventLocation
import streetlight.model.data.Entity
import streetlight.model.data.Galaxy
import streetlight.model.data.LeadType
import streetlight.model.data.PostEdit
import streetlight.model.data.PostId
import streetlight.model.data.PostType
import streetlight.model.io.ApiClient

/**
 * Posts an event to [galaxy] in stages: find or create its location with [LocationScout], then find or create
 * the event.
 */
class EventScout(
    val galaxy: Galaxy?,
    private val editor: EventEditor,
    private val locationScout: LocationScout,
    private val scope: CoroutineScope,
    private val api: ApiClient,
    private val toaster: Toaster,
    siteConfig: SiteConfig,
) {
    private val state = storeOf(EventScoutState())
    val stateFlow = state.flow
    val stateNow get() = state.now

    val leadEditor = LeadEditor(LeadType.Event, galaxy, scope, api)
    val postModeState = siteConfig.eventPostModeState

    val postFlow = stateFlow.dedup { it.post }
    val stage = state.mutableTapOf({ it.stage }) { copy(stage = it) }
    val query = state.mutableTapOf({ it.query }) { copy(query = it) }
    val event = state.mutableTapOf({ it.event }) { copy(event = it) }
    val queryEventsFlow = state.tapOf { it.queryEvents }

    init {
        locationScout.stageState.reactIn(scope) { locationStage ->
            val stage = when (locationStage) {
                LocationScoutStage.Search -> EventScoutStage.LocationSearch
                LocationScoutStage.Edit -> EventScoutStage.LocationEdit
                LocationScoutStage.Review -> EventScoutStage.EventSearch
            }
            state.set { copy(stage = stage) }
        }
        locationScout.locationState.reactIn(scope) { location ->
            editor.setLocationId(location?.locationId)
            if (location != null) {
                state.set { copy(stage = EventScoutStage.EventSearch)}
            }
        }
    }

    // fun setStage(value: EventScoutStage) = state.set { it. }
    // fun setEvent(value: EventLocation?) = state.set { copy(event = value) }

    /** Starts a new event titled with the query. */
    fun create() {
        editor.titleState.set(stateNow.query)
        state.set { copy(stage = EventScoutStage.EventEdit) }
    }

    fun review() {
        if (!editor.isEditValid()) return
        state.set { copy(stage = EventScoutStage.Post) }
    }

    fun submitLocation() {
        scope.launch {
            locationScout.submitLocation()
        }
    }

    /** Saves the event when it is new, then posts it to the galaxy when there is one. */
    fun post() {
        scope.launch {
            editor.message.deliverSending("Posting...")
            val (eventId, title, slug) = when (val event = stateNow.event) {
                null -> editor.submitSuspend()?.let { Triple(it.eventId, it.title, it.slug) }
                else -> Triple(event.eventId, event.title, event.eventSlug)
            } ?: return@launch

            val postId = galaxy?.let { galaxy ->
                val edit = PostEdit(null, galaxy.galaxyId, PostType.Event, eventId.value, null)
                api.post.createPost(edit).toDataOr(editor.message) { return@launch }.postId
            }
            when (postModeState.now) {
                EventPostMode.ResetLocation -> {
                    toaster.deliverSuccess("Posted! Ready for the next one.")
                    reset()
                }
                EventPostMode.ResetEvent -> {
                    toaster.deliverSuccess("Posted! Ready for another event here.")
                    resetEvent()
                }
                EventPostMode.Return -> {
                    toaster.deliverSuccess(galaxy?.let { "Posted to ${it.name}." } ?: "Posted $title.")
                    state.set { copy(postId = postId, postedSlug = slug) }
                }
            }
        }
    }

    /** Returns to the event search at the chosen location, with no event chosen. */
    fun resetEvent() {
        state.set { EventScoutState(stage = EventScoutStage.EventSearch) }
        editor.reset()
        editor.setLocationId(locationScout.stateNow.location?.locationId)
    }

    /** Returns to the location search with nothing chosen. */
    fun reset() {
        state.set { EventScoutState() }
        editor.reset()
        locationScout.reset()
    }

    private fun addConstructionMarker(point: GeoPoint) {
//        geo.tempEntities(listOf(
//            IconEntity("here", SvgFile.Guitar, point)
//        ))
    }
}

data class EventScoutState(
    val post: Entity? = null,
    val stage: EventScoutStage = EventScoutStage.LocationSearch,
    val query: String = "",
    val event: EventLocation? = null,
    val queryEvents: List<EventLocation> = emptyList(),
    val postId: PostId? = null,
    /** The slug of the event once it is posted and the scout is done. */
    val postedSlug: Slug? = null,
)

enum class EventScoutStage(label: String? = null) : Labeled {
    LocationSearch("Find a location"),
    LocationEdit,
    EventSearch("Add an event"),
    EventEdit,
    Post;

    override val label = label ?: name
}