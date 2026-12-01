package streetlight.web.layout

import koala.component.column
import koala.component.row
import koala.component.section
import koala.modifier.*
import kotlinx.html.DIV
import kotlinx.html.FlowContent
import kotlinx.html.SECTION
import streetlight.web.page.AppFooterStyle
import streetlight.web.page.appFooter
import streetlight.model.ui.TopBar
import streetlight.web.page.topBar

/** The page of a shell: the logo's [topBar], then [content] in a body section closed by the footer. */
fun FlowContent.mainBody(
    sourceFile: String,
    mod: Modifier? = null,
    header: (DIV.() -> Unit)? = { topBar(TopBar.Logo) },
    content: SECTION.() -> Unit
) = pageBody(sourcePathShell(sourceFile), mod, header, content)

/**
 * The shape every body shares: what [header] builds, then [content] in a body section closed by a footer linking
 * [sourcePath].
 */
fun FlowContent.pageBody(
    sourcePath: String,
    mod: Modifier?,
    header: (DIV.() -> Unit)?,
    content: SECTION.() -> Unit,
) {
    column(modify(BodyStyle.ShellColumn, mod)) {
        header?.invoke(this)
        section(BodyStyle.MainColumn) {
            content()
            appFooter(sourcePath)
        }
    }
}

fun FlowContent.columnRow(
    mod: Modifier? = null,
    content: DIV.() -> Unit,
) {
    row(modify(BodyStyle.ColumnRow, mod)) {
        content()
    }
}

object BodyStyle {
    val ShellColumnClass = Class("shell-column")
    val MainColumnClass = Class("main-column")
    val ShellColumn = modify(Gap0, ShellColumnClass)
    val MainColumn = modify(Gap(4), MainColumnClass)
    val ZenColumn = modify(Gap(8))
    val ColumnRow = Class("column-row")
}

//language="CSS"
val BodyCss = with(BodyStyle) { """
/* at least the viewport tall, so a short page leaves room for its footer at the bottom */
$ShellColumnClass { min-height: 100dvh; }

/* the room under the header, the footer at its bottom or right below content that fills it */
$MainColumnClass {
    flex: 1;

    > ${AppFooterStyle.Footer} { margin-block-start: auto; }
}

$ColumnRow {
    display: flex;
    flex-wrap: wrap;
    gap: var(--unit-2);
    justify-content: center;
    
    > * {
        flex: 1 1 400px;
        min-width: 0;
        max-width: 540px;
    }
}
"""}

fun sourcePathView(filename: String) = "web/src/jsMain/kotlin/streetlight/web/view/${filename}"
fun sourcePathShell(filename: String) = "web/src/commonMain/kotlin/streetlight/web/shell/${filename}"
