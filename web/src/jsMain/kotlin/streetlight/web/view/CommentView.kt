package streetlight.web.view

import web.dom.document
import koala.dom.getElementById
import koala.dom.component.revealPopover
import koala.page.Id
import kotlin.uuid.Uuid
import streetlight.web.dom.component.confirmPopover
import kotlinx.coroutines.launch
import kabinet.utils.toAgoFormat
import streetlight.model.data.RecordType
import streetlight.web.interop.ReportTarget
import streetlight.web.interop.startReport
import kampfire.api.Markdown
import kampfire.api.isAgent
import kampfire.api.toMarkdown
import koala.SvgFile
import koala.modifier.*
import koala.dom.*
import koala.component.image
import koala.markdown.markdown
import koala.component.navigationIfNotNull
import koala.component.spacer
import kotlinx.css.pct
import streetlight.model.data.Comment
import streetlight.model.ui.StarRoute
import streetlight.web.io.TalkLog
import web.html.HTMLElement
import web.html.HTMLParagraphElement
import koala.dom.component.*
import koala.dom.markdown.*
import streetlight.web.utility.element

/**
 * A comment in a talk log, with its replies, and its reply and edit forms.
 *
 * A new reply or edit to a comment is staged until the viewer asks to show it, so the thread does not shift
 * while read.
 */
