package streetlight.web.view

import koala.dom.*
import koala.utility.dedupNotNull
import streetlight.model.data.EventEdit
import streetlight.model.data.Galaxy
import streetlight.model.data.LocationEdit
import streetlight.model.data.Star
import streetlight.model.ui.EventScoutRoute
import koala.model.WebRoute
import koala.model.FetcherContent
import koala.model.toContentOrNull
import koala.modifier.AlignItemsEnd
import streetlight.model.ui.HomeRoute
import streetlight.web.layout.postRow
import streetlight.web.model.route
import streetlight.web.model.EventScoutStage
import koala.dom.component.*
import koala.dom.layout.*
import koala.utility.*
import streetlight.web.dom.layout.mainBody
import streetlight.web.dom.component.configHeading
import streetlight.web.dom.layout.feedRow
import streetlight.web.dom.layout.formBodyProto
import koala.model.MenuAction
import kampfire.model.storeOf
import streetlight.web.model.getEventEditor
import streetlight.web.model.getEventScout
import streetlight.web.model.getLocationEditor
import streetlight.web.model.getLocationScout

context(star: Star)
fun ViewScope.eventScoutScreen(galaxy: Galaxy?) {
    val locationEditor = app.getLocationEditor(LocationEdit(), contentScope)
    val locationScout = app.getLocationScout(galaxy, locationEditor, contentScope)
    val editor = app.getEventEditor(EventEdit(timeZoneId = getTimeZoneId()), contentScope)
    val model = app.getEventScout(galaxy, editor, locationScout, contentScope)
    val doneRoute: WebRoute = galaxy?.route ?: HomeRoute()
    val routeFlow = model.stateFlow.dedupNotNull { state -> doneRoute.takeIf { state.isPosted } }
    goOnRoute(routeFlow)

    fun isHeadingStage(stage: EventScoutStage) = when (stage) {
        EventScoutStage.LocationSearch, EventScoutStage.EventSearch, EventScoutStage.Post -> true
        else -> false
    }

    mainBody("Event", "Scout", "eventScoutScreen.kt") {
        configHeading(galaxy?.name ?: "Event", doneRoute)

        wizardCard(model.stage, storeOf<String?>(null), "New event", { model.stage.set(it) }, isRailStage = ::isHeadingStage) { stage ->
            when (stage) {
                EventScoutStage.LocationSearch -> formBodyProto {
                    column {
                        context(locationScout) {
                            locationFinder()
                        }
                        if (star.isAdmin) context(model.leadEditor) {
                            leadForm()
                        }
                    }
                }
                EventScoutStage.LocationEdit -> column {
                    context(locationEditor) {
                        locationEditFormBody()
                    }
                    messageBox(locationEditor.messages)
                    wizardFoot(MenuAction("Next") { model.submitLocation() })
                }
                EventScoutStage.EventSearch -> formBodyProto {
                    context(model) {
                        eventSearchForm()
                    }
                }
                EventScoutStage.EventEdit -> column {
                    context(editor) {
                        eventEditFormBody(star.isAdmin)
                    }
                    messageBox(editor.message)
                    wizardFoot(MenuAction("Next") { model.review() })
                }
                EventScoutStage.Post -> formBodyProto {
                    model.stateNow.event?.let {
                        feedRow(it)
                    } ?: run {
                        val location = locationScout.stateNow.location ?: error("location not found")
                        postRow(editor.editNow, location, star.username)
                    }
                    column(AlignItemsEnd) {
                        dropMenu(model.postModeState)
                    }
                    messageBox(model.postMessage)
                    wizardFoot(MenuAction("Post") { model.post() })
                }
            }
        }
    }
}

fun RouteScope.viewEventScoutRoute() {
    starRouteBlock<EventScoutRoute, FetcherContent> { content ->
        eventScoutScreen(content.toContentOrNull<Galaxy>())
    }
}