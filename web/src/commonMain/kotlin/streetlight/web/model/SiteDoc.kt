package streetlight.web.model

import kampfire.api.toMarkdown
import koala.SiteImage
import koala.model.Doc
import koala.model.DocSection
import koala.model.docTreeOf
import koala.model.toTable
import streetlight.web.shell.AboutLuke
import streetlight.web.shell.AccountDeletionContent
import streetlight.web.shell.IdeasContent
import streetlight.web.shell.InformationSharedContent
import streetlight.web.shell.PrivacyIntro
import streetlight.web.shell.UpcomingSectionsContent

/** The site's own docs, such as About and Privacy. */
object SiteDoc {
    /** The title of the privacy policy's section on deletion, which its id is made from. */
    const val DeletionTitle = "Deleting your account"

    val About = Doc("about-streetlight", "About Streetlight", "[Intro Content]".toMarkdown())

    val Team = Doc("about-team", "The Team", listOf(
        DocSection("Luke", AboutLuke)
    ))

    val Ideas = Doc("about-ideas", "Theory", IdeasContent)

    val Roadmap = Doc("about-roadmap", "Roadmap Page", "[information]".toMarkdown())

    val Privacy = Doc(
        docId = "privacy-policy", title = "Privacy on Streetlight",
        sections = listOf(
            DocSection(null, PrivacyIntro),
            DocSection("Information shared on Streetlight", InformationSharedContent),
            DocSection(DeletionTitle, AccountDeletionContent),
            DocSection("Upcoming Sections", UpcomingSectionsContent),
        ),
        image = SiteImage.crossing
    )
}

/** The site docs as a tree, for their navigation. */
val SiteDocTree by lazy {
    docTreeOf {
        add(SiteDoc.About) {
            add(SiteDoc.Team)
            add(SiteDoc.Ideas)
            add(SiteDoc.Roadmap)
        }
        add(SiteDoc.Privacy)
    }
}

/** The site docs by id. */
val SiteDocTable by lazy {
    SiteDocTree.toTable()
}