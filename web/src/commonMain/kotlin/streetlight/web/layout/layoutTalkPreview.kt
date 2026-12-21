package streetlight.web.layout

import kabinet.utils.toAgoFormat
import kampfire.api.isAgent
import koala.SvgFile
import koala.modifier.*
import kotlinx.html.FlowContent
import streetlight.model.data.Comment
import streetlight.model.data.CommentId
import streetlight.model.ui.StarRoute
import streetlight.web.shell.SectionHeadingMod
import koala.component.*
import koala.markdown.*
import koala.model.*
import streetlight.web.model.route

/** The comments of [route] as threads. */
fun FlowContent.layoutTalkPreview(route: WebRoute, comments: List<Comment>) {
    val comments = comments.sortedBy { it.createdAt }
    val childIds = mutableListOf<CommentId>()

    val controlMod = modify(BorderRadius1, FlexDirectionRow, AlignItemsCenter)

    fun FlowContent.layoutComment(comment: Comment) {
        if (childIds.contains(comment.commentId)) return
        val children = comments.filter { it.parentId == comment.commentId }

        column {
            row(modify(AlignItemsCenter, Height(5))) {
                navigationIfNotNull(comment.username?.let { StarRoute(it)}) {
                    row(AlignItemsCenter) {
                        image(comment.thumb, Aspect1)
                        heading5(comment.username?.value ?: if (comment.isDeleted) "[deleted]" else "Someone")
                        if (comment.username?.isAgent == true) icon(SvgFile.Robot.small)
                    }
                }
                textBlock(comment.createdAt.toAgoFormat())
                row(modify(JustifySelfEnd, AlignItemsCenter)) {
                    card(controlMod) {
                        textBlock(comment.lightCount.toString())
                        icon(SvgFile.Flame.large)
                    }

                    card(controlMod) {
                        textBlock(comment.replyCount.toString())
                        icon(SvgFile.MessagePlus.large)
                    }
                }
            }
            markdown(comment.text)

            if (children.isNotEmpty()) {
                column(PaddingLeft(3)) {
                    children.forEach {
                        childIds.add(it.commentId)
                        layoutComment(comment)
                    }
                }
            }
        }
    }

    section {
        filigree { heading2("Galaxy Talk", SectionHeadingMod) }
        comments.forEach {
            layoutComment(it)
        }
        navigation(route) {
            column(modify(AlignItemsCenter, JustifyContentCenter, Height(12))) {
                textBlock("No comments here yet, be the first.", OpacityHigh)
            }
        }
    }
}