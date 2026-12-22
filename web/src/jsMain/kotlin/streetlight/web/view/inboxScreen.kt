package streetlight.web.view

import kabinet.utils.toHourAndMinutesFormat
import kabinet.utils.toPastFormat
import kampfire.api.Markdown
import kampfire.api.isAgent
import koala.modifier.*
import koala.dom.*
import kampfire.model.storeOf
import kampfire.model.tapOf
import koala.LottieFile
import koala.SvgFile
import streetlight.model.data.RecordType
import streetlight.web.interop.ReportTarget
import streetlight.web.interop.startReport
import koala.component.heading3
import koala.component.heading5
import kotlinx.css.dvh
import kotlinx.css.pct
import streetlight.model.data.InboxContent
import streetlight.model.data.Star
import streetlight.model.data.StarBadge
import streetlight.model.ui.InboxRoute
import streetlight.web.io.OmniClient
import streetlight.web.model.Inbox
import koala.dom.component.*
import koala.dom.layout.*
import koala.dom.markdown.*
import koala.model.*
import streetlight.web.model.api
import streetlight.web.dom.layout.formSubmit
import streetlight.web.model.toaster
import streetlight.web.dom.component.workSignal

context(star: Star)
fun ViewScope.inboxScreen(content: InboxContent) {
    val omni = app.get<OmniClient>()
    val model = Inbox(scope, star, content.chats, api, toaster, omni)
    val isChatOpenState = model.openChatState.tapOf { it != null }

    column(modify(Height(100.dvh), Gap0)) {
        flowBlock(model.openChatState, Height(8)) { chat ->
            when (chat) {
                null -> flowBlock(model.isArchiveState, Height(100.pct)) { isArchive ->
                    val title = if (isArchive) "Archive" else "Inbox"
                    column(modify(Height(100.pct), JustifyContentCenter)) {
                        filigree {
                            heading3(title, OpacityHigh)
                        }
                    }
                }
                else -> row(modify(AlignItemsCenter, Height(100.pct), ScaleIn, Gap(2), IconSize(5))) {
                    val title = if (chat.subject != null) {
                        chat.subject
                    } else if (chat.badges.size == 2) {
                        chat.badges.firstOrNull { it.username != star.username }?.username?.value ?: "A Chat"
                    } else {
                        "Group Chat"
                    }
                    row(modify(Flex1, JustifyContentEnd)) {
                        button(SvgFile.ArrowLeft.large, "Back to chats", { model.openChat(null) })
                    }
                    column(modify(Gap0, AlignItemsCenter)) {
                        heading5(title, SingleLine)
                        textBlock(chat.createdAt.toHourAndMinutesFormat(), modify(TextSmall, OpacityHigh))
                    }
                    val isArchive = model.isArchiveState.now
                    val icon = if (isArchive) SvgFile.DatabaseMinus.large else SvgFile.DatabasePlus.large
                    row(modify(Flex1, JustifyContentStart)) {
                        button(icon, if (isArchive) "Unarchive chat" else "Archive chat", model::toggleArchive)
                        if (chat.badges.size == 2) flowBlock(model.isBlockedState) { isBlocked ->
                            button(SvgFile.Ban.large, if (isBlocked) "Unblock" else "Block", model::toggleBlock)
                        }
                    }
                }
            }
        }
        row(modify(InboxStyle.Grid, Flex1, MinHeight0)) {
            context(model) {
                chatList()
                messageList()
            }
        }.flowModifier(isChatOpenState, Reveal, contentScope)
    }
}

fun RouteScope.viewInboxRoute() {
    starRouteBlock<InboxRoute, InboxContent> { content ->
        inboxScreen(content)
    }
}