class CommentView(
    comment: Comment,
    val model: TalkLog,
    val isUserComment: Boolean,
) {
    var comment = comment
        private set
    var isRendered = false
        private set
    var hasReplies = false
        private set

    private var _rootBlock: HTMLElement? = null
    private var _repliesBlock: HTMLElement? = null
    private var _replyBlock: HTMLElement? = null
    private var _bodyBlock: HTMLElement? = null
    private var _editBlock: HTMLElement? = null
    private var _contentBlock: HTMLElement? = null
    private var _editButtonText: HTMLParagraphElement? = null
    private var _replyButtonText: HTMLParagraphElement? = null
    private var _showUpdateButton: HTMLElement? = null
    private var _authorText: HTMLParagraphElement? = null
    private var _agentIcon: HTMLElement? = null
    private var _actionsRow: HTMLElement? = null

    val rootBlock get() = _rootBlock ?: error("body not found")
    val repliesBlock get() = _repliesBlock ?: error("child column not found")
    val replyBlock get() = _replyBlock ?: error("reply element not found")
    val bodyBlock get() = _bodyBlock ?: error("body block not found")
    val editBlock get() = _editBlock ?: error("edit block not found")
    val contentBlock get() = _contentBlock ?: error("content block not found")
    val editButtonText get() = _editButtonText ?: error("edit button text not found")
    val replyButtonText get() = _replyButtonText ?: error("reply button text not")
    val showUpdateButton get() = _showUpdateButton ?: error("show update button not found")

    private var stagedUpdate: Markdown? = null
    private val stagedReplies = mutableListOf<CommentView>()
    private val replies = mutableListOf<CommentView>()

    var isEditing
        get() = bodyBlock.isModified(CommentClass.IsEditing)
        set(value: Boolean) {
            when (value) {
                true -> {
                    bodyBlock.modify(CommentClass.IsEditing)
                    editButtonText.textContent = "cancel"
                }
                false -> {
                    bodyBlock.unmodify(CommentClass.IsEditing)
                    editButtonText.textContent = "edit"
                }
            }
        }

    var isReplying
        get() = replyBlock.isModified(CommentClass.IsReplying)
        set(value: Boolean) {
            when (value) {
                true -> {
                    replyBlock.modify(CommentClass.IsReplying)
                    replyButtonText.textContent = "cancel"
                }
                false -> {
                    replyBlock.unmodify(CommentClass.IsReplying)
                    replyButtonText.textContent = "reply"
                }
            }
        }

    fun addReply(reply: CommentView) {
        hasReplies = true
        replies.add(reply)
    }

    fun ViewScope.replyAction() {
        if (stagedReplies.isNotEmpty()) {
            showStagedReplies()
        } else {
            startReply()
        }
    }

    fun ViewScope.startReply() {
        isReplying = !isReplying
        if (isReplying) {
            rootBlock.modify(CommentClass.HasNestedContent)
            if (replyBlock.hasChildNodes()) return
            mountChildView("comment-reply", replyBlock) {
                commentEditor("reply", "".toMarkdown(), modify(AutoMagic, SlideLeft)) { text ->
                    val commentId = model.createComment(comment.commentId, text)

                    return@commentEditor when (commentId) {
                        null -> null
                        else -> {
                            replyBlock.clear()
                            isReplying = false
                            "".toMarkdown()
                        }
                    }
                }
            }
        } else {
            if (!hasReplies) {
                rootBlock.unmodify(CommentClass.HasNestedContent)
            }
        }
    }

    fun ViewScope.toggleEdit() {
        isEditing = !isEditing
        if (isEditing) {
            editBlock.unmodify(DisplayNone)
            if (editBlock.hasChildNodes()) return
            mountChildView("comment-edit", editBlock) {
                commentEditor("edit", comment.text) { text ->
                    val isSuccess = model.updateComment(comment.commentId, text)
                    return@commentEditor when (isSuccess) {
                        true -> {
                            isEditing = false
                            editBlock.modify(DisplayNone)
                            text
                        }
                        else -> {
                            text
                        }
                    }
                }
            }
        } else {
            editBlock.modify(DisplayNone)
        }
    }

    fun ViewScope.stageReply(comment: CommentView, isUserReply: Boolean) {
        if (isUserReply) {
            renderStagedReplies(listOf(comment))
        } else {
            stagedReplies.add(comment)
            replyButtonText.textContent = "show ${stagedReplies.size} new replies"
        }
    }

    fun ViewScope.showStagedReplies() {
        val replies = stagedReplies.toList()
        stagedReplies.clear()
        renderStagedReplies(replies)
        replyButtonText.textContent = "reply"
        rootBlock.modify(CommentClass.HasNestedContent)
    }

    private fun ViewScope.renderStagedReplies(replies: List<CommentView>) {
        repliesBlock.prependChildView("comment-replies", this) {
            replies.forEach { reply ->
                with (reply) {
                    render()
                }
            }
        }
    }

    fun ViewScope.stageUpdate(text: Markdown) {
        if (isUserComment) {
            updateTextContent(text)
        } else {
            stagedUpdate = text
            showUpdateButton.unmodify(DisplayNone)
        }
    }

    fun ViewScope.showStagedUpdate() {
        val text = stagedUpdate ?: error("staged update not found")
        showUpdateButton.modify(DisplayNone)
        updateTextContent(text)
    }

    /** Shows the comment as deleted when [isKept], for its replies, otherwise takes it away. */
    fun ViewScope.showDeleted(isKept: Boolean) {
        if (!isRendered) return
        if (!isKept) return rootBlock.remove()
        comment = comment.copy(username = null, thumb = null, text = "".toMarkdown())
        _authorText?.textContent = DELETED_TEXT
        _agentIcon?.remove()
        _actionsRow?.remove()
        mountChildView("comment-text", contentBlock) {
            textBlock(DELETED_TEXT, OpacityHigh)
        }
    }

    private fun ViewScope.updateTextContent(text: Markdown) {
        comment = comment.copy(text = text)

        mountChildView("comment-text", contentBlock) {
            markdown(text)
        }
    }

    fun ViewScope.render() {
        if (isRendered) return
        isRendered = true

        _rootBlock = column(modify(CommentClass.Root, Gap0)) {
            card(modify(ZenBg, Gap0, Padding(0), OverflowClip, AutoMagic)) {
                row(modify(AlignItemsCenter, modify(ZenBg, Padding(1)))) {
                    navigationIfNotNull(comment.username?.let { StarRoute(it) }) {
                        row(AlignItemsCenter) {
                            image(comment.thumb, modify(Aspect1, Height(6), BorderRadius50P))
                            column(Gap0) {
                                row(modify(AlignItemsCenter, Gap(0))) {
                                    _authorText = textBlock(comment.username?.value ?: if (comment.isDeleted) DELETED_TEXT else "Someone")
                                    if (comment.username?.isAgent == true) _agentIcon = icon(SvgFile.Robot.small)
                                }
                                textBlock(comment.createdAt.toAgoFormat(), modify(OpacityHigh, TextSmall))
                            }
                        }
                    }
                    spacer(Flex1)
                    button(SvgFile.EyeMinus.large, "Hide comment", mod = modify(IconSize(5), OpacityHigh)).onClickElement {
                        val isHidden = rootBlock.toggle(Hide)
                        val svg = when (isHidden) {
                            true -> SvgFile.EyePlus.large
                            else -> SvgFile.EyeMinus.large
                        }
                        it.setStyle(Css.MaskUrl.of(svg))
                        it.ariaLabel = if (isHidden) "Show comment" else "Hide comment"
                    }
                }
                column(modify(Padding(1), CommentClass.InnerCard)) {
                    _bodyBlock = box(CommentClass.Body) {
                        _editBlock = div(modify(CommentClass.Editor, Height(100.pct)))
                        _contentBlock = div(modify(CommentClass.Content, Padding(1))) {
                            when (comment.isDeleted) {
                                true -> textBlock(DELETED_TEXT, OpacityHigh)
                                false -> markdown(comment.text)
                            }
                        }
                    }
                    _actionsRow = row(AlignItemsCenter) {
                        if (isUserComment) {
                            zenButton {
                                _editButtonText = textBlock("edit", ButtonText)
                            }.onClick {
                                toggleEdit()
                                if (isEditing) editBlock.focusTextArea()
                            }
                            val deleteId = Id(Uuid.random().toString())
                            confirmPopover(deleteId, "Delete this comment?", "Delete") {
                                contentScope.launch { model.deleteComment(comment.commentId) }
                            }
                            zenButton {
                                textBlock("delete", ButtonText)
                            }.onClick {
                                document.getElementById(deleteId).revealPopover()
                            }
                        } else {
                            _showUpdateButton = zenButton(DisplayNone) {
                                textBlock("show update", ButtonText)
                            }.onClick {
                                showStagedUpdate()
                            }
                            if (!comment.isDeleted) zenButton {
                                textBlock("report", ButtonText)
                            }.onClick {
                                startReport(ReportTarget(comment.commentId.value, RecordType.Comment, "comment"))
                            }
                        }
                        spacer(Flex1)
                        zenButton {
                            _replyButtonText = textBlock("reply", ButtonText)
                        }.onClick {
                            replyAction()
                            if (isReplying) replyBlock.focusTextArea()
                        }
                    }
                }
            }

            row(modify(Gap0, CommentClass.AfterCard)) {
                // indent indicator
                div(modify(ZenBg, Width(1), BorderRadiusBottom1))

                column(modify(CommentClass.NestedContent, Flex1)) {
                    _replyBlock = div(CommentClass.Reply)

                    _repliesBlock = column(CommentClass.ChildColumn) {
                        replies.forEach { reply ->
                            with (reply) {
                                render()
                            }
                        }
                    }
                }
            }
        }

        if (hasReplies) {
            rootBlock.modify(CommentClass.HasNestedContent)
        }
    }
}

private fun HTMLElement.focusTextArea() = (querySelector("textarea") as? HTMLElement)?.focus()

private const val DELETED_TEXT = "[deleted]"
