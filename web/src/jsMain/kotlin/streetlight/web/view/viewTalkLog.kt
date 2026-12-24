package streetlight.web.view

import streetlight.model.data.CommentDeleted
import kampfire.api.Markdown
import kampfire.api.toMarkdown
import kampfire.model.toDataOr
import koala.modifier.*
import koala.dom.*
import koala.component.filigree
import koala.component.spacer
import kampfire.model.storeOf
import koala.component.heading4
import kotlinx.coroutines.launch
import kotlinx.html.BUTTON
import streetlight.model.data.Comment
import streetlight.model.data.CommentCreated
import streetlight.model.data.CommentUpdated
import streetlight.model.data.PostOrder
import streetlight.web.interop.starCheck
import streetlight.web.io.TalkLog
import web.html.HTMLElement
import koala.dom.component.*
import streetlight.web.model.session
import streetlight.web.model.toaster

fun ViewScope.viewTalkLog(model: TalkLog) {
    // this could be flawed
    var treeRoot: HTMLElement? = null

    column {
        filigree { heading4("Talk") }
        commentEditor("comment", "".toMarkdown()) {
            val commentId = model.createComment(null, it)
            return@commentEditor when (commentId) {
                null -> null
                else -> "".toMarkdown()
            }
        }
        row {
            dropMenu(model.sortByField)
        }

        treeRoot = column { }
    }

    contentScope.launch() {

        launch {
            val comments = model.readHistory().toDataOr(toaster) { return@launch }
            buildTree(model, treeRoot!!, comments)

            model.messageFlow.collect { message ->
                when (message) {
                    is CommentCreated -> {
                        growTree(model, treeRoot, message.comment)
                    }

                    is CommentUpdated -> {
                        updateComment(model, message)
                    }

                    is CommentDeleted -> {
                        val view = model.commentViews[message.commentId] ?: return@collect
                        with(view) { showDeleted(message.isKept) }
                    }
                }
            }
        }

        launch {
            model.sortByField.flow.collect {
                buildTree(model, treeRoot!!, model.comments.toList())
            }
        }
    }
}

fun RouteScope.viewTalkRoute() {
    // td: fix later
    // routeBlock<TalkRoute> { route ->
    //     val model = TalkLog(contentScope, route.id, route.type, api)
    //     viewTalkLog(model)
    // }
}

// should not have ViewScope receiver and then mountChildView, mountChildView first
fun ViewScope.buildTree(model: TalkLog, treeRoot: HTMLElement, comments: List<Comment>) {
    val sortBy = model.stateNow.sortBy

    val comments = when (sortBy) {
        PostOrder.New -> comments.sortedByDescending { it.createdAt }
        PostOrder.Old, PostOrder.Lean -> comments.sortedBy { it.createdAt }
    }
    val roots = comments.filter { it.parentId == null }

    mountChildView("comment-tree", treeRoot) {
        roots.forEach {
            val view = addCommentView(model, it, comments) ?: return@forEach
            with(view) {
                render()
            }
        }
    }
}

/** Adds a new [comment]: a root at the end its sort order puts it, or a reply staged on its parent. */
fun ViewScope.growTree(model: TalkLog, treeRoot: HTMLElement, comment: Comment) {
    val view = addCommentView(model, comment, emptyList()) ?: return
    when (val parentId = comment.parentId) {
        null -> {
            when (model.stateNow.sortBy) {
                PostOrder.New -> {
                    treeRoot.prependChildView("comment", this@growTree) {
                        with (view) {
                            render()
                        }
                    }
                }
                PostOrder.Old, PostOrder.Lean -> {
                    treeRoot.appendChildView("comment", this@growTree) {
                        with (view) {
                            render()
                        }
                    }
                }
            }
        }
        else -> {
            val parentView = model.commentViews[parentId] ?: return
            with (parentView) {
                stageReply(view, view.isUserComment)
            }
        }
    }
}

/** Stages the updated text of a comment. */
fun ViewScope.updateComment(model: TalkLog, message: CommentUpdated) {
    val view = model.commentViews[message.commentId] ?: return

    with(view) {
        stageUpdate(message.text)
    }
}

/** A text editor that calls [send] and clears when it returns. A signed-out visitor is asked to sign in, and keeps their text. */
fun ViewScope.commentEditor(
    label: String,
    initialText: Markdown,
    mod: Modifier? = null,
    send: suspend (Markdown) -> Markdown?
) {
    val text = storeOf(initialText)

    column(modify(Height100Pct, mod)) {
        textAreaEditor(text, label, Flex1)
        row {
            spacer(Flex1)
            button("send", onClick = {
                if (text.now.value.isEmpty()) return@button
                starCheck { return@button }
                contentScope.launch {
                    val resultText = send(text.now)
                    if (resultText != null) {
                        text.set(resultText)
                    }
                }
            })
        }
    }
}

fun ViewScope.addCommentView(
    model: TalkLog,
    comment: Comment,
    comments: List<Comment>
): CommentView? {
    if (model.commentViews.contains(comment.commentId)) return null
    val isUserComment = comment.username != null && comment.username == session.stateNow.star?.username

    val view = CommentView(comment, model, isUserComment)
    model.commentViews[comment.commentId] = view

    comments.forEach {
        if (it.parentId != comment.commentId) return@forEach
        val reply = addCommentView(model, it, comments) ?: return@forEach
        view.addReply(reply)
    }
    return view
}

fun AppendScope.zenButton(mod: Modifier? = null, block: BUTTON.() -> Unit) =
    button(mod = modify(mod, ZenBg, ButtonBorderRadius, ButtonPadding)) {
        block()
    }