context(model: Inbox, star: Star)
private fun ViewScope.chatList() {
    column(modify(InboxStyle.ChatList, Flex1, Gap0)) {
        box(modify(Flex1, PositionRelative, MinHeight0)) {
            workSignal(model.chatCursorState, modify(Bottom0, Right0))
            lazyColumn(
                list = model.chatList,
                mod = modify(FlexColumn, Gap2Px, BorderRadius1),
                scrollState = model.chatScrollState,
                hideBar = true,
            ) { chat ->
                val isOpenState = model.openChatState.tapOf { it?.chatId == chat.chatId }
                flowBlock(isOpenState) { isOpen ->
                    val isReadMod = if (isOpen || chat.isRead) null else Bold
                    val isSelectedMod = if (isOpen) PrimaryCardBg else CardBg
                    row(modify(BorderRadiusPillLeft, OverflowClip, Height(7), Gap0, isReadMod, isSelectedMod)) {
                        val usernames = chat.badges.filter { it.username != star.username }.joinToString(", ") { it.username.value }
                        val badge = chat.badges.firstOrNull { it.username != star.username } ?: chat.badges.first()
                        starBadge(badge)
                        column(modify(Gap0, Padding(1), JustifyContentCenter, Flex1)) {
                            row {
                                chat.subject?.let {
                                    textBlock(it, modify(SingleLine, Bold))
                                }
                                textBlock(chat.lastMessagePreview, modify(SingleLine, Flex1))
                            }
                            row(TextSmall) {
                                textBlock(usernames, modify(SingleLine, Flex1, MinWidth(16), OpacityHigh))
                                textBlock(chat.lastMessageAt.toPastFormat(), OpacityHigh)
                            }
                        }
                    }.onClick {
                        model.openChat(chat)
                    }
                }
            }
        }
        row(modify(Height(7), JustifyContentCenter, Padding(1), IconSize(5))) {
            button(SvgFile.Mail.large, "Inbox", { model.setIsArchive(false) })
                .flowModifier(model.isArchiveState.tapOf { !it }, PrimaryFg, contentScope)
            button(SvgFile.Database.large, "Archive", { model.setIsArchive(true) })
                .flowModifier(model.isArchiveState, PrimaryFg, contentScope)
        }
    }
}

fun AppendScope.starBadge(badge: StarBadge) {
    when (val thumb = badge.thumb) {
        null -> box(modify(Aspect1, BorderRadius50P, Outline, CardBg)) {
            span(badge.username.value.first().uppercase(), modify(PlaceSelfCenter, TextLarge, Bold))
        }
        else -> image(thumb, modify(Aspect1, BorderRadius50P, Outline))
    }
}

context(model: Inbox, star: Star)
private fun ViewScope.messageList() {
    flowBlock(model.openChatState, modify(InboxStyle.MessageList, Flex2, FlexColumn, PositionRelative)) { chat ->
        workSignal(model.messageCursorState, modify(Top0, Right0))
        if (chat == null) {
            box(Height100Pct) {
                lottie(LottieFile.Ghost, modify(PlaceSelfCenter, MaxHeight(32), OpacityLow))
            }
            return@flowBlock
        }
        val messenger = MessageStore()

        lazyColumn(
            list = model.messageList,
            mod = modify(Flex1, PaddingTop(1), FlexColumn, FlexReverse, BorderRadius1),
            scrollState = model.messageScrollState
        ) { message ->
            val index = model.messageList.liveItems.indexOf(message)
            val nextAuthor = model.messageList.liveItems.getOrNull(index + 1)?.author
            if (message.author != nextAuthor) {
                filigree(MarginBottom(1)) {
                    row(modify(AlignItemsCenter, Gap(0))) {
                        textBlock(message.author.value, modify(TextSmall, OpacityHigh))
                        if (message.author.isAgent) icon(SvgFile.Robot.small)
                    }
                }
            }

            row(AlignItemsCenter) {
                card(modify(ZenBg, BorderRadius1, PaddingX(2), FadeIn, Flex1)) {
                    markdown(message.content)
                }
                if (message.author != star.username) {
                    icon(SvgFile.Flag.small, OpacityLow).onClick {
                        startReport(ReportTarget(message.messageId.value, RecordType.Message, "message"))
                    }
                }
            }
        }

        column(modify(MinHeight(16), MaxHeight(50.pct), MarginBottom(1))) {
            val replyState = storeOf(Markdown.Empty)

            fun onSubmit() = launchEffect {
                if (model.sendReply(replyState.now, messenger)) {
                    replyState.set { Markdown.Empty }
                }
            }

            markdownEditor(
                replyState,
                mod = modify(Flex1, OverflowYScroll), onEnterSubmit = ::onSubmit
            )
            formSubmit("send", ::onSubmit, messenger, Zen)
        }
    }
}