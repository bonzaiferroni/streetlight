package streetlight.web.view

import koala.dom.*
import koala.dom.component.*
import koala.dom.layout.*
import koala.modifier.*
import kabinet.utils.toAgoFormat
import kampfire.api.isAgent
import kampfire.model.Url
import koala.SvgFile
import streetlight.model.data.FlagReport
import streetlight.model.ui.StarRoute
import streetlight.web.layout.cell
import streetlight.web.layout.cellGrid
import streetlight.web.dom.layout.centeredText
import streetlight.web.model.ReportDesk
import streetlight.web.model.api
import streetlight.web.model.toaster

/** The open reports, newest first, each with a way to close it. */
fun ViewScope.viewReports() {
    val model = ReportDesk(contentScope, api.flag, toaster)
    flowBlock(model.reportsState, modify(FlexColumn, MarginTop(1))) { reports ->
        when {
            reports == null -> Unit
            reports.isEmpty() -> centeredText("No open reports.")
            else -> reports.forEach { reportCard(it, model) }
        }
    }
}

private fun ViewScope.reportCard(report: FlagReport, model: ReportDesk) {
    column(Card) {
        row(AlignItemsCenter) {
            strong(report.policyLabel ?: "Something else", Flex1)
            button("close", onClick = { model.close(report.flag.flagId) })
        }
        report.flag.note?.let { textBlock(it) }
        report.flag.recordText?.let { card(ZenBg) { +it } }
        cellGrid {
            when (val reporter = report.reporter) {
                null -> cell(SvgFile.SomeoneSmall, "Someone")
                else -> cell(if (reporter.isAgent) SvgFile.Robot.small else SvgFile.SomeoneSmall, reporter.value, StarRoute(reporter))
            }
            val record = report.flag.recordType.label.lowercase()
            when (val path = report.recordPath) {
                null -> cell(SvgFile.Flag.small, record)
                else -> cell(SvgFile.Flag.small, record, Url(path))
            }
            cell(SvgFile.Clock.small, report.flag.updatedAt.toAgoFormat())
        }
    }
}
