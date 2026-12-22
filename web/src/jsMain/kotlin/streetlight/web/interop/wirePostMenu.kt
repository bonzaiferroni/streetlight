package streetlight.web.interop

import kampfire.api.Username
import kampfire.model.toDataOr
import koala.modifier.*
import koala.dom.*
import koala.modifier.Attribute
import streetlight.model.data.PostId
import streetlight.model.data.RecordType
import web.dom.document
import koala.dom.component.*
import streetlight.web.page.PopoverId
import streetlight.web.component.PostMenu
import streetlight.web.model.api
import streetlight.web.dom.component.popoverMenu
import streetlight.web.model.portal
import streetlight.web.model.session
import streetlight.web.model.toaster

/** The menu of a post, for reporting or removing it. */
fun ViewScope.wirePostMenu() {
    popoverMenu(PostMenu.PopoverId, {
        val username = it.getAttribute(Attribute.Username) ?: return@popoverMenu null
        val postId = it.getAttribute(PostMenu.PostId) ?: return@popoverMenu null
        PostValue(postId, username)
    }) { (postId, username) ->
        val isUser = session.stateNow.star?.username == username
        column {
            if (isUser) {
                // td: figure out what edit options to provide here
                // do we edit the post or the target record?
                // btn("edit", MediaUpdateRoute(postId), modify(Secondary))
                safetyButton("remove", onConfirm = {
                    launchEffect("remove post") {
                        api.post.removePost(postId).toDataOr(toaster) { return@launchEffect }
                        portal.refresh()
                    }
                })
            } else {
                button("report", onClick = {
                    document.getElementById(PostMenu.PopoverId).closePopover()
                    startReport(ReportTarget(postId.value, RecordType.Post, "post"))
                }, mod = Zen)
            }
        }
    }
}

private data class PostValue(
    val postId: PostId,
    val username: Username,
)

